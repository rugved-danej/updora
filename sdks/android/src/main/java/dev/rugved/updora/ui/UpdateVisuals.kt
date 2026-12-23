package dev.rugved.updora.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal enum class UpdoraTone {
    Accent,
    Success,
    Warning,
    Error,
    Neutral;

    fun dot(colors: UpdoraColors): Color = when (this) {
        Accent -> colors.accent
        Success -> colors.success
        Warning -> colors.warning
        Error -> colors.error
        Neutral -> colors.onSurfaceVariant
    }

    fun container(colors: UpdoraColors): Color = when (this) {
        Accent -> colors.accentContainer
        Success -> colors.success.copy(alpha = 0.16f)
        Warning -> colors.warning.copy(alpha = 0.16f)
        Error -> colors.errorContainer
        Neutral -> colors.surfaceElevated
    }

    fun content(colors: UpdoraColors): Color = when (this) {
        Accent -> colors.onAccentContainer
        Success -> colors.onSuccessContainer
        Warning -> colors.onWarningContainer
        Error -> colors.onErrorContainer
        Neutral -> colors.onSurfaceVariant
    }
}

@Composable
internal fun PulsingLogoWithCaption(
    caption: String,
    appIcon: (@Composable (Modifier) -> Unit)?,
    colors: UpdoraColors,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    size: Dp = 124.dp
) {
    val transition = rememberInfiniteTransition(label = "logo_pulse")
    val scale by transition.animateFloat(
        initialValue = 0.84f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                },
            contentAlignment = Alignment.Center
        ) {
            if (appIcon != null) {
                appIcon(Modifier.size(size))
            } else {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = colors.accentContainer,
                    modifier = Modifier.size(size)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.SystemUpdate,
                            contentDescription = caption,
                            tint = colors.onAccentContainer,
                            modifier = Modifier.size(size * 0.48f)
                        )
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = caption,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                textAlign = TextAlign.Center
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun UpdateCompletedContent(
    version: String?,
    title: String,
    colors: UpdoraColors
) {
    val scale by rememberEntranceScale(
        from = 0.6f,
        dampingRatio = Spring.DampingRatioMediumBouncy,
        label = "successScale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = colors.success.copy(alpha = 0.16f),
            modifier = Modifier
                .size(84.dp)
                .scale(scale)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = title,
                    tint = colors.onSuccessContainer,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        if (!version.isNullOrBlank()) {
            Text(
                text = withVersionPrefix(version),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun UpdoraStatusBadge(
    text: String,
    colors: UpdoraColors,
    tone: UpdoraTone = UpdoraTone.Neutral
) {
    Surface(
        shape = CircleShape,
        color = tone.container(colors)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tone.content(colors),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun UpdoraNotice(
    icon: ImageVector,
    text: String,
    colors: UpdoraColors,
    tone: UpdoraTone,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = tone.container(colors)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tone.content(colors),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = tone.content(colors)
            )
        }
    }
}

@Composable
internal fun ExpandChevron(
    expanded: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chevronRotation"
    )
    Icon(
        imageVector = Icons.Rounded.ExpandMore,
        contentDescription = null,
        tint = tint,
        modifier = modifier.rotate(rotation)
    )
}

@Composable
internal fun ShimmerBox(
    colors: UpdoraColors,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp)
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )
    val brush = Brush.linearGradient(
        colors = listOf(
            colors.surfaceElevated.copy(alpha = 0.55f),
            colors.outline.copy(alpha = 0.85f),
            colors.surfaceElevated.copy(alpha = 0.55f)
        ),
        start = Offset(shift, 0f),
        end = Offset(shift + 300f, 100f)
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

@Composable
internal fun ShimmerText(
    widthFraction: Float,
    height: Dp,
    colors: UpdoraColors,
    modifier: Modifier = Modifier
) {
    ShimmerBox(
        colors = colors,
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(height),
        shape = RoundedCornerShape(6.dp)
    )
}

internal fun withVersionPrefix(version: String): String =
    if (version.startsWith("v", ignoreCase = true)) version else "v$version"
