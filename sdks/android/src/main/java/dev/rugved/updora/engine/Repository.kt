package dev.rugved.updora.engine

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import dev.rugved.updora.core.ChangelogEntry
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.UpdateCheckResult
import dev.rugved.updora.core.UpdateConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * Single source of truth for update checks, changelog caching, and verified APK staging.
 * Concurrent callers on the same [ReleaseChannel] share a single network call.
 */
class UpdateRepository(
    context: Context,
    val config: UpdateConfig
) {
    private val appContext = context.applicationContext
    private val stagingDir: File =
        config.stagingDirectoryProvider?.invoke(appContext.cacheDir)
            ?: File(appContext.cacheDir, "updater").apply { mkdirs() }

    val downloadedApk: File = File(stagingDir, config.stagingFileName)

    private val _lastCheck = MutableStateFlow<UpdateCheckResult?>(null)
    val lastCheck: StateFlow<UpdateCheckResult?> = _lastCheck.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()
    private val inFlight = mutableMapOf<ReleaseChannel, Deferred<ReleaseAsset?>>()
    private val changelogCache = mutableMapOf<Boolean, List<ChangelogEntry>>()

    @Volatile
    private var requestedChannel: ReleaseChannel? = null

    private class Resolved(
        val channel: ReleaseChannel,
        val resolvedAtMs: Long,
        val asset: ReleaseAsset?
    )

    @Volatile
    private var resolved: Resolved? = null

    suspend fun refresh(
        channel: ReleaseChannel = config.channelProvider(),
        force: Boolean = false
    ): ReleaseAsset? = awaitFetch(channel, force)

    suspend fun getOrRefresh(channel: ReleaseChannel = config.channelProvider()): ReleaseAsset? {
        val current = resolved
        if (current != null && current.channel == channel && current.asset != null) {
            return current.asset
        }
        return awaitFetch(channel, force = false)
    }

    /** Clears cached check results, parsed Markdown changelogs, and release-note entries. */
    suspend fun clearCache() {
        refreshMutex.withLock {
            resolved = null
            changelogCache.clear()
        }
        releaseNotesCache.clear()
    }

    private suspend fun awaitFetch(channel: ReleaseChannel, force: Boolean): ReleaseAsset? {
        val deferred = refreshMutex.withLock {
            requestedChannel = channel
            val cached = resolved
            if (!force &&
                cached != null &&
                cached.channel == channel &&
                System.currentTimeMillis() - cached.resolvedAtMs < config.resultReuseWindowMs
            ) {
                return cached.asset
            }
            inFlight.getOrPut(channel) {
                scope.async {
                    try {
                        fetch(channel)
                    } finally {
                        refreshMutex.withLock { inFlight.remove(channel) }
                    }
                }
            }
        }
        return deferred.await()
    }

    private suspend fun fetch(channel: ReleaseChannel): ReleaseAsset? {
        val result = config.releaseSource.fetchLatestRelease(
            client = config.httpClient,
            channel = channel,
            currentVersion = config.currentVersion,
            comparator = config.versionComparator
        )
        val asset = (result as? UpdateCheckResult.Available)?.asset
        refreshMutex.withLock {
            // Ignore late responses from a channel the user already switched away from.
            if (channel == requestedChannel) {
                resolved = Resolved(channel, System.currentTimeMillis(), asset)
                _lastCheck.value = result
            }
        }
        return asset
    }

    private val releaseNotesCache = ConcurrentHashMap<ReleaseChannel, List<ChangelogEntry>>()

    suspend fun fetchChangelogEntries(forPrereleaseBranch: Boolean): List<ChangelogEntry> =
        withContext(Dispatchers.IO) {
            changelogCache[forPrereleaseBranch]?.let { return@withContext it }
            val markdown = config.releaseSource.fetchChangelogMarkdown(config.httpClient, forPrereleaseBranch)
            val parsed = config.changelogParser.parse(markdown, config.versionComparator)
            if (parsed.isNotEmpty()) {
                changelogCache[forPrereleaseBranch] = parsed
            }
            parsed
        }

    suspend fun fetchReleaseNoteEntries(channel: ReleaseChannel): List<ChangelogEntry> =
        withContext(Dispatchers.IO) {
            releaseNotesCache[channel]?.let { return@withContext it }
            val releases = config.releaseSource.fetchReleaseHistory(
                config.httpClient,
                channel,
                config.versionComparator
            )
            val parsed = releases.map { config.changelogParser.fromReleaseNotes(it) }
                .filter { it.sections.isNotEmpty() || it.rawNotes.isNotBlank() }
            if (parsed.isNotEmpty()) {
                releaseNotesCache[channel] = parsed
            }
            parsed
        }

    /**
     * Downloads [release] into a `.part` file, resuming via HTTP `Range` when a
     * matching partial download exists, then verifies SHA-256 and APK ZIP integrity.
     */
    suspend fun download(
        release: ReleaseAsset,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        stagingDir.mkdirs()
        val tempFile = File(stagingDir, "${config.stagingFileName}.part")
        val existingBytes = if (tempFile.exists() && tempFile.length() > 0L) tempFile.length() else 0L

        val reqBuilder = Request.Builder()
            .url(release.downloadUrl)
            .header("User-Agent", config.userAgent)
        config.customHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        config.httpClient.newCall(reqBuilder.build()).execute().use { response ->
            // 416 means our partial file is already past EOF, so restart cleanly.
            if (response.code == 416 && existingBytes > 0L) {
                tempFile.delete()
                return@withContext download(release, onProgress)
            }
            if (!response.isSuccessful) {
                throw IOException("Update download failed (HTTP ${response.code})")
            }

            val isPartial = response.code == 206 && existingBytes > 0L
            if (!isPartial && existingBytes > 0L) {
                tempFile.delete()
            }

            val startOffset = if (isPartial) existingBytes else 0L
            val contentLength = response.body.contentLength()
            val total = when {
                isPartial && contentLength > 0L -> startOffset + contentLength
                contentLength > 0L -> contentLength
                else -> release.sizeBytes
            }

            var readTotal = startOffset
            val buffer = ByteArray(64 * 1024)
            response.body.byteStream().use { input ->
                FileOutputStream(tempFile, isPartial).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        readTotal += read
                        onProgress(readTotal, total)
                    }
                }
            }
        }

        // Compute SHA-256 across the complete staged file so resumed downloads verify cleanly too.
        val computedSha = sha256Of(tempFile)
        if (!release.sha256.isNullOrBlank() && !computedSha.equals(release.sha256, ignoreCase = true)) {
            tempFile.delete()
            throw IOException("Update checksum mismatch")
        }

        if (!isValidApkZip(tempFile)) {
            tempFile.delete()
            throw IOException("Downloaded update is not a valid APK")
        }

        if (downloadedApk.exists()) downloadedApk.delete()
        if (!tempFile.renameTo(downloadedApk)) {
            tempFile.copyTo(downloadedApk, overwrite = true)
            tempFile.delete()
        }
        downloadedApk
    }

    /**
     * Streams [release] directly into an Android [PackageInstaller.Session] without
     * writing any APK file into app data or cache storage, verifying SHA-256 on the fly.
     */
    suspend fun streamInstallToSession(
        release: ReleaseAsset,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Unit = withContext(Dispatchers.IO) {
        clearStagedApk()
        val reqBuilder = Request.Builder()
            .url(release.downloadUrl)
            .header("User-Agent", config.userAgent)
        config.customHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }

        config.httpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Update download failed (HTTP ${response.code})")
            }
            val contentLength = response.body.contentLength()
            val total = if (contentLength > 0L) contentLength else release.sizeBytes
            val pkgInstaller = appContext.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            if (total > 0L) params.setSize(total)

            val sessionId = pkgInstaller.createSession(params)
            var committed = false
            try {
                pkgInstaller.openSession(sessionId).use { session ->
                    val digest = MessageDigest.getInstance("SHA-256")
                    val writeSize = if (total > 0L) total else -1L
                    var readTotal = 0L
                    val buffer = ByteArray(64 * 1024)
                    session.openWrite("update.apk", 0, writeSize).use { out ->
                        response.body.byteStream().use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                readTotal += read
                                onProgress(readTotal, total)
                            }
                        }
                        session.fsync(out)
                    }

                    val computedSha = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!release.sha256.isNullOrBlank() && !computedSha.equals(release.sha256, ignoreCase = true)) {
                        throw IOException("Update checksum mismatch")
                    }

                    val callbackIntent = Intent("${appContext.packageName}.UPDATE_INSTALL_STATUS")
                        .setPackage(appContext.packageName)
                    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    } else {
                        PendingIntent.FLAG_UPDATE_CURRENT
                    }
                    val pending = PendingIntent.getBroadcast(appContext, sessionId, callbackIntent, flags)
                    session.commit(pending.intentSender)
                    committed = true
                }
            } finally {
                if (!committed) {
                    runCatching { pkgInstaller.abandonSession(sessionId) }
                }
            }
        }
    }

    fun hasDownloadedApk(): Boolean = downloadedApk.exists() && downloadedApk.length() > 1024L

    fun clearStagedApk() {
        runCatching { downloadedApk.delete() }
        runCatching { File(stagingDir, "${config.stagingFileName}.part").delete() }
    }

    fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun isValidApkZip(file: File): Boolean = runCatching {
        if (!file.exists() || file.length() < 1024L) return false
        ZipFile(file).use { zip -> zip.getEntry("AndroidManifest.xml") != null }
    }.getOrDefault(false)
}
