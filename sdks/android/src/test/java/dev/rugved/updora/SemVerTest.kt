package dev.rugved.updora

import dev.rugved.updora.core.SemVer
import dev.rugved.updora.core.SemVerBump
import dev.rugved.updora.core.SemVerComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemVerTest {

    @Test
    fun parsesAndNormalizesStandardVersions() {
        val v = SemVer.parse("v2.4.1-beta.2+build.99")
        assertEquals(2, v.major)
        assertEquals(4, v.minor)
        assertEquals(1, v.patch)
        assertEquals("beta.2", v.prerelease)
        assertEquals("build.99", v.buildMetadata)
        assertEquals("2.4.1-beta.2", v.normalized())
        assertTrue(v.isPrerelease)
        assertNull(SemVer.tryParse("not-a-version"))
    }

    @Test
    fun ordersStableAndPrereleaseProperly() {
        assertTrue(SemVerComparator.isNewer("v1.2.0", "1.1.9"))
        assertTrue(SemVerComparator.isNewer("1.0.0", "1.0.0-beta.1"))
        assertTrue(SemVerComparator.isNewer("1.0.0-beta.10", "1.0.0-beta.2"))
        assertTrue(SemVerComparator.isNewer("1.0.0-rc.1", "1.0.0-beta.9"))
        assertEquals(0, SemVerComparator.compare("v1.0.0-debug", "1.0.0"))
        assertFalse(SemVerComparator.isPrerelease("1.0.0-debug"))
    }

    @Test
    fun classifiesConventionalCommitsAndComputesNextVersion() {
        assertEquals(SemVerBump.MAJOR, SemVer.classifyCommit("feat!: drop API 24 support"))
        assertEquals(SemVerBump.MAJOR, SemVer.classifyCommit("fix: update\n\nBREAKING CHANGE: renamed config"))
        assertEquals(SemVerBump.MINOR, SemVer.classifyCommit("feat(ui): add obsidian theme"))
        assertEquals(SemVerBump.PATCH, SemVer.classifyCommit("fix(installer): clarify FileProvider error"))
        assertEquals(SemVerBump.PATCH, SemVer.classifyCommit("perf: cache changelog entries"))
        assertEquals(SemVerBump.NONE, SemVer.classifyCommit("docs: update README"))
        assertEquals(SemVerBump.NONE, SemVer.classifyCommit("chore: format files"))

        val base = SemVer.parse("1.2.3")
        assertEquals("1.3.0", SemVer.nextVersionFromCommits(base, listOf("fix: typo", "feat: new banner")).toString())
        assertEquals("2.0.0", SemVer.nextVersionFromCommits(base, listOf("feat: a", "feat!: b")).toString())
        assertEquals("1.2.4", SemVer.nextVersionFromCommits(base, listOf("docs: readme", "fix: crash")).toString())
        assertEquals("1.2.3", SemVer.nextVersionFromCommits(base, listOf("docs: readme")).toString())
    }
}
