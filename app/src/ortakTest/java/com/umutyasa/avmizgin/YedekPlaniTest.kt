package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YedekPlaniTest {
    private val simdi = 1_800_000_000_000L
    private fun hatirlatma(kod: Int, ms: Long) = Hatirlatma.Kayit(ms, kod, "Yarın son gün: $kod", "", "sure:$kod", 0)

    private val ayse = Dosya(id = 1, muvekkil = "Ayşe", ucret = 100_050, eklenme = 100, kimlik = "ayse")
    private val mehmet = Dosya(id = 2, muvekkil = "Mehmet", eklenme = 200, kimlik = "mehmet")
    private val yedek = Kayitlar(
        dosya = listOf(ayse, mehmet),
        durusma = listOf(Durusma(1, 1, 5000, "tanık", "u1"), Durusma(2, 2, 6000, "", "u2")),
        tahsilat = listOf(Tahsilat(1, 1, 50_025, 300, "1. taksit", "t1"), Tahsilat(2, 2, 70_000, 301, "", "t2")),
        masraf = listOf(Masraf(1, 1, 5_000, 302, "harç", "m1")),
        belge = listOf(Belge(1, 1, "Vekâletname.pdf", "a.pdf", 303, "b1"), Belge(2, 2, "Yok.pdf", "yok.pdf", 304, "b2")),
        karar = listOf(KararKayit("k1", "d", "e", "k", "t", "m", "s", "tur", "metin", 1)),
        not = listOf(MaddeNot("TMK", "166", "yedekteki not", 1, 900)),
        favori = listOf(Favori("TCK", "81", "", 1)),
        hatirlatma = listOf(hatirlatma(7, simdi + 1000), hatirlatma(8, simdi - 1000)),
        taslak = listOf(Taslak("dilekce|ayse|Cevap dilekçesi|1", "yedekteki", 5)),
        zaman = 400, gorev = listOf(Gorev(1, 1, "İstinaf", 20_600, sure = true, kimlik = "g1"), Gorev(2, 2, "Harç", kimlik = "g2")),
    )
    private fun planla(telefon: Kayitlar, y: Kayitlar = yedek) = yedekPlanla(y, telefon, simdi) { it.dosyaAdi != "yok.pdf" }

    @Test fun bos_telefona_hepsi_eklenir() {
        val p = planla(Kayitlar())
        assertEquals("2 dosya, 2 duruşma, 2 iş, 2 ödeme, 1 masraf, 1 belge, 1 karar, 1 not, 1 favori, 1 hatırlatma, 1 dilekçe taslağı", p.yeni.ozet())
        assertEquals(0, p.varOlan)
        assertEquals(1, p.eksikBelge)
        assertTrue(p.dosyaNo.isEmpty())
    }

    @Test fun ayni_telefona_hicbir_sey_eklenmez() {
        val p = planla(yedek)
        assertEquals(0, p.yeni.sayi)
        assertEquals("kayıt yok", p.yeni.ozet())
        assertEquals(yedek.sayi - 1, p.varOlan) // geçmiş hatırlatma sayılmaz
    }

    // Eski yedekleme burada yanlış müvekkile yazıyordu: iki telefonda 1 numara başka başka dosyalardır.
    @Test fun numaralar_cakissa_da_odeme_baska_muvekkile_gecmez() {
        val telefon = Kayitlar(
            dosya = listOf(Dosya(id = 1, muvekkil = "Zeynep", eklenme = 999, kimlik = "zeynep"), ayse.copy(id = 5, notlar = "telefonda düzenlendi")),
            tahsilat = listOf(Tahsilat(1, 1, 900, 1, "", "tz"), Tahsilat(2, 5, 50_025, 300, "1. taksit", "t1")),
        )
        val p = planla(telefon)
        assertEquals(listOf("Mehmet"), p.yeni.dosya.map { it.muvekkil })
        assertEquals(mapOf(1L to 5L), p.dosyaNo)
        assertEquals(listOf("t2"), p.yeni.tahsilat.map { it.kimlik })
        assertEquals(listOf("u1", "u2"), p.yeni.durusma.map { it.kimlik })
        assertEquals(listOf("g1", "g2"), p.yeni.gorev.map { it.kimlik })
    }

    @Test fun telefondaki_not_ezilmez() {
        val ayni = planla(Kayitlar(not = yedek.not))
        assertEquals(0, ayni.farkliNot)
        val p = planla(Kayitlar(not = listOf(MaddeNot("TMK", "166", "telefondaki not", 1, 1))))
        assertTrue(p.yeni.not.isEmpty())
        assertEquals(1, p.farkliNot)
    }

    @Test fun telefondaki_taslak_ezilmez() {
        val p = planla(Kayitlar(taslak = listOf(Taslak("dilekce|ayse|Cevap dilekçesi|1", "telefondaki", 1))))
        assertTrue(p.yeni.taslak.isEmpty())
        assertEquals(1, p.varOlan)
    }

    @Test fun silinen_kayit_yedekten_geri_gelir() {
        val p = planla(yedek.copy(tahsilat = yedek.tahsilat.drop(1)))
        assertEquals(listOf("t1"), p.yeni.tahsilat.map { it.kimlik })
        assertEquals(mapOf(1L to 1L, 2L to 2L), p.dosyaNo)
    }

    @Test fun sahipsiz_kayit_alinmaz() {
        val p = planla(Kayitlar(), Kayitlar(dosya = listOf(ayse), durusma = listOf(Durusma(9, 77, 1, "", "x"))))
        assertEquals(1, p.yeni.sayi)
        assertEquals(0, p.varOlan)
    }

    @Test fun eski_yedek_iki_kez_yuklenince_cift_kayit_olmaz() {
        val kimliksiz = yedek.copy(
            dosya = yedek.dosya.map { it.copy(kimlik = "") }, durusma = yedek.durusma.map { it.copy(kimlik = "") },
            tahsilat = yedek.tahsilat.map { it.copy(kimlik = "") }, masraf = yedek.masraf.map { it.copy(kimlik = "") }, belge = emptyList(),
        ).eskiKimlikle()
        assertEquals(listOf("e100-1", "e200-2"), kimliksiz.dosya.map { it.kimlik })
        assertEquals(listOf("e100-300-1", "e200-301-2"), kimliksiz.tahsilat.map { it.kimlik })
        val ilk = planla(Kayitlar(), kimliksiz)
        assertEquals(2, ilk.yeni.dosya.size)
        assertEquals(0, planla(ilk.yeni, kimliksiz).yeni.sayi)
    }

    @Test fun eski_yedekteki_not_ve_favori_dogru_maddeye_tasinir() {
        val k = Kayitlar(
            not = listOf(MaddeNot("KMK", "Geçici 3", "a", 1, 1), MaddeNot("VUK", "53", "b", 0, 1), MaddeNot("TBK", "53", "c", 0, 1)),
            favori = listOf(Favori("AVUKATLIK", "32", "", 1), Favori("TCK", "81", "", 1)),
        ).yeniNumarayla()
        assertEquals(listOf("5711:Geçici 3", "53-55", "53"), k.not.map { it.no })
        assertEquals(listOf("32-33", "81"), k.favori.map { it.no })
    }
}
