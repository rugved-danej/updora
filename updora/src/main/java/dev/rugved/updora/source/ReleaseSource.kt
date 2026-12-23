package dev.rugved.updora.source

import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.UpdateCheckResult
import dev.rugved.updora.core.VersionComparator
import okhttp3.OkHttpClient

/**
 * Pluggable backend that resolves the latest release and optional changelog Markdown.
 * Implement this interface to connect Updora to GitLab, Gitea, S3, Firebase, or a private API.
 */
interface ReleaseSource {
    suspend fun fetchLatestRelease(
        client: OkHttpClient,
        channel: ReleaseChannel,
        currentVersion: String,
        comparator: VersionComparator
    ): UpdateCheckResult

    suspend fun fetchChangelogMarkdown(
        client: OkHttpClient,
        forPrereleaseBranch: Boolean
    ): String = ""

    /** Optional list of published releases with description notes for [dev.rugved.updora.core.ChangelogMode.RELEASE_NOTES_ONLY]. */
    suspend fun fetchReleaseHistory(
        client: OkHttpClient,
        channel: ReleaseChannel,
        comparator: VersionComparator
    ): List<ReleaseAsset> = emptyList()
}
