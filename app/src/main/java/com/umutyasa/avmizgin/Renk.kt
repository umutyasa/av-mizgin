package com.umutyasa.avmizgin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** İki rengin kontrastı. Yazıda en az 4,5, düğme ve kutu kenarında en az 3 aranır (WCAG AA); RenkTest denetler. */
fun kontrast(a: Color, b: Color): Float = maxOf(a.luminance(), b.luminance()).plus(0.05f) / minOf(a.luminance(), b.luminance()).plus(0.05f)

private val tonlar = HashMap<Pair<Color, Boolean>, Color>()

/** Rengin kart, sayfa ve kendi soluk zemini üstünde okunan tonu: açık temada gerektiği kadar koyulaşır, koyu temada açılır. */
fun okunurTon(renk: Color, koyu: Boolean): Color = tonlar.getOrPut(renk to koyu) {
    val zeminler = (if (koyu) Koyu else Acik).let { listOf(it.surface, it.background) }
    (0..20).map { lerp(renk, if (koyu) Color.White else Color.Black, it / 20f) }
        .first { t -> zeminler.all { z -> kontrast(t, z) >= 4.6f && kontrast(t, t.copy(alpha = 0.20f).compositeOver(z)) >= 4.6f } }
}
