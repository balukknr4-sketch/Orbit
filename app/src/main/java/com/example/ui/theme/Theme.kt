package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ChromeLightColorScheme = lightColorScheme(
    primary = ChromeBlue,
    onPrimary = ChromeOnPrimary,
    primaryContainer = ChromeBlueContainer,
    onPrimaryContainer = ChromeOnBlueContainer,
    secondary = OrbitSecondary,
    onSecondary = ChromeOnPrimary,
    secondaryContainer = ChromeLightPill,
    onSecondaryContainer = ChromeLightOnSurface,
    tertiary = OrbitTertiary,
    background = ChromeLightBg,
    onBackground = ChromeLightOnSurface,
    surface = ChromeLightSurface,
    onSurface = ChromeLightOnSurface,
    surfaceVariant = ChromeLightPill,
    onSurfaceVariant = ChromeLightOnSurfaceVariant,
    surfaceContainerLow = ChromeLightSurface,
    surfaceContainer = ChromeLightPill,
    surfaceContainerHigh = ChromeLightContainerHigh,
    outline = ChromeLightOutline,
    outlineVariant = ChromeLightOutlineSubtle,
    error = DangerRed
)

private val ChromeDarkColorScheme = darkColorScheme(
    primary = ChromeDarkBlue,
    onPrimary = ChromeDarkOnPrimary,
    primaryContainer = ChromeDarkBlueContainer,
    onPrimaryContainer = ChromeDarkOnBlueContainer,
    secondary = ChromeDarkBlue,
    onSecondary = ChromeDarkOnPrimary,
    secondaryContainer = ChromeDarkPill,
    onSecondaryContainer = ChromeDarkOnSurface,
    tertiary = OrbitTertiary,
    background = ChromeDarkBg,
    onBackground = ChromeDarkOnSurface,
    surface = ChromeDarkSurface,
    onSurface = ChromeDarkOnSurface,
    surfaceVariant = ChromeDarkPill,
    onSurfaceVariant = ChromeDarkOnSurfaceVariant,
    surfaceContainerLow = ChromeDarkSurface,
    surfaceContainer = ChromeDarkPill,
    surfaceContainerHigh = ChromeDarkContainerHigh,
    outline = ChromeDarkOutline,
    outlineVariant = ChromeDarkOutlineSubtle,
    error = DangerRed
)

private val ChromeIncognitoColorScheme = darkColorScheme(
    primary = IncognitoPrimary,
    onPrimary = IncognitoOnPrimary,
    primaryContainer = IncognitoContainer,
    onPrimaryContainer = IncognitoOnContainer,
    secondary = ChromeDarkBlue,
    onSecondary = ChromeDarkOnPrimary,
    secondaryContainer = IncognitoPill,
    onSecondaryContainer = IncognitoOnSurface,
    tertiary = IncognitoPrimary,
    background = IncognitoBg,
    onBackground = IncognitoOnSurface,
    surface = IncognitoSurface,
    onSurface = IncognitoOnSurface,
    surfaceVariant = IncognitoPill,
    onSurfaceVariant = IncognitoOnSurfaceVariant,
    surfaceContainerLow = IncognitoSurface,
    surfaceContainer = IncognitoPill,
    surfaceContainerHigh = IncognitoContainerHigh,
    outline = IncognitoOutline,
    outlineVariant = IncognitoOutline,
    error = DangerRed
)

val OrbitShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun OrbitBrowserTheme(
    isIncognito: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        isIncognito -> ChromeIncognitoColorScheme
        darkTheme -> ChromeDarkColorScheme
        else -> ChromeLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = OrbitTypography,
        shapes = OrbitShapes,
        content = content
    )
}
