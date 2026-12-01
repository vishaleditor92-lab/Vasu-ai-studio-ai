package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorOutlineSubtle = androidx.compose.ui.graphics.Color(0xFF1F1F33)

private val NeonDarkColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = InkPrimary,
    primaryContainer = NeonPurpleContainer,
    onPrimaryContainer = NeonPurpleBright,
    secondary = ElectricBlue,
    onSecondary = InkPrimary,
    secondaryContainer = ElectricBlueContainer,
    onSecondaryContainer = ElectricBlueBright,
    tertiary = SubtleCyan,
    onTertiary = ObsidianBlack,
    tertiaryContainer = CyanContainer,
    onTertiaryContainer = SubtleCyan,
    background = ObsidianBlack,
    onBackground = InkPrimary,
    surface = CharcoalSurface,
    onSurface = InkPrimary,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalElevated,
    surfaceContainerHigh = CharcoalHigh,
    surfaceContainerHighest = CharcoalBorder,
    outline = CharcoalBorder,
    outlineVariant = ColorOutlineSubtle,
    error = AccentError,
    onError = InkPrimary,
    errorContainer = ErrorContainerDark,
    onErrorContainer = InkPrimary
)

private val AmoledDarkColorScheme = NeonDarkColorScheme.copy(
    background = AmoledBlack,
    surface = AmoledSurface,
    surfaceVariant = AmoledElevated,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = AmoledSurface,
    surfaceContainer = AmoledElevated
)

private val MidnightDarkColorScheme = NeonDarkColorScheme.copy(
    background = DeepStudioBlue,
    surface = MidnightSurface,
    surfaceVariant = MidnightElevated,
    surfaceContainerLowest = DeepStudioBlue,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightElevated
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AiShortsMakerTheme(
    themeMode: String = "dark",
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        "amoled" -> AmoledDarkColorScheme
        "system" -> MidnightDarkColorScheme
        else -> NeonDarkColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}
