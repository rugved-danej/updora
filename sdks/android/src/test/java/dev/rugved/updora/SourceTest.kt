package dev.rugved.updora

import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.SemVerComparator
import dev.rugved.updora.core.UpdateCheckResult
import dev.rugved.updora.source.GitHubReleaseSource
import dev.rugved.updora.source.JsonReleaseSource
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseSourceTest {

    @Test
    fun gitHubReleaseSourceResolvesStableAndPrerelease() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val payload = """
                [
                  {
                    "tag_name": "v2.0.0-beta.1",
                    "prerelease": true,
                    "draft": false,
                    "html_url": "https://example.com/beta",
                    "published_at": "2026-12-22T00:00:00Z",
                    "body": "- Beta feature",
                    "assets": [
                      {"name": "app-beta.apk", "browser_download_url": "https://example.com/beta.apk", "url": "https://api/a1", "size": 5000000, "digest": "sha256:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"}
                    ]
                  },
                  {
                    "tag_name": "v1.5.0",
                    "prerelease": false,
                    "draft": false,
                    "html_url": "https://example.com/stable",
                    "published_at": "2026-12-20T00:00:00Z",
                    "body": "- Stable update",
                    "assets": [
                      {"name": "app.apk", "browser_download_url": "https://example.com/stable.apk", "url": "https://api/a2", "size": 4500000, "digest": null}
                    ]
                  }
                ]
            """.trimIndent()
            server.enqueue(MockResponse().setBody(payload))
            server.enqueue(MockResponse().setBody(payload))

            val source = GitHubReleaseSource(
                owner = "rugved-danej",
                repo = "my-app",
                apiBaseUrl = server.url("/").toString()
            )
            val client = OkHttpClient()

            val stable = source.fetchLatestRelease(client, ReleaseChannel.STABLE, "1.0.0", SemVerComparator)
            assertTrue(stable is UpdateCheckResult.Available)
            assertEquals("1.5.0", (stable as UpdateCheckResult.Available).asset.version)

            val pre = source.fetchLatestRelease(client, ReleaseChannel.PRERELEASE, "1.0.0", SemVerComparator)
            assertTrue(pre is UpdateCheckResult.Available)
            assertEquals("2.0.0-beta.1", (pre as UpdateCheckResult.Available).asset.version)
            assertNotNull(pre.asset.sha256)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun jsonReleaseSourceReadsUnifiedAndroidAndWebManifest() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            val manifest = """
                {
                  "version": "1.4.0",
                  "tag": "v1.4.0",
                  "prerelease": false,
                  "created_at": "2026-12-23T00:00:00Z",
                  "page_url": "https://example.com/releases/v1.4.0",
                  "description": "Unified manifest update",
                  "platforms": {
                    "android": {
                      "url": "https://example.com/app-1.4.0.apk",
                      "file_name": "app-1.4.0.apk",
                      "size": 2400000
                    },
                    "web": {
                      "url": "https://example.com"
                    }
                  }
                }
            """.trimIndent()
            server.enqueue(MockResponse().setBody(manifest))

            val source = JsonReleaseSource(endpointUrl = server.url("/manifest.json").toString())
            val res = source.fetchLatestRelease(OkHttpClient(), ReleaseChannel.STABLE, "1.0.0", SemVerComparator)
            assertTrue(res is UpdateCheckResult.Available)
            val asset = (res as UpdateCheckResult.Available).asset
            assertEquals("1.4.0", asset.version)
            assertEquals("app-1.4.0.apk", asset.name)
            assertEquals(2_400_000L, asset.sizeBytes)
        } finally {
            server.shutdown()
        }
    }
}
