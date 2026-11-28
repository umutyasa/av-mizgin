package com.umutyasa.avmizgin

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Lacivert = Color(0xFF14213D)
val Altin = Color(0xFFB8912F)

private val Acik = lightColorScheme(
    primary = Lacivert, onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE4F3), onPrimaryContainer = Lacivert,
    secondary = Altin, onSecondary = Color.White,
    background = Color(0xFFF8F6F1), onBackground = Color(0xFF1B1B1F),
    surface = Color.White, onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFEFEBE2), onSurfaceVariant = Color(0xFF5C5B57),
    outlineVariant = Color(0xFFE3DED2),
)

private val Koyu = darkColorScheme(
    primary = Color(0xFFAFC1EC), onPrimary = Color(0xFF0E1A33),
    primaryContainer = Color(0xFF26355A), onPrimaryContainer = Color(0xFFDDE4F3),
    secondary = Color(0xFFE0B954), onSecondary = Color(0xFF1B1400),
    background = Color(0xFF10131A), onBackground = Color(0xFFE6E6EA),
    surface = Color(0xFF181C25), onSurface = Color(0xFFE6E6EA),
    surfaceVariant = Color(0xFF232836), onSurfaceVariant = Color(0xFFB0B2BC),
    outlineVariant = Color(0xFF2E3445),
)

@Composable
fun AvTema(tema: Int = 0, content: @Composable () -> Unit) {
    val koyu = when (tema) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (koyu) Koyu else Acik, content = content)
}
