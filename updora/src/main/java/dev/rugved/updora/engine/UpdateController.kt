package dev.rugved.updora.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import dev.rugved.updora.background.UpdateNotifications
import dev.rugved.updora.core.ChangelogMode
import dev.rugved.updora.core.InstallOutcome
import dev.rugved.updora.core.InstallStrategy
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.UpdateCheckResult
import dev.rugved.updora.core.UpdateConfig
import dev.rugved.updora.core.UpdateStage
import dev.rugved.updora.core.UpdateState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * Coordinates update checks, changelog loading, verified downloads, network
 * state monitoring, and APK installation behind a single [StateFlow].
 */
class UpdateController(
    context: Context,
    val config: UpdateConfig,
    val repository: UpdateRepository = UpdateRepository(context, config),
    private val installer: UpdateInstaller = UpdateInstaller(
        context,
        config.fileProviderAuthority,
        config.installStrategy
    ),
    val notifications: UpdateNotifications = UpdateNotifications(context, config),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(
        UpdateState(
            channel = config.channelProvider(),
            policy = config.policyProvider(),
            interval = config.intervalProvider(),
            currentVersion = config.currentVersion
        )
    )
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var changelogJob: Job? = null
    private var olderJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun checkOnLaunchIfEnabled() {
        val policy = config.policyProvider()
        syncPreferences()
        if (!policy.checksOnLaunch) return
        checkForUpdate(autoTriggered = true)
    }

    fun syncPreferences() {
        _state.update {
            it.copy(
                channel = config.channelProvider(),
                policy = config.policyProvider(),
                interval = config.intervalProvider(),
                currentVersion = config.currentVersion
            )
        }
    }

    fun checkForUpdate(autoTriggered: Boolean = false) {
        val channel = config.channelProvider()
        val policy = config.policyProvider()
        activeJob?.cancel()
        activeJob = scope.launch {
            _state.update {
                it.copy(
                    stage = UpdateStage.CHECKING,
                    channel = channel,
                    policy = policy,
                    currentVersion = config.currentVersion,
                    errorMessage = null,
                    showMeteredWarning = false
                )
            }
            val asset = repository.refresh(channel)
            when (val result = repository.lastCheck.value) {
                is UpdateCheckResult.Available -> {
                    _state.update {
                        it.copy(
                            stage = UpdateStage.AVAILABLE,
                            availableRelease = asset,
                            lastCheckResult = result,
                            errorMessage = null
                        )
                    }
                    loadChangelog()
                    if (autoTriggered && policy.downloadsOnLaunch(isNetworkMetered())) {
                        downloadUpdate(ignoreMeteredCheck = true)
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _state.update {
                        it.copy(
                            stage = UpdateStage.UP_TO_DATE,
                            availableRelease = null,
                            lastCheckResult = result,
                            errorMessage = null
                        )
                    }
                    loadChangelog()
                }
                is UpdateCheckResult.Failed -> {
                    _state.update {
                        it.copy(
                            stage = UpdateStage.FAILED,
                            lastCheckResult = result,
                            errorMessage = result.error.message ?: "Unable to check for updates"
                        )
                    }
                }
                null -> _state.update { it.copy(stage = UpdateStage.IDLE) }
            }
        }
    }

    fun downloadUpdate(ignoreMeteredCheck: Boolean = false) {
        val release = _state.value.availableRelease ?: return
        val policy = config.policyProvider()
        if (policy.sparesMobileData && isNetworkMetered() && !ignoreMeteredCheck) {
            _state.update { it.copy(showMeteredWarning = true) }
            return
        }
        if (config.installStrategy == InstallStrategy.BROWSER_HANDOFF) {
            val outcome = installer.install(repository.downloadedApk, release.downloadUrl.ifBlank { release.pageUrl })
            if (outcome is InstallOutcome.Failure) {
                _state.update { it.copy(stage = UpdateStage.FAILED, errorMessage = outcome.message) }
            }
            return
        }
        activeJob?.cancel()
        activeJob = scope.launch {
            startNetworkObserver()
            _state.update {
                it.copy(
                    stage = UpdateStage.DOWNLOADING,
                    downloadedBytes = 0L,
                    totalBytes = release.sizeBytes.coerceAtLeast(0L),
                    waitingForNetwork = !isNetworkConnected(),
                    showMeteredWarning = false,
                    errorMessage = null
                )
            }
            try {
                val apkFile = repository.download(release) { downloaded, total ->
                    _state.update {
                        it.copy(
                            downloadedBytes = downloaded,
                            totalBytes = if (total > 0L) total else it.totalBytes,
                            waitingForNetwork = false
                        )
                    }
                }
                stopNetworkObserver()
                _state.update { it.copy(stage = UpdateStage.READY_TO_INSTALL, waitingForNetwork = false) }
                installDownloadedApk(apkFile, release)
            } catch (cancelled: CancellationException) {
                stopNetworkObserver()
                _state.update { it.copy(waitingForNetwork = false) }
                throw cancelled
            } catch (error: Throwable) {
                stopNetworkObserver()
                _state.update {
                    it.copy(
                        stage = UpdateStage.FAILED,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        waitingForNetwork = false,
                        errorMessage = error.message ?: "Failed to download update"
                    )
                }
            }
        }
    }

    fun installUpdate() {
        val release = _state.value.availableRelease
        if (!repository.hasDownloadedApk()) {
            _state.update {
                it.copy(
                    stage = if (release != null) UpdateStage.AVAILABLE else UpdateStage.IDLE,
                    errorMessage = "Downloaded update file is missing"
                )
            }
            return
        }
        installDownloadedApk(repository.downloadedApk, release)
    }

    private fun installDownloadedApk(apkFile: File, release: ReleaseAsset?) {
        _state.update { it.copy(stage = UpdateStage.INSTALLING, errorMessage = null) }
        when (val outcome = installer.install(apkFile, release?.downloadUrl ?: release?.pageUrl)) {
            InstallOutcome.Launched -> _state.update { it.copy(stage = UpdateStage.READY_TO_INSTALL) }
            InstallOutcome.Success -> _state.update { it.copy(stage = UpdateStage.INSTALLED) }
            is InstallOutcome.Failure -> _state.update {
                it.copy(stage = UpdateStage.FAILED, errorMessage = outcome.message)
            }
        }
    }

    fun loadChangelog() {
        changelogJob?.cancel()
        changelogJob = scope.launch {
            _state.update { it.copy(changelogLoading = true, changelogError = null) }
            val release = _state.value.availableRelease
            val targetIsPrerelease = release?.prerelease == true ||
                config.versionComparator.isPrerelease(config.currentVersion)
            try {
                val targetChannel = if (targetIsPrerelease) ReleaseChannel.PRERELEASE else ReleaseChannel.STABLE
                val allEntries = when (config.changelogMode) {
                    ChangelogMode.RELEASE_NOTES_ONLY -> repository.fetchReleaseNoteEntries(targetChannel)
                    ChangelogMode.MARKDOWN_ONLY -> repository.fetchChangelogEntries(targetIsPrerelease)
                    ChangelogMode.AUTO -> {
                        val md = repository.fetchChangelogEntries(targetIsPrerelease)
                        md.ifEmpty { repository.fetchReleaseNoteEntries(targetChannel) }
                    }
                }
                val allowFallback = config.changelogMode != ChangelogMode.MARKDOWN_ONLY
                val normalizedInstalled = config.versionComparator.normalize(config.currentVersion)
                val newer = if (release == null) {
                    emptyList()
                } else {
                    val candidates = config.changelogParser.entriesNewerThan(
                        allEntries,
                        normalizedInstalled,
                        config.versionComparator
                    )
                    val filtered = if (targetIsPrerelease) candidates else candidates.filterNot { it.isPrerelease }
                    if (filtered.isEmpty() && allowFallback) {
                        listOf(config.changelogParser.fromReleaseNotes(release))
                    } else {
                        filtered
                    }
                }
                val installedIdx = allEntries.indexOfFirst {
                    config.versionComparator.normalize(it.version) == normalizedInstalled
                }
                val installedRun = when {
                    installedIdx < 0 -> emptyList()
                    allEntries[installedIdx].isPrerelease -> {
                        val run = allEntries.drop(installedIdx).takeWhile { it.isPrerelease }
                        run + listOfNotNull(allEntries.getOrNull(installedIdx + run.size))
                    }
                    else -> listOf(allEntries[installedIdx])
                }
                val shownVersions = newer.map { config.versionComparator.normalize(it.version) }.toSet()
                val display = newer + installedRun.filter {
                    config.versionComparator.normalize(it.version) !in shownVersions
                }
                _state.update {
                    it.copy(
                        changelogEntries = display.ifEmpty {
                            if (release != null && allowFallback) listOf(config.changelogParser.fromReleaseNotes(release))
                            else allEntries.take(3)
                        },
                        newReleaseCount = newer.size,
                        changelogLoading = false
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                val fallback = if (config.changelogMode != ChangelogMode.MARKDOWN_ONLY) {
                    release?.let { listOf(config.changelogParser.fromReleaseNotes(it)) }
                } else {
                    null
                }
                if (!fallback.isNullOrEmpty()) {
                    _state.update {
                        it.copy(
                            changelogEntries = fallback,
                            newReleaseCount = 1,
                            changelogLoading = false,
                            changelogError = null
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            changelogLoading = false,
                            changelogError = error.message ?: "Unable to load changelog"
                        )
                    }
                }
            }
        }
    }

    fun loadOlderChangelog() {
        val current = _state.value
        if (current.olderLoading || current.olderChangelogEntries != null) return
        val exclude = current.changelogEntries
            .map { config.versionComparator.normalize(it.version) }
            .toSet()
        olderJob?.cancel()
        olderJob = scope.launch {
            _state.update { it.copy(olderLoading = true, olderFailed = false) }
            try {
                val entries = when (config.changelogMode) {
                    ChangelogMode.RELEASE_NOTES_ONLY -> repository.fetchReleaseNoteEntries(ReleaseChannel.STABLE)
                    ChangelogMode.MARKDOWN_ONLY -> repository.fetchChangelogEntries(forPrereleaseBranch = false)
                    ChangelogMode.AUTO -> repository.fetchChangelogEntries(forPrereleaseBranch = false)
                        .ifEmpty { repository.fetchReleaseNoteEntries(ReleaseChannel.STABLE) }
                }
                val older = entries.filter {
                    val norm = config.versionComparator.normalize(it.version)
                    norm !in exclude && !it.isPrerelease
                }
                _state.update {
                    it.copy(olderChangelogEntries = older, olderLoading = false, olderFailed = false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _state.update { it.copy(olderLoading = false, olderFailed = true) }
            }
        }
    }

    fun resetOlderChangelog() {
        olderJob?.cancel()
        _state.update { it.copy(olderChangelogEntries = null, olderLoading = false, olderFailed = false) }
    }

    fun dismissMeteredWarning() {
        _state.update { it.copy(showMeteredWarning = false) }
    }

    fun resetState() {
        activeJob?.cancel()
        stopNetworkObserver()
        _state.update {
            it.copy(
                stage = if (it.availableRelease != null) UpdateStage.AVAILABLE else UpdateStage.IDLE,
                downloadedBytes = 0L,
                totalBytes = 0L,
                waitingForNetwork = false,
                errorMessage = null,
                showMeteredWarning = false
            )
        }
    }

    private fun startNetworkObserver() {
        stopNetworkObserver()
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _state.update { it.copy(waitingForNetwork = false) }
            }

            override fun onLost(network: Network) {
                _state.update {
                    if (it.stage == UpdateStage.DOWNLOADING) it.copy(waitingForNetwork = !isNetworkConnected())
                    else it
                }
            }
        }
        networkCallback = callback
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, callback)
        }
    }

    private fun stopNetworkObserver() {
        val cb = networkCallback ?: return
        networkCallback = null
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
    }

    private fun isNetworkConnected(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val capabilities = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isNetworkMetered(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val capabilities = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
}
