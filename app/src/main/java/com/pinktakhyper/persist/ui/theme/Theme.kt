package com.pinktakhyper.persist.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    // Material primary drives text buttons, links and focus; the sky-blue sign colour lives in [Band].
    primary = Color(0xFF00658A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8EBF7),
    onPrimaryContainer = Color(0xFF0B1A20),
    secondary = Color(0xFF0B1A20),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC8EBF7),
    onSecondaryContainer = Color(0xFF0B1A20),
    tertiary = Color(0xFF8A5A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE1B0),
    onTertiaryContainer = Color(0xFF2C1A00),
    background = Color(0xFFF2F5F6),
    onBackground = Color(0xFF0B1A20),
    surface = Color(0xFFF2F5F6),
    onSurface = Color(0xFF0B1A20),
    surfaceVariant = Color(0xFFE3EAED),
    onSurfaceVariant = Color(0xFF4B5D65),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFB),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEAF0F2),
    surfaceContainerHighest = Color(0xFFE3EAED),
    outline = Color(0xFF6F8189),
    outlineVariant = Color(0xFFDDE5E8),
    error = Color(0xFFB3261E),
    onError = Color.White,
    inverseSurface = Color(0xFF263236),
    inverseOnSurface = Color(0xFFEDF3F5),
    inversePrimary = Color(0xFF8BD8F2),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8BD8F2),
    onPrimary = Color(0xFF003548),
    primaryContainer = Color(0xFF173E4E),
    onPrimaryContainer = Color(0xFFD4F0FA),
    secondary = Color(0xFF0B1A20),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF173E4E),
    onSecondaryContainer = Color(0xFFD4F0FA),
    tertiary = Color(0xFFF0C06A),
    onTertiary = Color(0xFF2C1A00),
    tertiaryContainer = Color(0xFF4A3300),
    onTertiaryContainer = Color(0xFFFFE1B0),
    background = Color(0xFF0F1416),
    onBackground = Color(0xFFE3EBEE),
    surface = Color(0xFF0F1416),
    onSurface = Color(0xFFE3EBEE),
    surfaceVariant = Color(0xFF253034),
    onSurfaceVariant = Color(0xFFA5B6BD),
    surfaceContainerLowest = Color(0xFF0A0F11),
    surfaceContainerLow = Color(0xFF141B1E),
    surfaceContainer = Color(0xFF182023),
    surfaceContainerHigh = Color(0xFF20292D),
    surfaceContainerHighest = Color(0xFF2A3439),
    outline = Color(0xFF7D9098),
    outlineVariant = Color(0xFF2A363B),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    inverseSurface = Color(0xFFE3EBEE),
    inverseOnSurface = Color(0xFF263236),
    inversePrimary = Color(0xFF1F6E8C),
)

private val base = Typography()

private val PersistTypography = base.copy(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.02).em),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Medium),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Bold),
    bodyLarge = base.bodyLarge.copy(fontWeight = FontWeight.Medium),
)

/** The wayfinding band: the brand's sign colour and the ink printed on it. */
data class BandColors(val ground: Color, val ink: Color)

private val LightBand = BandColors(ground = Color(0xFF56C4E8), ink = Color(0xFF0B1A20))
private val DarkBand = BandColors(ground = Color(0xFF22698A), ink = Color(0xFFF2FAFD))

val LocalBand = staticCompositionLocalOf { LightBand }

object Band {
    val colors: BandColors
        @Composable @ReadOnlyComposable get() = LocalBand.current
}

/** Tabular numerals for times in rows. */
val TimeStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")

@Composable
fun PersistTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBand provides if (dark) DarkBand else LightBand) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = PersistTypography, content = content)
    }
}
