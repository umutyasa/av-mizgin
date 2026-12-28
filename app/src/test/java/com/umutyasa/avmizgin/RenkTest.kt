package com.umutyasa.avmizgin

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Test

/** Yazılar her iki temada okunur: kontrast en az 4,5. */
class RenkTest {
    private fun ciftler(s: ColorScheme) = listOf(
        "ana" to (s.onPrimary to s.primary), "ana kutu" to (s.onPrimaryContainer to s.primaryContainer), "altın" to (s.onSecondary to s.secondary),
        "altın kutu" to (s.onSecondaryContainer to s.secondaryContainer), "sayfa" to (s.onBackground to s.background), "kart" to (s.onSurface to s.surface),
        "soluk/kart" to (s.onSurfaceVariant to s.surface), "soluk/sayfa" to (s.onSurfaceVariant to s.background), "soluk/kutu" to (s.onSurfaceVariant to s.surfaceVariant),
        "altın yazı/kart" to (s.secondary to s.surface), "altın yazı/sayfa" to (s.secondary to s.background), "altın yazı/altın kutu" to (s.secondary to s.secondary.copy(alpha = 0.10f).compositeOver(s.background)),
        "başlık/sayfa" to (s.primary to s.background), "hata/kart" to (s.error to s.surface), "hata/sayfa" to (s.error to s.background), "bildirim" to (s.inverseOnSurface to s.inverseSurface),
        "bildirim düğmesi" to (s.inversePrimary to s.inverseSurface), "lacivert üstünde altın" to (Altin to Lacivert),
    )

    @Test fun tema_renkleri_okunur() {
        val kotu = listOf("açık" to Acik, "koyu" to Koyu).flatMap { (ad, s) -> ciftler(s).map { (c, r) -> "$ad $c" to kontrast(r.first, r.second) } }.filter { it.second < 4.5f }
        assertEquals(emptyList<Any>(), kotu)
    }

    @Test fun kanun_ve_sonuc_etiketleri_okunur() {
        val renkler = GRUPLAR.map { it.renk } + listOf(Lacivert, Altin, Color(0xFF2E7D5B), Color(0xFFB3261E), Color(0xFFC0392B), Color(0xFF6B6B6B))
        for (koyu in listOf(false, true)) for (z in (if (koyu) Koyu else Acik).let { listOf(it.surface, it.background) }) for (r in renkler) {
            val t = okunurTon(r, koyu)
            for (a in listOf(0f, 0.09f, 0.14f, 0.20f)) assertEquals("$r koyu=$koyu alfa=$a ${kontrast(t, t.copy(alpha = a).compositeOver(z))}", true, kontrast(t, t.copy(alpha = a).compositeOver(z)) >= 4.5f)
        }
    }

    @Test fun kutu_kenari_secilir() {
        for (s in listOf(Acik, Koyu)) for (z in listOf(s.surface, s.background)) assertEquals("${kontrast(s.outline, z)}", true, kontrast(s.outline, z) >= 3f)
    }
}
