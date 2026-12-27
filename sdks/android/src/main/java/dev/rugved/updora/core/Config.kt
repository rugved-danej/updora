package dev.rugved.updora.core

import androidx.annotation.RawRes
import dev.rugved.updora.changelog.ChangelogParser
import dev.rugved.updora.changelog.MarkdownChangelogParser
import dev.rugved.updora.extension.UpdoraExtension
import dev.rugved.updora.source.ReleaseSource
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** Customizable labels used across Updora's Compose dialogs, banners, dock, and notifications. */
data class UpdateStrings(
    val updateAvailableTitle: String = "Update available",
    val checkingTitle: String = "Checking for updates…",
    val checkingDescription: String = "Checking for updates…",
    val downloadingTitle: String = "Downloading update",
    val readyToInstallTitle: String = "Ready to install",
    val installingTitle: String = "Installing update",
    val installingHint: String = "Confirm installation in the system prompt",
    val installFailedTitle: String = "Update failed",
    val failedDescription: String = "Check your internet connection and try again.",
    val updateCompletedTitle: String = "Update completed",
    val upToDateTitle: String = "You are up to date",
    val upToDateDescription: String = "You are running the latest version.",
    val notConfiguredTitle: String = "Updates unavailable",
    val notConfiguredDescription: String = "Update server is not configured yet.",
    val updatesHeaderTitle: String = "Updates",
    val downloadAction: String = "Download",
    val installAction: String = "Install",
    val retryAction: String = "Retry",
    val checkAgainAction: String = "Check again",
    val historyAction: String = "History",
    val laterAction: String = "Later",
    val closeAction: String = "Close",
    val cancelAction: String = "Cancel",
    val minimizeAction: String = "Minimize",
    val changelogTitle: String = "Changelog",
    val earlierReleasesTitle: String = "Earlier releases",
    val noOlderReleases: String = "No earlier releases",
    val olderFailedMessage: String = "Couldn't load earlier releases",
    val notReadyMessage: String = "This release isn't ready to download yet. Check again in a moment.",
    val waitingForNetwork: String = "Waiting for network...",
    val releasePageAction: String = "GitHub",
    val showAllAction: String = "Show all",
    val showLessAction: String = "Show less",
    val tapToReviewInstallHint: String = "Tap to review & install",
    val prereleaseReviewHint: String = "Pre-release · Tap to review notes",
    val tapToUpdateHint: String = "Tap to review & update",
    val prereleaseUpdateHint: String = "Pre-release · Tap to update",
    val downloadingPrefix: String = "Downloading",
    val readyToInstallSuffix: String = "ready to install",
    val installingPrefix: String = "Installing",
    val policyDialogTitle: String = "Auto-update behavior",
    val unableToCheckMessage: String = "Unable to check for updates",
    val unableToLoadDetailsMessage: String = "Unable to load update details",
    val installFailedFallbackMessage: String = "Installation failed",
    val downloadFailedMessage: String = "Failed to download update",
    val missingApkMessage: String = "Downloaded update file is missing",
    val unableToLoadChangelogMessage: String = "Unable to load changelog",
    val meteredTitle: String = "Download on mobile data?",
    val meteredMessage: String = "You are on a metered connection. Download this update anyway?",
    val meteredConfirm: String = "Download",
    val notificationChannelName: String = "App Updates",
    val notificationChannelDescription: String = "Alerts when a newer app release is available",
    val notificationTitle: String = "Update available",
    val notificationBodyPrefix: String = "Version"
)

/**
 * Optional sound hooks played when an update is found or an installation completes.
 *
 * Provide either raw audio resources ([updateAvailableRes] / [updateCompletedRes])
 * or custom callbacks ([onUpdateAvailable] / [onUpdateCompleted]) for full control.
 */
data class UpdateSoundConfig(
    @RawRes val updateAvailableRes: Int = 0,
    @RawRes val updateCompletedRes: Int = 0,
    val onUpdateAvailable: (() -> Unit)? = null,
    val onUpdateCompleted: (() -> Unit)? = null
)

/** Optional lifecycle callbacks for host apps needing analytics, logging, or custom reactions. */
data class UpdateCallbacks(
    val onStageChanged: ((UpdateStage) -> Unit)? = null,
    val onCheckResult: ((UpdateCheckResult) -> Unit)? = null,
    val onDownloadProgress: ((downloadedBytes: Long, totalBytes: Long) -> Unit)? = null,
    val onInstallOutcome: ((InstallOutcome) -> Unit)? = null
)

/** Full configuration for an Updora instance. Most users can start via `dev.rugved.updora.Updora`. */
data class UpdateConfig(
    val appName: String,
    val currentVersion: String,
    val fileProviderAuthority: String,
    val releaseSource: ReleaseSource,
    val httpClient: OkHttpClient = defaultHttpClient(),
    val userAgent: String = "Updora/1.2",
    val customHeaders: Map<String, String> = emptyMap(),
    val enabled: Boolean = true,
    val channelProvider: () -> ReleaseChannel = { ReleaseChannel.STABLE },
    val policyProvider: () -> AutoUpdatePolicy = { AutoUpdatePolicy.CHECK_ONLY },
    val intervalProvider: () -> UpdateCheckInterval = { UpdateCheckInterval.DAILY },
    val intervalMinutesProvider: (() -> Long)? = null,
    val versionComparator: VersionComparator = SemVerComparator,
    val changelogParser: ChangelogParser = MarkdownChangelogParser,
    val changelogMode: ChangelogMode = ChangelogMode.AUTO,
    val installStrategy: InstallStrategy = InstallStrategy.PACKAGE_INSTALLER_SESSION,
    val resultReuseWindowMs: Long = 15_000L,
    val stagingFileName: String = "app_update.apk",
    val notificationChannelId: String = "app_updates",
    val notificationIconRes: Int = 0,
    val notificationId: Int = 4201,
    val strings: UpdateStrings = UpdateStrings(),
    val sounds: UpdateSoundConfig = UpdateSoundConfig(),
    val callbacks: UpdateCallbacks = UpdateCallbacks(),
    val extensionsDirectory: File? = null,
    val extensions: List<UpdoraExtension> = emptyList(),
    val stagingDirectoryProvider: ((cacheDir: File) -> File)? = null
) {
    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
