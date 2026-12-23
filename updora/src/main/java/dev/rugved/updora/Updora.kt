package dev.rugved.updora

import android.content.Context
import dev.rugved.updora.background.UpdateCheckWorker
import dev.rugved.updora.background.UpdateWorkerBridge
import dev.rugved.updora.background.WorkerSnapshotStore
import dev.rugved.updora.core.AutoUpdatePolicy
import dev.rugved.updora.core.ChangelogMode
import dev.rugved.updora.core.InstallStrategy
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.UpdateCheckInterval
import dev.rugved.updora.core.UpdateConfig
import dev.rugved.updora.engine.UpdateController
import dev.rugved.updora.source.GitHubReleaseSource
import dev.rugved.updora.source.JsonReleaseSource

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
        if (enableBackgroundChecks) {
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
        configure: (UpdateConfig) -> UpdateConfig = { it }
    ): UpdateController {
        val base = UpdateConfig(
            appName = appName,
            currentVersion = currentVersion,
            fileProviderAuthority = "${context.applicationContext.packageName}.files",
            releaseSource = JsonReleaseSource(endpointUrl = manifestUrl, changelogUrl = changelogUrl),
            intervalProvider = { interval },
            changelogMode = changelogMode,
            installStrategy = installStrategy
        )
        val finalConfig = configure(base)
        if (enableBackgroundChecks) {
            WorkerSnapshotStore.saveManifest(context, manifestUrl, changelogUrl, finalConfig)
        }
        return create(context, finalConfig, enableBackgroundChecks, interval)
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
        if (enableBackgroundChecks) {
            UpdateWorkerBridge.repositoryProvider = { controller.repository }
            UpdateWorkerBridge.notificationsProvider = { controller.notifications }
            UpdateWorkerBridge.enabledProvider = { config.policyProvider() != AutoUpdatePolicy.OFF }
            UpdateCheckWorker.schedule(appContext, interval)
        }
        return controller
    }
}
