package com.umutyasa.avmizgin

import androidx.compose.ui.platform.LocalCursorBlinkEnabled
import androidx.compose.runtime.CompositionLocalProvider
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val Lacivert = Color(0xFF14213D)
/** Lacivert zemin üstündeki altın. Açık zemindeki yazılarda [AltinYazi] kullanılır, bu renk orada soluk kalır. */
val Altin = Color(0xFFD9AE45)

internal val Acik = lightColorScheme(
    primary = Lacivert, onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E8F6), onPrimaryContainer = Lacivert,
    secondary = Color(0xFF7D5C0B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF7E8C0), onSecondaryContainer = Color(0xFF3B2B00),
    tertiary = Color(0xFF8E2C3A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF8E1E4), onTertiaryContainer = Color(0xFF3F0A13),
    background = Color(0xFFF6F4EE), onBackground = Color(0xFF1B1E26),
    surface = Color.White, onSurface = Color(0xFF1B1E26), surfaceTint = Color.White,
    surfaceVariant = Color(0xFFEEEAE0), onSurfaceVariant = Color(0xFF585A63),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFCFBF8), surfaceContainer = Color(0xFFF9F7F2),
    surfaceContainerHigh = Color(0xFFF4F1EA), surfaceContainerHighest = Color(0xFFEEEAE0),
    outline = Color(0xFF89877F), outlineVariant = Color(0xFFE4DFD3),
    inverseSurface = Color(0xFF1D2C50), inverseOnSurface = Color.White, inversePrimary = Altin,
)

internal val Koyu = darkColorScheme(
    primary = Color(0xFFB4C6F2), onPrimary = Color(0xFF0E1A33),
    primaryContainer = Color(0xFF243460), onPrimaryContainer = Color(0xFFDFE7FA),
    secondary = Color(0xFFE6C26A), onSecondary = Color(0xFF1B1400),
    secondaryContainer = Color(0xFF40361F), onSecondaryContainer = Color(0xFFFBE7B2),
    tertiary = Color(0xFFF0B3BC), onTertiary = Color(0xFF3F0A13),
    tertiaryContainer = Color(0xFF55222C), onTertiaryContainer = Color(0xFFFBDDE1),
    background = Color(0xFF0E131E), onBackground = Color(0xFFE6E8EF),
    surface = Color(0xFF182030), onSurface = Color(0xFFE6E8EF),
    surfaceVariant = Color(0xFF242D40), onSurfaceVariant = Color(0xFFB3B8C6),
    surfaceContainerLowest = Color(0xFF0B0F18), surfaceContainerLow = Color(0xFF151C2A), surfaceContainer = Color(0xFF182030),
    surfaceContainerHigh = Color(0xFF1F283A), surfaceContainerHighest = Color(0xFF283246),
    outline = Color(0xFF7A8296), outlineVariant = Color(0xFF2C364B),
    inverseSurface = Color(0xFFE6E8EF), inverseOnSurface = Color(0xFF1B1E26), inversePrimary = Color(0xFF7D5C0B),
)

// Satır aralığı yazı boyuna göre: küçük yazılarda satırlar birbirinden kopmaz. Alan etiketi bodyLarge ile bodySmall arasında geçiş yapar, ikisinin birimi aynı kalmalı.
private val Yazilar = Typography().run {
    fun TextStyle.sik(satir: Double) = copy(letterSpacing = 0.sp, lineHeight = satir.em)
    copy(
        headlineSmall = headlineSmall.sik(1.25).copy(fontSize = 22.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.sik(1.25), titleMedium = titleMedium.sik(1.3), titleSmall = titleSmall.sik(1.3),
        bodyLarge = bodyLarge.sik(1.42), bodyMedium = bodyMedium.sik(1.42), bodySmall = bodySmall.sik(1.42),
        labelLarge = labelLarge.sik(1.3), labelMedium = labelMedium.sik(1.3), labelSmall = labelSmall.sik(1.3),
    )
}

private val Koseler = Shapes(
    extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun AvTema(tema: Int = 0, content: @Composable () -> Unit) {
    val koyu = when (tema) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val renkler = if (koyu) Koyu else Acik
    // İçerik telefonun üst ve alt çubuğunun altına uzar (Android 15'ten beri zorunlu); çubukların arkasını Uygulama boyar.
    val etkinlik = LocalActivity.current as? ComponentActivity
    SideEffect {
        val saydam = android.graphics.Color.TRANSPARENT
        etkinlik?.enableEdgeToEdge(SystemBarStyle.dark(saydam), if (koyu) SystemBarStyle.dark(saydam) else SystemBarStyle.light(saydam, saydam))
    }
    // Android 9'da imlecin her yanıp sönüşü ekran okuyucuya "ekran değişti" diye bildiriliyor; orada imleç sabit durur.
    CompositionLocalProvider(LocalCursorBlinkEnabled provides (Build.VERSION.SDK_INT != 28)) {
        MaterialTheme(colorScheme = renkler, typography = Yazilar, shapes = Koseler, content = content)
    }
}
