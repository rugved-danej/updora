package dev.rugved.updora

import dev.rugved.updora.background.UpdateNotifications
import dev.rugved.updora.changelog.MarkdownChangelogParser
import dev.rugved.updora.core.InstallStrategy
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.UpdateConfig
import dev.rugved.updora.core.UpdateSoundConfig
import dev.rugved.updora.core.UpdateStrings
import dev.rugved.updora.extension.UpdoraExtension
import dev.rugved.updora.extension.UpdoraExtensionContext
import dev.rugved.updora.extension.UpdoraExtensionHost
import dev.rugved.updora.source.JsonReleaseSource
import dev.rugved.updora.ui.formatReleaseDate
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureTest {

    @Test
    fun stripMarkdownPreviewRemovesHeadingsLinksAndFormatting() {
        val raw = """
            ### What's New
            - Added **wavy ring** and `zero-storage` install
            - Fixed [CVE-2026-0001](https://example.com/advisory)
        """.trimIndent()

        val cleaned = UpdateNotifications.stripMarkdownForPreview(raw)
        assertFalse(cleaned.contains("###"))
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("`"))
        assertFalse(cleaned.contains("https://example.com/advisory"))
        assertTrue(cleaned.contains("• Added wavy ring and zero-storage install"))
        assertTrue(cleaned.contains("• Fixed CVE-2026-0001"))
    }

    @Test
    fun updateConfigDefaultsToZeroStorageSessionAndAllowsFullOverrides() {
        val defaultConfig = UpdateConfig(
            appName = "Test",
            currentVersion = "1.0.0",
            fileProviderAuthority = "dev.test.files",
            releaseSource = JsonReleaseSource("https://example.com/manifest.json")
        )
        assertEquals(InstallStrategy.PACKAGE_INSTALLER_SESSION, defaultConfig.installStrategy)

        var soundTriggered = false
        val customConfig = defaultConfig.copy(
            installStrategy = InstallStrategy.SYSTEM_INSTALLER,
            strings = UpdateStrings(updateAvailableTitle = "Actualizacion disponible"),
            sounds = UpdateSoundConfig(onUpdateCompleted = { soundTriggered = true })
        )
        assertEquals(InstallStrategy.SYSTEM_INSTALLER, customConfig.installStrategy)
        assertEquals("Actualizacion disponible", customConfig.strings.updateAvailableTitle)
        customConfig.sounds.onUpdateCompleted?.invoke()
        assertTrue(soundTriggered)
    }

    @Test
    fun releaseNotesParserPreservesSecurityAndBreakingSections() {
        val release = ReleaseAsset(
            version = "2.0.0",
            tag = "v2.0.0",
            name = "app-v2.0.0.apk",
            downloadUrl = "https://example.com/app.apk",
            pageUrl = "https://example.com/release",
            sizeBytes = 1024L,
            sha256 = null,
            notes = """
                ### Security
                - Patched token validation
                ### Breaking Changes
                - Dropped legacy format
            """.trimIndent(),
            prerelease = false,
            publishedAt = "2026-12-23T08:00:00Z"
        )
        val entry = MarkdownChangelogParser.fromReleaseNotes(release)
        assertEquals(2, entry.sections.size)
        assertEquals("Security", entry.sections[0].category)
        assertEquals("Breaking Changes", entry.sections[1].category)
    }

    @Test
    fun extensionHostDiscoversFolderExtensionsAndAppliesOverrides() {
        val extDir = Files.createTempDirectory("updora_ext_test").toFile()
        try {
            File(extDir, "custom_pack.updora.json").writeText(
                """
                {
                  "id": "custom-pack",
                  "name": "Custom Pack",
                  "version": "1.2.0",
                  "theme": { "dark": false, "accent": "#22C55E", "cardCorner": 28 },
                  "strings": { "updateAvailableTitle": "Plugin Update Ready" },
                  "releaseSource": { "manifestUrl": "https://example.com/plugin-manifest.json" }
                }
                """.trimIndent()
            )
            val baseConfig = UpdateConfig(
                appName = "HostApp",
                currentVersion = "1.0.0",
                fileProviderAuthority = "dev.host.files",
                releaseSource = JsonReleaseSource("https://example.com/default.json"),
                extensionsDirectory = extDir
            )
            val host = UpdoraExtensionHost(directory = extDir)
            val ctx = UpdoraExtensionContext(
                androidContext = null,
                config = baseConfig,
                httpClient = baseConfig.httpClient,
                state = MutableStateFlow(dev.rugved.updora.core.UpdateState()),
                extensionsDir = extDir
            )

            var customHookLoaded = false
            host.register(object : UpdoraExtension {
                override val id = "runtime-hook"
                override fun onLoad(context: UpdoraExtensionContext) {
                    customHookLoaded = context.extensionsDir == extDir
                }
            })
            host.reload(ctx)

            assertTrue(customHookLoaded)
            assertEquals(2, host.extensions.value.size)
            assertEquals("Plugin Update Ready", host.resolveStrings(ctx, baseConfig.strings).updateAvailableTitle)
            assertEquals(28f, host.resolveThemeSpec(ctx)?.shapes?.cardCorner?.value)
            assertTrue(host.resolveReleaseSource(ctx) is JsonReleaseSource)
        } finally {
            extDir.deleteRecursively()
        }
    }

    @Test
    fun formatReleaseDateFormatsIsoAndRelativeDatesAccurately() {
        val nowMs = Instant.parse("2026-12-23T08:00:00Z").toEpochMilli()
        val justNow = formatReleaseDate("2026-12-23T07:59:30Z", Locale.US, nowMs, ZoneOffset.UTC)
        assertTrue(justNow.startsWith("Just now ·"))

        val twoDaysAgo = formatReleaseDate("2026-12-21", Locale.US, nowMs, ZoneOffset.UTC)
        assertTrue(twoDaysAgo.startsWith("2 days ago ·"))
    }
}
