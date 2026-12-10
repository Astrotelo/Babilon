package app.babilon.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Lapis lazuli and gold, after the glazed bricks of the Ishtar Gate.
private val Lapis = Color(0xFF1D4E89)
private val LapisDeep = Color(0xFF0E2A4D)
private val LapisLight = Color(0xFFA9C7F0)
// Dark enough for text on clay (≥ 4.5:1); the lighter golds are for fills only.
private val Gold = Color(0xFF8A6416)
private val GoldLight = Color(0xFFE9C46A)
private val Clay = Color(0xFFFAF6EE)
private val ClayDark = Color(0xFF14171C)

private val Light = lightColorScheme(
    primary = Lapis,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E3F7),
    onPrimaryContainer = LapisDeep,
    secondary = Gold,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF5E3B8),
    onSecondaryContainer = Color(0xFF3D2B00),
    background = Clay,
    onBackground = Color(0xFF1B1C1F),
    surface = Clay,
    onSurface = Color(0xFF1B1C1F),
    surfaceVariant = Color(0xFFECE4D6),
    onSurfaceVariant = Color(0xFF4A4740),
    surfaceContainer = Color(0xFFF3EDE2),
    surfaceContainerHigh = Color(0xFFEDE6D9),
    surfaceContainerLow = Color(0xFFF7F2E9),
)

private val Dark = darkColorScheme(
    primary = LapisLight,
    onPrimary = LapisDeep,
    primaryContainer = Color(0xFF1F3F66),
    onPrimaryContainer = Color(0xFFD6E3F7),
    secondary = GoldLight,
    onSecondary = Color(0xFF3D2B00),
    secondaryContainer = Color(0xFF5A4310),
    onSecondaryContainer = Color(0xFFF5E3B8),
    background = ClayDark,
    onBackground = Color(0xFFE4E2DD),
    surface = ClayDark,
    onSurface = Color(0xFFE4E2DD),
    surfaceVariant = Color(0xFF2C2F35),
    onSurfaceVariant = Color(0xFFC6C3BB),
    surfaceContainer = Color(0xFF1D2026),
    surfaceContainerHigh = Color(0xFF262A31),
    surfaceContainerLow = Color(0xFF181B20),
)

@Composable
fun BabilonTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
