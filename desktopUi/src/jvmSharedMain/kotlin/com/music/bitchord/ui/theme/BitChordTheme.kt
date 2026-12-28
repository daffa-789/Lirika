package com.music.bitchord.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Velvet Indigo: a deep midnight-blue canvas with frosted indigo glass, electric
 * violet as the primary action colour, and cyan reserved for live playback.
 */
object BcColors {
    val Canvas = Color(0xFF0A0F1E)
    val Surface = Color(0xFF121A2E)
    val Raised = Color(0xFF1B2642)
    val Hover = Color(0xFF253457)

    val TextPrimary = Color(0xFFF2F5FF)
    val TextMuted = Color(0xFFA5B1D0)
    val TextFaint = Color(0xFF6C7A9E)

    val Hairline = Color.Transparent
    val HairlineStrong = Color(0x146E5BFF)

    val Action = Color(0xFF6E5BFF)
    val Live = Color(0xFF22D3EE)
    val Destructive = Color(0xFFFF4D6D)

    /** The player surfaces: dock, island, headers and Now Playing. */
    val Glass = Color(0xD10B1224)
    val GlassSoft = Color(0x990B1224)
    val Scrim = Color(0xCC0B1224)
}

object BcShapes {
    val chip = 10.dp
    val artwork = 16.dp
    val card = 20.dp
    val dock = 24.dp
    val capsule = 28.dp
}

object BcSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** The page edge. Wider than the phone because a desktop page has the room. */
    val pageGutter = 24.dp
}

object BcType {
    val family: FontFamily = FontFamily.SansSerif
}

object BcMotion {
    const val hoverMs = 120
    const val standardMs = 180
    const val sheetMs = 280
    const val islandDamping = 0.85f
    const val dockDamping = 0.88f

    fun <T> islandSpring() = spring<T>(
        dampingRatio = islandDamping,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> dockSpring() = spring<T>(
        dampingRatio = dockDamping,
        stiffness = Spring.StiffnessMediumLow,
    )
}

/** The artwork tint a player surface can pick up without repainting the shell. */
val LocalBcTint = staticCompositionLocalOf { Color.Transparent }

fun bcColorScheme() = darkColorScheme(
    primary = BcColors.Action,
    onPrimary = Color.White,
    primaryContainer = Color(0x336E5BFF),
    onPrimaryContainer = BcColors.TextPrimary,
    background = BcColors.Canvas,
    onBackground = BcColors.TextPrimary,
    surface = BcColors.Surface,
    onSurface = BcColors.TextPrimary,
    surfaceVariant = BcColors.Raised,
    onSurfaceVariant = BcColors.TextMuted,
    outline = BcColors.HairlineStrong,
    outlineVariant = BcColors.Hairline,
    surfaceTint = BcColors.Action,
    error = BcColors.Destructive,
)

fun bcTypography(): Typography {
    val defaults = Typography()
    val family = BcType.family
    return defaults.copy(
        displayLarge = defaults.displayLarge.copy(fontFamily = family, fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.8).sp),
        displayMedium = defaults.displayMedium.copy(fontFamily = family),
        displaySmall = defaults.displaySmall.copy(fontFamily = family),
        headlineLarge = defaults.headlineLarge.copy(fontFamily = family, fontWeight = FontWeight.W800, fontSize = 28.sp, letterSpacing = (-0.5).sp),
        headlineMedium = defaults.headlineMedium.copy(fontFamily = family, fontWeight = FontWeight.W700, fontSize = 22.sp, letterSpacing = (-0.4).sp),
        headlineSmall = defaults.headlineSmall.copy(fontFamily = family, fontWeight = FontWeight.W700, fontSize = 20.sp, letterSpacing = (-0.3).sp),
        titleLarge = defaults.titleLarge.copy(fontFamily = family, fontWeight = FontWeight.W700, fontSize = 20.sp, letterSpacing = (-0.3).sp),
        titleMedium = defaults.titleMedium.copy(fontFamily = family, fontWeight = FontWeight.W500, fontSize = 14.sp, letterSpacing = (-0.1).sp),
        titleSmall = defaults.titleSmall.copy(fontFamily = family, fontWeight = FontWeight.W500, fontSize = 13.sp),
        bodyLarge = defaults.bodyLarge.copy(fontFamily = family, fontWeight = FontWeight.W400, fontSize = 16.sp),
        bodyMedium = defaults.bodyMedium.copy(fontFamily = family, fontWeight = FontWeight.W400, fontSize = 14.sp),
        bodySmall = defaults.bodySmall.copy(fontFamily = family, fontWeight = FontWeight.W400, fontSize = 12.sp),
        labelLarge = defaults.labelLarge.copy(fontFamily = family, fontWeight = FontWeight.W500, fontSize = 14.sp),
        labelMedium = defaults.labelMedium.copy(fontFamily = family, fontWeight = FontWeight.W400, fontSize = 12.sp),
        labelSmall = defaults.labelSmall.copy(fontFamily = family, fontWeight = FontWeight.W600, fontSize = 11.sp),
    )
}
