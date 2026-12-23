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
 * Fetches releases from Gitea, Forgejo, or Codeberg API v1.
 * Set `baseUrl = "https://codeberg.org"` or your self-hosted instance URL.
 */
class GiteaReleaseSource(
    val owner: String,
    val repo: String,
    private val baseUrl: String = "https://codeberg.org",
    private val stableBranch: String = "main",
    private val prereleaseBranch: String = "dev",
    private val changelogPath: String = "CHANGELOG.md",
    private val userAgent: String = "Updora/1.0",
    private val tokenProvider: (() -> String?)? = null,
    private val assetSelector: (assets: List<AssetDescriptor>) -> AssetDescriptor? = { list ->
        list.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
    }
) : ReleaseSource {

    data class AssetDescriptor(val name: String, val downloadUrl: String, val sizeBytes: Long)

    override suspend fun fetchLatestRelease(
        client: OkHttpClient,
        channel: ReleaseChannel,
        currentVersion: String,
        comparator: VersionComparator
    ): UpdateCheckResult = runCatching {
        val url = "${baseUrl.trimEnd('/')}/api/v1/repos/$owner/$repo/releases?limit=15"
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
        tokenProvider?.invoke()?.takeIf { it.isNotBlank() }?.let { token ->
            reqBuilder.header("Authorization", "token $token")
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 404) return@runCatching UpdateCheckResult.UpToDate
            if (!response.isSuccessful) throw IOException("Gitea releases HTTP ${response.code}")

            val array = JsonParser.parseString(response.body.string()).asJsonArray
            val candidates = array.mapNotNull { element ->
                val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                if (obj.get("draft")?.asBoolean == true) return@mapNotNull null
                val isPre = obj.get("prerelease")?.asBoolean == true
                if (channel == ReleaseChannel.STABLE && isPre) return@mapNotNull null

                val tag = obj.get("tag_name")?.asString?.trim().orEmpty()
                if (tag.isBlank()) return@mapNotNull null

                val assets = obj.getAsJsonArray("assets")?.mapNotNull { entry ->
                    val ao = entry.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                    val dlUrl = ao.get("browser_download_url")?.asString.orEmpty()
                    if (dlUrl.isBlank()) return@mapNotNull null
                    AssetDescriptor(
                        name = ao.get("name")?.asString.orEmpty(),
                        downloadUrl = dlUrl,
                        sizeBytes = ao.get("size")?.asLong ?: 0L
                    )
                }.orEmpty()

                val chosen = assetSelector(assets) ?: return@mapNotNull null
                ReleaseAsset(
                    version = comparator.normalize(tag),
                    tag = tag,
                    name = chosen.name,
                    downloadUrl = chosen.downloadUrl,
                    pageUrl = obj.get("html_url")?.asString.orEmpty(),
                    sizeBytes = chosen.sizeBytes,
                    sha256 = null,
                    notes = obj.get("body")?.asString.orEmpty().trim(),
                    prerelease = isPre,
                    publishedAt = obj.get("published_at")?.asString.orEmpty().take(10)
                )
            }

            val newest = candidates.maxWithOrNull { a, b -> comparator.compare(a.version, b.version) }
                ?: return@runCatching UpdateCheckResult.UpToDate

            if (comparator.isNewer(newest.version, currentVersion)) {
                UpdateCheckResult.Available(newest)
            } else {
                UpdateCheckResult.UpToDate
            }
        }
    }.getOrElse { UpdateCheckResult.Failed(it) }

    override suspend fun fetchChangelogMarkdown(
        client: OkHttpClient,
        forPrereleaseBranch: Boolean
    ): String = runCatching {
        val branch = if (forPrereleaseBranch) prereleaseBranch else stableBranch
        val url = "${baseUrl.trimEnd('/')}/$owner/$repo/raw/branch/$branch/$changelogPath"
        val req = Request.Builder().url(url).header("User-Agent", userAgent).build()
        client.newCall(req).execute().use { res -> if (res.isSuccessful) res.body.string() else "" }
    }.getOrDefault("")
}
