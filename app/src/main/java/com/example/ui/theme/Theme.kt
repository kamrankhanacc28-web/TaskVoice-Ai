package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class TaskVoiceExtendedColors(
    val isDark: Boolean = true,
    val bgTop: Color = MidnightBgTop,
    val bgMiddle: Color = MidnightBgMiddle,
    val bgBottom: Color = MidnightBgBottom,
    val cardSurface: Color = CardSurface,
    val cardSurfaceElevated: Color = CardSurfaceElevated,
    val rowSurface: Color = CardRowSurface,
    val bottomBarSurface: Color = BottomBarSurface,
    val glassBorderLight: Color = GlassBorderLight,
    val glassBorderSubtle: Color = GlassBorderSubtle,
    val textPrimary: Color = TextPrimary,
    val textSecondary: Color = TextSecondary,
    val textMuted: Color = TextMuted,
    val electricBlue: Color = ElectricBlue,
    val electricBlueBright: Color = ElectricBlueBright,
    val cyanGlow: Color = CyanGlow,
    val cyanSoft: Color = CyanSoft,
    val violetAmbient: Color = VioletAmbient,
    val indigoAmbient: Color = IndigoAmbient,
    val emeraldAccent: Color = EmeraldAccent,
    val emeraldBadgeBg: Color = EmeraldBadgeBg,
    val purpleAccent: Color = PurpleAccent,
    val purpleBadgeBg: Color = PurpleBadgeBg,
    val amberAccent: Color = AmberAccent,
    val amberBadgeBg: Color = AmberBadgeBg,
    val roseAccent: Color = RoseAccent,
    val roseBadgeBg: Color = RoseBadgeBg,
    val pendingWarmCount: Color = PendingWarmCount,
    val progressTrack: Color = ProgressTrackDark,
    val profileCircleBg: Color = ProfileCircleBg
)

private fun lightExtendedColors(): TaskVoiceExtendedColors = TaskVoiceExtendedColors(
    isDark = false,
    bgTop = LightBgTop,
    bgMiddle = LightBgMiddle,
    bgBottom = LightBgBottom,
    cardSurface = LightCardSurface,
    cardSurfaceElevated = LightCardSurfaceElevated,
    rowSurface = LightCardRowSurface,
    bottomBarSurface = LightBottomBarSurface,
    glassBorderLight = LightGlassBorderLight,
    glassBorderSubtle = LightGlassBorderSubtle,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted,
    electricBlue = LightElectricBlue,
    electricBlueBright = LightElectricBlueBright,
    cyanGlow = LightCyanGlow,
    cyanSoft = LightCyanSoft,
    violetAmbient = LightVioletAmbient,
    indigoAmbient = LightIndigoAmbient,
    emeraldAccent = LightEmeraldAccent,
    emeraldBadgeBg = LightEmeraldBadgeBg,
    purpleAccent = LightPurpleAccent,
    purpleBadgeBg = LightPurpleBadgeBg,
    amberAccent = LightAmberAccent,
    amberBadgeBg = LightAmberBadgeBg,
    roseAccent = LightRoseAccent,
    roseBadgeBg = LightRoseBadgeBg,
    pendingWarmCount = LightPendingWarmCount,
    progressTrack = LightProgressTrack,
    profileCircleBg = LightProfileCircleBg
)

val LocalTaskVoiceColors = staticCompositionLocalOf { TaskVoiceExtendedColors() }

object TaskVoiceTheme {
    val colors: TaskVoiceExtendedColors
        @Composable get() = LocalTaskVoiceColors.current
}

private val TaskVoiceDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = TextPrimary,
    primaryContainer = CardSurfaceElevated,
    onPrimaryContainer = CyanSoft,
    secondary = CyanGlow,
    onSecondary = MidnightBgTop,
    secondaryContainer = IndigoAmbient,
    onSecondaryContainer = TextPrimary,
    tertiary = PurpleAccent,
    onTertiary = MidnightBgTop,
    background = MidnightBgTop,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorderLight,
    outlineVariant = GlassBorderSubtle,
    error = RoseAccent,
    onError = MidnightBgTop
)

private val TaskVoiceLightColorScheme = lightColorScheme(
    primary = LightElectricBlue,
    onPrimary = Color.White,
    primaryContainer = LightCardSurfaceElevated,
    onPrimaryContainer = LightCyanSoft,
    secondary = LightCyanGlow,
    onSecondary = Color.White,
    secondaryContainer = LightCardRowSurface,
    onSecondaryContainer = LightTextPrimary,
    tertiary = LightPurpleAccent,
    onTertiary = Color.White,
    background = LightBgTop,
    onBackground = LightTextPrimary,
    surface = LightCardSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightCardSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightGlassBorderLight,
    outlineVariant = LightGlassBorderSubtle,
    error = LightRoseAccent,
    onError = Color.White
)

val TaskVoiceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val extendedColors = if (darkTheme) TaskVoiceExtendedColors() else lightExtendedColors()
    val colorScheme = if (darkTheme) TaskVoiceDarkColorScheme else TaskVoiceLightColorScheme
    CompositionLocalProvider(LocalTaskVoiceColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = TaskVoiceShapes,
            content = content
        )
    }
}
