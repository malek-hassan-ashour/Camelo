package com.camelo.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val glassDockBrush: Brush,
    val glassDockBorderBrush: Brush,
    val glassCardColor: Color,
    val ambientGlowColor: Color,
    val isDark: Boolean,
)

private val LightGradients = CameloGradients(
    canvasBrush = Brush.verticalGradient(
        colors = listOf(DayGradientTop, DayGradientMid, DayGradientBottom),
    ),
    headerBrush = Brush.horizontalGradient(
        colors = listOf(DayHeaderStart.copy(alpha = 0.90f), DayHeaderEnd.copy(alpha = 0.86f)),
    ),
    heroCardBrush = Brush.linearGradient(
        colors = listOf(DayHeroStart.copy(alpha = 0.90f), DayHeroMid.copy(alpha = 0.92f), DayHeroEnd.copy(alpha = 0.94f)),
    ),
    glassDockBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xDCFFFFFF),
            Color(0xBCE3F0FF),
        ),
    ),
    glassDockBorderBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xF5FFFFFF),
            Color(0x661A6AF0),
        ),
    ),
    glassCardColor = Color(0xEBFFFFFF),
    ambientGlowColor = Color(0x55428BFF),
    isDark = false,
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
    glassDockBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xDE1F2838),
            Color(0xC9121722),
        ),
    ),
    glassDockBorderBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0x3DFFFFFF),
            Color(0x384B8DF8),
        ),
    ),
    glassCardColor = Color(0xE8181C24),
    ambientGlowColor = Color(0x284B8DF8),
    isDark = true,
)

val LocalCameloGradients = staticCompositionLocalOf { LightGradients }

object CameloTheme {
    val gradients: CameloGradients
        @Composable
        @ReadOnlyComposable
        get() = LocalCameloGradients.current

    @Composable
    fun switchColors(): SwitchColors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = MaterialTheme.colorScheme.primary,
        checkedBorderColor = MaterialTheme.colorScheme.primary,
        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    )
}

private val LightColors = lightColorScheme(
    primary = RefinedBlueLight,
    onPrimary = CanvasWhite,
    primaryContainer = RefinedBlueLightContainer,
    onPrimaryContainer = RefinedBlueLightInk,
    secondary = HeadingInk,
    onSecondary = CanvasWhite,
    secondaryContainer = MutedSurface,
    onSecondaryContainer = HeadingInk,
    tertiary = RefinedBlueLightInk,
    onTertiary = CanvasWhite,
    tertiaryContainer = RefinedBlueLightContainer,
    onTertiaryContainer = RefinedBlueLightInk,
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
    primary = RefinedBlueDark,
    onPrimary = Color(0xFF06152D),
    primaryContainer = RefinedBlueDarkContainer,
    onPrimaryContainer = RefinedBlueDarkInk,
    secondary = DarkHeadingInk,
    onSecondary = DarkCanvas,
    secondaryContainer = DarkMutedSurface,
    onSecondaryContainer = DarkHeadingInk,
    tertiary = RefinedBlueDarkInk,
    onTertiary = RefinedBlueDarkContainer,
    tertiaryContainer = RefinedBlueDarkContainer,
    onTertiaryContainer = RefinedBlueDarkInk,
    background = DarkCanvas,
    onBackground = DarkHeadingInk,
    surface = DarkCanvasBlack,
    onSurface = DarkHeadingInk,
    surfaceVariant = DarkRaisedSurface,
    onSurfaceVariant = DarkBodyInk,
    surfaceContainerLowest = Color(0xFF0A0C10),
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
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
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
