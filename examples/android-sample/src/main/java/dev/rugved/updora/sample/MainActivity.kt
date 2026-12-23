package dev.rugved.updora.sample

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableFloatStateOf
import dev.rugved.updora.ui.SheetStyle
import dev.rugved.updora.ui.UpdoraShapes
import dev.rugved.updora.ui.UpdoraUiSpec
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
import dev.rugved.updora.core.ChangelogMode
import dev.rugved.updora.core.ChangelogSection
import dev.rugved.updora.core.ReleaseAsset
import dev.rugved.updora.core.ReleaseChannel
import dev.rugved.updora.core.UpdateCheckInterval
import dev.rugved.updora.core.UpdateStage
import dev.rugved.updora.core.UpdateState
import dev.rugved.updora.engine.UpdateController
import dev.rugved.updora.ui.AutoUpdatePolicyDialog
import dev.rugved.updora.ui.UpdateFloatingDock
import dev.rugved.updora.ui.UpdateInAppNotification
import dev.rugved.updora.ui.UpdateSheetDialog
import dev.rugved.updora.ui.UpdoraColors
import dev.rugved.updora.ui.UpdoraTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Preset themes shown inside the sample playground so testers can try overrides live. */
private data class ThemePreset(val name: String, val swatch: Color, val isLight: Boolean, val colors: UpdoraColors)

