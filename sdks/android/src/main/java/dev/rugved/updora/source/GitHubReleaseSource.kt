package dev.rugved.updora.source

import com.google.gson.JsonParser
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.UpdateCheckResult
import dev.rugved.updora.core.VersionComparator
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Fetches releases from GitHub Releases REST API and raw `CHANGELOG.md` files.
 *
 * Supports:
 * - Separate `main` (stable) and `dev` (pre-release) changelog branches
 * - Optional Bearer token for private repositories or higher rate limits
 * - Custom [assetSelector] (for example, preferring `arm64-v8a` APKs)
 * - GitHub's native SHA-256 `digest` field when present
 */
class GitHubReleaseSource(
    val owner: String,
    val repo: String,
    private val stableBranch: String = "main",
    private val prereleaseBranch: String = "dev",
    private val changelogPath: String = "CHANGELOG.md",
    private val apiBaseUrl: String = "https://api.github.com",
    private val rawBaseUrl: String = "https://raw.githubusercontent.com",
    private val userAgent: String = "Updora/1.0",
    private val tokenProvider: (() -> String?)? = null,
    private val assetSelector: (assets: List<AssetDescriptor>) -> AssetDescriptor? = { list ->
        list.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
    }
) : ReleaseSource {

    data class AssetDescriptor(
        val name: String,
        val browserDownloadUrl: String,
        val apiUrl: String,
        val sizeBytes: Long,
        val digest: String?
    )

    private fun fetchParsedReleases(
        client: OkHttpClient,
        channel: ReleaseChannel,
        comparator: VersionComparator
    ): List<ReleaseAsset>? {
        val url = "${apiBaseUrl.trimEnd('/')}/repos/$owner/$repo/releases?per_page=15"
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", userAgent)
        tokenProvider?.invoke()?.takeIf { it.isNotBlank() }?.let { token ->
            reqBuilder.header("Authorization", "Bearer $token")
        }

        return client.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 404) return null
            if (!response.isSuccessful) throw IOException("GitHub releases HTTP ${response.code}")

            val array = JsonParser.parseString(response.body.string()).asJsonArray
            array.mapNotNull { element ->
                val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                if (obj.get("draft")?.asBoolean == true) return@mapNotNull null
                val isPrerelease = obj.get("prerelease")?.asBoolean == true
                if (channel == ReleaseChannel.STABLE && isPrerelease) return@mapNotNull null

                val tag = obj.get("tag_name")?.asString?.trim().orEmpty()
                if (tag.isBlank()) return@mapNotNull null

                val rawAssets = obj.getAsJsonArray("assets")?.mapNotNull { entry ->
                    val ao = entry.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    val digest = ao.get("digest")?.takeIf { !it.isJsonNull }?.asString
                        ?.removePrefix("sha256:")
                        ?.takeIf { it.length == 64 }
                    AssetDescriptor(
                        name = ao.get("name")?.asString.orEmpty(),
                        browserDownloadUrl = ao.get("browser_download_url")?.asString.orEmpty(),
                        apiUrl = ao.get("url")?.asString.orEmpty(),
                        sizeBytes = ao.get("size")?.asLong ?: 0L,
                        digest = digest
                    )
                }.orEmpty()

                val chosen = assetSelector(rawAssets)
                ReleaseAsset(
                    version = comparator.normalize(tag),
                    tag = tag,
                    name = chosen?.name.orEmpty(),
                    downloadUrl = chosen?.browserDownloadUrl.orEmpty(),
                    pageUrl = obj.get("html_url")?.asString.orEmpty(),
                    sizeBytes = chosen?.sizeBytes ?: 0L,
                    sha256 = chosen?.digest,
                    notes = obj.get("body")?.asString.orEmpty().trim(),
                    prerelease = isPrerelease,
                    publishedAt = obj.get("published_at")?.asString.orEmpty().take(10)
                )
            }
        }
    }

    override suspend fun fetchLatestRelease(
        client: OkHttpClient,
        channel: ReleaseChannel,
        currentVersion: String,
        comparator: VersionComparator
    ): UpdateCheckResult = runCatching {
        val candidates = fetchParsedReleases(client, channel, comparator)
            ?.filter { it.downloadUrl.isNotBlank() }
            ?: return@runCatching UpdateCheckResult.UpToDate

        val newest = candidates.maxWithOrNull { a, b -> comparator.compare(a.version, b.version) }
            ?: return@runCatching UpdateCheckResult.UpToDate

        if (comparator.isNewer(newest.version, currentVersion)) {
            UpdateCheckResult.Available(newest)
        } else {
            UpdateCheckResult.UpToDate
        }
    }.getOrElse { error ->
        UpdateCheckResult.Failed(error)
    }

    override suspend fun fetchReleaseHistory(
        client: OkHttpClient,
        channel: ReleaseChannel,
        comparator: VersionComparator
    ): List<ReleaseAsset> = runCatching {
        fetchParsedReleases(client, channel, comparator).orEmpty()
            .sortedWith { a, b -> comparator.compare(b.version, a.version) }
    }.getOrDefault(emptyList())

    override suspend fun fetchChangelogMarkdown(
        client: OkHttpClient,
        forPrereleaseBranch: Boolean
    ): String = runCatching {
        val branch = if (forPrereleaseBranch) prereleaseBranch else stableBranch
        // Per-minute query key bypasses stale GitHub raw CDN copies right after a release.
        val minuteKey = System.currentTimeMillis() / 60_000L
        val url = "${rawBaseUrl.trimEnd('/')}/$owner/$repo/$branch/$changelogPath?t=$minuteKey"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()
        client.newCall(req).execute().use { response ->
            if (!response.isSuccessful) "" else response.body.string()
        }
    }.getOrDefault("")
}
