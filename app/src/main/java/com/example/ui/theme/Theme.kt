package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StadiumDarkColorScheme = darkColorScheme(
    primary = LepraBlueBright,
    onPrimary = StadiumWhite,
    primaryContainer = LepraNavySurfaceHigh,
    onPrimaryContainer = StadiumWhite,
    secondary = PitchEmerald,
    onSecondary = LepraNavyDeep,
    secondaryContainer = PitchEmeraldDark,
    onSecondaryContainer = StadiumWhite,
    tertiary = FloodlightGold,
    onTertiary = LepraNavyDeep,
    background = LepraNavyDeep,
    onBackground = StadiumWhite,
    surface = LepraNavy,
    onSurface = StadiumWhite,
    surfaceVariant = LepraNavySurface,
    onSurfaceVariant = StadiumSilver,
    outline = GlassBorder,
    error = AlertCrimson,
    onError = StadiumWhite
)

private val StadiumShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun EstadioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StadiumDarkColorScheme,
        typography = Typography,
        shapes = StadiumShapes,
        content = content
    )
}
