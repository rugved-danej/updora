package dev.rugved.updora.ui

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import dev.rugved.updora.core.ChangelogEntry
import dev.rugved.updora.core.ChangelogSection
import dev.rugved.updora.core.UpdateStrings
import dev.rugved.updora.core.VersionComparator
import kotlinx.coroutines.flow.filter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private val RailStrokeWidth = 2.dp
private val NodeRadius = 5.5.dp
private val NodeHaloRadius = 10.dp
private val RailSlotWidth = NodeHaloRadius * 2
private val RailContentGap = 12.dp
private val NodeCenterY = 16.dp
private val ReleaseSpacing = 18.dp
private val SectionIconSize = 28.dp
private val ItemDotSize = 6.dp
private val ItemDotOffset = 7.dp
private val CodeChipRadius = 6.dp
private val CodeChipInset = 1.dp
private const val SECTION_PREVIEW_LIMIT = 6
private const val SECTION_PREVIEW_SIZE = 5
private const val OLDER_PREFETCH = 2
private const val CODE_TAG = "code"
private val INLINE_REGEX = Regex("""`([^`]+)`|\*\*(.+?)\*\*|\[([^]]+)]\(([^)\s]+)\)""")

internal enum class ChangelogBadge(val label: String, val tone: UpdoraTone) {
    INSTALLED("Installed", UpdoraTone.Success),
    PRERELEASE("Pre-release", UpdoraTone.Warning),
    LATEST("Latest", UpdoraTone.Accent)
}

