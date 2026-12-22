package dev.rugved.updora

import android.content.Context
import android.content.ContextWrapper
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.SemVerComparator
import dev.rugved.updora.core.UpdateCheckResult
import dev.rugved.updora.core.UpdateConfig
import dev.rugved.updora.engine.UpdateRepository
import dev.rugved.updora.source.JsonReleaseSource
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Random
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class RepositoryTest {

    // Random bytes prevent DEFLATE from shrinking the mock APK under the 1 KB validity threshold.
    private fun fakeApkBytes(): ByteArray {
        val rng = Random(42L)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            val manifest = ByteArray(1400).also(rng::nextBytes)
            zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zip.write(manifest)
            zip.closeEntry()
            val dex = ByteArray(1400).also(rng::nextBytes)
            zip.putNextEntry(ZipEntry("classes.dex"))
            zip.write(dex)
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun fakeContext(cacheDir: File): Context = object : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getCacheDir(): File = cacheDir
    }

    @Test
    fun downloadsResumesWithRangeAndVerifiesSha256() = runBlocking {
        val server = MockWebServer()
        server.start()
        val tempCache = File(System.getProperty("java.io.tmpdir"), "updora-test-${System.nanoTime()}").apply { mkdirs() }
        try {
            val apk = fakeApkBytes()
            val split = apk.size / 2
            val partFile = File(File(tempCache, "updater").apply { mkdirs() }, "app_update.apk.part")
            partFile.writeBytes(apk.copyOfRange(0, split))

            server.enqueue(
                MockResponse()
                    .setResponseCode(206)
                    .setHeader("Content-Length", (apk.size - split).toString())
                    .setBody(Buffer().write(apk.copyOfRange(split, apk.size)))
            )

            val config = UpdateConfig(
                appName = "Test",
                currentVersion = "1.0.0",
                fileProviderAuthority = "dev.test.files",
                releaseSource = JsonReleaseSource(server.url("/m.json").toString()),
                userAgent = "UpdoraTest/1.0"
            )
            val repo = UpdateRepository(fakeContext(tempCache), config)
            val release = ReleaseAsset(
                version = "1.1.0",
                tag = "v1.1.0",
                name = "app.apk",
                downloadUrl = server.url("/app.apk").toString(),
                pageUrl = server.url("/").toString(),
                sizeBytes = apk.size.toLong(),
                sha256 = sha256(apk),
                notes = "",
                prerelease = false,
                publishedAt = "2026-12-23"
            )

            val staged = repo.download(release) { _, _ -> }
            val req = server.takeRequest()
            assertEquals("bytes=$split-", req.getHeader("Range"))
            assertEquals("UpdoraTest/1.0", req.getHeader("User-Agent"))
            assertEquals(apk.size.toLong(), staged.length())
            assertTrue(repo.hasDownloadedApk())
        } finally {
            tempCache.deleteRecursively()
            server.shutdown()
        }
    }

    @Test
    fun deletesFileOnSha256Mismatch() = runBlocking {
        val server = MockWebServer()
        server.start()
        val tempCache = File(System.getProperty("java.io.tmpdir"), "updora-bad-${System.nanoTime()}").apply { mkdirs() }
        try {
            val apk = fakeApkBytes()
            server.enqueue(MockResponse().setBody(Buffer().write(apk)))

            val config = UpdateConfig(
                appName = "Test",
                currentVersion = "1.0.0",
                fileProviderAuthority = "dev.test.files",
                releaseSource = JsonReleaseSource(server.url("/m.json").toString())
            )
            val repo = UpdateRepository(fakeContext(tempCache), config)
            val release = ReleaseAsset(
                version = "1.1.0",
                tag = "v1.1.0",
                name = "app.apk",
                downloadUrl = server.url("/app.apk").toString(),
                pageUrl = server.url("/").toString(),
                sizeBytes = apk.size.toLong(),
                sha256 = "0".repeat(64),
                notes = "",
                prerelease = false,
                publishedAt = "2026-12-23"
            )

            var threw = false
            try {
                repo.download(release) { _, _ -> }
            } catch (_: Exception) {
                threw = true
            }
            assertTrue("Expected checksum mismatch exception", threw)
            assertTrue(!File(tempCache, "updater/app_update.apk.part").exists())
            assertTrue(!repo.hasDownloadedApk())
        } finally {
            tempCache.deleteRecursively()
            server.shutdown()
        }
    }

    @Test
    fun jsonReleaseSourceSelectsRequestedChannel() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val body = """
                {
                  "channels": {
                    "stable": { "version": "1.2.0", "prerelease": false, "platforms": { "android": { "url": "https://example.com/s.apk" } } },
                    "prerelease": { "version": "1.3.0-rc.1", "prerelease": true, "platforms": { "android": { "url": "https://example.com/p.apk" } } }
                  }
                }
            """.trimIndent()
            server.enqueue(MockResponse().setBody(body))
            server.enqueue(MockResponse().setBody(body))

            val src = JsonReleaseSource(server.url("/manifest.json").toString())
            val client = OkHttpClient()
            val stable = src.fetchLatestRelease(client, ReleaseChannel.STABLE, "1.0.0", SemVerComparator) as UpdateCheckResult.Available
            val pre = src.fetchLatestRelease(client, ReleaseChannel.PRERELEASE, "1.0.0", SemVerComparator) as UpdateCheckResult.Available
            assertEquals("1.2.0", stable.asset.version)
            assertEquals("1.3.0-rc.1", pre.asset.version)
        } finally {
            server.shutdown()
        }
    }
}
