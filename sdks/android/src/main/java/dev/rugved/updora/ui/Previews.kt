package dev.rugved.updora.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.rugved.updora.core.AutoUpdatePolicy
import dev.rugved.updora.core.ChangelogEntry
import dev.rugved.updora.core.ChangelogSection
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.UpdateStage
import dev.rugved.updora.core.UpdateState

private val previewRelease = ReleaseAsset(
    version = "1.2.0",
    tag = "v1.2.0",
    name = "updora-sample.apk",
    downloadUrl = "https://github.com/rugved-danej/updora/releases/download/v1.2.0/sample.apk",
    pageUrl = "https://github.com/rugved-danej/updora/releases/tag/v1.2.0",
    sizeBytes = 6_400_000L,
    sha256 = null,
    notes = "",
    prerelease = false,
    publishedAt = "2026-12-23"
)

private val previewEntries = listOf(
    ChangelogEntry(
        version = "1.2.0",
        date = "2026-12-23",
        isPrerelease = false,
        sections = listOf(
            ChangelogSection(
                category = "Features",
                items = listOf(
                    "Added obsidian **monochrome** theme defaults with full color overrides",
                    "Added built-in `SemVer` parser and Conventional Commit classifier",
                    "Added `updora` companion helper for PWAs and hybrid apps"
                )
            ),
            ChangelogSection(
                category = "Bug Fixes",
                items = listOf("Fixed missing `FileProvider` hint when staging APK fails")
            )
        ),
        rawNotes = ""
    ),
    ChangelogEntry(
        version = "1.0.0",
        date = "2026-12-10",
        isPrerelease = false,
        sections = listOf(
            ChangelogSection(
                category = "Features",
                items = listOf("Initial release of Updora in-app update library")
            )
        ),
        rawNotes = ""
    )
)

@Preview(name = "Banner - Obsidian Default", showBackground = true, backgroundColor = 0xFF080808)
@Composable
private fun PreviewBannerObsidian() {
    MaterialTheme {
        UpdoraTheme(colors = UpdoraColors.obsidian()) {
            Box(Modifier.background(Color(0xFF080808)).padding(16.dp)) {
                UpdateAvailableBanner(
                    state = UpdateState(
                        stage = UpdateStage.AVAILABLE,
                        currentVersion = "1.0.0",
                        availableRelease = previewRelease
                    ),
                    onClick = {}
                )
            }
        }
    }
}

@Preview(name = "Banner - Downloading Ring", showBackground = true, backgroundColor = 0xFF080808)
@Composable
private fun PreviewBannerDownloading() {
    MaterialTheme {
        UpdoraTheme(colors = UpdoraColors.obsidian()) {
            Box(Modifier.background(Color(0xFF080808)).padding(16.dp)) {
                UpdateAvailableBanner(
                    state = UpdateState(
                        stage = UpdateStage.DOWNLOADING,
                        currentVersion = "1.0.0",
                        availableRelease = previewRelease,
                        downloadedBytes = 3_900_000L,
                        totalBytes = 6_400_000L
                    ),
                    onClick = {}
                )
            }
        }
    }
}

@Preview(name = "Sheet - Changelog (Obsidian)", widthDp = 390, heightDp = 760)
@Composable
private fun PreviewSheetChangelogDark() {
    MaterialTheme {
        UpdoraTheme(colors = UpdoraColors.obsidian()) {
            UpdateSheetContent(
                state = UpdateState(
                    stage = UpdateStage.AVAILABLE,
                    currentVersion = "1.0.0",
                    availableRelease = previewRelease,
                    changelogEntries = previewEntries,
                    olderChangelogEntries = emptyList(),
                    newReleaseCount = 1
                ),
                appName = "Updora",
                expectsUpdate = true
            )
        }
    }
}

@Preview(name = "Sheet - Wavy Ring (Obsidian)", widthDp = 390, heightDp = 760)
@Composable
private fun PreviewSheetWavyDark() {
    MaterialTheme {
        UpdoraTheme(colors = UpdoraColors.obsidian()) {
            UpdateSheetContent(
                state = UpdateState(
                    stage = UpdateStage.DOWNLOADING,
                    currentVersion = "1.0.0",
                    availableRelease = previewRelease,
                    downloadedBytes = 4_100_000L,
                    totalBytes = 6_400_000L
                ),
                appName = "Updora"
            )
        }
    }
}

@Preview(name = "Sheet - Installing (Light)", widthDp = 390, heightDp = 760)
@Composable
private fun PreviewSheetInstallingLight() {
    MaterialTheme {
        UpdoraTheme(colors = UpdoraColors.light()) {
            UpdateSheetContent(
                state = UpdateState(
                    stage = UpdateStage.INSTALLING,
                    currentVersion = "1.0.0",
                    availableRelease = previewRelease
                ),
                appName = "Updora"
            )
        }
    }
}

@Preview(name = "Sheet - Completed (Custom Accent)", widthDp = 390, heightDp = 760)
@Composable
private fun PreviewSheetCompletedCustom() {
    MaterialTheme {
        UpdoraTheme(colors = UpdoraColors.obsidian(accent = Color(0xFF22C55E))) {
            UpdateSheetContent(
                state = UpdateState(
                    stage = UpdateStage.INSTALLED,
                    currentVersion = "1.2.0",
                    availableRelease = previewRelease
                ),
                appName = "Updora"
            )
        }
    }
}

@Preview(name = "Policy Dialog - Obsidian", showBackground = true, backgroundColor = 0xFF080808)
@Composable
private fun PreviewPolicyDialog() {
    MaterialTheme {
        UpdoraTheme(colors = UpdoraColors.obsidian()) {
            AutoUpdatePolicyDialog(
                selected = AutoUpdatePolicy.WIFI_ONLY,
                onSelect = {},
                onDismiss = {}
            )
        }
    }
}
