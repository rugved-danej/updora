package dev.rugved.updora.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.gson.JsonParser

/** Selectable presentation container used by [UpdateSheetDialog]. */
enum class SheetStyle(val label: String) {
    FULL_DIALOG("Full Screen"),
    BOTTOM_SHEET("Bottom Sheet")
}

/**
 * Full color tokens for every Updora surface.
 *
 * Defaults to a minimal obsidian monochrome palette:
 * deep OLED obsidian (`#080808`) with crisp pure white (`#FFFFFF`) accents.
 * Override any field to match your app's own brand.
 */
@Immutable
data class UpdoraColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val outline: Color,
    val onBackground: Color,
    val onSurfaceVariant: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val track: Color,
    val success: Color = Color(0xFF22C55E),
    val onSuccessContainer: Color = Color(0xFF4ADE80),
    val warning: Color = Color(0xFFF59E0B),
    val onWarningContainer: Color = Color(0xFFFBBF24),
    val error: Color = Color(0xFFEF4444),
    val errorContainer: Color = Color(0xFF3F1D1D),
    val onErrorContainer: Color = Color(0xFFFCA5A5)
) {
    companion object {
        /** Default dark monochrome theme (OLED obsidian + crisp white). */
        fun obsidian(accent: Color = Color(0xFFFFFFFF)): UpdoraColors {
            val isLightAccent = (accent.red * 0.299f + accent.green * 0.587f + accent.blue * 0.114f) > 0.6f
            return UpdoraColors(
                background = Color(0xFF080808),
                surface = Color(0xFF141416),
                surfaceElevated = Color(0xFF1E1E22),
                outline = Color(0xFF2C2C32),
                onBackground = Color(0xFFF5F5F7),
                onSurfaceVariant = Color(0xFFA1A1AA),
                accent = accent,
                onAccent = if (isLightAccent) Color(0xFF080808) else Color(0xFFFFFFFF),
                accentContainer = if (accent == Color(0xFFFFFFFF)) Color(0xFF1C1C20) else accent.copy(alpha = 0.16f),
                onAccentContainer = if (accent == Color(0xFFFFFFFF)) Color(0xFFFFFFFF) else accent,
                track = Color(0xFF25252A),
                success = Color(0xFF22C55E),
                onSuccessContainer = Color(0xFF4ADE80),
                warning = Color(0xFFF59E0B),
                onWarningContainer = Color(0xFFFBBF24),
                error = Color(0xFFEF4444),
                errorContainer = Color(0xFF3B1517),
                onErrorContainer = Color(0xFFFCA5A5)
            )
        }

        /** Clean light monochrome theme paired with [obsidian]. */
        fun light(accent: Color = Color(0xFF0A0A0B)): UpdoraColors {
            val isLightAccent = (accent.red * 0.299f + accent.green * 0.587f + accent.blue * 0.114f) > 0.6f
            return UpdoraColors(
                background = Color(0xFFFAFAFA),
                surface = Color(0xFFFFFFFF),
                surfaceElevated = Color(0xFFF1F1F4),
                outline = Color(0xFFE0E0E6),
                onBackground = Color(0xFF0A0A0B),
                onSurfaceVariant = Color(0xFF5A5A63),
                accent = accent,
                onAccent = if (isLightAccent) Color(0xFF0A0A0B) else Color(0xFFFFFFFF),
                accentContainer = if (accent == Color(0xFF0A0A0B)) Color(0xFFECECF0) else accent.copy(alpha = 0.12f),
                onAccentContainer = accent,
                track = Color(0xFFE4E4E8),
                success = Color(0xFF16A34A),
                onSuccessContainer = Color(0xFF15803D),
                warning = Color(0xFFD97706),
                onWarningContainer = Color(0xFFB45309),
                error = Color(0xFFDC2626),
                errorContainer = Color(0xFFFEE2E2),
                onErrorContainer = Color(0xFFB91C1C)
            )
        }

        /** Builds Updora colors straight from a host app's Material 3 [ColorScheme]. */
        fun fromMaterialScheme(scheme: ColorScheme): UpdoraColors = UpdoraColors(
            background = scheme.background,
            surface = scheme.surfaceContainerHigh,
            surfaceElevated = scheme.surfaceContainerHighest,
            outline = scheme.outlineVariant,
            onBackground = scheme.onBackground,
            onSurfaceVariant = scheme.onSurfaceVariant,
            accent = scheme.primary,
            onAccent = scheme.onPrimary,
            accentContainer = scheme.primaryContainer,
            onAccentContainer = scheme.onPrimaryContainer,
            track = scheme.surfaceContainerHighest,
            error = scheme.error,
            errorContainer = scheme.errorContainer,
            onErrorContainer = scheme.onErrorContainer
        )
    }
}