@Composable
internal fun ChangelogListLoading(
    withSummary: Boolean,
    colors: UpdoraColors,
    shapes: UpdoraShapes,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (withSummary) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.outline, RoundedCornerShape(shapes.cardCorner)),
                shape = RoundedCornerShape(shapes.cardCorner),
                color = colors.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShimmerBox(colors, Modifier.size(width = 86.dp, height = 26.dp), CircleShape)
                        ShimmerBox(colors, Modifier.size(18.dp), CircleShape)
                        ShimmerBox(colors, Modifier.size(width = 86.dp, height = 26.dp), CircleShape)
                    }
                    ShimmerText(0.48f, 20.dp, colors)
                    ShimmerBox(colors, Modifier.size(width = 110.dp, height = 30.dp), CircleShape)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        TimelineRow(badge = null, isFirst = true, isLast = false, colors = colors) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ShimmerText(0.4f, 22.dp, colors)
                ShimmerText(0.58f, 14.dp, colors)
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, colors.outline, RoundedCornerShape(shapes.sectionCorner)),
                shape = RoundedCornerShape(shapes.sectionCorner),
                color = colors.surface
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShimmerBox(colors, Modifier.size(SectionIconSize), RoundedCornerShape(8.dp))
                        ShimmerText(0.32f, 16.dp, colors)
                    }
                    repeat(3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ShimmerBox(colors, Modifier.padding(top = 6.dp).size(ItemDotSize), CircleShape)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                                ShimmerText(0.88f, 14.dp, colors)
                                ShimmerText(0.5f, 14.dp, colors)
                            }
                        }
                    }
                }
            }
        }
        repeat(2) { idx ->
            TimelineRow(badge = null, isFirst = false, isLast = idx == 1, colors = colors) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShimmerText(0.42f, 20.dp, colors)
                    ShimmerText(0.55f, 14.dp, colors)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChangelogUpdateSummary(
    fromVersion: String,
    toVersion: String,
    entries: List<ChangelogEntry>,
    colors: UpdoraColors,
    shapes: UpdoraShapes,
    selectedFilter: SectionKind? = null,
    onToggleFilter: ((SectionKind) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val counts = remember(entries) {
        val grouped = LinkedHashMap<SectionKind, Int>()
        entries.flatMap { it.sections }.forEach { section ->
            val kind = classifySection(section.category)
            grouped[kind] = (grouped[kind] ?: 0) + section.items.size
        }
        listOf(
            SectionKind.FEATURES,
            SectionKind.FIXES,
            SectionKind.SECURITY,
            SectionKind.BREAKING,
            SectionKind.PERFORMANCE,
            SectionKind.IMPROVEMENTS
        ).mapNotNull { kind -> grouped[kind]?.takeIf { it > 0 }?.let { kind to it } }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colors.outline, RoundedCornerShape(shapes.cardCorner)),
        shape = RoundedCornerShape(shapes.cardCorner),
        color = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (fromVersion.isNotBlank()) {
                    UpdoraStatusBadge(text = withVersionPrefix(fromVersion), colors = colors)
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                UpdoraStatusBadge(text = withVersionPrefix(toVersion), colors = colors, tone = UpdoraTone.Accent)
            }

            Text(
                text = if (entries.size == 1) "1 new release" else "${entries.size} new releases",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                textAlign = TextAlign.Center
            )

            if (counts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    counts.forEach { (kind, count) ->
                        val style = kind.style()
                        val isSelected = selectedFilter == kind
                        val isDimmed = selectedFilter != null && !isSelected
                        Row(
                            modifier = Modifier
                                .alpha(if (isDimmed) 0.45f else 1f)
                                .clip(CircleShape)
                                .background(style.tone.container(colors))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(1.5.dp, style.tone.content(colors), CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .then(
                                    if (onToggleFilter != null) {
                                        Modifier.clickable { onToggleFilter(kind) }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = style.icon,
                                contentDescription = null,
                                tint = style.tone.content(colors),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "$count ${style.pluralLabel(count)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = style.tone.content(colors),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (selectedFilter != null && onToggleFilter != null) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.outline, CircleShape)
                                .clickable { onToggleFilter(selectedFilter) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear filter",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChangelogTimelineList(
    entries: List<ChangelogEntry>,
    olderEntries: List<ChangelogEntry>?,
    olderLoading: Boolean,
    olderFailed: Boolean,
    onLoadOlder: () -> Unit,
    installedVersion: String,
    strings: UpdateStrings,
    versionComparator: VersionComparator,
    colors: UpdoraColors,
    shapes: UpdoraShapes,
    filterKind: SectionKind? = null,
    header: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier
) {
    val visibleEntries = remember(entries, filterKind) {
        if (filterKind == null) entries
        else entries.mapNotNull { entry ->
            val matching = entry.sections.filter { classifySection(it.category) == filterKind }
            if (matching.isEmpty()) null else entry.copy(sections = matching)
        }
    }
    val visibleOlder = remember(olderEntries, filterKind) {
        if (olderEntries == null || filterKind == null) olderEntries
        else olderEntries.mapNotNull { entry ->
            val matching = entry.sections.filter { classifySection(it.category) == filterKind }
            if (matching.isEmpty()) null else entry.copy(sections = matching)
        }
    }
    val listState = rememberLazyListState()
    val expansion = remember { ChangelogExpansion() }
    val currentLoadOlder by rememberUpdatedState(onLoadOlder)
    val currentPending by rememberUpdatedState(olderEntries == null && !olderLoading && !olderFailed)
    val normalizedInstalled = remember(installedVersion) {
        if (installedVersion.isBlank()) "" else versionComparator.normalize(installedVersion)
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow false
            currentPending && layout.totalItemsCount > 0 && last >= layout.totalItemsCount - OLDER_PREFETCH
        }.filter { it }.collect { currentLoadOlder() }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = contentPadding
    ) {
        if (header != null) {
            item("changelog_header") {
                Box(modifier = Modifier.padding(bottom = 18.dp)) { header() }
            }
        }

        releaseItems(
            entries = visibleEntries,
            keyPrefix = "changelog",
            expansion = expansion,
            normalizedInstalled = normalizedInstalled,
            comparator = versionComparator,
            startsTimeline = true,
            continuesBelow = visibleOlder?.isEmpty() != true,
            strings = strings,
            colors = colors,
            shapes = shapes
        )

        when {
            olderFailed -> item("changelog_older_failed") {
                TimelineRow(badge = null, isFirst = false, isLast = true, colors = colors) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = strings.olderFailedMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onLoadOlder)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            Text(strings.retryAction, style = MaterialTheme.typography.labelLarge, color = colors.accent)
                        }
                    }
                }
            }
            visibleOlder == null || olderLoading -> item("changelog_older_loading") {
                TimelineRow(badge = null, isFirst = false, isLast = true, colors = colors) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShimmerText(0.4f, 18.dp, colors)
                        ShimmerText(0.55f, 13.dp, colors)
                    }
                }
            }
            visibleOlder.isEmpty() -> item("changelog_older_empty") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.History, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.noOlderReleases, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            else -> {
                item("changelog_older_label") {
                    TimelineRow(badge = null, isFirst = false, isLast = false, colors = colors, hasNode = false) {
                        Text(
                            text = strings.earlierReleasesTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                releaseItems(
                    entries = visibleOlder,
                    keyPrefix = "older",
                    expansion = expansion,
                    normalizedInstalled = normalizedInstalled,
                    comparator = versionComparator,
                    startsTimeline = false,
                    continuesBelow = false,
                    strings = strings,
                    colors = colors,
                    shapes = shapes
                )
            }
        }
    }
}

private fun LazyListScope.releaseItems(
    entries: List<ChangelogEntry>,
    keyPrefix: String,
    expansion: ChangelogExpansion,
    normalizedInstalled: String,
    comparator: VersionComparator,
    startsTimeline: Boolean,
    continuesBelow: Boolean,
    strings: UpdateStrings,
    colors: UpdoraColors,
    shapes: UpdoraShapes
) {
    itemsIndexed(
        items = entries,
        key = { idx, entry -> "${keyPrefix}_${idx}_${entry.version}" }
    ) { index, entry ->
        val isNewest = startsTimeline && index == 0
        val norm = comparator.normalize(entry.version)
        val badge = when {
            normalizedInstalled.isNotBlank() && norm == normalizedInstalled -> ChangelogBadge.INSTALLED
            entry.isPrerelease -> ChangelogBadge.PRERELEASE
            isNewest -> ChangelogBadge.LATEST
            else -> null
        }
        val expanded = expansion.isExpanded(entry.version, default = isNewest)
        TimelineRow(
            badge = badge,
            isFirst = isNewest,
            isLast = index == entries.lastIndex && !continuesBelow,
            colors = colors
        ) {
            val sections = remember(entry.sections, entry.rawNotes) {
                if (entry.sections.isNotEmpty()) entry.sections
                else if (entry.rawNotes.isNotBlank()) listOf(ChangelogSection("Notes", listOf(entry.rawNotes.trim())))
                else emptyList()
            }
            val hasBody = sections.isNotEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (hasBody) Modifier.clickable { expansion.toggle(entry.version, default = isNewest) } else Modifier)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = withVersionPrefix(entry.version),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        if (badge != null) {
                            UpdoraStatusBadge(text = badge.label, colors = colors, tone = badge.tone)
                        }
                    }
                    releaseSummaryText(entry.date, sections)?.let { summary ->
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                if (hasBody) ExpandChevron(expanded = expanded, tint = colors.onSurfaceVariant)
            }

            AnimatedVisibility(
                visible = expanded && hasBody,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    sections.forEachIndexed { secIdx, section ->
                        ChangelogSectionCard(
                            section = section,
                            expanded = expansion.isSectionExpanded(entry.version, secIdx),
                            onToggle = { expansion.toggleSection(entry.version, secIdx) },
                            strings = strings,
                            colors = colors,
                            shapes = shapes
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogSectionCard(
    section: ChangelogSection,
    expanded: Boolean,
    onToggle: () -> Unit,
    strings: UpdateStrings,
    colors: UpdoraColors,
    shapes: UpdoraShapes
) {
    val kind = remember(section.category) { classifySection(section.category) }
    val style = kind.style(customTitle = section.category)
    val collapsible = section.items.size > SECTION_PREVIEW_LIMIT
    val shown = if (collapsible && !expanded) section.items.take(SECTION_PREVIEW_SIZE) else section.items

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.outline, RoundedCornerShape(shapes.sectionCorner)),
        shape = RoundedCornerShape(shapes.sectionCorner),
        color = colors.surface
    ) {
        Column(modifier = Modifier.animateContentSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(SectionIconSize)
                            .clip(RoundedCornerShape(8.dp))
                            .background(style.tone.container(colors)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = style.icon,
                            contentDescription = null,
                            tint = style.tone.content(colors),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = style.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground
                    )
                }
                UpdoraStatusBadge(text = section.items.size.toString(), colors = colors)
            }
            shown.forEach { item ->
                HorizontalDivider(color = colors.outline.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = ItemDotOffset)
                            .size(ItemDotSize)
                            .background(style.tone.dot(colors), CircleShape)
                    )
                    FormattedChangelogText(text = item, colors = colors)
                }
            }
            if (collapsible) {
                HorizontalDivider(color = colors.outline.copy(alpha = 0.7f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggle)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (expanded) strings.showLessAction else "${strings.showAllAction} (${section.items.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accent
                    )
                    ExpandChevron(expanded = expanded, tint = colors.accent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun FormattedChangelogText(text: String, colors: UpdoraColors) {
    val formatted = remember(text, colors.accent) {
        buildAnnotatedString {
            var cursor = 0
            INLINE_REGEX.findAll(text).forEach { match ->
                append(text.substring(cursor, match.range.first))
                when {
                    match.groups[1] != null -> {
                        val code = match.groupValues[1]
                        val start = length
                        append("\u202F")
                        append(code)
                        append("\u202F")
                        addStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.9.em), start, length)
                        addStringAnnotation(CODE_TAG, code, start, length)
                    }
                    match.groups[2] != null -> {
                        val bold = match.groupValues[2]
                        val start = length
                        append(bold)
                        addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
                    }
                    match.groups[3] != null -> {
                        val linkLabel = match.groupValues[3]
                        val start = length
                        append(linkLabel)
                        addStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.Medium), start, length)
                    }
                }
                cursor = match.range.last + 1
            }
            if (cursor < text.length) append(text.substring(cursor))
        }
    }
    val codeRanges = remember(formatted) { formatted.getStringAnnotations(CODE_TAG, 0, formatted.length) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = formatted,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onBackground,
        onTextLayout = { layout = it },
        modifier = Modifier.drawBehind {
            val result = layout ?: return@drawBehind
            val radius = CornerRadius(CodeChipRadius.toPx())
            val inset = CodeChipInset.toPx()
            for ((_, codeStart, codeEnd) in codeRanges) {
                val firstLine = result.getLineForOffset(codeStart)
                val lastLine = result.getLineForOffset((codeEnd - 1).coerceAtLeast(codeStart))
                for (line in firstLine..lastLine) {
                    val start = maxOf(codeStart, result.getLineStart(line))
                    val end = minOf(codeEnd, result.getLineEnd(line, visibleEnd = true))
                    if (start >= end) continue
                    val from = result.getHorizontalPosition(start, usePrimaryDirection = true)
                    val to = result.getHorizontalPosition(end, usePrimaryDirection = true)
                    drawRoundRect(
                        color = colors.surfaceElevated,
                        topLeft = Offset(minOf(from, to), result.getLineTop(line) + inset),
                        size = Size(
                            (maxOf(from, to) - minOf(from, to)).coerceAtLeast(0f),
                            result.getLineBottom(line) - result.getLineTop(line) - inset * 2f
                        ),
                        cornerRadius = radius
                    )
                }
            }
        }
    )
}

@Composable
private fun TimelineRow(
    badge: ChangelogBadge?,
    isFirst: Boolean,
    isLast: Boolean,
    colors: UpdoraColors,
    hasNode: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val tone = badge?.tone ?: UpdoraTone.Accent
    val accentDot = tone.dot(colors)
    val halo = tone.container(colors)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val centerX = RailSlotWidth.toPx() / 2f
                val centerY = NodeCenterY.toPx()
                val stroke = RailStrokeWidth.toPx()
                val topY = if (isFirst) centerY else 0f
                val bottomY = if (isLast) centerY else size.height
                if (bottomY > topY) {
                    drawLine(
                        color = colors.outline,
                        start = Offset(centerX, topY),
                        end = Offset(centerX, bottomY),
                        strokeWidth = stroke
                    )
                }
                if (hasNode) {
                    drawCircle(color = halo, radius = NodeHaloRadius.toPx(), center = Offset(centerX, centerY))
                    drawCircle(color = accentDot, radius = NodeRadius.toPx(), center = Offset(centerX, centerY))
                }
            }
    ) {
        Spacer(modifier = Modifier.width(RailSlotWidth + RailContentGap))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else ReleaseSpacing),
            content = content
        )
    }
}

