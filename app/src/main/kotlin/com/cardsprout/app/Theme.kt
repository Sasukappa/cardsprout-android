package com.cardsprout.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class AnswerColors(val container: Color, val border: Color, val content: Color)

data class AppColors(val right: AnswerColors, val almost: AnswerColors, val wrong: AnswerColors)

private val lightAppColors = AppColors(
    right = AnswerColors(
        container = Color(0xFFD3F0DD),
        border = Color(0xFF26915A),
        content = Color(0xFF0C4426)
    ),
    almost = AnswerColors(
        container = Color(0xFFFFEBC8),
        border = Color(0xFFB8740A),
        content = Color(0xFF5C3B00)
    ),
    wrong = AnswerColors(
        container = Color(0xFFFBDDD7),
        border = Color(0xFFCC4A38),
        content = Color(0xFF64170D)
    )
)

private val darkAppColors = AppColors(
    right = AnswerColors(
        container = Color(0xFF1D4A32),
        border = Color(0xFF5CC08B),
        content = Color(0xFFCDF2DC)
    ),
    almost = AnswerColors(
        container = Color(0xFF4A3613),
        border = Color(0xFFDDA545),
        content = Color(0xFFFBE5BF)
    ),
    wrong = AnswerColors(
        container = Color(0xFF53241D),
        border = Color(0xFFE07F6E),
        content = Color(0xFFFBDBD5)
    )
)

private val lightColors = lightColorScheme(
    primary = Color(0xFF1F7A4D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F0E0),
    onPrimaryContainer = Color(0xFF0C3B23),
    secondary = Color(0xFF2F6B9E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEAF6),
    onSecondaryContainer = Color(0xFF12344F),
    tertiary = Color(0xFFCF6A12),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE9D6),
    onTertiaryContainer = Color(0xFF6B3200),
    background = Color(0xFFF4F6F3),
    onBackground = Color(0xFF1B221D),
    surface = Color.White,
    onSurface = Color(0xFF1B221D),
    onSurfaceVariant = Color(0xFF566159),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEAEFEA),
    outline = Color(0xFF7F8C83),
    outlineVariant = Color(0xFFDCE3DD),
    error = Color(0xFFB3372B)
)

private val darkColors = darkColorScheme(
    primary = Color(0xFF5DB98A),
    onPrimary = Color(0xFF06230F),
    primaryContainer = Color(0xFF1F4A33),
    onPrimaryContainer = Color(0xFFCBF0DB),
    secondary = Color(0xFF93BFE8),
    onSecondary = Color(0xFF0B2236),
    secondaryContainer = Color(0xFF223A50),
    onSecondaryContainer = Color(0xFFD5E7F8),
    tertiary = Color(0xFFE9A45C),
    onTertiary = Color(0xFF331A00),
    tertiaryContainer = Color(0xFF4A2F14),
    onTertiaryContainer = Color(0xFFFCE0C4),
    background = Color(0xFF101412),
    onBackground = Color(0xFFE4EAE5),
    surface = Color(0xFF1A1F1C),
    onSurface = Color(0xFFE4EAE5),
    onSurfaceVariant = Color(0xFFA7B3AA),
    surfaceContainer = Color(0xFF232A26),
    surfaceContainerHigh = Color(0xFF232A26),
    surfaceContainerHighest = Color(0xFF323B35),
    outline = Color(0xFF76847B),
    outlineVariant = Color(0xFF2C342F),
    error = Color(0xFFF0A396)
)

val LocalAppColors = staticCompositionLocalOf { lightAppColors }

val ControlShape = RoundedCornerShape(14.dp)

private val appShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp)
)

private val notoSans = FontFamily(Font(R.font.noto_sans_bold, FontWeight.Bold))

private val headingStyle = TextStyle(fontFamily = notoSans, fontWeight = FontWeight.Bold)

private val appTypography = Typography(
    displaySmall = headingStyle.copy(fontSize = 36.sp, lineHeight = 48.sp),
    headlineMedium = headingStyle.copy(fontSize = 28.sp, lineHeight = 38.sp),
    headlineSmall = headingStyle.copy(fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge = headingStyle.copy(fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp)
)

@Composable
fun CardSproutTheme(isDark: Boolean, content: @Composable () -> Unit) {
    var colors = lightColors
    var appColors = lightAppColors
    if (isDark) {
        colors = darkColors
        appColors = darkAppColors
    }
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colors,
            shapes = appShapes,
            typography = appTypography,
            content = content
        )
    }
}
