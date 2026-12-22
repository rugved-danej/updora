package dev.rugved.updora.sample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.rugved.updora.Updora
import dev.rugved.updora.background.UpdateCheckWorker
import dev.rugved.updora.core.AutoUpdatePolicy
import dev.rugved.updora.core.ChangelogEntry
import dev.rugved.updora.core.ChangelogSection
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.UpdateCheckInterval
import dev.rugved.updora.core.UpdateStage
import dev.rugved.updora.core.UpdateState
import dev.rugved.updora.engine.UpdateController
import dev.rugved.updora.ui.AutoUpdatePolicyDialog
import dev.rugved.updora.ui.UpdateAvailableBanner
import dev.rugved.updora.ui.UpdateSheetDialog
import dev.rugved.updora.ui.UpdoraColors
import dev.rugved.updora.ui.UpdoraTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Preset themes shown inside the sample playground so testers can try overrides live. */
private data class ThemePreset(val name: String, val swatch: Color, val isLight: Boolean, val colors: UpdoraColors)

private val themePresets = listOf(
    ThemePreset("Obsidian", Color(0xFFFFFFFF), false, UpdoraColors.obsidian()),
    ThemePreset("Light", Color(0xFF0A0A0B), true, UpdoraColors.light()),
    ThemePreset("Emerald", Color(0xFF22C55E), false, UpdoraColors.obsidian(accent = Color(0xFF22C55E))),
    ThemePreset("Crimson", Color(0xFFEF4444), false, UpdoraColors.obsidian(accent = Color(0xFFEF4444))),
    ThemePreset("Amber", Color(0xFFF59E0B), false, UpdoraColors.obsidian(accent = Color(0xFFF59E0B))),
    ThemePreset("Ocean", Color(0xFF38BDF8), false, UpdoraColors.obsidian(accent = Color(0xFF38BDF8)))
)

/**
 * Sample app showcasing how easy Updora is to integrate and customize.
 *
 * Includes two ways to test right on your phone:
 * 1. **Simulate full update flow:** runs offline with realistic changelog notes,
 *    animated wavy ring (0% -> 100%), pulsing logo install screen, and completion state.
 * 2. **Check GitHub Releases:** hits the live GitHub API via `Updora.github(...)`.
 */
class MainActivity : ComponentActivity() {

    private var selectedChannel = ReleaseChannel.STABLE
    private var selectedPolicy = AutoUpdatePolicy.WIFI_ONLY
    private lateinit var updater: UpdateController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // One-line setup for GitHub Releases + automatic WorkManager background checks.
        updater = Updora.github(
            context = this,
            owner = "rugved-danej",
            repo = "updora",
            currentVersion = BuildConfig.VERSION_NAME,
            appName = "Updora Sample",
            channelProvider = { selectedChannel },
            policyProvider = { selectedPolicy },
            interval = UpdateCheckInterval.DAILY
        )

