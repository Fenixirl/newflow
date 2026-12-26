package com.aiworkflowstudio.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = TextPrimaryDark,
    onPrimary = GraphiteDeepDark,
    secondary = TealAccentDark,
    onSecondary = Color(0xFF042F2E),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = GraphiteDeepDark,
    surfaceContainerLow = ObsidianBg,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateSurfaceVariant,
    surfaceContainerHighest = Color(0xFF2B2B2F),
    outline = SlateOutline,
    outlineVariant = HairlineDark,
    error = NegativeDark,
    onError = GraphiteDeepDark,
)

private val LightColorScheme = lightColorScheme(
    primary = TextPrimaryLight,
    onPrimary = Color.White,
    secondary = TealAccentLight,
    onSecondary = Color.White,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBg,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFEBEBEE),
    outline = LightOutline,
    outlineVariant = HairlineLight,
    error = NegativeLight,
    onError = Color.White,
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun AIWorkflowStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content,
    )
}
