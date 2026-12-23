package dev.rugved.updora.ui

import android.animation.ValueAnimator
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.text.NumberFormat

/**
 * Material 3 Expressive circular wavy progress ring.
 *
 * Pass `progress = null` while the total download size is unknown to spin indeterminately.
 * Automatically flattens the wave when system animations are disabled for accessibility.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WavyProgressRing(
    progress: (() -> Float)?,
    modifier: Modifier = Modifier,
    wavelength: Dp = LocalUpdoraTheme.current.shapes.progressWavelength,
    accentColor: Color = LocalUpdoraTheme.current.colors.accent,
    trackColor: Color = LocalUpdoraTheme.current.colors.track,
    strokeWidth: Dp = LocalUpdoraTheme.current.shapes.progressStrokeWidth,
    amplitude: Float = 1f
) {
    val stroke = with(LocalDensity.current) { Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round) }
    val waveHeight = rememberWaveHeight(amplitude)
    val animatedColor by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(220),
        label = "wavyProgressColor"
    )

    if (progress != null) {
        CircularWavyProgressIndicator(
            progress = progress,
            modifier = modifier,
            color = animatedColor,
            trackColor = trackColor,
            stroke = stroke,
            trackStroke = stroke,
            amplitude = { WavyProgressIndicatorDefaults.indicatorAmplitude(it) * waveHeight },
            wavelength = wavelength
        )
    } else {
        CircularWavyProgressIndicator(
            modifier = modifier,
            color = animatedColor,
            trackColor = trackColor,
            stroke = stroke,
            trackStroke = stroke,
            amplitude = waveHeight,
            wavelength = wavelength
        )
    }
}

@Composable
internal fun DownloadProgressRingContent(
    downloadedBytes: Long,
    totalBytes: Long,
    progress: Float,
    waitingForNetwork: Boolean,
    waitingText: String,
    colors: UpdoraColors,
    shapes: UpdoraShapes
) {
    val hasKnownSize = totalBytes > 0L
    val isStreaming = !hasKnownSize && downloadedBytes > 0L
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = 0.001f
        ),
        label = "downloadProgress"
    )
    val scale by rememberEntranceScale(
        from = 0.85f,
        dampingRatio = Spring.DampingRatioLowBouncy,
        label = "downloadRingScale"
    )

    Box(
        modifier = Modifier
            .size(shapes.progressRingSize)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        WavyProgressRing(
            progress = if (isStreaming) null else ({ animatedProgress }),
            wavelength = shapes.progressWavelength,
            strokeWidth = shapes.progressStrokeWidth,
            accentColor = colors.accent,
            trackColor = colors.track,
            modifier = Modifier.fillMaxSize()
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (!isStreaming) {
                val locale = LocalConfiguration.current.locales[0]
                Text(
                    text = remember(locale) { NumberFormat.getPercentInstance(locale) }
                        .format(progress.coerceIn(0f, 1f)),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
            }
            if (waitingForNetwork || hasKnownSize || isStreaming) {
                Text(
                    text = when {
                        waitingForNetwork -> waitingText
                        hasKnownSize -> "${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)}"
                        else -> "${formatBytes(downloadedBytes)} downloaded"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun rememberEntranceScale(
    from: Float,
    dampingRatio: Float,
    label: String
): State<Float> {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    return animateFloatAsState(
        targetValue = if (appeared) 1f else from,
        animationSpec = spring(dampingRatio = dampingRatio, stiffness = Spring.StiffnessLow),
        label = label
    )
}

@Composable
private fun rememberWaveHeight(amplitude: Float): Float {
    val scale = remember {
        runCatching { ValueAnimator.getDurationScale() }.getOrDefault(1f)
    }
    return if (scale <= 0f) 0f else amplitude
}

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1_024L -> "%.0f KB".format(bytes / 1_024.0)
    else -> "$bytes B"
}
