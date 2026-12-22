package com.aextube.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import com.aextube.tv.R

/**
 * Shared AEX ecosystem dark-slate palette (aligned with AEXDeck).
 */
object AexColors {
    val SlateBg = Color(0xFF0D1017)
    val SlateSurface = Color(0xFF151A24)
    val SlateSurfaceHigh = Color(0xFF1D2433)
    val SlateBorder = Color(0xFF283142)
    val SlateBorderSubtle = Color(0xFF202838)
    val AccentBlue = Color(0xFF4F8CFF)
    val AccentSky = Color(0xFF82B6FF)
    val AccentCyan = Color(0xFF38BDF8)
    val PrimaryContainer = Color(0xFF172742)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val RoseError = Color(0xFFEF4444)
    val ErrorContainer = Color(0xFF3B1519)
    val OnErrorContainer = Color(0xFFFCA5A5)
    val TextPrimary = Color(0xFFF3F5F9)
    val TextSecondary = Color(0xFF9AA5B8)
    val TextMuted = Color(0xFF6B768A)
}

val UbuntuFontFamily = FontFamily(
    Font(R.font.ubuntu_regular, FontWeight.Normal),
    Font(R.font.ubuntu_medium, FontWeight.Medium),
    Font(R.font.ubuntu_medium, FontWeight.SemiBold),
    Font(R.font.ubuntu_bold, FontWeight.Bold),
)

val UbuntuMonoFontFamily = FontFamily(
    Font(R.font.ubuntu_mono_regular, FontWeight.Normal),
    Font(R.font.ubuntu_mono_regular, FontWeight.Medium),
    Font(R.font.ubuntu_mono_regular, FontWeight.SemiBold),
    Font(R.font.ubuntu_mono_regular, FontWeight.Bold),
)

@OptIn(ExperimentalTvMaterial3Api::class)
private val AexDarkColors = darkColorScheme(
    primary = AexColors.AccentBlue,
    onPrimary = Color.White,
    primaryContainer = AexColors.PrimaryContainer,
    onPrimaryContainer = AexColors.AccentSky,
    secondary = AexColors.AccentSky,
    onSecondary = Color(0xFF09162B),
    secondaryContainer = AexColors.SlateSurfaceHigh,
    onSecondaryContainer = AexColors.TextPrimary,
    tertiary = AexColors.Emerald,
    onTertiary = Color(0xFF04261B),
    background = AexColors.SlateBg,
    onBackground = AexColors.TextPrimary,
    surface = AexColors.SlateSurface,
    onSurface = AexColors.TextPrimary,
    surfaceVariant = AexColors.SlateSurfaceHigh,
    onSurfaceVariant = AexColors.TextSecondary,
    border = AexColors.SlateBorder,
    borderVariant = AexColors.SlateBorderSubtle,
    error = AexColors.RoseError,
    onError = Color.White,
    errorContainer = AexColors.ErrorContainer,
    onErrorContainer = AexColors.OnErrorContainer,
)

@OptIn(ExperimentalTvMaterial3Api::class)
private val AexTubeTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 42.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.4).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.3).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = UbuntuFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AexTubeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AexDarkColors,
        typography = AexTubeTypography,
        content = content,
    )
}
