package com.camelo.browser.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.camelo.browser.R

/**
 * Single Arabic-friendly typeface installed locally as a bundled TTF asset.
 * Strict 4-size type scale: Title 22sp, Body 16sp, Label 13sp, Caption 12sp.
 */
val IbmPlexSansArabicFont = FontFamily(
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Bold),
)

// Backwards-compatible aliases pointing to the single font family
val PlusJakartaSansFont = IbmPlexSansArabicFont
val InterFont = IbmPlexSansArabicFont
val JetBrainsMonoFont = IbmPlexSansArabicFont

private val TitleSize = 22.sp
private val BodySize = 16.sp
private val LabelSize = 13.sp
private val CaptionSize = 12.sp

val CameloTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.Bold,
        fontSize = TitleSize,
        lineHeight = 30.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.Bold,
        fontSize = TitleSize,
        lineHeight = 30.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = TitleSize,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.Bold,
        fontSize = TitleSize,
        lineHeight = 30.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = BodySize,
        lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = LabelSize,
        lineHeight = 19.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.Normal,
        fontSize = BodySize,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.Normal,
        fontSize = LabelSize,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.Normal,
        fontSize = CaptionSize,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = LabelSize,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.Medium,
        fontSize = CaptionSize,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = IbmPlexSansArabicFont,
        fontWeight = FontWeight.Medium,
        fontSize = CaptionSize,
        lineHeight = 16.sp,
    ),
)
