package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FaizTest {
    private fun g(y: Int, a: Int, d: Int) = LocalDate.of(y, a, d)
    private fun toplam(l: List<FaizSatir>?) = l!!.sumOf { it.tutar }

    @Test fun yasal_faiz_tam_yil() {
        // 100.000 TL, 1.7.2024 - 1.7.2025 = 365 gün, %24
        assertEquals(24_000.0, toplam(faizHesapla(100_000.0, g(2024, 7, 1), g(2025, 7, 1), YASAL_FAIZ)), 0.005)
    }

    @Test fun yasal_faiz_oran_degisiminde_bolunur() {
        val l = faizHesapla(100_000.0, g(2026, 7, 1), g(2026, 8, 30), YASAL_FAIZ)!!
        assertEquals(listOf(30L, 30L), l.map { it.gun })
        assertEquals(listOf(24.0, 31.0), l.map { it.oran })
        // 100.000 × 24 × 30 / 36.500 + 100.000 × 31 × 30 / 36.500
        assertEquals(1972.60 + 2547.95, toplam(l), 0.01)
    }

    @Test fun avans_faizi_yari_yillari() {
        val l = faizHesapla(100_000.0, g(2025, 1, 1), g(2026, 1, 1), AVANS_FAIZI)!!
        assertEquals(listOf(49.25, 44.25), l.map { it.oran })
        assertEquals(listOf(181L, 184L), l.map { it.gun })
        assertEquals(24_422.60 + 22_306.85, toplam(l), 0.01)
        assertEquals(39.75, faizHesapla(1.0, g(2026, 3, 1), g(2026, 12, 1), AVANS_FAIZI)!!.single().oran!!, 0.0)
        assertEquals(listOf(44.25, 51.75), faizHesapla(1.0, g(2024, 1, 1), g(2024, 12, 31), AVANS_FAIZI)!!.map { it.oran })
        assertEquals(16.75, faizHesapla(1.0, g(2023, 8, 1), g(2023, 9, 1), AVANS_FAIZI)!!.single().oran!!, 0.0)
    }

    @Test fun gec_odeme_faizi_avanstan_ayridir() {
        assertEquals(43.0, faizHesapla(1.0, g(2026, 3, 1), g(2026, 12, 1), GEC_ODEME_FAIZI)!!.single().oran!!, 0.0)
        assertNull(faizHesapla(1.0, g(2023, 3, 1), g(2026, 12, 1), GEC_ODEME_FAIZI))
    }

    @Test fun bilinmeyen_oran_eski_oranla_hesaplanmaz() {
        for (tur in listOf(YASAL_FAIZ, AVANS_FAIZI, GEC_ODEME_FAIZI)) {
            val l = faizHesapla(100_000.0, g(2026, 12, 1), g(2027, 2, 1), tur)!!
            assertEquals(tur.ad, listOf(31L, 31L), l.map { it.gun })
            assertNull(tur.ad, l.last().oran)
            assertEquals(tur.ad, 0.0, l.last().tutar, 0.0)
            assertEquals(g(2027, 1, 1), l.last().bas)
        }
    }

    @Test fun yeni_oran_girilince_hesaba_katilir() {
        val l = faizHesapla(100_000.0, g(2026, 12, 1), g(2027, 2, 1), YASAL_FAIZ, 29.4)!!
        assertEquals(29.4, l.last().oran!!, 0.0)
        assertEquals(100_000.0 * 31 * 31 / 36_500 + 100_000.0 * 29.4 * 31 / 36_500, toplam(l), 0.01)
        // Tamamı yeni yılda olan hesap
        assertEquals(1, faizHesapla(1.0, g(2027, 1, 10), g(2027, 2, 1), YASAL_FAIZ, 29.4)!!.size)
    }

    @Test fun ozel_oran_ve_ters_tarih() {
        assertEquals(10_000.0, toplam(faizHesapla(100_000.0, g(2027, 1, 1), g(2028, 1, 1), ozelFaiz(10.0))), 0.005)
        assertTrue(faizHesapla(1.0, g(2026, 2, 1), g(2026, 1, 1), YASAL_FAIZ)!!.isEmpty())
    }

    @Test fun gunler_ne_eksik_ne_fazla() {
        for (tur in listOf(YASAL_FAIZ, AVANS_FAIZI)) for (i in 0L..1500L step 37) {
            val b = g(2023, 1, 1).plusDays(i)
            val e = b.plusDays(900)
            assertEquals(900L, faizHesapla(1.0, b, e, tur)!!.sumOf { it.gun })
        }
    }
}
