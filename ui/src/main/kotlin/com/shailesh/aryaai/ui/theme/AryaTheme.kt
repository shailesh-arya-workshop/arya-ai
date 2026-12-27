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
    val orbCoreColor: Color,
    val orbGlowColor: Color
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

fun buildAryaStyleSpec(
    designSystem: DesignSystemStyle,
    palette: ColorPaletteTheme,
    darkMode: Boolean,
    customHex: String = "#FFD166"
): AryaStyleSpec {
    val (accent1, accent2, darkBg1, darkBg2, lightBg1, lightBg2) = when (palette) {
        ColorPaletteTheme.BLACK_AND_GOLD -> Sextuple(Color(0xFFE6B84C), Color(0xFFB38728), Color(0xFF0B0A08), Color(0xFF1A150B), Color(0xFFFBF8F0), Color(0xFFEDE4CE))
        ColorPaletteTheme.GOLDEN_AND_NEON -> Sextuple(Color(0xFFFFD166), Color(0xFF00F5D4), Color(0xFF07090F), Color(0xFF161326), Color(0xFFF5F8FF), Color(0xFFE3ECFA))
        ColorPaletteTheme.BLACK_AND_CYAN -> Sextuple(Color(0xFF00E5FF), Color(0xFF0091EA), Color(0xFF050A0E), Color(0xFF0A1F29), Color(0xFFF0FAFD), Color(0xFFD7EEF5))
        ColorPaletteTheme.PURPLE_AND_BLUE -> Sextuple(Color(0xFF9B5DE5), Color(0xFF4361EE), Color(0xFF090717), Color(0xFF1B123A), Color(0xFFF4F1FC), Color(0xFFE1DAFA))
        ColorPaletteTheme.WHITE_AND_SILVER -> Sextuple(Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF111318), Color(0xFF212630), Color(0xFFFFFFFF), Color(0xFFE9EDF2))
        ColorPaletteTheme.CUSTOM -> {
            val c = parseHexOrDefault(customHex, Color(0xFFFFD166))
            Sextuple(c, c.copy(alpha = 0.72f), Color(0xFF0B0C10), Color(0xFF161925), Color(0xFFF8F9FC), Color(0xFFE4E7F0))
        }
    }

    val useDark = if (palette == ColorPaletteTheme.WHITE_AND_SILVER) false else darkMode
    val bgTop = if (useDark) darkBg1 else lightBg1
    val bgBottom = if (useDark) darkBg2 else lightBg2
    val primaryText = if (useDark) Color(0xFFF5F7FA) else Color(0xFF111827)
    val secondaryText = if (useDark) Color(0xFFB3BCCB) else Color(0xFF4B5563)

    // Each of the 9 Design Systems defines a genuinely distinct visual system!
    val cornerRadius: Dp
    val borderWidth: Dp
    val elevation: Dp
    val surfaceAlpha: Float
    val borderAlpha: Float
    val bgBrush: Brush

    when (designSystem) {
        DesignSystemStyle.SKEUOMORPHISM -> {
            cornerRadius = 16.dp; borderWidth = 1.5.dp; elevation = 8.dp
            surfaceAlpha = 0.96f; borderAlpha = 0.45f
            bgBrush = Brush.verticalGradient(listOf(bgBottom, bgTop, bgBottom))
        }
        DesignSystemStyle.GLASSMORPHISM -> {
            cornerRadius = 24.dp; borderWidth = 1.dp; elevation = 2.dp
            surfaceAlpha = if (useDark) 0.24f else 0.62f; borderAlpha = 0.30f
            bgBrush = Brush.linearGradient(listOf(bgTop, accent1.copy(alpha = 0.14f), bgBottom))
        }
        DesignSystemStyle.CLAYMORPHISM -> {
            cornerRadius = 30.dp; borderWidth = 0.dp; elevation = 12.dp
            surfaceAlpha = if (useDark) 0.92f else 0.98f; borderAlpha = 0.0f
            bgBrush = Brush.verticalGradient(listOf(bgTop, accent2.copy(alpha = 0.10f), bgBottom))
        }
        DesignSystemStyle.BRUTALISM -> {
            cornerRadius = 0.dp; borderWidth = 3.dp; elevation = 0.dp
            surfaceAlpha = 1.0f; borderAlpha = 1.0f
            bgBrush = Brush.verticalGradient(listOf(bgTop, bgTop))
        }
        DesignSystemStyle.MINIMALISM -> {
            cornerRadius = 12.dp; borderWidth = 0.5.dp; elevation = 0.dp
            surfaceAlpha = if (useDark) 0.55f else 0.95f; borderAlpha = 0.18f
            bgBrush = Brush.verticalGradient(listOf(bgTop, bgTop))
        }
        DesignSystemStyle.MAXIMALISM -> {
            cornerRadius = 22.dp; borderWidth = 2.dp; elevation = 10.dp
            surfaceAlpha = if (useDark) 0.85f else 0.90f; borderAlpha = 0.78f
            bgBrush = Brush.sweepGradient(listOf(accent1.copy(alpha = 0.28f), bgTop, accent2.copy(alpha = 0.28f), bgBottom))
        }
        DesignSystemStyle.LIQUID_GLASS -> {
            cornerRadius = 28.dp; borderWidth = 1.2.dp; elevation = 6.dp
            surfaceAlpha = if (useDark) 0.32f else 0.58f; borderAlpha = 0.45f
            bgBrush = Brush.linearGradient(listOf(bgTop, accent2.copy(alpha = 0.22f), accent1.copy(alpha = 0.16f), bgBottom))
        }
        DesignSystemStyle.BENTO_GRID -> {
            cornerRadius = 20.dp; borderWidth = 1.dp; elevation = 2.dp
            surfaceAlpha = if (useDark) 0.88f else 0.94f; borderAlpha = 0.22f
            bgBrush = Brush.verticalGradient(listOf(bgTop, bgBottom))
        }
        DesignSystemStyle.SPATIAL_UI -> {
            cornerRadius = 32.dp; borderWidth = 1.dp; elevation = 14.dp
            surfaceAlpha = if (useDark) 0.42f else 0.72f; borderAlpha = 0.36f
            bgBrush = Brush.radialGradient(listOf(accent1.copy(alpha = 0.20f), bgTop, bgBottom))
        }
    }

    val baseSurface = if (useDark) Color(0xFF171B24) else Color(0xFFFFFFFF)
    val baseElevated = if (useDark) Color(0xFF212633) else Color(0xFFF3F4F6)
    val borderColor = if (designSystem == DesignSystemStyle.BRUTALISM) accent1 else accent1.copy(alpha = borderAlpha)

    return AryaStyleSpec(
        designSystem = designSystem,
        palette = palette,
        isDark = useDark,
        backgroundBrush = bgBrush,
        surfaceColor = baseSurface.copy(alpha = surfaceAlpha),
        surfaceElevated = baseElevated.copy(alpha = surfaceAlpha),
        primaryAccent = accent1,
        secondaryAccent = accent2,
        borderColor = borderColor,
        borderWidth = borderWidth,
        cornerRadius = cornerRadius,
        cardElevation = elevation,
        textPrimary = primaryText,
        textSecondary = secondaryText,
        dangerColor = Color(0xFFFF4D6D),
        successColor = Color(0xFF10B981),
        orbCoreColor = accent1,
        orbGlowColor = accent2
    )
}

