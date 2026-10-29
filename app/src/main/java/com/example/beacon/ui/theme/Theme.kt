package com.example.beacon.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SignalOrange = Color(0xFF9B3F12)
private val SignalOrangeDark = Color(0xFFFFB68F)
private val WarmWhite = Color(0xFFFFF8F4)
private val Ink = Color(0xFF241A15)

val BeaconLightColors = lightColorScheme(
    primary = SignalOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCC),
    onPrimaryContainer = Color(0xFF360F00),
    secondary = Color(0xFF77574A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBCC),
    onSecondaryContainer = Color(0xFF2C160C),
    tertiary = Color(0xFF645D2F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE2A7),
    onTertiaryContainer = Color(0xFF1F1C00),
    background = Color(0xFFFFF8F4),
    onBackground = Ink,
    surface = Color(0xFFFFF8F4),
    onSurface = Ink,
    surfaceVariant = Color(0xFFF4DED4),
    onSurfaceVariant = Color(0xFF52443D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF1EB),
    surfaceContainer = Color(0xFFFCEAE2),
    surfaceContainerHigh = Color(0xFFF6E4DC),
    surfaceContainerHighest = Color(0xFFF0DED6),
    outline = Color(0xFF85736B),
    outlineVariant = Color(0xFFD8C2B8),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

val BeaconDarkColors = darkColorScheme(
    primary = SignalOrangeDark,
    onPrimary = Color(0xFF5B1D00),
    primaryContainer = Color(0xFF7A2E06),
    onPrimaryContainer = Color(0xFFFFDBCC),
    secondary = Color(0xFFE7BEAF),
    onSecondary = Color(0xFF432A20),
    secondaryContainer = Color(0xFF5C4034),
    onSecondaryContainer = Color(0xFFFFDBCC),
    tertiary = Color(0xFFD1C68D),
    onTertiary = Color(0xFF353100),
    tertiaryContainer = Color(0xFF4C471B),
    onTertiaryContainer = Color(0xFFEDE2A7),
    background = Color(0xFF1C110C),
    onBackground = Color(0xFFF4DED4),
    surface = Color(0xFF1C110C),
    onSurface = Color(0xFFF4DED4),
    surfaceVariant = Color(0xFF52443D),
    onSurfaceVariant = Color(0xFFD8C2B8),
    surfaceContainerLowest = Color(0xFF160B07),
    surfaceContainerLow = Color(0xFF241A15),
    surfaceContainer = Color(0xFF291E19),
    surfaceContainerHigh = Color(0xFF342823),
    surfaceContainerHighest = Color(0xFF3F332D),
    outline = Color(0xFFA08D84),
    outlineVariant = Color(0xFF52443D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

val BeaconCameraColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFB68F),
    onPrimary = Color(0xFF4D1B00),
    primaryContainer = Color(0xFF6D2A06),
    onPrimaryContainer = Color(0xFFFFDBCC),
    surface = Color(0xFF090807),
    onSurface = Color(0xFFF4DED4),
    surfaceContainer = Color(0xFF1E1B19),
    surfaceContainerHigh = Color(0xFF2B2724),
    onSurfaceVariant = Color(0xFFD8C2B8),
    outline = Color(0xFFA08D84),
)

private val BeaconShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun BeaconTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) BeaconDarkColors else BeaconLightColors,
        shapes = BeaconShapes,
        typography = Typography(),
        content = content,
    )
}

@Composable
fun BeaconCameraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BeaconCameraColors,
        shapes = BeaconShapes,
        typography = Typography(),
        content = content,
    )
}
