package dev.rugved.updora

import android.content.Context
import dev.rugved.updora.background.UpdateCheckWorker
import dev.rugved.updora.background.UpdateWorkerBridge
import dev.rugved.updora.background.WorkerSnapshotStore
import dev.rugved.updora.core.AutoUpdatePolicy
import dev.rugved.updora.core.ChangelogMode
import dev.rugved.updora.core.InstallStrategy
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.UpdateCheckInterval
import dev.rugved.updora.core.UpdateCheckResult
import dev.rugved.updora.core.UpdateConfig
import dev.rugved.updora.core.VersionComparator
import dev.rugved.updora.engine.UpdateController
import dev.rugved.updora.source.GitHubReleaseSource
import dev.rugved.updora.source.JsonReleaseSource
import dev.rugved.updora.source.ReleaseSource
import okhttp3.OkHttpClient

/**
 * Beginner-friendly entry point for setting up Updora in a few lines of Kotlin.
 *
 * ```kotlin
 * val updater = Updora.github(
 *     context = this,
 *     owner = "rugved-danej",
 *     repo = "my-app",
 *     currentVersion = BuildConfig.VERSION_NAME
 * )
 * ```
 */
object Updora {

    /** Creates an [UpdateController] backed by GitHub Releases and wires WorkManager automatically. */
    fun github(
        context: Context,
        owner: String,
        repo: String,
        currentVersion: String,
        appName: String = repo,
        channelProvider: () -> ReleaseChannel = { ReleaseChannel.STABLE },
        policyProvider: () -> AutoUpdatePolicy = { AutoUpdatePolicy.WIFI_ONLY },
        interval: UpdateCheckInterval = UpdateCheckInterval.DAILY,
        changelogMode: ChangelogMode = ChangelogMode.AUTO,
        installStrategy: InstallStrategy = InstallStrategy.PACKAGE_INSTALLER_SESSION,
        enableBackgroundChecks: Boolean = true,
        configure: (UpdateConfig) -> UpdateConfig = { it }
    ): UpdateController {
        val base = UpdateConfig(
            appName = appName,
            currentVersion = currentVersion,
            fileProviderAuthority = "${context.applicationContext.packageName}.files",
            releaseSource = GitHubReleaseSource(owner = owner, repo = repo),
            channelProvider = channelProvider,
            policyProvider = policyProvider,
            intervalProvider = { interval },
            changelogMode = changelogMode,
            installStrategy = installStrategy
        )
        val finalConfig = configure(base)
        if (enableBackgroundChecks && finalConfig.enabled) {
            WorkerSnapshotStore.saveGitHub(context, owner, repo, finalConfig)
        }
        return create(context, finalConfig, enableBackgroundChecks, interval)
    }

    /** Creates an [UpdateController] backed by a static JSON manifest shared with `updora`. */
    fun manifest(
        context: Context,
        manifestUrl: String,
        currentVersion: String,
        appName: String,
        changelogUrl: String? = null,
        changelogMode: ChangelogMode = ChangelogMode.AUTO,
        installStrategy: InstallStrategy = InstallStrategy.PACKAGE_INSTALLER_SESSION,
        enableBackgroundChecks: Boolean = true,
        interval: UpdateCheckInterval = UpdateCheckInterval.DAILY,
        headers: Map<String, String> = emptyMap(),
        userAgent: String = "Updora/1.2",
        configure: (UpdateConfig) -> UpdateConfig = { it }
    ): UpdateController {
        val draft = UpdateConfig(
            appName = appName,
            currentVersion = currentVersion,
            fileProviderAuthority = "${context.applicationContext.packageName}.files",
            releaseSource = JsonReleaseSource(
                endpointUrl = manifestUrl,
                changelogUrl = changelogUrl,
                userAgent = userAgent,
                headers = headers
            ),
            userAgent = userAgent,
            customHeaders = headers,
            intervalProvider = { interval },
            changelogMode = changelogMode,
            installStrategy = installStrategy
        )
        val configured = configure(draft)
        val finalConfig = if (
            configured.releaseSource is JsonReleaseSource &&
            (configured.customHeaders != headers || configured.userAgent != userAgent)
        ) {
            configured.copy(
                releaseSource = JsonReleaseSource(
                    endpointUrl = manifestUrl,
                    changelogUrl = changelogUrl,
                    userAgent = configured.userAgent,
                    headers = configured.customHeaders
                )
            )
        } else {
            configured
        }
        if (enableBackgroundChecks && finalConfig.enabled) {
            WorkerSnapshotStore.saveManifest(context, manifestUrl, changelogUrl, finalConfig)
        }
        return create(context, finalConfig, enableBackgroundChecks, interval)
    }

    /** Creates a disabled [UpdateController] when no update server is configured yet. */
    fun disabled(
        context: Context,
        currentVersion: String,
        appName: String,
        configure: (UpdateConfig) -> UpdateConfig = { it }
    ): UpdateController {
        val noOpSource = object : ReleaseSource {
            override suspend fun fetchLatestRelease(
                client: OkHttpClient,
                channel: ReleaseChannel,
                currentVersion: String,
                comparator: VersionComparator
            ): UpdateCheckResult = UpdateCheckResult.UpToDate

            override suspend fun fetchChangelogMarkdown(
                client: OkHttpClient,
                forPrereleaseBranch: Boolean
            ): String = ""

            override suspend fun fetchReleaseHistory(
                client: OkHttpClient,
                channel: ReleaseChannel,
                comparator: VersionComparator
            ): List<ReleaseAsset> = emptyList()
        }
        val base = UpdateConfig(
            appName = appName,
            currentVersion = currentVersion,
            fileProviderAuthority = "${context.applicationContext.packageName}.files",
            releaseSource = noOpSource,
            enabled = false,
            policyProvider = { AutoUpdatePolicy.OFF }
        )
        return create(context, configure(base), enableBackgroundChecks = false)
    }

    /** Low-level factory when you supply a full custom [UpdateConfig]. */
    fun create(
        context: Context,
        config: UpdateConfig,
        enableBackgroundChecks: Boolean = true,
        interval: UpdateCheckInterval = config.intervalProvider()
    ): UpdateController {
        val appContext = context.applicationContext
        val controller = UpdateController(appContext, config)
        if (enableBackgroundChecks && config.enabled) {
            UpdateWorkerBridge.repositoryProvider = { controller.repository }
            UpdateWorkerBridge.notificationsProvider = { controller.notifications }
            UpdateWorkerBridge.enabledProvider = { config.enabled && config.policyProvider() != AutoUpdatePolicy.OFF }
            val minutes = config.intervalMinutesProvider?.invoke() ?: interval.minutes
            UpdateCheckWorker.scheduleMinutes(appContext, minutes)
        } else {
            UpdateCheckWorker.cancel(appContext)
        }
        return controller
    }
}
