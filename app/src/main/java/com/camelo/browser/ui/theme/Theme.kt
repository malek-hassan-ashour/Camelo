package com.camelo.browser.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.provider.Settings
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    val solidCardFallbackColor: Color,
    val solidDockFallbackColor: Color,
    val ambientGlowColor: Color,
    val secureColor: Color,
    val warningColor: Color,
    val warningContainerColor: Color,
    val isDark: Boolean,
)

private val LightGradients = CameloGradients(
    canvasBrush = Brush.verticalGradient(
        colors = listOf(DayGradientTop, DayGradientMid, DayGradientBottom),
    ),
    headerBrush = Brush.horizontalGradient(
        colors = listOf(DayHeaderStart.copy(alpha = 0.94f), DayHeaderEnd.copy(alpha = 0.92f)),
    ),
    heroCardBrush = Brush.linearGradient(
        colors = listOf(DayHeroStart.copy(alpha = 0.92f), DayHeroMid.copy(alpha = 0.94f), DayHeroEnd.copy(alpha = 0.96f)),
    ),
    glassDockBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xEBFFFFFF),
            Color(0xDCE6F1FF),
        ),
    ),
    glassDockBorderBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFFFFFFF),
            Color(0x661A4FD6),
        ),
    ),
    glassCardColor = Color(0xF0FFFFFF),
    solidCardFallbackColor = Color(0xFFFFFFFF),
    solidDockFallbackColor = Color(0xFFF2F7FF),
    ambientGlowColor = Color(0x441A4FD6),
    secureColor = SecureGreenLight,
    warningColor = WarningAmberLight,
    warningContainerColor = WarningContainerLight,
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
            Color(0xE81F2735),
            Color(0xDC141A24),
        ),
    ),
    glassDockBorderBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0x40FFFFFF),
            Color(0x387AB3FF),
        ),
    ),
    glassCardColor = Color(0xEE171D28),
    solidCardFallbackColor = Color(0xFF171D28),
    solidDockFallbackColor = Color(0xFF1A2230),
    ambientGlowColor = Color(0x287AB3FF),
    secureColor = SecureGreenDark,
    warningColor = WarningAmberDark,
    warningContainerColor = WarningContainerDark,
    isDark = true,
)

val LocalCameloGradients = staticCompositionLocalOf { LightGradients }
val LocalIsLowEndDevice = staticCompositionLocalOf { false }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalUseEasternArabicDigits = staticCompositionLocalOf { false }

/**
 * Converts Western digits (0-9) to Eastern Arabic-Indic digits (٠-٩) when requested,
 * or leaves them as Western digits otherwise.
 */
fun formatDigits(value: String, easternArabic: Boolean): String {
    if (!easternArabic) return value
    val sb = StringBuilder(value.length)
    for (ch in value) {
        if (ch in '0'..'9') {
            sb.append('\u0660' + (ch - '0'))
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

fun formatNumber(value: Int, easternArabic: Boolean): String =
    formatDigits(value.toString(), easternArabic)

fun detectLowEndDevice(context: Context): Boolean {
    val sdkTooOld = Build.VERSION.SDK_INT < Build.VERSION_CODES.P
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = runCatching { activityManager?.isLowRamDevice == true }.getOrDefault(false)
    return sdkTooOld || isLowRam
}

fun detectReduceMotion(context: Context): Boolean = runCatching {
    val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
    scale == 0f
}.getOrDefault(false)

object CameloShapesTokens {
    val SearchBar = RoundedCornerShape(28.dp)
    val Card = RoundedCornerShape(16.dp)
    val Chip = RoundedCornerShape(12.dp)
    val Dock = RoundedCornerShape(28.dp)
}

object CameloTheme {
    val gradients: CameloGradients
        @Composable
        @ReadOnlyComposable
        get() = LocalCameloGradients.current

    val isLowEndDevice: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalIsLowEndDevice.current

    val reduceMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReduceMotion.current

    val useEasternArabicDigits: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalUseEasternArabicDigits.current

    @Composable
    fun cardColor(): Color =
        if (isLowEndDevice) gradients.solidCardFallbackColor else gradients.glassCardColor

    @Composable
    fun switchColors(): SwitchColors = SwitchDefaults.colors(
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
        checkedTrackColor = MaterialTheme.colorScheme.primary,
        checkedBorderColor = MaterialTheme.colorScheme.primary,
        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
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
    onPrimary = Color(0xFF071A38),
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
    onError = Color(0xFF2C0B0E),
    errorContainer = DarkAlertTint,
    onErrorContainer = AlertOnContainerDark,
)

private val CameloShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),   // Chips
    medium = RoundedCornerShape(16.dp),  // Cards
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp), // Search / Omnibox
)

@Composable
fun CameloTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    fontScaleMultiplier: Float = 1.0f,
    useEasternArabicDigits: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val isLowEnd = remember(context) { detectLowEndDevice(context) }
    val reduceMotion = remember(context) { detectReduceMotion(context) }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * fontScaleMultiplier).coerceIn(0.8f, 2.0f),
    )

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalCameloGradients provides if (darkTheme) DarkGradients else LightGradients,
        LocalIsLowEndDevice provides isLowEnd,
        LocalReduceMotion provides reduceMotion,
        LocalUseEasternArabicDigits provides useEasternArabicDigits,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = CameloTypography,
            shapes = CameloShapes,
            content = content,
        )
    }
}