private data class Sextuple<A, B, C, D, E, F>(val a: A, val b: B, val c: C, val d: D, val e: E, val f: F)

@Composable
fun AryaTheme(
    designSystem: DesignSystemStyle = DesignSystemStyle.GLASSMORPHISM,
    palette: ColorPaletteTheme = ColorPaletteTheme.BLACK_AND_GOLD,
    darkMode: Boolean = true,
    customAccentHex: String = "#FFD166",
    content: @Composable () -> Unit
) {
    val spec = buildAryaStyleSpec(designSystem, palette, darkMode, customAccentHex)
    val colorScheme = if (spec.isDark) {
        darkColorScheme(
            primary = spec.primaryAccent,
            secondary = spec.secondaryAccent,
            background = Color(0xFF0A0C12),
            surface = spec.surfaceColor,
            onPrimary = Color.Black,
            onBackground = spec.textPrimary,
            onSurface = spec.textPrimary,
            error = spec.dangerColor
        )
    } else {
        lightColorScheme(
            primary = spec.primaryAccent,
            secondary = spec.secondaryAccent,
            background = Color(0xFFF9FAFB),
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
            letterSpacing = if (designSystem == DesignSystemStyle.MINIMALISM) 0.5.sp else (-0.2).sp
        ),
        titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.4.sp)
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