private val themePresets = listOf(
    ThemePreset("Dark", Color(0xFFFFFFFF), false, UpdoraColors.obsidian()),
    ThemePreset("Light", Color(0xFF0A0A0B), true, UpdoraColors.light())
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
    private var onOpenUpdateSheetFromNotification: (() -> Unit)? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        updater.handleIntent(intent) {
            onOpenUpdateSheetFromNotification?.invoke()
        }
    }

    private fun buildLiveController(
        owner: String,
        repo: String,
        currentVersion: String,
        changelogMode: ChangelogMode
    ): UpdateController = Updora.github(
        context = this,
        owner = owner.trim().ifEmpty { "rugved-danej" },
        repo = repo.trim().ifEmpty { "updora" },
        currentVersion = currentVersion.trim().ifEmpty { BuildConfig.VERSION_NAME },
        appName = repo.trim().ifEmpty { "Updora Sample" },
        channelProvider = { selectedChannel },
        policyProvider = { selectedPolicy },
        interval = UpdateCheckInterval.DAILY,
        changelogMode = changelogMode,
        enableBackgroundChecks = false
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
            var customAccentHex by remember { mutableStateOf("") }
            var sheetStyle by remember { mutableStateOf(SheetStyle.FULL_DIALOG) }
            var cornerDp by remember { mutableFloatStateOf(20f) }
            var strokeDp by remember { mutableFloatStateOf(10f) }
            var waveDp by remember { mutableFloatStateOf(30f) }
            var showJsonDialog by remember { mutableStateOf(false) }
            var jsonDraft by remember {
                mutableStateOf("""{"dark":true,"accent":"#00B8B0","sheetStyle":"BOTTOM_SHEET","cardCorner":24}""")
            }

            var repoOwner by remember { mutableStateOf("rugved-danej") }
            var repoName by remember { mutableStateOf("updora") }
            var testCurrentVersion by remember { mutableStateOf(BuildConfig.VERSION_NAME) }
            var selectedChangelogMode by remember { mutableStateOf(ChangelogMode.AUTO) }
            var activeController by remember { mutableStateOf(updater) }
            val liveState by activeController.state.collectAsState()
            var showLiveDialog by remember { mutableStateOf(false) }
            var showDemoDialog by remember { mutableStateOf(false) }
            var showTopNotification by remember { mutableStateOf(true) }
            var showPolicyDialog by remember { mutableStateOf(false) }
            var demoState by remember { mutableStateOf(buildDemoState(UpdateStage.AVAILABLE)) }
            var demoDownloadJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
            val scope = rememberCoroutineScope()

            val parsedCustomAccent = remember(customAccentHex) {
                val clean = customAccentHex.trim()
                if (clean.isEmpty()) null
                else runCatching {
                    Color(android.graphics.Color.parseColor(if (clean.startsWith("#")) clean else "#$clean"))
                }.getOrNull()
            }
            val effectiveColors = remember(activePreset, parsedCustomAccent) {
                if (parsedCustomAccent == null) activePreset.colors
                else if (activePreset.isLight) UpdoraColors.light(accent = parsedCustomAccent)
                else UpdoraColors.obsidian(accent = parsedCustomAccent)
            }
            val effectiveShapes = remember(sheetStyle, cornerDp, strokeDp, waveDp) {
                UpdoraShapes(
                    bannerCorner = (cornerDp + 2f).dp,
                    cardCorner = cornerDp.dp,
                    sectionCorner = (cornerDp - 2f).coerceAtLeast(8f).dp,
                    progressStrokeWidth = strokeDp.dp,
                    progressWavelength = waveDp.dp,
                    sheetStyle = sheetStyle
                )
            }

            val materialScheme = if (activePreset.isLight) {
                lightColorScheme(
                    background = effectiveColors.background,
                    surface = effectiveColors.surface,
                    primary = effectiveColors.accent,
                    onPrimary = effectiveColors.onAccent
                )
            } else {
                darkColorScheme(
                    background = effectiveColors.background,
                    surface = effectiveColors.surface,
                    primary = effectiveColors.accent,
                    onPrimary = effectiveColors.onAccent
                )
            }

            LaunchedEffect(Unit) {
                onOpenUpdateSheetFromNotification = { showLiveDialog = true }
                if (!updater.handleIntent(intent) { showLiveDialog = true }) {
                    updater.checkOnLaunchIfEnabled()
                }
            }

            MaterialTheme(colorScheme = materialScheme) {
                UpdoraTheme(colors = effectiveColors, shapes = effectiveShapes) {
                    val colors = effectiveColors
                    Scaffold(containerColor = colors.background) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .verticalScroll(rememberScrollState())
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

                            // Live UI & Style Engine (zero reinstall needed).
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = colors.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, colors.outline, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "Live UI & Style Studio",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onBackground
                                        )
                                        TextButton(onClick = { showJsonDialog = true }) {
                                            Text("Import JSON")
                                        }
                                    }
                                    Text("Presentation Style", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(SheetStyle.entries) { sh ->
                                            FilterChip(
                                                selected = sheetStyle == sh,
                                                onClick = { sheetStyle = sh },
                                                label = { Text(sh.label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = colors.accentContainer,
                                                    selectedLabelColor = colors.onAccentContainer
                                                )
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = customAccentHex,
                                        onValueChange = { customAccentHex = it },
                                        label = { Text("Custom Accent Hex (e.g. #00B8B0)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Corner Radius: ${cornerDp.toInt()}dp", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    Slider(value = cornerDp, onValueChange = { cornerDp = it }, valueRange = 6f..32f)
                                    Text("Progress Stroke: ${strokeDp.toInt()}dp · Wavelength: ${waveDp.toInt()}dp", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    Slider(value = strokeDp, onValueChange = { strokeDp = it }, valueRange = 4f..18f)
                                    Slider(value = waveDp, onValueChange = { waveDp = it }, valueRange = 12f..48f)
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
                                        "Check GitHub Releases",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onBackground
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = repoOwner,
                                            onValueChange = { repoOwner = it },
                                            label = { Text("Owner") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = repoName,
                                            onValueChange = { repoName = it },
                                            label = { Text("Repo") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = testCurrentVersion,
                                        onValueChange = { testCurrentVersion = it },
                                        label = { Text("Simulated Current Version") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(ChangelogMode.entries) { mode ->
                                            FilterChip(
                                                selected = selectedChangelogMode == mode,
                                                onClick = { selectedChangelogMode = mode },
                                                label = { Text(mode.name) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = colors.accentContainer,
                                                    selectedLabelColor = colors.onAccentContainer
                                                )
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ReleaseChannel.entries.forEach { channel ->
                                            FilterChip(
                                                selected = liveState.channel == channel,
                                                onClick = {
                                                    selectedChannel = channel
                                                    activeController.syncPreferences()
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
                                                activeController = buildLiveController(
                                                    owner = repoOwner,
                                                    repo = repoName,
                                                    currentVersion = testCurrentVersion,
                                                    changelogMode = selectedChangelogMode
                                                )
                                                activeController.checkForUpdate(autoTriggered = false)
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

                        }
                    }

                    // Top in-app update notification (auto-dismisses after 6s; tap to update).
                    val notifState = if (liveState.hasUpdate) liveState else demoState
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        UpdateInAppNotification(
                            visible = showTopNotification && !showLiveDialog && !showDemoDialog,
                            state = notifState,
                            onClick = {
                                showTopNotification = false
                                if (liveState.hasUpdate) showLiveDialog = true else showDemoDialog = true
                            },
                            onDismiss = { showTopNotification = false }
                        )
                    }

                    val dockState = when {
                        liveState.stage == UpdateStage.DOWNLOADING ||
                            liveState.stage == UpdateStage.INSTALLING ||
                            liveState.stage == UpdateStage.READY_TO_INSTALL -> if (!showLiveDialog) liveState else null
                        demoState.stage == UpdateStage.DOWNLOADING ||
                            demoState.stage == UpdateStage.INSTALLING ||
                            demoState.stage == UpdateStage.READY_TO_INSTALL -> if (!showDemoDialog) demoState else null
                        else -> null
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 24.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        UpdateFloatingDock(
                            state = dockState,
                            onClick = {
                                if (dockState === liveState) showLiveDialog = true else showDemoDialog = true
                            },
                            onCancelDownload = {
                                if (dockState === liveState) {
                                    activeController.cancelDownload()
                                } else {
                                    demoDownloadJob?.cancel()
                                    demoState = buildDemoState(UpdateStage.AVAILABLE)
                                }
                            }
                        )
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
                                demoDownloadJob?.cancel()
                                demoDownloadJob = scope.launch {
                                    val total = 12_400_000L
                                    demoState = demoState.copy(
                                        stage = UpdateStage.DOWNLOADING,
                                        downloadedBytes = 0L,
                                        totalBytes = total
                                    )
                                    for (step in 1..40) {
                                        delay(95)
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
                            onCancelDownload = {
                                demoDownloadJob?.cancel()
                                demoState = buildDemoState(UpdateStage.AVAILABLE)
                            },
                            onMinimize = { showDemoDialog = false },
                            onDismiss = { showDemoDialog = false }
                        )
                    }

                    // Real network dialog connected to GitHub Releases or Dev Manifest.
                    if (showLiveDialog) {
                        UpdateSheetDialog(
                            state = liveState,
                            appName = repoName.ifBlank { "Updora" },
                            expectsUpdate = liveState.hasUpdate,
                            onDownload = { ignore -> activeController.downloadUpdate(ignore) },
                            onInstall = { activeController.installUpdate() },
                            onRetry = { activeController.downloadUpdate(ignoreMeteredCheck = true) },
                            onRetryCheck = { activeController.checkForUpdate(autoTriggered = false) },
                            onLoadOlder = { activeController.loadOlderChangelog() },
                            onDismissMetered = { activeController.dismissMeteredWarning() },
                            onCancelDownload = { activeController.cancelDownload() },
                            onMinimize = { showLiveDialog = false },
                            onDismiss = {
                                activeController.resetOlderChangelog()
                                showLiveDialog = false
                            }
                        )
                    }

                    if (showJsonDialog) {
                        AlertDialog(
                            onDismissRequest = { showJsonDialog = false },
                            title = { Text("Import Live UI Spec JSON") },
                            text = {
                                OutlinedTextField(
                                    value = jsonDraft,
                                    onValueChange = { jsonDraft = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 4
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    runCatching {
                                        val spec = UpdoraUiSpec.fromJson(jsonDraft)
                                        sheetStyle = spec.shapes.sheetStyle
                                        cornerDp = spec.shapes.cardCorner.value
                                        strokeDp = spec.shapes.progressStrokeWidth.value
                                        waveDp = spec.shapes.progressWavelength.value
                                        val accentInt = android.graphics.Color.argb(
                                            (spec.colors.accent.alpha * 255).toInt(),
                                            (spec.colors.accent.red * 255).toInt(),
                                            (spec.colors.accent.green * 255).toInt(),
                                            (spec.colors.accent.blue * 255).toInt()
                                        )
                                        customAccentHex = String.format("#%06X", 0xFFFFFF and accentInt)
                                        showJsonDialog = false
                                    }.onFailure {
                                        Toast.makeText(this@MainActivity, "Invalid UI JSON: ${it.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }) { Text("Apply") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showJsonDialog = false }) { Text("Cancel") }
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
                        items = listOf("Initial release of Updora in-app update system")
                    )
                ),
                rawNotes = ""
            )
        ),
        olderChangelogEntries = emptyList(),
        newReleaseCount = 1
    )
}
