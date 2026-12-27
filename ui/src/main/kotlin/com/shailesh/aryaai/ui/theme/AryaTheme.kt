package com.shailesh.aryaai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.settings.ColorPaletteTheme
import com.shailesh.aryaai.settings.DesignSystemStyle

@Immutable
data class AryaStyleSpec(
    val designSystem: DesignSystemStyle,
    val palette: ColorPaletteTheme,
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val backgroundBrush: Brush,
    val surfaceColor: Color,
    val surfaceElevated: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val borderColor: Color,
    val borderWidth: Dp,
    val cornerRadius: Dp,
    val cardElevation: Dp,
    val textPrimary: Color,
    val textSecondary: Color,
    val dangerColor: Color,
    val successColor: Color,
    val warningColor: Color,
    val orbCoreColor: Color,
    val orbGlowColor: Color,
    val showHudGrid: Boolean,
    val showCornerBrackets: Boolean
)

val LocalAryaStyle = staticCompositionLocalOf<AryaStyleSpec> {
    error("LocalAryaStyle not provided")
}

private fun parseHexOrDefault(hex: String, fallback: Color): Color = runCatching {
    val clean = hex.trim().removePrefix("#")
    val value = clean.toLong(16)
    when (clean.length) {
        6 -> Color((0xFF000000L or value).toInt())
        8 -> Color(value.toInt())
        else -> fallback
    }
}.getOrDefault(fallback)

private data class PaletteTokens(
    val accent1: Color,
    val accent2: Color,
    val darkTop: Color,
    val darkBot: Color,
    val lightTop: Color,
    val lightBot: Color
)

fun buildAryaStyleSpec(
    designSystem: DesignSystemStyle,
    palette: ColorPaletteTheme,
    darkMode: Boolean,
    customHex: String = "#00F0FF"
): AryaStyleSpec {
    val p = when (palette) {
        ColorPaletteTheme.BLACK_AND_CYAN -> PaletteTokens(Color(0xFF00F0FF), Color(0xFF0077FF), Color(0xFF02060D), Color(0xFF071628), Color(0xFFECF9FD), Color(0xFFD0EDF7))
        ColorPaletteTheme.BLACK_AND_GOLD -> PaletteTokens(Color(0xFFFFC145), Color(0xFFFF7A00), Color(0xFF070604), Color(0xFF1A1205), Color(0xFFFDF8EC), Color(0xFFEDE0C0))
        ColorPaletteTheme.GOLDEN_AND_NEON -> PaletteTokens(Color(0xFF00FFA3), Color(0xFFFFD166), Color(0xFF04070D), Color(0xFF111026), Color(0xFFF1FFF9), Color(0xFFE0ECFF))
        ColorPaletteTheme.PURPLE_AND_BLUE -> PaletteTokens(Color(0xFF8B5CF6), Color(0xFF38BDF8), Color(0xFF060414), Color(0xFF160E35), Color(0xFFF3EFFE), Color(0xFFDDD5FA))
        ColorPaletteTheme.WHITE_AND_SILVER -> PaletteTokens(Color(0xFF0F172A), Color(0xFF475569), Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFFF8FAFC), Color(0xFFE2E8F0))
        ColorPaletteTheme.CUSTOM -> {
            val c = parseHexOrDefault(customHex, Color(0xFF00F0FF))
            PaletteTokens(c, c.copy(alpha = 0.72f), Color(0xFF03060E), Color(0xFF0E1626), Color(0xFFF5F8FD), Color(0xFFDFE7F3))
        }
    }

    val useDark = if (palette == ColorPaletteTheme.WHITE_AND_SILVER) false else darkMode
    val bgTop = if (useDark) p.darkTop else p.lightTop
    val bgBottom = if (useDark) p.darkBot else p.lightBot
    val primaryText = if (useDark) Color(0xFFF0F6FC) else Color(0xFF0B1220)
    val secondaryText = if (useDark) Color(0xFF8BA3C0) else Color(0xFF475569)

    val cornerRadius: Dp
    val borderWidth: Dp
    val elevation: Dp
    val surfaceAlpha: Float
    val borderAlpha: Float
    val showGrid: Boolean
    val showBrackets: Boolean
    val bgBrush: Brush

    when (designSystem) {
        DesignSystemStyle.SPATIAL_UI -> {
            cornerRadius = 22.dp; borderWidth = 1.dp; elevation = 0.dp
            surfaceAlpha = if (useDark) 0.56f else 0.78f; borderAlpha = 0.42f
            showGrid = useDark; showBrackets = true
            bgBrush = Brush.radialGradient(listOf(p.accent1.copy(alpha = if (useDark) 0.16f else 0.10f), bgTop, bgBottom))
        }
        DesignSystemStyle.LIQUID_GLASS -> {
            cornerRadius = 28.dp; borderWidth = 1.2.dp; elevation = 4.dp
            surfaceAlpha = if (useDark) 0.34f else 0.62f; borderAlpha = 0.48f
            showGrid = false; showBrackets = false
            bgBrush = Brush.linearGradient(listOf(bgTop, p.accent2.copy(alpha = 0.25f), p.accent1.copy(alpha = 0.16f), bgBottom))
        }
        DesignSystemStyle.GLASSMORPHISM -> {
            cornerRadius = 24.dp; borderWidth = 1.dp; elevation = 2.dp
            surfaceAlpha = if (useDark) 0.28f else 0.66f; borderAlpha = 0.32f
            showGrid = false; showBrackets = false
            bgBrush = Brush.linearGradient(listOf(bgTop, p.accent1.copy(alpha = 0.14f), bgBottom))
        }
        DesignSystemStyle.SKEUOMORPHISM -> {
            cornerRadius = 16.dp; borderWidth = 1.5.dp; elevation = 8.dp
            surfaceAlpha = 0.96f; borderAlpha = 0.45f
            showGrid = false; showBrackets = false
            bgBrush = Brush.verticalGradient(listOf(bgBottom, bgTop, bgBottom))
        }
        DesignSystemStyle.CLAYMORPHISM -> {
            cornerRadius = 32.dp; borderWidth = 0.dp; elevation = 12.dp
            surfaceAlpha = if (useDark) 0.92f else 0.98f; borderAlpha = 0.0f
            showGrid = false; showBrackets = false
            bgBrush = Brush.verticalGradient(listOf(bgTop, p.accent2.copy(alpha = 0.10f), bgBottom))
        }
        DesignSystemStyle.BRUTALISM -> {
            cornerRadius = 0.dp; borderWidth = 2.5.dp; elevation = 0.dp
            surfaceAlpha = 1.0f; borderAlpha = 1.0f
            showGrid = true; showBrackets = false
            bgBrush = Brush.verticalGradient(listOf(bgTop, bgTop))
        }
        DesignSystemStyle.MINIMALISM -> {
            cornerRadius = 14.dp; borderWidth = 0.5.dp; elevation = 0.dp
            surfaceAlpha = if (useDark) 0.50f else 0.96f; borderAlpha = 0.16f
            showGrid = false; showBrackets = false
            bgBrush = Brush.verticalGradient(listOf(bgTop, bgTop))
        }
        DesignSystemStyle.MAXIMALISM -> {
            cornerRadius = 22.dp; borderWidth = 2.dp; elevation = 10.dp
            surfaceAlpha = if (useDark) 0.85f else 0.90f; borderAlpha = 0.80f
            showGrid = true; showBrackets = true
            bgBrush = Brush.sweepGradient(listOf(p.accent1.copy(alpha = 0.25f), bgTop, p.accent2.copy(alpha = 0.25f), bgBottom))
        }
        DesignSystemStyle.BENTO_GRID -> {
            cornerRadius = 20.dp; borderWidth = 1.dp; elevation = 2.dp
            surfaceAlpha = if (useDark) 0.84f else 0.94f; borderAlpha = 0.24f
            showGrid = false; showBrackets = false
            bgBrush = Brush.verticalGradient(listOf(bgTop, bgBottom))
        }
    }

    val baseSurface = if (useDark) Color(0xFF0A1424) else Color(0xFFFFFFFF)
    val baseElevated = if (useDark) Color(0xFF102038) else Color(0xFFF1F5F9)
    val borderColor = if (designSystem == DesignSystemStyle.BRUTALISM) p.accent1 else p.accent1.copy(alpha = borderAlpha)

    return AryaStyleSpec(
        designSystem = designSystem,
        palette = palette,
        isDark = useDark,
        bgTop = bgTop,
        bgBottom = bgBottom,
        backgroundBrush = bgBrush,
        surfaceColor = baseSurface.copy(alpha = surfaceAlpha),
        surfaceElevated = baseElevated.copy(alpha = surfaceAlpha),
        primaryAccent = p.accent1,
        secondaryAccent = p.accent2,
        borderColor = borderColor,
        borderWidth = borderWidth,
        cornerRadius = cornerRadius,
        cardElevation = elevation,
        textPrimary = primaryText,
        textSecondary = secondaryText,
        dangerColor = Color(0xFFFF4060),
        successColor = Color(0xFF00E699),
        warningColor = Color(0xFFFFB703),
        orbCoreColor = p.accent1,
        orbGlowColor = p.accent2,
        showHudGrid = showGrid,
        showCornerBrackets = showBrackets
    )
}