@Stable
private class ChangelogExpansion {
    private val releases = mutableStateMapOf<String, Boolean>()
    private val sections = mutableStateMapOf<String, Boolean>()

    fun isExpanded(version: String, default: Boolean): Boolean = releases[version] ?: default
    fun toggle(version: String, default: Boolean) { releases[version] = !isExpanded(version, default) }
    fun isSectionExpanded(version: String, index: Int): Boolean = sections["$version#$index"] == true
    fun toggleSection(version: String, index: Int) {
        val key = "$version#$index"
        sections[key] = sections[key] != true
    }
}

internal enum class SectionKind { FEATURES, FIXES, IMPROVEMENTS, PERFORMANCE, SECURITY, BREAKING, OTHER }

private data class SectionStyle(
    val title: String,
    val icon: ImageVector,
    val tone: UpdoraTone,
    val singular: String,
    val plural: String
) {
    fun pluralLabel(count: Int): String = if (count == 1) singular else plural
}

private fun classifySection(title: String): SectionKind {
    val low = title.lowercase()
    return when {
        "break" in low || "remov" in low || "deprecat" in low -> SectionKind.BREAKING
        "secur" in low || "cve" in low || "vuln" in low || "privac" in low -> SectionKind.SECURITY
        "feat" in low || "new" in low || "added" in low -> SectionKind.FEATURES
        "fix" in low || "bug" in low -> SectionKind.FIXES
        "perf" in low || "speed" in low -> SectionKind.PERFORMANCE
        "improv" in low || "change" in low || "refactor" in low || "ui" in low -> SectionKind.IMPROVEMENTS
        else -> SectionKind.OTHER
    }
}

