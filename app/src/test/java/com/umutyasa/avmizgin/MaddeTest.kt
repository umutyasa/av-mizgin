package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Madde numaraları ve metin kuralları, uygulamadaki bütün kanunlarla. */
class MaddeTest {
    private fun no(kod: String, yazilan: String): String? = Mevzuat.dizin.getValue(kod).let { d -> d.ara(yazilan).takeIf { it >= 0 }?.let { d.nolar[it] } }

    @Test fun etiket_ve_kisa_numara() {
        val beklenen = mapOf(
            "81" to ("Madde 81" to "81"), "309/l" to ("Madde 309/l" to "309/l"), "53-55" to ("Madde 53-55" to "53-55"),
            "Geçici 3" to ("Geçici Madde 3" to "G-3"), "Ek 1" to ("Ek Madde 1" to "Ek-1"), "Ek Geçici 1" to ("Ek Geçici Madde 1" to "EG-1"),
            "Mükerrer 298" to ("Mükerrer Madde 298" to "M-298"), "5711:Geçici 3" to ("5711 s.K. Geçici Madde 3" to "5711 G-3"),
            "3222:Geçici" to ("3222 s.K. Geçici Madde" to "3222 G"), "Geçici 79 (7196 s.K.)" to ("Geçici Madde 79 (7196 s.K.)" to "G-79"),
            "1 Sayılı Cetvel" to ("1 Sayılı Cetvel" to "1. Cetvel"), "Başlangıç" to ("Başlangıç" to "Baş."), "6771:18" to ("6771 s.K. Madde 18" to "6771 18"),
        )
        for ((n, b) in beklenen) assertEquals(b, maddeEtiket(n) to maddeKisa(n))
        assertEquals("m.81", maddeAnilis("81")); assertEquals("5711 s.K. Geçici 3", maddeAnilis("5711:Geçici 3")); assertEquals("Ek 1", maddeAnilis("Ek 1"))
    }

    @Test fun elle_yazilan_numara_bulunur() {
        assertEquals("298", no("VUK", "298")); assertEquals("Mükerrer 298", no("VUK", "mükerrer 298"))
        assertEquals("Mükerrer 298", no("VUK", "mük. 298")); assertEquals("Mükerrer 298", no("VUK", "Mukerrer Madde 298"))
        assertEquals("53-55", no("VUK", "54")); assertEquals("Geçici 3", no("HMK", "geçici madde 3")); assertEquals("Geçici 3", no("HMK", "gecici 3"))
        assertEquals("345", no("HMK", "md. 345")); assertEquals("345", no("HMK", "m.345")); assertEquals("345", no("HMK", " 345 "))
        // Türkçe harfler ayrı maddelerdir
        assertEquals("309/ı", no("IIK", "309/ı")); assertEquals("309/i", no("IIK", "309/i")); assertEquals("309/ü", no("IIK", "309/Ü")); assertEquals("309/l", no("IIK", "309/L"))
        // Kat Mülkiyeti Kanununda tek "geçici 3", 5711 sayılı Kanunundur
        assertEquals("5711:Geçici 3", no("KMK", "geçici 3")); assertEquals(null, no("KMK", "geçici 9"))
        assertEquals(null, no("HMK", "999")); assertEquals(null, no("HMK", "")); assertEquals(null, no("HMK", "kira"))
    }

    @Test fun liste_numaraya_gore_suzulur() {
        val d = Mevzuat.dizin.getValue("VUK")
        fun s(y: String) = d.suz(y)?.map { d.nolar[it] }?.toSet()
        assertTrue(s("298")!!.containsAll(listOf("298", "Mükerrer 298")))
        assertEquals(setOf("53-55"), s("54")!!.filter { '-' in it }.toSet())
        assertTrue(s("geçici 1")!!.all { "Geçici 1" in it })
        assertEquals(null, d.suz("kira")); assertEquals(null, d.suz("5 yıl")); assertEquals(null, d.suz(""))
    }

    @Test fun tasinan_maddelerin_yenisi_var_eskisi_yok() {
        for ((eski, yeni) in TASINAN_MADDE) {
            val nolar = Mevzuat.dizin.getValue(eski.first).nolar
            assertTrue("$eski -> $yeni", yeni in nolar && eski.second !in nolar)
        }
    }

    @Test fun her_madde_numarasiyla_kendini_bulur() {
        for ((kod, d) in Mevzuat.dizin) d.nolar.forEachIndexed { i, n -> assertEquals("$kod $n", i, d.bul(n)); assertEquals("$kod $n", i, d.ara(n)) }
    }

    @Test fun dipnot_isareti_kopyaya_ve_ozete_girmez() {
        val m = Madde(1, "HMK", "", "341", "Başlık", "(1) Sınır üç bin liradır.⁴⁵\u202f⁴⁶\na) İkinci⁷ bent", "", "45) not\n46) not\n7) not")
        assertEquals("HMK Madde 341 - Başlık\n\n(1) Sınır üç bin liradır.\na) İkinci bent", paylasMetni(m, "HMK"))
        for (x in Mevzuat.liste) assertFalse("${x.kanunKodu} ${x.maddeNo}", isaretsiz(x.metin).any { it in "⁰¹²³⁴⁵⁶⁷⁸⁹\u202f" })
    }

    @Test fun ust_cubuk_ve_girinti() {
        assertEquals(listOf("Madde 341", "Mükerrer 298", "5711 s.K. Geçici 3", "Başlangıç"), listOf("341", "Mükerrer 298", "5711:Geçici 3", "Başlangıç").map(::ustBaslik))
        fun g(kod: String, no: String) = Mevzuat.madde(kod, no).metin.split('\n').let { s -> s.zip(girintiler(s)) }
        val cmk = g("CMK", "100")
        assertEquals(0, cmk.first { it.first.startsWith("(3)") }.second)
        assertEquals(1, cmk.first { it.first.startsWith("b)") }.second)
        assertEquals(2, cmk.first { it.first.startsWith("1. Delilleri") }.second)
        assertEquals(0, cmk.first { it.first.startsWith("(4)") }.second)
        assertEquals(0, g("IYUK", "45").first { it.first.startsWith("2.") }.second)
    }

    @Test fun ictihat_sorgusu() {
        assertEquals("\"Türk Ceza Kanunu\" \"81. maddesi\"", ictihatSorgusu("Türk Ceza Kanunu", "81"))
        assertEquals("\"Türk Ceza Kanunu\" \"123/A maddesi\"", ictihatSorgusu("Türk Ceza Kanunu", "123/A"))
        assertEquals("\"Vergi Usul Kanunu\" \"mükerrer 298. maddesi\"", ictihatSorgusu("Vergi Usul Kanunu", "Mükerrer 298"))
        assertEquals("\"Vergi Usul Kanunu\" \"53. maddesi\"", ictihatSorgusu("Vergi Usul Kanunu", "53-55"))
        assertEquals("\"Anayasa\" \"36. maddesi\"", ictihatSorgusu("Türkiye Cumhuriyeti Anayasası", "36"))
        assertEquals("\"Kat Mülkiyeti Kanunu\"", ictihatSorgusu("Kat Mülkiyeti Kanunu", "5711:Geçici 3"))
        assertEquals("Türk Ceza Kanunu 81. maddesi", genisSorgu("\"Türk Ceza Kanunu\" \"81. maddesi\""))
        assertEquals(null, genisSorgu("kira \"tahliye taahhüdü\"")); assertEquals(null, genisSorgu("kira"))
        assertEquals(listOf("turk ceza kanun", "81 madde"), aramaKokleri("\"Türk Ceza Kanunu\" \"81. maddesi\""))
    }
}