@Composable
fun AryaTheme(
    designSystem: DesignSystemStyle = DesignSystemStyle.SPATIAL_UI,
    palette: ColorPaletteTheme = ColorPaletteTheme.BLACK_AND_CYAN,
    darkMode: Boolean = true,
    customAccentHex: String = "#00F0FF",
    content: @Composable () -> Unit
) {
    val spec = buildAryaStyleSpec(designSystem, palette, darkMode, customAccentHex)
    val colorScheme = if (spec.isDark) {
        darkColorScheme(
            primary = spec.primaryAccent,
            secondary = spec.secondaryAccent,
            background = spec.bgTop,
            surface = spec.surfaceColor,
            onPrimary = Color(0xFF02060D),
            onBackground = spec.textPrimary,
            onSurface = spec.textPrimary,
            error = spec.dangerColor
        )
    } else {
        lightColorScheme(
            primary = spec.primaryAccent,
            secondary = spec.secondaryAccent,
            background = spec.bgTop,
            surface = spec.surfaceColor,
            onPrimary = Color.White,
            onBackground = spec.textPrimary,
            onSurface = spec.textPrimary,
            error = spec.dangerColor
        )
    }

    val typography = Typography(
        headlineMedium = TextStyle(
            fontFamily = if (designSystem == DesignSystemStyle.BRUTALISM) FontFamily.Monospace else FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            letterSpacing = 0.6.sp
        ),
        titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 1.sp)
    )

    CompositionLocalProvider(LocalAryaStyle provides spec) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = MaterialTheme.shapes.copy(
                small = RoundedCornerShape((spec.cornerRadius * 0.6f).coerceAtLeast(0.dp)),
                medium = RoundedCornerShape(spec.cornerRadius),
                large = RoundedCornerShape((spec.cornerRadius * 1.2f).coerceAtLeast(0.dp))
            ),
            content = content
        )
    }
}
