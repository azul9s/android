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
import com.example.model.DisplayTheme

@Immutable
data class TelemetrySemanticColors(
    val cool: Color,
    val warm: Color,
    val critical: Color,
    val ramAccent: Color,
    val chartGrid: Color,
    val digitPrimary: Color,
)

val LocalTelemetryColors = staticCompositionLocalOf {
    TelemetrySemanticColors(
        cool = EmeraldCool,
        warm = AmberThermal,
        critical = CrimsonHot,
        ramAccent = CyanElectric,
        chartGrid = CarbonOutline,
        digitPrimary = Color.White,
    )
}

private val NeonBlackColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = Color(0xFF041E2F),
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = AmberThermal,
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = EmeraldCool,
    onTertiary = Color(0xFF002116),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = CarbonSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CarbonSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = CarbonOutline,
    error = CrimsonHot,
    onError = Color.White,
)

private val ClassicCockpitColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = Color(0xFF041E2F),
    primaryContainer = Color(0xFF0B3B59),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = AmberThermal,
    onSecondary = Color(0xFF2B1700),
    secondaryContainer = Color(0xFF4A2B04),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = EmeraldCool,
    onTertiary = Color(0xFF002116),
    background = ClassicObsidianBg,
    onBackground = TextPrimaryClassic,
    surface = ClassicCarbonSurface,
    onSurface = TextPrimaryClassic,
    surfaceVariant = ClassicCarbonSurfaceElevated,
    onSurfaceVariant = TextSecondaryClassic,
    outline = ClassicCarbonOutline,
    error = CrimsonHot,
    onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF082F49),
    secondary = AmberDeep,
    onSecondary = Color.White,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = EmeraldDeep,
    onTertiary = Color.White,
    background = AlabasterBg,
    onBackground = TextPrimaryLight,
    surface = WhiteSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = SlateOutline,
    error = CrimsonDeep,
    onError = Color.White,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun PcMonitorTheme(
    displayTheme: DisplayTheme = DisplayTheme.NEON_WHITE,
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        !darkTheme -> LightColorScheme
        displayTheme == DisplayTheme.CLASSIC_COCKPIT -> ClassicCockpitColorScheme
        else -> NeonBlackColorScheme
    }
    val semanticColors = if (darkTheme) {
        TelemetrySemanticColors(
            cool = EmeraldCool,
            warm = AmberThermal,
            critical = CrimsonHot,
            ramAccent = CyanElectric,
            chartGrid = if (displayTheme == DisplayTheme.CLASSIC_COCKPIT) {
                ClassicCarbonOutline.copy(alpha = 0.65f)
            } else {
                CarbonOutline.copy(alpha = 0.75f)
            },
            digitPrimary = Color.White,
        )
    } else {
        TelemetrySemanticColors(
            cool = EmeraldDeep,
            warm = AmberDeep,
            critical = CrimsonDeep,
            ramAccent = CyanDeep,
            chartGrid = SlateOutline.copy(alpha = 0.7f),
            digitPrimary = TextPrimaryLight,
        )
    }

    CompositionLocalProvider(LocalTelemetryColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
