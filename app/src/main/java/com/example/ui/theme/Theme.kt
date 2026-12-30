package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = SagePrimaryDark,
    onPrimary = OnSagePrimaryDark,
    primaryContainer = SageContainerDark,
    onPrimaryContainer = OnSageContainerDark,
    secondary = AmberWarningDark,
    onSecondary = OnAmberWarningDark,
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = OnAmberContainerDark,
    tertiary = LavenderAccentDark,
    onTertiary = OnLavenderAccentDark,
    error = CoralAlertDark,
    onError = OnCoralAlertDark,
    errorContainer = CoralContainerDark,
    background = ObsidianCanvas,
    onBackground = SandTextDark,
    surface = ForestSurface,
    onSurface = SandTextDark,
    surfaceVariant = PineContainer,
    onSurfaceVariant = SlateMutedDark,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ForestSurface,
    surfaceContainer = PineContainer,
    surfaceContainerHigh = PineContainerHigh,
    surfaceContainerHighest = PineContainerHigh,
    outline = MistBorderDark,
    outlineVariant = PineContainerHigh
)

private val LightColorScheme = lightColorScheme(
    primary = SagePrimaryLight,
    onPrimary = OnSagePrimaryLight,
    primaryContainer = SageContainerLight,
    onPrimaryContainer = OnSageContainerLight,
    secondary = AmberWarningLight,
    onSecondary = OnAmberWarningLight,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = OnAmberContainerLight,
    tertiary = LavenderAccentLight,
    onTertiary = OnLavenderAccentLight,
    error = CoralAlertLight,
    onError = OnCoralAlertLight,
    errorContainer = CoralContainerLight,
    background = LinenCanvas,
    onBackground = CharcoalTextLight,
    surface = PureWhiteSurface,
    onSurface = CharcoalTextLight,
    surfaceVariant = SageWashContainer,
    onSurfaceVariant = SlateMutedLight,
    surfaceContainerLowest = PureWhiteSurface,
    surfaceContainerLow = LinenCanvas,
    surfaceContainer = SageWashContainer,
    surfaceContainerHigh = SageWashHigh,
    surfaceContainerHighest = SageWashHigh,
    outline = MistBorderLight,
    outlineVariant = SageWashHigh
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun StillnessTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
