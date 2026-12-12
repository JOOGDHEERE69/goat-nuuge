package com.xawile.goatnuuge.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xawile.goatnuuge.R

/**
 * Xawile system's look (candyland_theme.dart): green primary, slate
 * neutrals, white cards on a soft grey page, 1 px borders instead of
 * shadows, Inter throughout.
 */
object Palette {
    val lightBackground = Color(0xFFF4F6F8)
    val lightCard = Color(0xFFFFFFFF)
    val lightForeground = Color(0xFF0F172A)
    val lightMutedFg = Color(0xFF64748B)
    val lightMuted = Color(0xFFEEF1F4)
    val lightBorder = Color(0xFFE2E8F0)
    val lightPrimary = Color(0xFF15803D)
    val lightPrimaryContainer = Color(0xFFDCFCE7)
    val lightOnPrimaryContainer = Color(0xFF14532D)
    val lightDestructive = Color(0xFFDC2626)
    val lightErrorContainer = Color(0xFFFEE2E2)
    val lightOnErrorContainer = Color(0xFF7F1D1D)
    val lightPartial = Color(0xFFEA580C)
    val lightHero = Color(0xFF15803D)

    val darkBackground = Color(0xFF0B0E11)
    val darkCard = Color(0xFF151A1E)
    val darkForeground = Color(0xFFF1F5F9)
    val darkMutedFg = Color(0xFF94A3B8)
    val darkMuted = Color(0xFF1F262B)
    val darkBorder = Color(0xFF273036)
    val darkPrimary = Color(0xFF22C55E)
    val darkPrimaryFg = Color(0xFF052E16)
    val darkPrimaryContainer = Color(0xFF14532D)
    val darkOnPrimaryContainer = Color(0xFFDCFCE7)
    val darkDestructive = Color(0xFFF87171)
    val darkDestructiveFg = Color(0xFF450A0A)
    val darkErrorContainer = Color(0xFF7F1D1D)
    val darkOnErrorContainer = Color(0xFFFEE2E2)
    val darkPartial = Color(0xFFFB923C)
    val darkHero = Color(0xFF166534)
}

object Radius {
    val sm = 8.dp
    val md = 12.dp
    val base = 14.dp
    val xl = 16.dp
    val xxl = 20.dp
}

/** One strong ease-out for everything that enters or changes. */
val EaseOutStrong = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

@Immutable
data class ExtraColors(val border: Color, val muted: Color, val mutedFg: Color, val hero: Color, val partial: Color)

val LocalExtraColors = staticCompositionLocalOf {
    ExtraColors(Palette.lightBorder, Palette.lightMuted, Palette.lightMutedFg, Palette.lightHero, Palette.lightPartial)
}

private val lightScheme: ColorScheme = lightColorScheme(
    primary = Palette.lightPrimary,
    onPrimary = Color.White,
    primaryContainer = Palette.lightPrimaryContainer,
    onPrimaryContainer = Palette.lightOnPrimaryContainer,
    secondary = Palette.lightPrimary,
    onSecondary = Color.White,
    background = Palette.lightBackground,
    onBackground = Palette.lightForeground,
    surface = Palette.lightCard,
    onSurface = Palette.lightForeground,
    surfaceVariant = Palette.lightMuted,
    onSurfaceVariant = Palette.lightMutedFg,
    surfaceContainerHigh = Palette.lightCard,
    surfaceContainerHighest = Palette.lightMuted,
    outline = Palette.lightBorder,
    outlineVariant = Palette.lightBorder,
    error = Palette.lightDestructive,
    onError = Color.White,
    errorContainer = Palette.lightErrorContainer,
    onErrorContainer = Palette.lightOnErrorContainer,
)

private val darkScheme: ColorScheme = darkColorScheme(
    primary = Palette.darkPrimary,
    onPrimary = Palette.darkPrimaryFg,
    primaryContainer = Palette.darkPrimaryContainer,
    onPrimaryContainer = Palette.darkOnPrimaryContainer,
    secondary = Palette.darkPrimary,
    onSecondary = Palette.darkPrimaryFg,
    background = Palette.darkBackground,
    onBackground = Palette.darkForeground,
    surface = Palette.darkCard,
    onSurface = Palette.darkForeground,
    surfaceVariant = Palette.darkMuted,
    onSurfaceVariant = Palette.darkMutedFg,
    surfaceContainerHigh = Palette.darkCard,
    surfaceContainerHighest = Palette.darkMuted,
    outline = Palette.darkBorder,
    outlineVariant = Palette.darkBorder,
    error = Palette.darkDestructive,
    onError = Palette.darkDestructiveFg,
    errorContainer = Palette.darkErrorContainer,
    onErrorContainer = Palette.darkOnErrorContainer,
)

@OptIn(ExperimentalTextApi::class)
private fun inter(weight: Int) = Font(
    R.font.inter,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700), inter(800))

private fun style(size: Int, weight: Int, height: Float? = null, spacing: Float = 0f) = TextStyle(
    fontFamily = Inter,
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    letterSpacing = spacing.sp,
    lineHeight = height?.let { (size * it).sp } ?: TextStyle.Default.lineHeight,
)

private val typography = Typography(
    displayLarge = style(57, 700, 1.12f, -1.2f),
    displayMedium = style(45, 700, 1.16f, -1.0f),
    displaySmall = style(36, 700, 1.22f, -0.8f),
    headlineLarge = style(32, 700, 1.25f, -0.6f),
    headlineMedium = style(28, 700, 1.29f, -0.5f),
    headlineSmall = style(24, 700, 1.33f, -0.4f),
    titleLarge = style(20, 700, 1.3f, -0.2f),
    titleMedium = style(16, 600, 1.4f),
    titleSmall = style(14, 600, 1.4f),
    bodyLarge = style(16, 400, 1.5f),
    bodyMedium = style(14, 400, 1.45f),
    bodySmall = style(12, 400, 1.4f),
    labelLarge = style(15, 600, 1.3f),
    labelMedium = style(12, 600, 1.3f, 0.2f),
    labelSmall = style(11, 600, 1.3f, 0.3f),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.sm),
    small = RoundedCornerShape(Radius.md),
    medium = RoundedCornerShape(Radius.base),
    large = RoundedCornerShape(Radius.xl),
    extraLarge = RoundedCornerShape(Radius.xxl),
)

@Composable
fun GoatTheme(darkOverride: Boolean? = null, content: @Composable () -> Unit) {
    val dark = darkOverride ?: isSystemInDarkTheme()
    val extra = if (dark) {
        ExtraColors(Palette.darkBorder, Palette.darkMuted, Palette.darkMutedFg, Palette.darkHero, Palette.darkPartial)
    } else {
        ExtraColors(Palette.lightBorder, Palette.lightMuted, Palette.lightMutedFg, Palette.lightHero, Palette.lightPartial)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalExtraColors provides extra) {
        MaterialTheme(
            colorScheme = if (dark) darkScheme else lightScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
