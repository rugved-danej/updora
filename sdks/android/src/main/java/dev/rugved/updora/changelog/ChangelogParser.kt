package dev.rugved.updora.changelog

import dev.rugved.updora.core.ChangelogEntry
import dev.rugved.updora.core.ChangelogSection
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.SemVerComparator
import dev.rugved.updora.core.VersionComparator

/** Converts raw changelog text (e.g. `CHANGELOG.md`) into structured timeline entries. */
interface ChangelogParser {
    fun parse(
        markdown: String,
        versionComparator: VersionComparator = SemVerComparator
    ): List<ChangelogEntry>

    fun entriesNewerThan(
        entries: List<ChangelogEntry>,
        installedVersion: String,
        versionComparator: VersionComparator = SemVerComparator
    ): List<ChangelogEntry>

    fun fromReleaseNotes(asset: ReleaseAsset): ChangelogEntry
}

/**
 * Parses Keep-a-Changelog and conventional-changelog Markdown files.
 * Supports `# [1.2.0](...) (2026-12-20)` and `## 1.2.0 - 2026-12-20` headings.
 */
object MarkdownChangelogParser : ChangelogParser {
    private val headerRegex = Regex(
        """^#{1,2}\s+\[?v?([0-9]+(?:\.[0-9]+)*(?:-[A-Za-z0-9._-]+)?)\]?(?:.*?(\d{4}-\d{2}-\d{2}))?"""
    )
    private val sectionRegex = Regex("""^###\s+(.+)$""")
    private val bulletRegex = Regex("""^[-*]\s+(.+)$""")

    override fun parse(
        markdown: String,
        versionComparator: VersionComparator
    ): List<ChangelogEntry> {
        if (markdown.isBlank()) return emptyList()
        val entries = mutableListOf<ChangelogEntry>()
        var currentVersion: String? = null
        var currentDate = ""
        var currentCategory = "Changes"
        val sections = LinkedHashMap<String, MutableList<String>>()
        val rawLines = mutableListOf<String>()

        fun flushCurrent() {
            val version = currentVersion ?: return
            val builtSections = sections
                .filterValues { it.isNotEmpty() }
                .map { (category, items) -> ChangelogSection(category, items.toList()) }
            entries.add(
                ChangelogEntry(
                    version = versionComparator.normalize(version),
                    date = currentDate,
                    isPrerelease = versionComparator.isPrerelease(version),
                    sections = builtSections,
                    rawNotes = rawLines.joinToString("\n").trim()
                )
            )
            currentVersion = null
            currentDate = ""
            currentCategory = "Changes"
            sections.clear()
            rawLines.clear()
        }

        markdown.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val headerMatch = headerRegex.find(trimmed)
            if (headerMatch != null) {
                flushCurrent()
                currentVersion = headerMatch.groupValues[1]
                currentDate = headerMatch.groupValues.getOrNull(2).orEmpty()
                return@forEach
            }
            if (currentVersion == null) return@forEach
            rawLines.add(line)

            val secMatch = sectionRegex.find(trimmed)
            if (secMatch != null) {
                currentCategory = secMatch.groupValues[1].trim()
                sections.getOrPut(currentCategory) { mutableListOf() }
                return@forEach
            }

            val bulletMatch = bulletRegex.find(trimmed)
            if (bulletMatch != null) {
                val cleaned = bulletMatch.groupValues[1].trim()
                if (cleaned.isNotBlank()) {
                    sections.getOrPut(currentCategory) { mutableListOf() }.add(cleaned)
                }
            }
        }
        flushCurrent()
        return entries
    }

    override fun entriesNewerThan(
        entries: List<ChangelogEntry>,
        installedVersion: String,
        versionComparator: VersionComparator
    ): List<ChangelogEntry> = entries.filter { versionComparator.isNewer(it.version, installedVersion) }

    override fun fromReleaseNotes(asset: ReleaseAsset): ChangelogEntry {
        val sections = LinkedHashMap<String, MutableList<String>>()
        var currentCategory = "Highlights"
        asset.notes.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val secMatch = sectionRegex.find(trimmed)
            if (secMatch != null) {
                currentCategory = secMatch.groupValues[1].trim()
                return@forEach
            }
            val bulletMatch = bulletRegex.find(trimmed)
            if (bulletMatch != null) {
                val item = bulletMatch.groupValues[1].trim()
                if (item.isNotBlank()) {
                    sections.getOrPut(currentCategory) { mutableListOf() }.add(item)
                }
            }
        }
        val built = when {
            sections.isNotEmpty() -> sections.map { (category, items) -> ChangelogSection(category, items) }
            asset.notes.isNotBlank() -> listOf(ChangelogSection("Release Notes", listOf(asset.notes.trim())))
            else -> emptyList()
        }
        return ChangelogEntry(
            version = asset.version,
            date = asset.publishedAt,
            isPrerelease = asset.prerelease,
            sections = built,
            rawNotes = asset.notes
        )
    }
}
