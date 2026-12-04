package br.com.arquivosacessiveis.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SpaceLight = lightColorScheme(
    primary = Color(0xFF2264DC), onPrimary = Color.White,
    secondary = Color(0xFF315B96), background = Color(0xFFF3F6FB),
    surface = Color.White, onSurface = Color(0xFF18253B),
    error = Color(0xFFB3261E)
)

private val SpaceDark = darkColorScheme(
    primary = Color(0xFF9DBBFF), onPrimary = Color(0xFF10264D),
    secondary = Color(0xFFB5C9F4), background = Color(0xFF101827),
    surface = Color(0xFF182337), onSurface = Color(0xFFE6ECF5),
    error = Color(0xFFFFB4AB)
)

@Composable
fun AndroidSpaceTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) SpaceDark else SpaceLight, content = content)
}
