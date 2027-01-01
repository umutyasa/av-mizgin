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
            val ilk = tur.gecerlilikSonu!!.plusDays(1)
            val l = faizHesapla(100_000.0, ilk.minusDays(20), ilk.plusDays(31), tur)!!
            assertEquals(tur.ad, listOf(20L, 31L), l.map { it.gun })
            assertNull(tur.ad, l.last().oran)
            assertEquals(tur.ad, 0.0, l.last().tutar, 0.0)
            assertEquals(ilk, l.last().bas)
        }
    }

    @Test fun yeni_oran_girilince_hesaba_katilir() {
        val l = faizHesapla(100_000.0, g(2027, 12, 1), g(2028, 2, 1), GEC_ODEME_FAIZI, 39.0)!!
        assertEquals(39.0, l.last().oran!!, 0.0)
        assertEquals(100_000.0 * 41 * 31 / 36_500 + 100_000.0 * 39 * 31 / 36_500, toplam(l), 0.01)
        // Tamamı oranı bilinmeyen dönemde olan hesap
        assertEquals(1, faizHesapla(1.0, g(2028, 1, 10), g(2028, 2, 1), GEC_ODEME_FAIZI, 39.0)!!.size)
    }

    @Test fun yeni_yilin_oranlari() {
        // 2026'nın son 31 günü %31, 2027'nin ilk 31 günü %29,40
        assertEquals(100_000.0 * 31 * 31 / 36_500 + 100_000.0 * 29.4 * 31 / 36_500, toplam(faizHesapla(100_000.0, g(2026, 12, 1), g(2027, 2, 1), YASAL_FAIZ)), 0.01)
        assertEquals(listOf(39.75, 37.75), faizHesapla(1.0, g(2026, 12, 1), g(2027, 2, 1), AVANS_FAIZI)!!.map { it.oran })
        assertEquals(listOf(43.0, 41.0), faizHesapla(1.0, g(2026, 12, 1), g(2027, 2, 1), GEC_ODEME_FAIZI)!!.map { it.oran })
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

    private fun o(y: Int, a: Int, d: Int, tl: Long) = Odeme(g(y, a, d), tl * 100)

    @Test fun kismi_odeme_once_faizden_duser() {
        // 100.000 TL, %10: 73 günde 2.000 TL faiz. 12.000 TL ödenince 2.000'i faize, 10.000'i anaparaya; kalan 90.000 ile 73 gün daha 1.800
        val s = faizOdemeli(10_000_000, g(2025, 1, 1), g(2025, 1, 1).plusDays(146), ozelFaiz(10.0), null, listOf(Odeme(g(2025, 1, 1).plusDays(73), 1_200_000)))!!
        assertEquals(listOf(200_000L, 1_000_000L, 9_000_000L), s.odemeler.single().let { listOf(it.faize, it.anaya, it.kalanAna) })
        assertEquals(listOf(380_000L, 180_000L, 9_180_000L, 0L), listOf(s.faiz, s.kalanFaiz, s.toplam, s.artan))
        // Anaparadan düşülürse: kalan 88.000 ile 73 gün 1.760, faiz toplamı 3.760
        val a = faizOdemeli(10_000_000, g(2025, 1, 1), g(2025, 1, 1).plusDays(146), ozelFaiz(10.0), null, listOf(Odeme(g(2025, 1, 1).plusDays(73), 1_200_000)), onceAnapara = true)!!
        assertEquals(listOf(8_800_000L, 376_000L), listOf(a.kalanAna, a.kalanFaiz))
    }

    @Test fun odeme_sinir_durumlari() {
        val bas = g(2025, 1, 1); val bit = g(2025, 12, 31)
        fun f(vararg l: Odeme) = faizOdemeli(1_000_000, bas, bit, ozelFaiz(10.0), null, l.toList())!!
        assertEquals(faizOdemeli(1_000_000, bas, bit, ozelFaiz(10.0), null, emptyList())!!.faiz, f(o(2026, 1, 5, 500)).faiz) // bitişten sonra
        assertEquals(500_000L, f(o(2024, 12, 1, 5_000)).satirlar.first().let { (it.ana * 100).toLong() }) // başlangıçtan önce
        val fazla = f(o(2025, 1, 1, 15_000)); assertEquals(listOf(0L, 0L, 500_000L), listOf(fazla.toplam, fazla.faiz, fazla.artan))
        // Aynı gün iki ödeme, sırasız giriş: para ne kaybolur ne çoğalır
        val s = f(o(2025, 6, 1, 1_000), o(2025, 3, 1, 2_000), o(2025, 6, 1, 500))
        assertEquals(1_000_000L + s.faiz - 350_000L, s.toplam)
        assertEquals(s.faiz, s.satirlar.sumOf { Math.round(it.tutar * 100) })
        assertNull(faizOdemeli(1_000_000, g(2000, 1, 1), bit, YASAL_FAIZ, null, listOf(o(2025, 1, 1, 1))))
    }

    @Test fun faiz_dokumu_satirlari_sonucu_tutar() {
        val s = faizOdemeli(10_000_000, g(2026, 12, 1), g(2027, 2, 1), YASAL_FAIZ, null, listOf(o(2027, 1, 10, 1_000)))!!
        val m = faizDokumu(10_000_000, g(2026, 12, 1), g(2027, 2, 1), "Yasal faiz", s, false)
        assertTrue(m, "- 1.12.2026 – 1.1.2027: 100.000 ₺ × 31 gün × %31,00 = 2.632,88 ₺" in m && "TBK 100" in m && m.trimEnd().endsWith("TOPLAM: ${tutarYaz(s.toplam)}"))
    }
}
