package com.camelo.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Immutable
data class CameloGradients(
    val canvasBrush: Brush,
    val headerBrush: Brush,
    val heroCardBrush: Brush,
)

private val LightGradients = CameloGradients(
    canvasBrush = Brush.verticalGradient(
        colors = listOf(DayGradientTop, DayGradientMid, DayGradientBottom),
    ),
    headerBrush = Brush.horizontalGradient(
        colors = listOf(DayHeaderStart, DayHeaderEnd),
    ),
    heroCardBrush = Brush.linearGradient(
        colors = listOf(DayHeroStart, DayHeroMid, DayHeroEnd),
    ),
)

private val DarkGradients = CameloGradients(
    canvasBrush = Brush.verticalGradient(
        colors = listOf(NightGradientTop, NightGradientMid, NightGradientBottom),
    ),
    headerBrush = Brush.horizontalGradient(
        colors = listOf(NightHeaderStart, NightHeaderEnd),
    ),
    heroCardBrush = Brush.linearGradient(
        colors = listOf(NightHeroStart, NightHeroMid, NightHeroEnd),
    ),
)

val LocalCameloGradients = staticCompositionLocalOf { LightGradients }

object CameloTheme {
    val gradients: CameloGradients
        @Composable
        @ReadOnlyComposable
        get() = LocalCameloGradients.current
}

private val LightColors = lightColorScheme(
    primary = InkBlack,
    onPrimary = CanvasWhite,
    primaryContainer = PaleBlueTint,
    onPrimaryContainer = PaleBlueInk,
    secondary = HeadingInk,
    onSecondary = CanvasWhite,
    secondaryContainer = MutedSurface,
    onSecondaryContainer = HeadingInk,
    tertiary = PaleBlueInk,
    onTertiary = CanvasWhite,
    tertiaryContainer = PaleBlueTint,
    onTertiaryContainer = PaleBlueInk,
    background = Canvas,
    onBackground = HeadingInk,
    surface = CanvasWhite,
    onSurface = HeadingInk,
    surfaceVariant = RaisedSurface,
    onSurfaceVariant = BodyInk,
    surfaceContainerLowest = CanvasWhite,
    surfaceContainerLow = Canvas,
    surfaceContainer = RaisedSurface,
    surfaceContainerHigh = MutedSurface,
    surfaceContainerHighest = DeepSurface,
    outline = IconStroke,
    outlineVariant = Hairline,
    error = AlertRedLight,
    onError = CanvasWhite,
    errorContainer = AlertTint,
    onErrorContainer = AlertOnContainerLight,
)

private val DarkColors = darkColorScheme(
    primary = DarkHeadingInk,
    onPrimary = DarkCanvasBlack,
    primaryContainer = DarkPaleBlueTint,
    onPrimaryContainer = DarkPaleBlueInk,
    secondary = DarkHeadingInk,
    onSecondary = DarkCanvasBlack,
    secondaryContainer = DarkMutedSurface,
    onSecondaryContainer = DarkHeadingInk,
    tertiary = DarkPaleBlueInk,
    onTertiary = DarkPaleBlueTint,
    tertiaryContainer = DarkPaleBlueTint,
    onTertiaryContainer = DarkPaleBlueInk,
    background = DarkCanvas,
    onBackground = DarkHeadingInk,
    surface = DarkCanvasBlack,
    onSurface = DarkHeadingInk,
    surfaceVariant = DarkRaisedSurface,
    onSurfaceVariant = DarkBodyInk,
    surfaceContainerLowest = DarkCanvasBlack,
    surfaceContainerLow = DarkCanvas,
    surfaceContainer = DarkRaisedSurface,
    surfaceContainerHigh = DarkMutedSurface,
    surfaceContainerHighest = DarkDeepSurface,
    outline = DarkIconStroke,
    outlineVariant = DarkHairline,
    error = AlertRedDark,
    onError = DarkAlertTint,
    errorContainer = DarkAlertTint,
    onErrorContainer = AlertOnContainerDark,
)

private val CameloShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CameloTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    fontScaleMultiplier: Float = 1.0f,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * fontScaleMultiplier).coerceIn(0.8f, 1.5f),
    )

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalCameloGradients provides if (darkTheme) DarkGradients else LightGradients,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = CameloTypography,
            shapes = CameloShapes,
            content = content,
        )
    }
}
