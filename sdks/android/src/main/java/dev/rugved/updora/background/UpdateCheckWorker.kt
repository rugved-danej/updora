package dev.rugved.updora.background

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.rugved.updora.core.ChangelogMode
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.UpdateCheckInterval
import dev.rugved.updora.core.UpdateConfig
import dev.rugved.updora.engine.UpdateRepository
import dev.rugved.updora.source.GitHubReleaseSource
import dev.rugved.updora.source.JsonReleaseSource
import java.util.concurrent.TimeUnit

/** Connects your app's single [UpdateRepository] instance to [UpdateCheckWorker]. */
object UpdateWorkerBridge {
    @Volatile
    var repositoryProvider: ((Context) -> UpdateRepository)? = null

    @Volatile
    var notificationsProvider: ((Context) -> UpdateNotifications)? = null

    @Volatile
    var enabledProvider: ((Context) -> Boolean)? = null
}

/**
 * Persists minimal release-source settings so [UpdateCheckWorker] can still
 * check for updates if Android wakes the worker in a fresh cold-start process.
 */
internal object WorkerSnapshotStore {
    private const val PREFS_NAME = "updora_worker_snapshot"
    private const val KEY_TYPE = "source_type"
    private const val KEY_OWNER = "owner"
    private const val KEY_REPO = "repo"
    private const val KEY_MANIFEST_URL = "manifest_url"
    private const val KEY_CHANGELOG_URL = "changelog_url"
    private const val KEY_APP_NAME = "app_name"
    private const val KEY_VERSION = "current_version"
    private const val KEY_CHANNEL = "channel"
    private const val KEY_MODE = "changelog_mode"
    private const val KEY_NOTIF_CHANNEL = "notif_channel"
    private const val KEY_NOTIF_ICON = "notif_icon"
    private const val KEY_NOTIF_ID = "notif_id"

    fun saveGitHub(context: Context, owner: String, repo: String, config: UpdateConfig) {
        saveCommon(context, config).apply {
            putString(KEY_TYPE, "github")
            putString(KEY_OWNER, owner)
            putString(KEY_REPO, repo)
        }.apply()
    }

    fun saveManifest(context: Context, manifestUrl: String, changelogUrl: String?, config: UpdateConfig) {
        saveCommon(context, config).apply {
            putString(KEY_TYPE, "manifest")
            putString(KEY_MANIFEST_URL, manifestUrl)
            putString(KEY_CHANGELOG_URL, changelogUrl)
        }.apply()
    }

    private fun saveCommon(context: Context, config: UpdateConfig) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putString(KEY_APP_NAME, config.appName)
            putString(KEY_VERSION, config.currentVersion)
            putString(KEY_CHANNEL, config.channelProvider().name)
            putString(KEY_MODE, config.changelogMode.name)
            putString(KEY_NOTIF_CHANNEL, config.notificationChannelId)
            putInt(KEY_NOTIF_ICON, config.notificationIconRes)
            putInt(KEY_NOTIF_ID, config.notificationId)
        }

    fun restoreConfig(context: Context): UpdateConfig? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val type = prefs.getString(KEY_TYPE, null) ?: return null
        val appName = prefs.getString(KEY_APP_NAME, null) ?: return null
        val version = prefs.getString(KEY_VERSION, null) ?: return null
        val source = when (type) {
            "github" -> {
                val owner = prefs.getString(KEY_OWNER, null) ?: return null
                val repo = prefs.getString(KEY_REPO, null) ?: return null
                GitHubReleaseSource(owner = owner, repo = repo)
            }
            "manifest" -> {
                val url = prefs.getString(KEY_MANIFEST_URL, null) ?: return null
                JsonReleaseSource(endpointUrl = url, changelogUrl = prefs.getString(KEY_CHANGELOG_URL, null))
            }
            else -> return null
        }
        val channel = runCatching {
            ReleaseChannel.valueOf(prefs.getString(KEY_CHANNEL, ReleaseChannel.STABLE.name)!!)
        }.getOrDefault(ReleaseChannel.STABLE)
        val mode = runCatching {
            ChangelogMode.valueOf(prefs.getString(KEY_MODE, ChangelogMode.AUTO.name)!!)
        }.getOrDefault(ChangelogMode.AUTO)

        return UpdateConfig(
            appName = appName,
            currentVersion = version,
            fileProviderAuthority = "${context.applicationContext.packageName}.files",
            releaseSource = source,
            channelProvider = { channel },
            changelogMode = mode,
            notificationChannelId = prefs.getString(KEY_NOTIF_CHANNEL, "app_updates") ?: "app_updates",
            notificationIconRes = prefs.getInt(KEY_NOTIF_ICON, 0),
            notificationId = prefs.getInt(KEY_NOTIF_ID, 4201)
        )
    }
}

/** WorkManager job that checks for updates periodically while connected to a network. */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val enabled = UpdateWorkerBridge.enabledProvider?.invoke(applicationContext) ?: true
        if (!enabled) return Result.success()

        val liveRepo = UpdateWorkerBridge.repositoryProvider?.invoke(applicationContext)
        val fallbackConfig = if (liveRepo == null) WorkerSnapshotStore.restoreConfig(applicationContext) else null
        val repository = liveRepo
            ?: fallbackConfig?.let { UpdateRepository(applicationContext, it) }
            ?: return Result.success()
        val notifications = UpdateWorkerBridge.notificationsProvider?.invoke(applicationContext)
            ?: fallbackConfig?.let { UpdateNotifications(applicationContext, it) }

        return try {
            val update = repository.refresh()
            if (update != null) {
                notifications?.showUpdateAvailable(update)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "updora_periodic_check"

        fun schedule(context: Context, interval: UpdateCheckInterval = UpdateCheckInterval.DAILY) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(
                interval.minutes,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setInitialDelay(interval.minutes, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
