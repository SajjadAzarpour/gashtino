package ir.gashtino.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.gashtino.app.R

/** Exact brand tokens from GASHTINO_UI_UX_CONCEPTS.md §2 / tokens.json. */
val Teal = Color(0xFF087F83)
val TealDark = Color(0xFF07545E)
val Saffron = Color(0xFFF39A22)
val Pomegranate = Color(0xFFC63B4A)
val Paper = Color(0xFFFFF9EF)
val Card = Color(0xFFFFFFFF)
val Ink = Color(0xFF10273A)
val Muted = Color(0xFF66727E)
val Success = Color(0xFF178B67)
val Warning = Color(0xFFC77A13)
val ErrorColor = Color(0xFFBA3541)

val DarkSurface = Color(0xFF0E1B22)
val DarkCard = Color(0xFF16262F)
val DarkText = Color(0xFFEAF2F0)

private val LightScheme = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EEEA),
    onPrimaryContainer = TealDark,
    secondary = Saffron,
    onSecondary = Color(0xFF3D2500),
    secondaryContainer = Color(0xFFFFE6C2),
    onSecondaryContainer = Color(0xFF5C3600),
    tertiary = Pomegranate,
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF0E9DA),
    onSurfaceVariant = Muted,
    error = ErrorColor,
    onError = Color.White,
    outline = Color(0xFFCCC5B4),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF5FC9C5),
    onPrimary = Color(0xFF00373A),
    primaryContainer = TealDark,
    onPrimaryContainer = Color(0xFFBCEBE8),
    secondary = Color(0xFFFFB74D),
    onSecondary = Color(0xFF3D2500),
    background = DarkSurface,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkCard,
    onSurfaceVariant = Color(0xFFB9C2B9),
    error = Color(0xFFF0A0A8),
    onError = Color(0xFF570913),
    outline = Color(0xFF42525A),
)

/** Vazirmatn — licensed Persian UI font (SIL OFL 1.1), multiple weights (spec §3). */
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold),
)

// Type scale per §2: display 28–32, title 22–26, card 17–20, body 14–17, label 12–14.
val GashtinoTypography = androidx.compose.material3.Typography(
    displayLarge = androidx.compose.material3.Typography().displayLarge.copy(fontFamily = Vazirmatn, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp),
    displaySmall = androidx.compose.material3.Typography().displaySmall.copy(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 28.sp),
    headlineLarge = androidx.compose.material3.Typography().headlineLarge.copy(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 26.sp),
    headlineMedium = androidx.compose.material3.Typography().headlineMedium.copy(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleLarge = androidx.compose.material3.Typography().titleLarge.copy(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    titleMedium = androidx.compose.material3.Typography().titleMedium.copy(fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleSmall = androidx.compose.material3.Typography().titleSmall.copy(fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    bodyLarge = androidx.compose.material3.Typography().bodyLarge.copy(fontFamily = Vazirmatn, fontSize = 17.sp),
    bodyMedium = androidx.compose.material3.Typography().bodyMedium.copy(fontFamily = Vazirmatn, fontSize = 15.sp),
    bodySmall = androidx.compose.material3.Typography().bodySmall.copy(fontFamily = Vazirmatn, fontSize = 14.sp), // min body 14sp
    labelLarge = androidx.compose.material3.Typography().labelLarge.copy(fontFamily = Vazirmatn, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = androidx.compose.material3.Typography().labelMedium.copy(fontFamily = Vazirmatn, fontSize = 13.sp),
    labelSmall = androidx.compose.material3.Typography().labelSmall.copy(fontFamily = Vazirmatn, fontSize = 12.sp),
)

// Cards 16–24dp corners; controls 12–18dp.
val GashtinoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun GashtinoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = GashtinoTypography,
        shapes = GashtinoShapes,
        content = content,
    )
}
