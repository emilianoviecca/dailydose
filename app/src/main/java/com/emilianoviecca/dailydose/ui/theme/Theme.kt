package com.emilianoviecca.dailydose.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.emilianoviecca.dailydose.R

// Palette "Dark-First & High Energy"
val ElectricCyan = Color(0xFF00E5FF)
val DeepAzure = Color(0xFF0077FF)
val VoltLime = Color(0xFFB8FF00)
val MidnightAbyss = Color(0xFF07111F)
val SlateNavy = Color(0xFF0F1E32)
val SteelBlue = Color(0xFF182C47)
val PureIce = Color(0xFFF4F8FB)
val CoolMist = Color(0xFF8FA4BD)
val CoralPulse = Color(0xFFFF4D6D)

val CardBorder = Color(0x1F00E5FF) // rgba(0,229,255,0.12)
val GridLine = Color(0x268FA4BD)   // rgba(143,164,189,0.15)

val CyanGradient = Brush.linearGradient(listOf(ElectricCyan, DeepAzure))

val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk_500, FontWeight.Medium),
    Font(R.font.space_grotesk_600, FontWeight.SemiBold),
    Font(R.font.space_grotesk_700, FontWeight.Bold),
)

val Jakarta = FontFamily(
    Font(R.font.jakarta_400, FontWeight.Normal),
    Font(R.font.jakarta_500, FontWeight.Medium),
    Font(R.font.jakarta_600, FontWeight.SemiBold),
    Font(R.font.jakarta_700, FontWeight.Bold),
)

/** Numeri tabellari: le cifre non "ballano" durante gli aggiornamenti. */
const val TNUM = "tnum"

object DD {
    val hero = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 36.sp, letterSpacing = (-0.02).em, fontFeatureSettings = TNUM, color = PureIce)
    val h1 = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = PureIce)
    val h2 = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = PureIce)
    val body = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = PureIce)
    val caption = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Normal, fontSize = 13.sp, color = CoolMist, fontFeatureSettings = TNUM)
    val number = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, fontFeatureSettings = TNUM, color = PureIce)
}

private val colors = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = MidnightAbyss,
    primaryContainer = SteelBlue,
    onPrimaryContainer = PureIce,
    secondary = DeepAzure,
    onSecondary = PureIce,
    secondaryContainer = SteelBlue,
    onSecondaryContainer = PureIce,
    tertiary = VoltLime,
    onTertiary = MidnightAbyss,
    background = MidnightAbyss,
    onBackground = PureIce,
    surface = MidnightAbyss,
    onSurface = PureIce,
    surfaceVariant = SlateNavy,
    onSurfaceVariant = CoolMist,
    surfaceContainerLowest = MidnightAbyss,
    surfaceContainerLow = SlateNavy,
    surfaceContainer = SlateNavy,
    surfaceContainerHigh = SteelBlue,
    surfaceContainerHighest = SteelBlue,
    outline = CoolMist,
    outlineVariant = SteelBlue,
    error = CoralPulse,
    onError = MidnightAbyss,
)

private val typography = Typography(
    displayLarge = DD.hero,
    headlineLarge = DD.h1,
    headlineMedium = DD.h1,
    headlineSmall = DD.h1.copy(fontSize = 22.sp),
    titleLarge = DD.h1.copy(fontSize = 22.sp),
    titleMedium = DD.h2,
    titleSmall = DD.h2.copy(fontSize = 15.sp),
    bodyLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodySmall = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    labelLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    labelMedium = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = 13.sp),
    labelSmall = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = 12.sp),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DailyDoseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
}
