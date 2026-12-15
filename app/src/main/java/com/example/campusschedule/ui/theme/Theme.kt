package com.example.campusschedule.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF4E8DF5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EDFF),
    onPrimaryContainer = Color(0xFF12305F),
    secondary = Color(0xFF5BC0A8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF5EE),
    onSecondaryContainer = Color(0xFF0E4036),
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF1B1F24),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1F24),
    surfaceVariant = Color(0xFFEEF2F8),
    onSurfaceVariant = Color(0xFF5A6572),
    outline = Color(0xFFC7D0DC),
    error = Color(0xFFD64545)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FAEFF),
    onPrimary = Color(0xFF0A1B33),
    primaryContainer = Color(0xFF1E3559),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFF6FCFB8),
    onSecondary = Color(0xFF062D25),
    secondaryContainer = Color(0xFF1B433A),
    onSecondaryContainer = Color(0xFFCFF2E8),
    background = Color(0xFF121418),
    onBackground = Color(0xFFE6E9EF),
    surface = Color(0xFF1A1D23),
    onSurface = Color(0xFFE6E9EF),
    surfaceVariant = Color(0xFF242932),
    onSurfaceVariant = Color(0xFFA7B0BD),
    outline = Color(0xFF4A5361),
    error = Color(0xFFFF7A7A)
)

@Composable
fun CampusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
