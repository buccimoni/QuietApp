package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class QuietSemanticColors(
    val monitoringActive: Color,
    val monitoringContainer: Color,
    val onMonitoringContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val subtleBorder: Color,
    val heroTintStart: Color,
    val heroTintEnd: Color
)

private val DarkSemanticColors = QuietSemanticColors(
    monitoringActive = MintActive,
    monitoringContainer = MintActiveContainer,
    onMonitoringContainer = OnMintActiveContainer,
    warning = AmberWarn,
    warningContainer = AmberWarnContainer,
    onWarningContainer = OnAmberWarnContainer,
    subtleBorder = NocturnalOutlineSubtle,
    heroTintStart = Color(0xFF1A2140),
    heroTintEnd = Color(0xFF0E1117)
)

private val LightSemanticColors = QuietSemanticColors(
    monitoringActive = MintDeep,
    monitoringContainer = MintDeepContainer,
    onMonitoringContainer = OnMintDeepContainer,
    warning = Color(0xFFB86E00),
    warningContainer = Color(0xFFFFF0D4),
    onWarningContainer = Color(0xFF472A00),
    subtleBorder = MistOutline,
    heroTintStart = Color(0xFF212A56),
    heroTintEnd = Color(0xFF13192B)
)

val LocalQuietColors = staticCompositionLocalOf { DarkSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = IndigoGlow,
    onPrimary = OnIndigoGlow,
    primaryContainer = IndigoGlowContainer,
    onPrimaryContainer = OnIndigoGlowContainer,
    secondary = VioletCalm,
    onSecondary = OnVioletCalm,
    secondaryContainer = VioletCalmContainer,
    onSecondaryContainer = OnVioletCalmContainer,
    tertiary = MintActive,
    onTertiary = OnMintActive,
    tertiaryContainer = MintActiveContainer,
    onTertiaryContainer = OnMintActiveContainer,
    background = NocturnalCanvas,
    onBackground = MoonlightText,
    surface = NocturnalSurface,
    onSurface = MoonlightText,
    surfaceVariant = NocturnalSurfaceHigh,
    onSurfaceVariant = SlateMutedText,
    surfaceContainerLowest = NocturnalCanvas,
    surfaceContainerLow = NocturnalSurface,
    surfaceContainer = NocturnalSurfaceHigh,
    surfaceContainerHigh = NocturnalSurfaceHighest,
    surfaceContainerHighest = NocturnalOutline,
    outline = Color(0xFF5D6C88),
    outlineVariant = NocturnalOutlineSubtle,
    error = RoseError,
    errorContainer = RoseErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoDeep,
    onPrimary = OnIndigoDeep,
    primaryContainer = IndigoDeepContainer,
    onPrimaryContainer = OnIndigoDeepContainer,
    secondary = VioletDeep,
    onSecondary = OnVioletDeep,
    secondaryContainer = VioletDeepContainer,
    onSecondaryContainer = OnVioletDeepContainer,
    tertiary = MintDeep,
    onTertiary = Color.White,
    tertiaryContainer = MintDeepContainer,
    onTertiaryContainer = OnMintDeepContainer,
    background = MistCanvas,
    onBackground = InkText,
    surface = MistSurface,
    onSurface = InkText,
    surfaceVariant = MistSurfaceHigh,
    onSurfaceVariant = InkMutedText,
    surfaceContainerLowest = MistSurface,
    surfaceContainerLow = MistCanvas,
    surfaceContainer = MistSurfaceHigh,
    surfaceContainerHigh = MistSurfaceHighest,
    surfaceContainerHighest = MistOutline,
    outline = MistOutline,
    outlineVariant = MistSurfaceHighest
)

private val QuietShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun QuietAppTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalQuietColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = QuietTypography,
            shapes = QuietShapes,
            content = content
        )
    }
}
