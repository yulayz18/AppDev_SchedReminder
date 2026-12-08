package com.uep.classhub.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uep.classhub.R

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B4AC8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E1FF),
    onPrimaryContainer = Color(0xFF1D1460),
    secondary = Color(0xFF00897B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB9F2E6),
    onSecondaryContainer = Color(0xFF00382F),
    tertiary = Color(0xFFE8608F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E5),
    background = Color(0xFFF7F6FC),
    onBackground = Color(0xFF1B1A28),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1A28),
    surfaceVariant = Color(0xFFEFECF8),
    onSurfaceVariant = Color(0xFF4B4763),
    error = Color(0xFFB3261E),
    onError = Color.White,
    outline = Color(0xFFC9C4D8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC0ABFF),
    onPrimary = Color(0xFF261959),
    primaryContainer = Color(0xFF3D2F7C),
    onPrimaryContainer = Color(0xFFE9E2FF),
    secondary = Color(0xFF69DDC9),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF00564B),
    onSecondaryContainer = Color(0xFFB9F2E6),
    tertiary = Color(0xFFFF9EBD),
    onTertiary = Color(0xFF60123A),
    background = Color(0xFF11101A),
    onBackground = Color(0xFFEDEAF6),
    surface = Color(0xFF1D1C29),
    onSurface = Color(0xFFEDEAF6),
    surfaceVariant = Color(0xFF2D2B3D),
    onSurfaceVariant = Color(0xFFCDC8DD),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    outline = Color(0xFF4C4861)
)

private val ClassHubShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Plus Jakarta Sans is a modern, friendly geometric sans that matches the soft,
 * rounded look of the app. Five bundled weights keep text crisp offline.
 */
private val ClassHubFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold)
)

/**
 * A tuned type scale: heavier, slightly tighter headings for clear hierarchy and
 * roomier body text with comfortable line height for easy reading.
 */
private val ClassHubTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.ExtraBold,
        fontSize = 57.sp, lineHeight = 64.sp, letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.ExtraBold,
        fontSize = 45.sp, lineHeight = 52.sp, letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-0.2).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = (-0.1).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 22.sp, letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 18.sp, letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = ClassHubFontFamily, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp
    )
)

@Composable
fun ClassHubTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = ClassHubShapes,
        typography = ClassHubTypography,
        content = content
    )
}