@Composable
private fun SectionKind.style(customTitle: String? = null): SectionStyle = when (this) {
    SectionKind.FEATURES -> SectionStyle("New", Icons.Rounded.AutoAwesome, UpdoraTone.Accent, "feature", "features")
    SectionKind.FIXES -> SectionStyle("Bug Fixes", Icons.Rounded.BugReport, UpdoraTone.Warning, "fix", "fixes")
    SectionKind.IMPROVEMENTS -> SectionStyle("Improvements", Icons.Rounded.Tune, UpdoraTone.Success, "improvement", "improvements")
    SectionKind.PERFORMANCE -> SectionStyle("Performance", Icons.Rounded.Speed, UpdoraTone.Success, "boost", "boosts")
    SectionKind.SECURITY -> SectionStyle("Security", Icons.Rounded.Shield, UpdoraTone.Accent, "patch", "patches")
    SectionKind.BREAKING -> SectionStyle("Breaking", Icons.Rounded.Warning, UpdoraTone.Error, "breaking change", "breaking changes")
    SectionKind.OTHER -> SectionStyle(customTitle ?: "Other", Icons.AutoMirrored.Rounded.Notes, UpdoraTone.Neutral, "change", "changes")
}

@Composable
private fun releaseSummaryText(date: String?, sections: List<ChangelogSection>): String? {
    val locale = LocalConfiguration.current.locales[0]
    val dateText = remember(date, locale) {
        if (date.isNullOrBlank()) null else formatReleaseDate(date, locale)
    }
    val total = sections.sumOf { it.items.size }
    val parts = buildList {
        dateText?.let(::add)
        if (total > 0) add(if (total == 1) "1 change" else "$total changes")
    }
    return parts.joinToString(" · ").ifEmpty { null }
}

internal fun formatReleaseDate(
    raw: String,
    locale: Locale,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
): String {
    val instant = runCatching { Instant.parse(raw.trim()) }.getOrNull()
    val day = instant?.atZone(zone)?.toLocalDate()
        ?: runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()
        ?: return raw

    val formattedDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(day)
    if (instant != null) {
        val elapsedMillis = nowMillis - instant.toEpochMilli()
        if (elapsedMillis in 0L until 86_400_000L) {
            val mins = elapsedMillis / 60_000L
            val hours = elapsedMillis / 3_600_000L
            val relative = when {
                mins < 1L -> "Just now"
                mins < 60L -> "${mins}m ago"
                else -> "${hours}h ago"
            }
            return "$relative · $formattedDate"
        }
    }

    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val ageDays = ChronoUnit.DAYS.between(day, today)
    val relative = when {
        ageDays == 0L -> "Today"
        ageDays == 1L -> "Yesterday"
        ageDays in 2L..6L -> "$ageDays days ago"
        ageDays in 7L..29L -> {
            val weeks = ageDays / 7L
            if (weeks == 1L) "1 week ago" else "$weeks weeks ago"
        }
        else -> null
    }
    return if (relative != null) "$relative · $formattedDate" else formattedDate
}
