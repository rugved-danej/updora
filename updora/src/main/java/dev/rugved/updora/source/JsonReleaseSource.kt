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
 * Fetches updates from any static JSON file or custom API conforming to
 * `schemas/manifest.schema.json`.
 *
 * Supports:
 * - Single-release flat JSON or `platforms.android`
 * - Multi-channel manifests via `channels.stable` and `channels.prerelease`
 * - Shared format with `updora`
 */
class JsonReleaseSource(
    private val endpointUrl: String,
    private val changelogUrl: String? = null,
    private val userAgent: String = "Updora/1.0",
    private val headers: Map<String, String> = emptyMap()
) : ReleaseSource {

    override suspend fun fetchLatestRelease(
        client: OkHttpClient,
        channel: ReleaseChannel,
        currentVersion: String,
        comparator: VersionComparator
    ): UpdateCheckResult = runCatching {
        val reqBuilder = Request.Builder()
            .url(endpointUrl)
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
        headers.forEach { (key, value) -> reqBuilder.header(key, value) }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Update manifest HTTP ${response.code}")
            val root = JsonParser.parseString(response.body.string()).asJsonObject

            val channelsObj = root.getAsJsonObject("channels")
            val entry = when {
                channelsObj != null && channel == ReleaseChannel.PRERELEASE ->
                    channelsObj.getAsJsonObject("prerelease") ?: channelsObj.getAsJsonObject("stable") ?: root
                channelsObj != null ->
                    channelsObj.getAsJsonObject("stable") ?: root
                else -> root
            }

            val version = entry.get("version")?.asString?.trim().orEmpty()
            val androidObj = entry.getAsJsonObject("platforms")?.getAsJsonObject("android")
            val downloadUrl = (androidObj?.get("url")?.asString ?: entry.get("download_url")?.asString)
                ?.trim()
                .orEmpty()

            if (version.isBlank() || downloadUrl.isBlank()) {
                return@runCatching UpdateCheckResult.UpToDate
            }

            val isPrerelease = entry.get("prerelease")?.asBoolean ?: comparator.isPrerelease(version)
            if (channel == ReleaseChannel.STABLE && isPrerelease) {
                return@runCatching UpdateCheckResult.UpToDate
            }
            if (!comparator.isNewer(version, currentVersion)) {
                return@runCatching UpdateCheckResult.UpToDate
            }

            val size = androidObj?.get("size")?.asLong ?: entry.get("size")?.asLong ?: 0L
            val sha = (androidObj?.get("sha256")?.asString ?: entry.get("sha256")?.asString)
                ?.takeIf { it.length == 64 }
            val fileName = androidObj?.get("file_name")?.asString
                ?: entry.get("file_name")?.asString
                ?: "$version.apk"

            UpdateCheckResult.Available(
                ReleaseAsset(
                    version = comparator.normalize(version),
                    tag = entry.get("tag")?.asString ?: "v${comparator.normalize(version)}",
                    name = fileName,
                    downloadUrl = downloadUrl,
                    pageUrl = entry.get("page_url")?.asString ?: root.get("page_url")?.asString ?: downloadUrl,
                    sizeBytes = size,
                    sha256 = sha,
                    notes = entry.get("description")?.asString.orEmpty(),
                    prerelease = isPrerelease,
                    publishedAt = entry.get("created_at")?.asString.orEmpty().take(10)
                )
            )
        }
    }.getOrElse { UpdateCheckResult.Failed(it) }

    override suspend fun fetchChangelogMarkdown(
        client: OkHttpClient,
        forPrereleaseBranch: Boolean
    ): String {
        val target = changelogUrl ?: return ""
        return runCatching {
            val req = Request.Builder().url(target).header("User-Agent", userAgent).build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) "" else res.body.string()
            }
        }.getOrDefault("")
    }
}
