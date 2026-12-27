package dev.rugved.updora.core

/** Controls where Updora loads changelog entries from. */
enum class ChangelogMode {
    /** Try CHANGELOG.md first; fall back to release description notes when missing. */
    AUTO,

    /** Read only CHANGELOG.md from the configured release source. */
    MARKDOWN_ONLY,

    /** Read only release descriptions (e.g. GitHub Release body notes). */
    RELEASE_NOTES_ONLY
}

/** Release track an app follows when checking for updates. */
enum class ReleaseChannel(val label: String) {
    STABLE("Stable"),
    PRERELEASE("Pre-release")
}

/** Controls how aggressively Updora checks and downloads updates automatically. */
enum class AutoUpdatePolicy(val title: String, val description: String) {
    DOWNLOAD("Auto-download", "Download updates automatically on any connection"),
    WIFI_ONLY("Wi-Fi only", "Download automatically only on unmetered networks"),
    CHECK_ONLY("Check only", "Notify when an update is available"),
    OFF("Off", "Disable automatic update checks");

    /** Only Wi-Fi-only mode pauses manual downloads on mobile data to ask first. */
    val sparesMobileData: Boolean
        get() = this == WIFI_ONLY

    val checksOnLaunch: Boolean
        get() = this != OFF

    fun downloadsOnLaunch(isMetered: Boolean): Boolean =
        this == DOWNLOAD || (this == WIFI_ONLY && !isMetered)
}

/** Frequency for background checks scheduled through WorkManager. */
enum class UpdateCheckInterval(val minutes: Long, val label: String) {
    SIX_HOURS(360L, "Every 6 hours"),
    TWELVE_HOURS(720L, "Every 12 hours"),
    DAILY(1440L, "Daily"),
    WEEKLY(10080L, "Weekly"),
    MONTHLY(43200L, "Monthly")
}

/** Strategy used to hand a downloaded APK (or link) off for installation. */
enum class InstallStrategy {
    /** Opens the standard Android package installer via FileProvider. */
    SYSTEM_INSTALLER,

    /** Streams the APK into a PackageInstaller session, falling back to [SYSTEM_INSTALLER]. */
    PACKAGE_INSTALLER_SESSION,

    /** Opens the release download URL in the browser (no REQUEST_INSTALL_PACKAGES needed). */
    BROWSER_HANDOFF
}

/** Metadata describing a downloadable release asset. */
data class ReleaseAsset(
    val version: String,
    val tag: String,
    val name: String,
    val downloadUrl: String,
    val pageUrl: String,
    val sizeBytes: Long,
    val sha256: String?,
    val notes: String,
    val prerelease: Boolean,
    val publishedAt: String
)

/** One grouped section inside a parsed changelog entry (e.g. Features, Bug Fixes). */
data class ChangelogSection(
    val category: String,
    val items: List<String>
)

/** One version block from a Markdown changelog or release description. */
data class ChangelogEntry(
    val version: String,
    val date: String,
    val isPrerelease: Boolean,
    val sections: List<ChangelogSection>,
    val rawNotes: String
)

/** Outcome of checking a [dev.rugved.updora.source.ReleaseSource]. */
sealed interface UpdateCheckResult {
    data class Available(val asset: ReleaseAsset) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Failed(val error: Throwable) : UpdateCheckResult
}

/** Result returned by [dev.rugved.updora.engine.UpdateInstaller.install]. */
sealed interface InstallOutcome {
    data object Launched : InstallOutcome
    data object Success : InstallOutcome
    data class Failure(val message: String) : InstallOutcome
}

/** Lifecycle stages exposed via [UpdateState.stage]. */
enum class UpdateStage {
    IDLE,
    CHECKING,
    AVAILABLE,
    UP_TO_DATE,
    DOWNLOADING,
    READY_TO_INSTALL,
    INSTALLING,
    INSTALLED,
    FAILED
}

/** Immutable snapshot collected by Compose UI screens. */
data class UpdateState(
    val stage: UpdateStage = UpdateStage.IDLE,
    val channel: ReleaseChannel = ReleaseChannel.STABLE,
    val policy: AutoUpdatePolicy = AutoUpdatePolicy.CHECK_ONLY,
    val interval: UpdateCheckInterval = UpdateCheckInterval.DAILY,
    val currentVersion: String = "",
    val availableRelease: ReleaseAsset? = null,
    val changelogEntries: List<ChangelogEntry> = emptyList(),
    val olderChangelogEntries: List<ChangelogEntry>? = null,
    val newReleaseCount: Int = 0,
    val changelogLoading: Boolean = false,
    val changelogError: String? = null,
    val olderLoading: Boolean = false,
    val olderFailed: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val waitingForNetwork: Boolean = false,
    val showMeteredWarning: Boolean = false,
    val errorMessage: String? = null,
    val lastCheckResult: UpdateCheckResult? = null,
    val lastCheckedAtMs: Long = 0L,
    val notConfigured: Boolean = false
) {
    val downloadProgress: Float
        get() = if (totalBytes <= 0L) 0f else (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)

    val isChecking: Boolean
        get() = stage == UpdateStage.CHECKING

    val hasUpdate: Boolean
        get() = availableRelease != null
}
