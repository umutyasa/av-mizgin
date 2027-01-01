package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HarcTest {
    private val t get() = Oranlar.v.harc
    private val u get() = Oranlar.v.ucret
    private fun toplam(l: List<HarcSatir>) = l.sumOf { it.tutar }

    @Test fun dava_acilis_harci() {
        // 500.000 TL: nispi harç 34.155, dörtte biri 8.538,75
        assertEquals(3_415_500L, nispiHarc(t, 50_000_000))
        val l = davaHarci(t, sulh = false, DavaKonusu.PARA, 50_000_000)
        assertEquals(listOf(93_570L, 853_875L, 13_290L), l.map { it.tutar })
        assertEquals(170_775L, davaHarci(t, false, DavaKonusu.OLUM, 50_000_000)[1].tutar) // yirmide biri
        assertEquals(42_840L, davaHarci(t, sulh = true, DavaKonusu.PARA, 50_000_000)[0].tutar)
        // Küçük davada peşin kısım da maktu harçtan az olamaz
        assertEquals(93_570L, davaHarci(t, false, DavaKonusu.PARA, 1_000_000)[1].tutar)
        assertEquals(93_570L, nispiHarc(t, 1_000_000))
        assertEquals(93_570L + 93_570 + 13_290, toplam(davaHarci(t, false, DavaKonusu.MAKTU, 0)))
    }

    @Test fun kanun_yolu_harci() {
        assertEquals(listOf(255_910L, 93_570L), kanunYoluHarci(t, temyiz = false, null).map { it.tutar })
        assertEquals(listOf(461_270L, 853_875L), kanunYoluHarci(t, temyiz = true, 50_000_000).map { it.tutar })
        assertEquals(93_570L, kanunYoluHarci(t, false, 100_000)[1].tutar)
    }

    @Test fun icra_harci() {
        assertEquals(listOf(93_570L, 50_000L, 13_290L), icraAcilisHarci(t, 10_000_000, ilamli = false).map { it.tutar })
        assertEquals(listOf(93_570L, 13_290L), icraAcilisHarci(t, 10_000_000, ilamli = true).map { it.tutar })
        assertEquals(listOf(455_000L, 910_000L, 1_138_000L, 455_000L), TahsilAsamasi.entries.map { tahsilHarci(t, 10_000_000, it) })
        assertEquals(200_000L, cezaeviHarci(t, 10_000_000))
    }

    @Test fun vekalet_ucreti_dilimleri() {
        val asliye = u.merciler.first { it.first == "Asliye mahkemeleri" }.second
        assertEquals(6_200_000L, asliye)
        fun ucret(tl: Long, maktu: Long = asliye) = vekaletUcreti(u, tl * 100, maktu).ucret / 100
        assertEquals(158_000L, ucret(1_000_000))    // 800.000 × %16 + 200.000 × %15
        // Dilim sonlarında birikmiş ücret
        assertEquals(listOf(128_000L, 248_000L, 472_000L, 680_000L, 944_000L, 1_200_000L, 1_400_000L, 1_544_000L, 1_656_000L),
            listOf(800_000L, 1_600_000, 3_200_000, 4_800_000, 7_200_000, 10_400_000, 14_400_000, 19_200_000, 24_800_000).map { ucret(it) })
        assertEquals(1_666_000L, ucret(25_800_000)) // üstü %1
        assertEquals(62_000L, ucret(300_000))       // 48.000, maktu ücretin altında
        assertEquals(20_000L, ucret(20_000))        // asıl alacağı geçemez
        assertEquals(62_000L, ucret(0))             // konusu para değil
        // İcrada 12.500 TL'nin karşılığı 78.125 TL'dir
        assertEquals(12_500L, ucret(78_125, u.icraMaktu)); assertEquals(12_500L, ucret(50_000, u.icraMaktu)); assertEquals(8_000L, ucret(8_000, u.icraMaktu))
        for (d in listOf(1_234_567_89L, 99_999_999_99L)) assertEquals(d, ucretDilimleri(u, d).sumOf { it.tutar })
    }

    @Test fun veri_tutarli() {
        val v = Oranlar.paketteki
        assertEquals(listOf("Yasal faiz", "Avans faizi", "Geç ödeme (TTK 1530)"), v.faizler.map { it.ad })
        for (f in v.faizler) { assertEquals(f.donemler.sortedBy { it.first }, f.donemler); assertTrue(f.gecerlilikSonu!! > f.donemler.last().first) }
        assertTrue(v.harc.yil >= 2027 && v.surum >= 20270102)
        // Eski ya da aynı veri, paketteki verinin yerini almaz
        Oranlar.indi(v); assertTrue(Oranlar.v === v)
    }
}
