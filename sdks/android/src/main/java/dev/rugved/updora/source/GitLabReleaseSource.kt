package dev.rugved.updora.source

import com.google.gson.JsonParser
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.UpdateCheckResult
import dev.rugved.updora.core.VersionComparator
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder

/**
 * Fetches releases from GitLab (gitlab.com or self-hosted) REST API v4.
 * Pass `projectPath` such as `"group/app"` or a numeric project ID.
 */
class GitLabReleaseSource(
    private val projectPath: String,
    private val baseUrl: String = "https://gitlab.com",
    private val stableBranch: String = "main",
    private val prereleaseBranch: String = "dev",
    private val changelogPath: String = "CHANGELOG.md",
    private val userAgent: String = "Updora/1.0",
    private val tokenProvider: (() -> String?)? = null,
    private val assetSelector: (links: List<LinkDescriptor>) -> LinkDescriptor? = { list ->
        list.firstOrNull { it.url.endsWith(".apk", ignoreCase = true) || it.name.endsWith(".apk", ignoreCase = true) }
    }
) : ReleaseSource {

    data class LinkDescriptor(val name: String, val url: String)

    private val encodedProject: String
        get() = URLEncoder.encode(projectPath.trim('/'), "UTF-8")

    override suspend fun fetchLatestRelease(
        client: OkHttpClient,
        channel: ReleaseChannel,
        currentVersion: String,
        comparator: VersionComparator
    ): UpdateCheckResult = runCatching {
        val url = "${baseUrl.trimEnd('/')}/api/v4/projects/$encodedProject/releases?per_page=15"
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
        tokenProvider?.invoke()?.takeIf { it.isNotBlank() }?.let { token ->
            reqBuilder.header("PRIVATE-TOKEN", token)
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (response.code == 404) return@runCatching UpdateCheckResult.UpToDate
            if (!response.isSuccessful) throw IOException("GitLab releases HTTP ${response.code}")

            val array = JsonParser.parseString(response.body.string()).asJsonArray
            val candidates = array.mapNotNull { element ->
                val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val tag = obj.get("tag_name")?.asString?.trim().orEmpty()
                if (tag.isBlank()) return@mapNotNull null

                val isPre = comparator.isPrerelease(tag)
                if (channel == ReleaseChannel.STABLE && isPre) return@mapNotNull null

                val links = obj.getAsJsonObject("assets")
                    ?.getAsJsonArray("links")
                    ?.mapNotNull { entry ->
                        val lo = entry.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                        val linkUrl = (lo.get("direct_asset_url")?.asString ?: lo.get("url")?.asString).orEmpty()
                        if (linkUrl.isBlank()) return@mapNotNull null
                        LinkDescriptor(lo.get("name")?.asString.orEmpty(), linkUrl)
                    }.orEmpty()

                val chosen = assetSelector(links) ?: return@mapNotNull null
                ReleaseAsset(
                    version = comparator.normalize(tag),
                    tag = tag,
                    name = chosen.name.ifBlank { "${comparator.normalize(tag)}.apk" },
                    downloadUrl = chosen.url,
                    pageUrl = obj.getAsJsonObject("_links")?.get("self")?.asString
                        ?: "${baseUrl.trimEnd('/')}/$projectPath/-/releases/$tag",
                    sizeBytes = 0L,
                    sha256 = null,
                    notes = obj.get("description")?.asString.orEmpty().trim(),
                    prerelease = isPre,
                    publishedAt = obj.get("released_at")?.asString.orEmpty().take(10)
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
        val url = "${baseUrl.trimEnd('/')}/$projectPath/-/raw/$branch/$changelogPath"
        val req = Request.Builder().url(url).header("User-Agent", userAgent).build()
        client.newCall(req).execute().use { res -> if (res.isSuccessful) res.body.string() else "" }
    }.getOrDefault("")
}
