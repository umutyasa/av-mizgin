package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bugün doğru çalışan aramalar; sıralama değişikliği (Aşama 5) bunları bozmamalı. */
class AramaTest {
    private fun ilk(q: String) = Mevzuat.indeks.ara(q).sonuc.firstOrNull()?.let { "${it.kanunKodu} ${it.maddeNo}" }

    @Test fun kisaltma_ve_numara_dogrudan_maddeyi_acar() = listOf(
        "tck 81" to "TCK 81", "TCK 142" to "TCK 142", "tmk 166" to "TMK 166", "tbk 49" to "TBK 49", "hmk 107" to "HMK 107",
        "cmk 100" to "CMK 100", "iik 68/b" to "IIK 68/b", "ttk 1530" to "TTK 1530", "iyuk 7" to "IYUK 7", "kmk 20" to "KMK 20",
        "avukatlik 34" to "AVUKATLIK 34", "kvkk 11" to "KVKK 11", "vuk 114" to "VUK 114",
    ).forEach { (q, b) -> assertEquals(q, b, ilk(q)) }

    @Test fun tirnak_icindeki_ifade_birebir_aranir() {
        val s = Mevzuat.indeks.ara("\"evlilik birliği\"").sonuc
        assertTrue(s.isNotEmpty())
        s.forEach { assertTrue("${it.kanunKodu} ${it.maddeNo}", "evlilik birligi" in norm(it.metin) || "evlilik birligi" in norm(it.baslik)) }
        assertTrue(Mevzuat.indeks.ara("\"birliği evlilik\"").sonuc.isEmpty())
    }

    @Test fun eksik_metni_tamamlanan_maddeler_bulunur() {
        val m = Mevzuat.liste.associateBy { "${it.kanunKodu} ${it.maddeNo}" }
        assertTrue("mesleği" in m.getValue("TMK 192").metin || "meslek" in m.getValue("TMK 192").metin)
        assertTrue(m.getValue("TTK 608").metin.endsWith("karar verebilir."))
        assertTrue(Mevzuat.indeks.ara("\"faiz şartı yazılmamış sayılır\"").sonuc.any { it.kanunKodu == "TTK" && it.maddeNo == "786" })
    }

    @Test fun butun_ana_maddelerin_metni_var() {
        val bos = Mevzuat.liste.filter { it.metin.isBlank() && it.maddeNo.first().isDigit() }
        assertEquals(emptyList<String>(), bos.map { "${it.kanunKodu} ${it.maddeNo}" })
    }

    @Test fun norm_uzunlugu_degistirmez() {
        val t = "İSTANBUL ıssız Şişli ÇĞÖÜ âîû İI"
        assertEquals(t.length, norm(t).length)
        assertEquals("istanbul issiz sisli cgou aiu ii", norm(t))
        Mevzuat.liste.forEach { assertFalse(norm(it.metin).length != it.metin.length) }
    }
}
