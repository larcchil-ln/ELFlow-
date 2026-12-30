package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ELFlowColorScheme = darkColorScheme(
    primary = BloodRed,
    onPrimary = WarmWhite,
    primaryContainer = NightIndigo,
    onPrimaryContainer = ChromeLight,
    secondary = Tosca,
    onSecondary = DeepAbyss,
    secondaryContainer = ToscaDeep,
    onSecondaryContainer = ToscaLight,
    tertiary = LampYellow,
    onTertiary = DeepAbyss,
    tertiaryContainer = LampShadowBrown,
    onTertiaryContainer = LampYellowLight,
    background = InkNight,
    onBackground = WarmWhite,
    surface = SurfacePoster,
    onSurface = WarmWhite,
    surfaceVariant = ElevatedNavy,
    onSurfaceVariant = SoftBlueGrey,
    outline = PanelOutline,
    outlineVariant = ChromeDark,
)

private val ELFlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun ELFlowTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ELFlowColorScheme,
        typography = AppTypography,
        shapes = ELFlowShapes,
        content = content,
    )
}
