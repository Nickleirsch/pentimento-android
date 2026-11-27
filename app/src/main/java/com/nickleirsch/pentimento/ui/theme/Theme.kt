package com.nickleirsch.pentimento.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

// Paper and ink, not product blue. A pentimento is a mark showing through paint, so the
// palette leans warm and slightly aged, with a single dusty accent for anything live.
private val Ink = Color(0xFF20201D)
private val Paper = Color(0xFFFBF7F0)
private val Rust = Color(0xFF9C5A3C)
private val Clay = Color(0xFF6E5B48)
private val FadedInk = Color(0xFF6E6A61)

private val NightInk = Color(0xFFEDE7DC)
private val NightPaper = Color(0xFF14120F)

// A ladder of paper tones rather than grey elevation. Cards are a slightly different
// sheet laid on the page, which is the only depth cue this palette can carry honestly:
// a warm scheme goes muddy the moment you put a black drop shadow under it.
private val LightColors = lightColorScheme(
    primary = Rust,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF0DFD3),
    onPrimaryContainer = Color(0xFF43200F),
    // Warm, not green. Nothing in the app asks for `secondary` by name, but Material
    // components reach for it by default (tonal buttons, sliders, selected chips), so a
    // moss secondary put green pills all over a rust-and-cream palette.
    secondary = Clay,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE1D0),
    onSecondaryContainer = Color(0xFF3A2C1E),
    tertiary = Color(0xFF7A6A55),
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF4EEE3),
    onSurfaceVariant = FadedInk,
    surfaceContainerLowest = Color(0xFFFFFDFA),
    surfaceContainerLow = Color(0xFFF8F3EA),
    surfaceContainer = Color(0xFFF4EEE3),
    surfaceContainerHigh = Color(0xFFEFE8DB),
    surfaceContainerHighest = Color(0xFFE9E1D2),
    outline = Color(0xFFC9C0B2),
    outlineVariant = Color(0xFFE3DBCD),
    error = Color(0xFF8C2F2F),
    onError = Color.White,
    errorContainer = Color(0xFFF6DEDA),
    onErrorContainer = Color(0xFF5A1A1A),
    scrim = Color(0xFF2B241C),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFD79A7C),
    onPrimary = Color(0xFF3A1B0C),
    primaryContainer = Color(0xFF563122),
    onPrimaryContainer = Color(0xFFF3DACB),
    secondary = Color(0xFFD3C0A9),
    onSecondary = Color(0xFF392C1E),
    secondaryContainer = Color(0xFF4A3F33),
    onSecondaryContainer = Color(0xFFEFE2D2),
    tertiary = Color(0xFFCDBCA3),
    onTertiary = Color(0xFF352C1E),
    background = NightPaper,
    onBackground = NightInk,
    surface = NightPaper,
    onSurface = NightInk,
    surfaceVariant = Color(0xFF201D19),
    onSurfaceVariant = Color(0xFFA8A197),
    surfaceContainerLowest = Color(0xFF0E0C0A),
    surfaceContainerLow = Color(0xFF1A1714),
    surfaceContainer = Color(0xFF201D19),
    surfaceContainerHigh = Color(0xFF2A2621),
    surfaceContainerHighest = Color(0xFF35302A),
    outline = Color(0xFF544E46),
    outlineVariant = Color(0xFF302B26),
    error = Color(0xFFE39494),
    onError = Color(0xFF3A1111),
    errorContainer = Color(0xFF4E2020),
    onErrorContainer = Color(0xFFF7DAD8),
    scrim = Color(0xFF000000),
)

/**
 * Three inks for the three textures. They have to sit under running verse without making
 * it unreadable, so these are used at low alpha and never as text colour for the line.
 */
data class SoundInk(val alliteration: Color, val assonance: Color, val sibilance: Color)

val soundInk: SoundInk
    @Composable get() = if (isSystemInDarkTheme()) {
        SoundInk(
            alliteration = Color(0xFFE0B354),
            assonance = Color(0xFF7FB8AC),
            sibilance = Color(0xFFA695D8),
        )
    } else {
        SoundInk(
            alliteration = Color(0xFFB88516),
            assonance = Color(0xFF3F7F72),
            sibilance = Color(0xFF6B58A6),
        )
    }

/** The face the poem itself is set in. Everything else is UI. */
val VerseStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontSize = 19.sp,
    lineHeight = 31.sp,
    letterSpacing = 0.1.sp,
)

/**
 * Serif for anything that is the writing: titles, headings, the verse. Sans for anything
 * that is the app talking about the writing: labels, buttons, helper text. The split is
 * what keeps a UI this warm from reading as a novelty font.
 *
 * All fifteen roles are set deliberately. Leaving any unset drops it back to Roboto, which
 * is how the serif and the sans previously ended up mixed at random.
 */
private val Serif = FontFamily.Serif
private val Sans = FontFamily.SansSerif

private val PentimentoTypography = Typography(
    displayLarge = TextStyle(fontFamily = Serif, fontSize = 52.sp, lineHeight = 60.sp, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontFamily = Serif, fontSize = 40.sp, lineHeight = 48.sp, letterSpacing = (-0.3).sp),
    displaySmall = TextStyle(fontFamily = Serif, fontSize = 31.sp, lineHeight = 39.sp, letterSpacing = (-0.2).sp),

    headlineLarge = TextStyle(fontFamily = Serif, fontSize = 30.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = Serif, fontSize = 26.sp, lineHeight = 33.sp),
    headlineSmall = TextStyle(fontFamily = Serif, fontSize = 22.sp, lineHeight = 29.sp),

    titleLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),

    // Deliberately *not* VerseStyle. Compose renders text-field input at bodyLarge, so
    // binding the verse face here set the library search box in 19sp serif.
    bodyLarge = TextStyle(fontFamily = Sans, fontSize = 16.sp, lineHeight = 23.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 0.15.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontSize = 12.5.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp),

    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.6.sp),
)

private val PentimentoShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PentimentoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val bars = WindowCompat.getInsetsController(window, view)
            bars.isAppearanceLightStatusBars = !darkTheme
            bars.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(
        colorScheme = colors,
        typography = PentimentoTypography,
        shapes = PentimentoShapes,
        content = content,
    )
}
