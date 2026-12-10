package br.com.arquivosacessiveis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SpaceGreen = Color(0xFF083025)
private val SpaceGold = Color(0xFFB0842A)
private val SpaceCanvas = Color(0xFFF6F7EF)
private val SpaceInk = Color(0xFF19362B)

private val SpaceColors = lightColorScheme(
    primary = SpaceGreen,
    onPrimary = Color.White,
    secondary = SpaceGold,
    onSecondary = Color.White,
    background = SpaceCanvas,
    onBackground = SpaceInk,
    surface = Color.White,
    onSurface = SpaceInk,
    surfaceVariant = Color(0xFFE8EEE5),
    onSurfaceVariant = Color(0xFF43564A),
    outline = Color(0xFF9AA99C)
)

@Composable
fun AndroidSpaceTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SpaceColors, content = content)
}
