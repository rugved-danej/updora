package dev.rugved.updora

import dev.rugved.updora.changelog.MarkdownChangelogParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangelogParserTest {

    @Test
    fun parsesVersionsSectionsAndBullets() {
        val md = """
            # [2.0.0](https://example.com) (2026-12-20)
            ### Features
            - Added obsidian default theme
            - Added SemVer commit classifier
            ### Bug Fixes
            * Fixed FileProvider error hint

            ## [1.1.0-beta.1] (2026-12-10)
            ### Changes
            - Preview build

            ## [1.0.0] (2026-12-01)
            ### Features
            - Initial release
        """.trimIndent()

        val entries = MarkdownChangelogParser.parse(md)
        assertEquals(3, entries.size)
        assertEquals("2.0.0", entries[0].version)
        assertEquals("2026-12-20", entries[0].date)
        assertEquals(2, entries[0].sections.size)
        assertEquals("Features", entries[0].sections[0].category)
        assertEquals(2, entries[0].sections[0].items.size)
        assertTrue(entries[1].isPrerelease)
        assertEquals(2, MarkdownChangelogParser.entriesNewerThan(entries, "1.0.0").size)
    }
}
