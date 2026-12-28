package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TutarTest {
    private fun al(s: String, kurus: Long) = assertEquals(s, kurus, tutarAl(s))

    @Test fun kuruslu_ve_binlikli_yazimlar() {
        al("1500", 150_000); al("1500,50", 150_050); al("1.500,50", 150_050); al("1.500", 150_000)
        al("1500.50", 150_050); al("12.5", 1_250); al("1.250.000,75", 125_000_075); al("1.250.000", 125_000_000)
        al(" 750 ₺", 75_000); al("0,05", 5); al(",5", 50); al("1500,", 150_000); al("999999999999,99", 99_999_999_999_999)
    }

    @Test fun belirsiz_yazim_kabul_edilmez() {
        listOf("", "abc", "1,500", "1,5,0", "1.50.00", "15.0000", "1500,505", "0.500", "-5", "1.5000,20").forEach { assertNull(it, tutarAl(it)) }
    }

    @Test fun gosterim() {
        assertEquals("1.500 ₺", tutarYaz(150_000))
        assertEquals("1.500,50 ₺", tutarYaz(150_050))
        assertEquals("0,05 ₺", tutarYaz(5))
        assertEquals("0 ₺", tutarYaz(0))
        assertEquals("1.250.000,75 ₺", tutarYaz(125_000_075))
    }

    @Test fun duzenlemeye_acilan_tutar_ayni_kalir() {
        listOf(150_000L, 150_050L, 5L, 99_999_999L, 125_000_000L).forEach { assertEquals(it, tutarAl(tutarDuzenle(it))) }
    }

    @Test fun eski_lira_tutari_kurusa_yuvarlanir() {
        // 0,1 + 0,2 gibi toplamlarda kuruş kayması kalmaz
        assertEquals(listOf(30L, 10L, 1_250_075L, 4_500_050L, 101L), listOf(0.1 + 0.2, 0.1, 12_500.75, 45_000.5, 1.005 + 0.001).map(::lirayiKurusa))
    }

    @Test fun filtre() = assertEquals("1.500,50", tutarFiltre("1.500,50 ₺a"))

    // ---------- Bakiye ----------

    private val d = Dosya(id = 1, muvekkil = "Ayşe", ucret = 100_000, eklenme = 0, kimlik = "a")
    private fun odeme(dosya: Long, kurus: Long) = Tahsilat(dosyaId = dosya, tutar = kurus, zaman = 0)

    @Test fun fazla_odeme_baskasinin_borcunu_azaltmaz() {
        val m = d.copy(id = 2, ucret = 50_000)
        val b = bakiyeler(listOf(d, m), listOf(Masraf(dosyaId = 1, tutar = 1_050, zaman = 0)), listOf(odeme(1, 1_050), odeme(1, 10), odeme(2, 80_000)))
        assertEquals(Bakiye(100_000, 1_050, 1_060), b[1L])
        assertEquals(listOf(99_990L, 0L), listOf(b.getValue(1).kalan, b.getValue(2).kalan))
        assertEquals(listOf(0L, 30_000L), listOf(b.getValue(1).fazla, b.getValue(2).fazla))
    }

    @Test fun ucret_girilmeden_alinan_para_fazla_odeme_sayilmaz() {
        val b = Bakiye(0, 0, 50_000)
        assertEquals(listOf(true, 0L, 0L), listOf(b.ucretYok, b.kalan, b.fazla))
        assertEquals(10_000L, Bakiye(0, 40_000, 50_000).fazla)
    }

    @Test fun hesap_dokumu_bakiyeyi_dogru_soyler() {
        fun son(vararg odenen: Long, ucret: Long = 100_000) = hesapDokumu(d.copy(ucret = ucret), emptyList(), odenen.map { odeme(1, it) }).lines().last()
        assertEquals("KALAN BAKİYE: 999,50 ₺", son(50))
        assertEquals("KALAN BAKİYE: Yok (tamamı ödendi)", son(50_000, 50_000))
        assertEquals("FAZLA ÖDEME: 0,01 ₺", son(100_001))
        assertEquals("KALAN BAKİYE: Ücret girilmedi", son(5_000, ucret = 0))
    }
}