/** Shape and dimension tokens for customizing Updora's geometry. */
@Immutable
data class UpdoraShapes(
    val bannerCorner: Dp = 22.dp,
    val cardCorner: Dp = 20.dp,
    val sectionCorner: Dp = 18.dp,
    val progressRingSize: Dp = 220.dp,
    val progressStrokeWidth: Dp = 10.dp,
    val progressWavelength: Dp = 30.dp,
    val sheetStyle: SheetStyle = SheetStyle.FULL_DIALOG
)

@Immutable
data class UpdoraThemeSpec(
    val colors: UpdoraColors,
    val shapes: UpdoraShapes = UpdoraShapes()
)

/** Parses a live UI JSON spec (`{"dark":true,"accent":"#00B8B0","sheetStyle":"BOTTOM_SHEET","cardCorner":24}`) into [UpdoraThemeSpec]. */
object UpdoraUiSpec {
    fun fromJson(rawJson: String): UpdoraThemeSpec {
        val obj = JsonParser.parseString(rawJson).asJsonObject
        val isDark = obj.get("dark")?.asBoolean ?: true
        val accentHex = obj.get("accent")?.asString?.trim()
        val accentColor = accentHex?.let {
            runCatching { Color(android.graphics.Color.parseColor(if (it.startsWith("#")) it else "#$it")) }.getOrNull()
        }
        val colors = when {
            isDark && accentColor != null -> UpdoraColors.obsidian(accent = accentColor)
            isDark -> UpdoraColors.obsidian()
            accentColor != null -> UpdoraColors.light(accent = accentColor)
            else -> UpdoraColors.light()
        }
        val sStyle = obj.get("sheetStyle")?.asString?.uppercase()?.let { name ->
            SheetStyle.entries.firstOrNull { it.name == name }
        } ?: SheetStyle.FULL_DIALOG
        val shapes = UpdoraShapes(
            bannerCorner = (obj.get("bannerCorner")?.asFloat ?: 22f).dp,
            cardCorner = (obj.get("cardCorner")?.asFloat ?: 20f).dp,
            sectionCorner = (obj.get("sectionCorner")?.asFloat ?: 18f).dp,
            progressStrokeWidth = (obj.get("strokeWidth")?.asFloat ?: 10f).dp,
            progressWavelength = (obj.get("wavelength")?.asFloat ?: 30f).dp,
            sheetStyle = sStyle
        )
        return UpdoraThemeSpec(colors = colors, shapes = shapes)
    }
}

val LocalUpdoraTheme = compositionLocalOf {
    UpdoraThemeSpec(colors = UpdoraColors.obsidian())
}

/**
 * Provides an [UpdoraColors] and [UpdoraShapes] override to any Updora composable inside [content].
 * When omitted, Updora automatically uses [UpdoraColors.obsidian] in dark mode and
 * [UpdoraColors.light] in light mode.
 */
@Composable
fun UpdoraTheme(
    colors: UpdoraColors = if (isSystemInDarkTheme()) UpdoraColors.obsidian() else UpdoraColors.light(),
    shapes: UpdoraShapes = UpdoraShapes(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalUpdoraTheme provides UpdoraThemeSpec(colors = colors, shapes = shapes),
        content = content
    )
}
