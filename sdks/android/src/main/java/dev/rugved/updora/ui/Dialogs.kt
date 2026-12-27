package dev.rugved.updora.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.rugved.updora.core.AutoUpdatePolicy
import dev.rugved.updora.core.SemVerComparator
import dev.rugved.updora.core.UpdateStage
import dev.rugved.updora.core.UpdateState
import dev.rugved.updora.core.UpdateStrings
import dev.rugved.updora.core.VersionComparator
import kotlin.math.roundToInt

/** Fine-grained behavioral and layout options for [UpdateSheetDialog] and [UpdateSheetContent]. */
data class UpdateSheetOptions(
    /** When true, shows a compact status card (Checking / Up to Date / Failed / Not Configured) instead of the changelog timeline until the user opens History. */
    val compactStatusWhenUpToDate: Boolean = false,
    val showHistoryButton: Boolean = true,
    val showReleaseLink: Boolean = true,
    val dismissOnClickOutside: Boolean = true,
    val dismissOnBackPress: Boolean = true,
    val maxSheetHeight: Dp = 640.dp
)

private enum class UpdateDialogBody {
    CompactStatus,
    DetailsLoading,
    DetailsFailed,
    Details,
    Downloading,
    Installing,
    Failed,
    Success
}

/** Compact floating banner announcing an available update (shows a mini wavy ring while downloading). */
@Composable
fun UpdateAvailableBanner(
    state: UpdateState,
    strings: UpdateStrings = UpdateStrings(),
    onClick: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    colors: UpdoraColors = LocalUpdoraTheme.current.colors,
    shapes: UpdoraShapes = LocalUpdoraTheme.current.shapes
) {
    val release = state.availableRelease ?: return
    val shape = RoundedCornerShape(shapes.bannerCorner)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colors.outline, shape)
            .clip(shape)
            .clickable(onClick = onClick),
        color = colors.surface,
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                if (state.stage == UpdateStage.DOWNLOADING) {
                    WavyProgressRing(
                        progress = if (state.totalBytes > 0L) ({ state.downloadProgress }) else null,
                        wavelength = 12.dp,
                        strokeWidth = 3.5.dp,
                        accentColor = colors.accent,
                        trackColor = colors.track,
                        modifier = Modifier.size(38.dp)
                    )
                } else {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = colors.onAccentContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${strings.updateAvailableTitle} · ${withVersionPrefix(release.version)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
                Text(
                    when (state.stage) {
                        UpdateStage.DOWNLOADING -> if (state.totalBytes > 0L) {
                            "${strings.downloadingPrefix} ${(state.downloadProgress * 100).toInt()}% · ${formatBytes(state.downloadedBytes)}"
                        } else {
                            "${strings.downloadingPrefix} ${formatBytes(state.downloadedBytes)}"
                        }
                        UpdateStage.READY_TO_INSTALL -> strings.readyToInstallTitle
                        UpdateStage.INSTALLING -> strings.installingTitle
                        UpdateStage.INSTALLED -> strings.updateCompletedTitle
                        else -> if (release.prerelease) strings.prereleaseReviewHint else strings.tapToReviewInstallHint
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.accent)
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = strings.closeAction,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Top in-app notification banner that slides in from the top when an update is available,
 * auto-dismisses after [durationMillis], and opens the update flow when tapped.
 */
@Composable
fun UpdateInAppNotification(
    visible: Boolean,
    state: UpdateState,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    durationMillis: Long = 6_000L,
    strings: UpdateStrings = UpdateStrings(),
    colors: UpdoraColors = LocalUpdoraTheme.current.colors,
    shapes: UpdoraShapes = LocalUpdoraTheme.current.shapes
) {
    val release = state.availableRelease
    LaunchedEffect(visible, release?.version) {
        if (visible && release != null && durationMillis > 0L) {
            kotlinx.coroutines.delay(durationMillis)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible && release != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(tween(240)),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(tween(200)),
        modifier = modifier
    ) {
        if (release != null) {
            val shape = RoundedCornerShape(shapes.bannerCorner)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .border(1.dp, colors.outline, shape)
                    .clip(shape)
                    .clickable(onClick = onClick),
                shape = shape,
                color = colors.surfaceElevated,
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.accentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = colors.onAccentContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.updateAvailableTitle} · ${withVersionPrefix(release.version)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (release.prerelease) strings.prereleaseUpdateHint else strings.tapToUpdateHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = strings.closeAction,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating pill dock shown when the user minimizes [UpdateSheetDialog] during
 * an active download or install so they can keep using the app while monitoring progress.
 */
@Composable
fun UpdateFloatingDock(
    state: UpdateState?,
    onClick: () -> Unit,
    onCancelDownload: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    strings: UpdateStrings = UpdateStrings(),
    colors: UpdoraColors = LocalUpdoraTheme.current.colors
) {
    val isDownloading = state?.stage == UpdateStage.DOWNLOADING
    val isInstalling = state?.stage == UpdateStage.INSTALLING
    val isReady = state?.stage == UpdateStage.READY_TO_INSTALL
    val isActive = state != null && (isDownloading || isInstalling || isReady)

    AnimatedVisibility(
        visible = isActive,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(220)),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180)),
        modifier = modifier
    ) {
        if (state != null) {
            val versionTag = state.availableRelease?.version?.let { "v${it.removePrefix("v")}" }
                ?: strings.updatesHeaderTitle
            val label = when (state.stage) {
                UpdateStage.DOWNLOADING -> if (state.totalBytes > 0L) {
                    "${strings.downloadingPrefix} $versionTag · ${(state.downloadProgress * 100).toInt()}%"
                } else {
                    "${strings.downloadingPrefix} $versionTag · ${formatBytes(state.downloadedBytes)}"
                }
                UpdateStage.READY_TO_INSTALL -> "$versionTag ${strings.readyToInstallSuffix}"
                UpdateStage.INSTALLING -> "${strings.installingPrefix} $versionTag..."
                else -> versionTag
            }

            Surface(
                modifier = Modifier
                    .border(1.dp, colors.outline, CircleShape)
                    .clip(CircleShape)
                    .clickable(onClick = onClick),
                shape = CircleShape,
                color = colors.surfaceElevated,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(
                        start = 10.dp,
                        end = if (isDownloading && onCancelDownload != null) 6.dp else 16.dp,
                        top = 8.dp,
                        bottom = 8.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.accentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isDownloading) {
                            WavyProgressRing(
                                progress = if (state.totalBytes > 0L) ({ state.downloadProgress }) else null,
                                wavelength = 10.dp,
                                strokeWidth = 3.dp,
                                accentColor = colors.accent,
                                trackColor = colors.track,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Icon(
                                Icons.Rounded.InstallMobile,
                                contentDescription = null,
                                tint = colors.onAccentContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isDownloading && onCancelDownload != null) {
                        IconButton(
                            onClick = onCancelDownload,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = strings.cancelAction,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen or bottom-sheet in-app update dialog.
 * Supports full theming, localization, optional compact status mode (`Up to date` / `Checking` /
 * `Failed` / `Not configured`), and optional custom composable slots & icon overrides.
 */
@Composable
fun UpdateSheetDialog(
    state: UpdateState,
    strings: UpdateStrings = UpdateStrings(),
    onDownload: (ignoreMetered: Boolean) -> Unit,
    onInstall: () -> Unit,
    onRetry: () -> Unit,
    onDismissMetered: () -> Unit,
    onDismiss: () -> Unit,
    onCancelDownload: (() -> Unit)? = null,
    onMinimize: (() -> Unit)? = null,
    appName: String = "",
    appIcon: (@Composable (Modifier) -> Unit)? = null,
    accentColor: Color? = null,
    colors: UpdoraColors = LocalUpdoraTheme.current.colors,
    shapes: UpdoraShapes = LocalUpdoraTheme.current.shapes,
    expectsUpdate: Boolean = false,
    onRetryCheck: (() -> Unit)? = null,
    onLoadOlder: (() -> Unit)? = null,
    onOpenHistory: (() -> Unit)? = null,
    showFullChangelog: Boolean = false,
    options: UpdateSheetOptions = UpdateSheetOptions(),
    headerSlot: (@Composable () -> Unit)? = null,
    statusContentSlot: (@Composable (UpdateState) -> Unit)? = null,
    bodySlot: (@Composable (UpdateState) -> Unit)? = null,
    footerSlot: (@Composable (UpdateState) -> Unit)? = null,
    successIcon: (@Composable () -> Unit)? = null,
    errorIcon: (@Composable () -> Unit)? = null,
    historyIcon: (@Composable () -> Unit)? = null,
    refreshIcon: (@Composable () -> Unit)? = null,
    closeIcon: (@Composable () -> Unit)? = null,
    versionComparator: VersionComparator = SemVerComparator
) {
    val activeColors = if (accentColor != null) {
        val isLightAccent = (accentColor.red * 0.299f + accentColor.green * 0.587f + accentColor.blue * 0.114f) > 0.6f
        colors.copy(
            accent = accentColor,
            onAccent = if (isLightAccent) Color(0xFF080808) else Color(0xFFFFFFFF),
            accentContainer = accentColor.copy(alpha = 0.16f),
            onAccentContainer = accentColor
        )
    } else {
        colors
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = options.dismissOnBackPress,
            dismissOnClickOutside = options.dismissOnClickOutside
        )
    ) {
        UpdateSheetContent(
            state = state,
            strings = strings,
            appName = appName,
            appIcon = appIcon,
            colors = activeColors,
            shapes = shapes,
            expectsUpdate = expectsUpdate,
            versionComparator = versionComparator,
            onDownload = onDownload,
            onInstall = onInstall,
            onRetry = onRetry,
            onRetryCheck = onRetryCheck,
            onLoadOlder = onLoadOlder,
            onOpenHistory = onOpenHistory,
            showFullChangelog = showFullChangelog,
            options = options,
            headerSlot = headerSlot,
            statusContentSlot = statusContentSlot,
            bodySlot = bodySlot,
            footerSlot = footerSlot,
            successIcon = successIcon,
            errorIcon = errorIcon,
            historyIcon = historyIcon,
            refreshIcon = refreshIcon,
            closeIcon = closeIcon,
            onCancelDownload = onCancelDownload,
            onMinimize = onMinimize,
            onDismiss = onDismiss
        )
    }

    if (state.showMeteredWarning) {
        AlertDialog(
            onDismissRequest = onDismissMetered,
            containerColor = activeColors.surface,
            titleContentColor = activeColors.onBackground,
            textContentColor = activeColors.onSurfaceVariant,
            title = { Text(strings.meteredTitle) },
            text = { Text(strings.meteredMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissMetered()
                        onDownload(true)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeColors.accent,
                        contentColor = activeColors.onAccent
                    )
                ) { Text(strings.meteredConfirm) }
            },
            dismissButton = {
                TextButton(onClick = onDismissMetered) {
                    Text(strings.laterAction, color = activeColors.onSurfaceVariant)
                }
            }
        )
    }
}

/**
 * Raw content inside [UpdateSheetDialog]. Exposed so hosts (and `@Preview`s) can
 * embed or screenshot every stage without launching a modal window.
 */
@Composable
fun UpdateSheetContent(
    state: UpdateState,
    strings: UpdateStrings = UpdateStrings(),
    appName: String = "",
    appIcon: (@Composable (Modifier) -> Unit)? = null,
    colors: UpdoraColors = LocalUpdoraTheme.current.colors,
    shapes: UpdoraShapes = LocalUpdoraTheme.current.shapes,
    expectsUpdate: Boolean = false,
    versionComparator: VersionComparator = SemVerComparator,
    onDownload: (ignoreMetered: Boolean) -> Unit = {},
    onInstall: () -> Unit = {},
    onRetry: () -> Unit = {},
    onRetryCheck: (() -> Unit)? = null,
    onLoadOlder: (() -> Unit)? = null,
    onOpenHistory: (() -> Unit)? = null,
    showFullChangelog: Boolean = false,
    options: UpdateSheetOptions = UpdateSheetOptions(),
    headerSlot: (@Composable () -> Unit)? = null,
    statusContentSlot: (@Composable (UpdateState) -> Unit)? = null,
    bodySlot: (@Composable (UpdateState) -> Unit)? = null,
    footerSlot: (@Composable (UpdateState) -> Unit)? = null,
    successIcon: (@Composable () -> Unit)? = null,
    errorIcon: (@Composable () -> Unit)? = null,
    historyIcon: (@Composable () -> Unit)? = null,
    refreshIcon: (@Composable () -> Unit)? = null,
    closeIcon: (@Composable () -> Unit)? = null,
    onCancelDownload: (() -> Unit)? = null,
    onMinimize: (() -> Unit)? = null,
    onDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val release = state.availableRelease
    val hasUpdate = release != null
    val isUpdateUnavailable = expectsUpdate && !hasUpdate && !state.isChecking

    var internalHistoryOpen by remember(showFullChangelog) { mutableStateOf(showFullChangelog) }
    val activeHistoryOpen = showFullChangelog || internalHistoryOpen
    val useCompactStatus = options.compactStatusWhenUpToDate &&
        !activeHistoryOpen &&
        !hasUpdate &&
        !expectsUpdate &&
        state.stage !in setOf(
            UpdateStage.DOWNLOADING,
            UpdateStage.READY_TO_INSTALL,
            UpdateStage.INSTALLING,
            UpdateStage.INSTALLED
        )

    val body = when {
        useCompactStatus -> UpdateDialogBody.CompactStatus
        state.stage == UpdateStage.DOWNLOADING -> UpdateDialogBody.Downloading
        state.stage == UpdateStage.INSTALLING -> UpdateDialogBody.Installing
        state.stage == UpdateStage.INSTALLED -> UpdateDialogBody.Success
        state.stage == UpdateStage.FAILED -> if (hasUpdate) UpdateDialogBody.Failed else UpdateDialogBody.DetailsFailed
        else -> when {
            state.isChecking || state.changelogLoading -> UpdateDialogBody.DetailsLoading
            state.changelogError != null && state.changelogEntries.isEmpty() -> UpdateDialogBody.DetailsFailed
            else -> UpdateDialogBody.Details
        }
    }

    val headerTitle = when {
        useCompactStatus -> strings.updatesHeaderTitle
        state.stage == UpdateStage.DOWNLOADING -> strings.downloadingTitle
        state.stage == UpdateStage.READY_TO_INSTALL -> strings.readyToInstallTitle
        state.stage == UpdateStage.INSTALLING -> strings.installingTitle
        state.stage == UpdateStage.FAILED -> strings.installFailedTitle
        state.stage == UpdateStage.INSTALLED -> strings.updateCompletedTitle
        !hasUpdate && !expectsUpdate -> strings.changelogTitle
        else -> strings.updateAvailableTitle
    }
    val displayVersion = release?.version ?: state.currentVersion
    val subtitle = buildList {
        if (appName.isNotBlank()) add(appName)
        if (displayVersion.isNotBlank()) add(withVersionPrefix(displayVersion))
    }.joinToString(" · ")

    val isFull = shapes.sheetStyle == SheetStyle.FULL_DIALOG
    val isBottomSheet = shapes.sheetStyle == SheetStyle.BOTTOM_SHEET
    val containerShape = when (shapes.sheetStyle) {
        SheetStyle.FULL_DIALOG -> RoundedCornerShape(0.dp)
        SheetStyle.BOTTOM_SHEET -> RoundedCornerShape(
            topStart = shapes.cardCorner + 6.dp,
            topEnd = shapes.cardCorner + 6.dp
        )
    }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedDragOffset by animateFloatAsState(
        targetValue = dragOffsetPx,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sheetDrag"
    )
    val dismissThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }
    val isActiveUpdate = state.stage == UpdateStage.DOWNLOADING ||
        state.stage == UpdateStage.INSTALLING ||
        state.stage == UpdateStage.READY_TO_INSTALL

    val backdropModifier = if (isBottomSheet && options.dismissOnClickOutside) {
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                if (isActiveUpdate && onMinimize != null) onMinimize() else onDismiss()
            }
    } else {
        Modifier.fillMaxSize()
    }

    Box(
        modifier = backdropModifier,
        contentAlignment = when (shapes.sheetStyle) {
            SheetStyle.BOTTOM_SHEET -> Alignment.BottomCenter
            SheetStyle.FULL_DIALOG -> Alignment.Center
        }
    ) {
        Surface(
            modifier = when (shapes.sheetStyle) {
                SheetStyle.FULL_DIALOG -> Modifier.fillMaxSize()
                SheetStyle.BOTTOM_SHEET -> Modifier
                    .fillMaxWidth()
                    .let { if (useCompactStatus) it else it.heightIn(max = options.maxSheetHeight) }
                    .offset { IntOffset(0, animatedDragOffset.roundToInt().coerceAtLeast(0)) }
                    .clickable(
                        enabled = false,
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {}
            },
            shape = containerShape,
            color = colors.background
        ) {
            Column(
                modifier = if (isFull) {
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = (if (isFull) Modifier.weight(1f) else Modifier)
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                ) {
                    if (isBottomSheet) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onVerticalDrag = { _, dragAmount ->
                                            dragOffsetPx = (dragOffsetPx + dragAmount).coerceAtLeast(0f)
                                        },
                                        onDragEnd = {
                                            if (dragOffsetPx >= dismissThresholdPx) {
                                                if (isActiveUpdate && onMinimize != null) onMinimize() else onDismiss()
                                            }
                                            dragOffsetPx = 0f
                                        },
                                        onDragCancel = { dragOffsetPx = 0f }
                                    )
                                }
                                .padding(top = 10.dp, bottom = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(colors.outline)
                            )
                        }
                    }

                    if (headerSlot != null) {
                        headerSlot()
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(48.dp),
                                shape = if (useCompactStatus) RoundedCornerShape(14.dp) else CircleShape,
                                color = colors.accentContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (appIcon != null) {
                                        appIcon(
                                            Modifier
                                                .size(if (useCompactStatus) 44.dp else 40.dp)
                                                .clip(if (useCompactStatus) RoundedCornerShape(12.dp) else CircleShape)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.SystemUpdate,
                                            contentDescription = null,
                                            tint = colors.onAccentContainer,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = headerTitle,
                                    style = if (useCompactStatus) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onBackground
                                )
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = if (useCompactStatus) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (isActiveUpdate && onMinimize != null) onMinimize() else onDismiss()
                                }
                            ) {
                                if (!isActiveUpdate && closeIcon != null) {
                                    closeIcon()
                                } else {
                                    Icon(
                                        imageVector = if (isActiveUpdate) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.Close,
                                        contentDescription = if (isActiveUpdate) strings.minimizeAction else strings.closeAction,
                                        tint = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    val contentModifier = if (useCompactStatus) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    }

                    AnimatedContent(
                        targetState = body,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                        modifier = contentModifier,
                        label = "updateBody"
                    ) { currentBody ->
                        if (bodySlot != null && currentBody != UpdateDialogBody.CompactStatus) {
                            bodySlot(state)
                        } else when (currentBody) {
                            UpdateDialogBody.CompactStatus -> {
                                if (statusContentSlot != null) {
                                    statusContentSlot(state)
                                } else {
                                    CompactStatusBody(
                                        state = state,
                                        strings = strings,
                                        colors = colors,
                                        successIcon = successIcon,
                                        errorIcon = errorIcon
                                    )
                                }
                            }
                            UpdateDialogBody.DetailsLoading -> ChangelogListLoading(
                                withSummary = hasUpdate || expectsUpdate,
                                colors = colors,
                                shapes = shapes,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                            UpdateDialogBody.DetailsFailed -> Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                UpdoraNotice(
                                    icon = Icons.Rounded.ErrorOutline,
                                    text = state.changelogError ?: state.errorMessage ?: strings.unableToLoadDetailsMessage,
                                    colors = colors,
                                    tone = UpdoraTone.Error
                                )
                            }
                            UpdateDialogBody.Details -> {
                                var selectedFilter by remember { mutableStateOf<SectionKind?>(null) }
                                val newReleases = state.changelogEntries.take(state.newReleaseCount)
                                ChangelogTimelineList(
                                    entries = state.changelogEntries,
                                    olderEntries = state.olderChangelogEntries,
                                    olderLoading = state.olderLoading,
                                    olderFailed = state.olderFailed,
                                    onLoadOlder = { onLoadOlder?.invoke() },
                                    installedVersion = state.currentVersion,
                                    strings = strings,
                                    versionComparator = versionComparator,
                                    colors = colors,
                                    shapes = shapes,
                                    filterKind = selectedFilter,
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                                    header = when {
                                        newReleases.isNotEmpty() && hasUpdate -> {
                                            {
                                                ChangelogUpdateSummary(
                                                    fromVersion = state.currentVersion,
                                                    toVersion = release.version,
                                                    entries = newReleases,
                                                    colors = colors,
                                                    shapes = shapes,
                                                    selectedFilter = selectedFilter,
                                                    onToggleFilter = { kind ->
                                                        selectedFilter = if (selectedFilter == kind) null else kind
                                                    }
                                                )
                                            }
                                        }
                                        isUpdateUnavailable -> {
                                            {
                                                UpdoraNotice(
                                                    icon = Icons.Rounded.HourglassEmpty,
                                                    text = strings.notReadyMessage,
                                                    colors = colors,
                                                    tone = UpdoraTone.Warning
                                                )
                                            }
                                        }
                                        else -> null
                                    }
                                )
                            }
                            UpdateDialogBody.Downloading -> Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                DownloadProgressRingContent(
                                    downloadedBytes = state.downloadedBytes,
                                    totalBytes = state.totalBytes,
                                    progress = state.downloadProgress,
                                    waitingForNetwork = state.waitingForNetwork,
                                    waitingText = strings.waitingForNetwork,
                                    colors = colors,
                                    shapes = shapes
                                )
                            }
                            UpdateDialogBody.Installing -> Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                PulsingLogoWithCaption(
                                    caption = strings.installingTitle,
                                    subtitle = strings.installingHint,
                                    appIcon = appIcon,
                                    colors = colors
                                )
                            }
                            UpdateDialogBody.Failed -> Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                UpdoraNotice(
                                    icon = Icons.Rounded.ErrorOutline,
                                    text = state.errorMessage ?: strings.installFailedFallbackMessage,
                                    colors = colors,
                                    tone = UpdoraTone.Error
                                )
                            }
                            UpdateDialogBody.Success -> Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                UpdateCompletedContent(
                                    version = release?.version ?: state.currentVersion,
                                    title = strings.updateCompletedTitle,
                                    colors = colors
                                )
                            }
                        }
                    }

                    if (footerSlot != null) {
                        footerSlot(state)
                    } else if (useCompactStatus) {
                        CompactStatusActions(
                            state = state,
                            strings = strings,
                            colors = colors,
                            showHistoryButton = options.showHistoryButton,
                            historyIcon = historyIcon,
                            refreshIcon = refreshIcon,
                            onOpenHistory = {
                                if (onOpenHistory != null) {
                                    onOpenHistory()
                                } else {
                                    internalHistoryOpen = true
                                    onLoadOlder?.invoke()
                                }
                            },
                            onRetryCheck = onRetryCheck,
                            onDismiss = onDismiss
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val pageUrl = release?.pageUrl?.takeIf { it.isNotBlank() }
                            val showReleaseLink = options.showReleaseLink &&
                                pageUrl != null &&
                                state.stage !in setOf(
                                    UpdateStage.DOWNLOADING,
                                    UpdateStage.INSTALLING,
                                    UpdateStage.INSTALLED
                                )
                            if (showReleaseLink) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(pageUrl))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        },
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, colors.outline),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onBackground)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.releasePageAction)
                                    }
                                }
                            }

                            when (state.stage) {
                                UpdateStage.DOWNLOADING -> Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onMinimize?.invoke() ?: onDismiss() },
                                        modifier = Modifier.weight(1f).height(52.dp),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, colors.outline),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onBackground)
                                    ) {
                                        Icon(Icons.Rounded.KeyboardArrowDown, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.minimizeAction, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (onCancelDownload != null) {
                                        OutlinedButton(
                                            onClick = onCancelDownload,
                                            modifier = Modifier.weight(1f).height(52.dp),
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, colors.error.copy(alpha = 0.5f)),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)
                                        ) {
                                            Icon(Icons.Rounded.Close, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.cancelAction, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }

                                UpdateStage.READY_TO_INSTALL -> Button(
                                    onClick = onInstall,
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accent,
                                        contentColor = colors.onAccent
                                    )
                                ) {
                                    Icon(Icons.Rounded.InstallMobile, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.installAction, fontWeight = FontWeight.SemiBold)
                                }

                                UpdateStage.INSTALLING -> Unit

                                UpdateStage.FAILED -> {
                                    Button(
                                        onClick = { if (hasUpdate) onRetry() else onRetryCheck?.invoke() },
                                        modifier = Modifier.fillMaxWidth().height(52.dp),
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.onAccent
                                        )
                                    ) {
                                        if (refreshIcon != null) {
                                            refreshIcon()
                                        } else {
                                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.retryAction, fontWeight = FontWeight.SemiBold)
                                    }
                                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                                        Text(strings.cancelAction, color = colors.onSurfaceVariant)
                                    }
                                }

                                UpdateStage.INSTALLED -> OutlinedButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, colors.outline),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onBackground)
                                ) { Text(strings.closeAction, fontWeight = FontWeight.SemiBold) }

                                else -> if (hasUpdate || expectsUpdate) {
                                    val ctaLabel = if (release != null && release.sizeBytes > 0L) {
                                        "${strings.downloadAction} · ${formatBytes(release.sizeBytes)}"
                                    } else {
                                        strings.downloadAction
                                    }
                                    Button(
                                        onClick = { onDownload(false) },
                                        enabled = hasUpdate,
                                        modifier = Modifier.fillMaxWidth().height(52.dp),
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.onAccent
                                        )
                                    ) {
                                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(ctaLabel, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (!hasUpdate && !state.isChecking && onRetryCheck != null) {
                                        OutlinedButton(
                                            onClick = onRetryCheck,
                                            modifier = Modifier.fillMaxWidth().height(52.dp),
                                            shape = CircleShape,
                                            border = BorderStroke(1.dp, colors.outline),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onBackground)
                                        ) {
                                            if (refreshIcon != null) {
                                                refreshIcon()
                                            } else {
                                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(strings.retryAction, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier.fillMaxWidth().height(52.dp),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, colors.outline),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onBackground)
                                    ) { Text(strings.closeAction, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactStatusBody(
    state: UpdateState,
    strings: UpdateStrings,
    colors: UpdoraColors,
    successIcon: (@Composable () -> Unit)?,
    errorIcon: (@Composable () -> Unit)?
) {
    val notConfigured = state.notConfigured
    val isChecking = !notConfigured && state.stage == UpdateStage.CHECKING
    val isFailed = !notConfigured && state.stage == UpdateStage.FAILED

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(if (isFailed) colors.errorContainer else colors.accentContainer),
            contentAlignment = Alignment.Center
        ) {
            when {
                isChecking -> CircularProgressIndicator(
                    modifier = Modifier.size(30.dp),
                    strokeWidth = 3.dp,
                    color = colors.accent,
                    trackColor = colors.track
                )
                isFailed -> if (errorIcon != null) {
                    errorIcon()
                } else {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.onErrorContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
                else -> if (successIcon != null) {
                    successIcon()
                } else {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = when {
                notConfigured -> strings.notConfiguredTitle
                isChecking -> strings.checkingTitle
                isFailed -> strings.installFailedTitle
                else -> strings.upToDateTitle
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                notConfigured -> strings.notConfiguredDescription
                isChecking -> strings.checkingDescription
                isFailed -> state.errorMessage?.takeIf { it.isNotBlank() } ?: strings.failedDescription
                else -> strings.upToDateDescription
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CompactStatusActions(
    state: UpdateState,
    strings: UpdateStrings,
    colors: UpdoraColors,
    showHistoryButton: Boolean,
    historyIcon: (@Composable () -> Unit)?,
    refreshIcon: (@Composable () -> Unit)?,
    onOpenHistory: () -> Unit,
    onRetryCheck: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val notConfigured = state.notConfigured
    val isChecking = !notConfigured && state.stage == UpdateStage.CHECKING
    val isFailed = !notConfigured && state.stage == UpdateStage.FAILED

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showHistoryButton && !notConfigured) {
            OutlinedButton(
                onClick = onOpenHistory,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = CircleShape,
                border = BorderStroke(1.dp, colors.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onBackground)
            ) {
                if (historyIcon != null) {
                    historyIcon()
                } else {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(strings.historyAction, fontWeight = FontWeight.SemiBold)
            }
        }
        Button(
            onClick = {
                if (isChecking || notConfigured || onRetryCheck == null) onDismiss() else onRetryCheck()
            },
            modifier = Modifier
                .weight(1f)
                .height(48.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.onAccent
            )
        ) {
            if (!isChecking && !notConfigured && onRetryCheck != null) {
                if (refreshIcon != null) {
                    refreshIcon()
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = when {
                    notConfigured || onRetryCheck == null -> strings.closeAction
                    isChecking -> strings.cancelAction
                    isFailed -> strings.retryAction
                    else -> strings.checkAgainAction
                },
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** Radio-card picker for choosing the app's [AutoUpdatePolicy]. */
@Composable
fun AutoUpdatePolicyDialog(
    selected: AutoUpdatePolicy,
    onSelect: (AutoUpdatePolicy) -> Unit,
    onDismiss: () -> Unit,
    strings: UpdateStrings = UpdateStrings(),
    colors: UpdoraColors = LocalUpdoraTheme.current.colors
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.onBackground,
        textContentColor = colors.onSurfaceVariant,
        title = { Text(strings.policyDialogTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AutoUpdatePolicy.entries.forEach { policy ->
                    val isSelected = selected == policy
                    val shape = RoundedCornerShape(16.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isSelected) colors.accent else colors.outline, shape)
                            .clip(shape)
                            .clickable {
                                onSelect(policy)
                                onDismiss()
                            },
                        shape = shape,
                        color = if (isSelected) colors.accentContainer else colors.surfaceElevated
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    onSelect(policy)
                                    onDismiss()
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.accent,
                                    unselectedColor = colors.onSurfaceVariant
                                )
                            )
                            Column {
                                Text(
                                    policy.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onBackground,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                                Text(
                                    policy.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.closeAction, color = colors.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