        setContent {
            var activePreset by remember { mutableStateOf(themePresets.first()) }
            val liveState by updater.state.collectAsState()
            var showLiveDialog by remember { mutableStateOf(false) }
            var showDemoDialog by remember { mutableStateOf(false) }
            var showPolicyDialog by remember { mutableStateOf(false) }
            var demoState by remember { mutableStateOf(buildDemoState(UpdateStage.AVAILABLE)) }
            val scope = rememberCoroutineScope()

            val materialScheme = if (activePreset.isLight) {
                lightColorScheme(
                    background = activePreset.colors.background,
                    surface = activePreset.colors.surface,
                    primary = activePreset.colors.accent,
                    onPrimary = activePreset.colors.onAccent
                )
            } else {
                darkColorScheme(
                    background = activePreset.colors.background,
                    surface = activePreset.colors.surface,
                    primary = activePreset.colors.accent,
                    onPrimary = activePreset.colors.onAccent
                )
            }

            // Automatically check on launch if policy permits.
            LaunchedEffect(Unit) { updater.checkOnLaunchIfEnabled() }

            MaterialTheme(colorScheme = materialScheme) {
                UpdoraTheme(colors = activePreset.colors) {
                    val colors = activePreset.colors
                    Scaffold(containerColor = colors.background) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Header with sample logo and installed version.
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_sample_logo),
                                    contentDescription = "Updora logo",
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Column {
                                    Text(
                                        text = "Updora Playground",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onBackground
                                    )
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME} · ${activePreset.name} theme",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }

                            // Theme override selector proving full flexibility.
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Theme Override",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(themePresets) { preset ->
                                        val isSelected = preset.name == activePreset.name
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isSelected) colors.accentContainer else colors.surface,
                                            modifier = Modifier
                                                .border(
                                                    1.dp,
                                                    if (isSelected) colors.accent else colors.outline,
                                                    CircleShape
                                                )
                                                .clip(CircleShape)
                                                .clickable { activePreset = preset }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(preset.swatch)
                                                )
                                                Text(
                                                    preset.name,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.onBackground
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Offline interactive demo button so testers see every animation right away.
                            Button(
                                onClick = {
                                    demoState = buildDemoState(UpdateStage.AVAILABLE)
                                    showDemoDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent
                                )
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Simulate Full Update Flow", fontWeight = FontWeight.SemiBold)
                            }

                            // Live GitHub release check + channel/policy controls.
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = colors.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, colors.outline, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        "Live GitHub Check",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onBackground
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ReleaseChannel.entries.forEach { channel ->
                                            FilterChip(
                                                selected = liveState.channel == channel,
                                                onClick = {
                                                    selectedChannel = channel
                                                    updater.syncPreferences()
                                                },
                                                label = { Text(channel.label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = colors.accentContainer,
                                                    selectedLabelColor = colors.onAccentContainer
                                                )
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                updater.checkForUpdate(autoTriggered = false)
                                                showLiveDialog = true
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (liveState.isChecking) "Checking..." else "Check")
                                        }
                                        OutlinedButton(
                                            onClick = { showPolicyDialog = true },
                                            shape = CircleShape,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Tune, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(liveState.policy.title, maxLines = 1)
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            // Floating banner preview on the main screen (tap to launch demo dialog).
                            UpdateAvailableBanner(
                                state = if (liveState.hasUpdate) liveState else demoState,
                                onClick = {
                                    if (liveState.hasUpdate) showLiveDialog = true else showDemoDialog = true
                                }
                            )
                        }
                    }

                    // Offline interactive dialog showcasing every stage smoothly.
                    if (showDemoDialog) {
                        UpdateSheetDialog(
                            state = demoState,
                            appName = "Updora Sample",
                            expectsUpdate = true,
                            appIcon = { mod ->
                                Image(
                                    painter = painterResource(R.drawable.ic_sample_logo),
                                    contentDescription = null,
                                    modifier = mod
                                )
                            },
                            onDownload = {
                                scope.launch {
                                    val total = 12_400_000L
                                    demoState = demoState.copy(
                                        stage = UpdateStage.DOWNLOADING,
                                        downloadedBytes = 0L,
                                        totalBytes = total
                                    )
                                    for (step in 1..40) {
                                        delay(65)
                                        demoState = demoState.copy(downloadedBytes = (total * step) / 40L)
                                    }
                                    demoState = demoState.copy(stage = UpdateStage.INSTALLING)
                                    delay(1600)
                                    demoState = demoState.copy(stage = UpdateStage.INSTALLED)
                                }
                            },
                            onInstall = {
                                scope.launch {
                                    demoState = demoState.copy(stage = UpdateStage.INSTALLING)
                                    delay(1400)
                                    demoState = demoState.copy(stage = UpdateStage.INSTALLED)
                                }
                            },
                            onRetry = { demoState = buildDemoState(UpdateStage.AVAILABLE) },
                            onDismissMetered = { demoState = demoState.copy(showMeteredWarning = false) },
                            onDismiss = { showDemoDialog = false }
                        )
                    }

                    // Real network dialog connected to GitHub Releases.
                    if (showLiveDialog) {
                        UpdateSheetDialog(
                            state = liveState,
                            appName = "Updora",
                            expectsUpdate = liveState.hasUpdate,
                            onDownload = { ignore -> updater.downloadUpdate(ignore) },
                            onInstall = { updater.installUpdate() },
                            onRetry = { updater.downloadUpdate(ignoreMeteredCheck = true) },
                            onRetryCheck = { updater.checkForUpdate(autoTriggered = false) },
                            onLoadOlder = { updater.loadOlderChangelog() },
                            onDismissMetered = { updater.dismissMeteredWarning() },
                            onDismiss = {
                                updater.resetOlderChangelog()
                                showLiveDialog = false
                            }
                        )
                    }

                    if (showPolicyDialog) {
                        AutoUpdatePolicyDialog(
                            selected = liveState.policy,
                            onSelect = { newPolicy ->
                                selectedPolicy = newPolicy
                                updater.syncPreferences()
                                if (newPolicy == AutoUpdatePolicy.OFF) {
                                    UpdateCheckWorker.cancel(applicationContext)
                                } else {
                                    UpdateCheckWorker.schedule(applicationContext, UpdateCheckInterval.DAILY)
                                }
                            },
                            onDismiss = { showPolicyDialog = false }
                        )
                    }
                }
            }
        }
    }

    private fun buildDemoState(stage: UpdateStage): UpdateState = UpdateState(
        stage = stage,
        currentVersion = BuildConfig.VERSION_NAME,
        availableRelease = ReleaseAsset(
            version = "1.2.0",
            tag = "v1.2.0",
            name = "updora-sample-1.2.0.apk",
            downloadUrl = "https://github.com/rugved-danej/updora/releases/latest",
            pageUrl = "https://github.com/rugved-danej/updora/releases",
            sizeBytes = 12_400_000L,
            sha256 = null,
            notes = "",
            prerelease = false,
            publishedAt = "2026-12-23"
        ),
        changelogEntries = listOf(
            ChangelogEntry(
                version = "1.2.0",
                date = "2026-12-23",
                isPrerelease = false,
                sections = listOf(
                    ChangelogSection(
                        category = "Features",
                        items = listOf(
                            "New **obsidian monochrome** default theme with live overrides",
                            "Built-in `SemVer` 2.0.0 parser & Conventional Commit bumper",
                            "Companion `updora` helper sharing one JSON manifest"
                        )
                    ),
                    ChangelogSection(
                        category = "Bug Fixes",
                        items = listOf(
                            "Helpful error hint when `updater/` is missing from `file_paths.xml`"
                        )
                    )
                ),
                rawNotes = ""
            ),
            ChangelogEntry(
                version = BuildConfig.VERSION_NAME,
                date = "2026-12-20",
                isPrerelease = false,
                sections = listOf(
                    ChangelogSection(
                        category = "Features",
                        items = listOf("Initial release of Updora self-update system")
                    )
                ),
                rawNotes = ""
            )
        ),
        olderChangelogEntries = emptyList(),
        newReleaseCount = 1
    )
}
