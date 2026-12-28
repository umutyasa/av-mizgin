package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Aramanın verdiği sözler. Sıralama ya da terim cetveli değişince önce burası bakılır. */
class AramaTest {
    private fun ilk(q: String) = Mevzuat.indeks.ara(q).sonuc.firstOrNull()?.let { "${it.kanunKodu} ${it.maddeNo}" }

    @Test fun kisaltma_ve_numara_dogrudan_maddeyi_acar() = listOf(
        "tck 81" to "TCK 81", "TCK 142" to "TCK 142", "tmk 166" to "TMK 166", "tbk 49" to "TBK 49", "hmk 107" to "HMK 107",
        "cmk 100" to "CMK 100", "iik 68/b" to "IIK 68/b", "ttk 1530" to "TTK 1530", "iyuk 7" to "IYUK 7", "kmk 20" to "KMK 20",
        "avukatlik 34" to "AVUKATLIK 34", "kvkk 11" to "KVKK 11", "vuk 114" to "VUK 114",
    ).forEach { (q, b) -> assertEquals(q, b, ilk(q)) }

    @Test fun kanun_adi_ve_numarasi_taninir() = listOf(
        "borçlar kanunu 49" to "TBK 49", "iş kanunu 17" to "ISK 17", "iş k. 17" to "ISK 17", "icra iflas 82" to "IIK 82", "medeni kanun 166" to "TMK 166",
        "5237 81" to "TCK 81", "5237 sayılı kanun 81. madde" to "TCK 81", "6098 sayılı kanunun 344. maddesi" to "TBK 344", "tck'nın 81. maddesi" to "TCK 81",
        "tck 81/1" to "TCK 81", "tck 142/2-b" to "TCK 142", "tck m.81" to "TCK 81", "tck md 81" to "TCK 81", "anayasa 36" to "ANAYASA 36", "tck 123/a" to "TCK 123/A",
        "ttk 634" to "TTK 634", "hmk geçici 3" to "HMK Geçici 3", "vuk mükerrer 298" to "VUK Mükerrer 298", "tüketici 48" to "TUKETICI 48", "tebligat 21" to "TEBLIGAT 21",
        "tbk ayıp" to "TBK 219", "hmk ihtiyati tedbir" to "HMK 389",
    ).forEach { (q, b) -> assertEquals(q, b, ilk(q)) }

    @Test fun yalniz_kanun_yazilinca_kanun_onerilir() {
        fun kanun(q: String) = Mevzuat.indeks.ara(q).kanunlar
        for ((q, k) in listOf("borçlar kanunu" to "TBK", "tck" to "TCK", "6100" to "HMK", "634" to "KMK", "213" to "VUK", "5510 sayılı kanun" to "SGK", "iş kanunu" to "ISK", "anayasa" to "ANAYASA"))
            assertEquals(q, listOf(k), kanun(q))
        // Madde numarası da olabilen sayıda maddeler gizlenmez; "iş" ve "medeni" tek başına konudur.
        assertTrue(Mevzuat.indeks.ara("634").sonuc.any { it.kanunKodu == "TTK" && it.maddeNo == "634" })
        assertEquals("213", Mevzuat.indeks.ara("213").sonuc.first().maddeNo)
        assertEquals(emptyList<String>(), kanun("iş kazası")); assertEquals(emptyList<String>(), kanun("tck 81"))
        assertTrue(Mevzuat.indeks.ara("tbk ayıp").sonuc.all { it.kanunKodu == "TBK" })
    }

    /** Beklenen madde ilk üçte mi. Aranan sözler src/test/aramalar.txt dosyasında. */
    @Test fun gercek_aramalarda_beklenen_madde_ilk_ucte() {
        val gruplar = java.io.File("src/test/aramalar.txt").readText().split("# cümle:", "# soru:")
        fun kacan(g: String) = g.lines().filter { '|' in it && !it.startsWith("#") }.let { l ->
            l.filter { s ->
                val (q, b) = s.split('|')
                Mevzuat.indeks.ara(q).sonuc.take(3).none { "${it.kanunKodu} ${it.maddeNo}" in b.split(';') }
            } to l.size
        }
        val (terim, n) = kacan(gruplar[0]); val (cumle, c) = kacan(gruplar[1]); val (soru, s) = kacan(gruplar[2])
        println("ARAMA terim ${n - terim.size}/$n, cümle ${c - cumle.size}/$c, soru ${s - soru.size}/$s")
        assertTrue("$n $c $s", n >= 140 && c == 100 && s == 177)
        assertEquals(emptyList<String>(), terim)
        assertTrue(cumle.toString(), cumle.size <= 5)
        assertTrue(soru.toString(), soru.size <= 10)
    }

    @Test fun terim_cetvelinde_eksik_madde_ve_tekrar_yok() {
        val var_ = Mevzuat.liste.mapTo(HashSet()) { "${it.kanunKodu} ${it.maddeNo}" }
        assertEquals(emptyList<String>(), TERIMLER.flatMap { (_, l) -> l.map { "${it.first} ${it.second}" } }.filter { it !in var_ })
        val adlar = TERIMLER.flatMap { it.first }
        assertEquals(emptyList<String>(), adlar.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
        assertTrue("${adlar.size}", adlar.size > 900)
    }

    @Test fun gundelik_durumlarda_eksik_madde_yok() {
        val var_ = Mevzuat.liste.mapTo(HashSet()) { "${it.kanunKodu} ${it.maddeNo}" }
        val satir = DURUMLAR.lines().filter { it.isNotBlank() }
        assertTrue("${satir.size}", satir.size > 600)
        assertEquals(emptyList<String>(), satir.filter { it.count { c -> c == '=' } != 1 || it.substringAfter(" = ").split(", ").any { m -> m !in var_ } })
        // Hiçbir kavramı kalmayan durum hiç bulunamaz.
        assertEquals(emptyList<String>(), satir.flatMap { it.substringBefore(" = ").split(", ") }.filter { Cumle.coz(norm(Cumle.hazirla(it))).isEmpty() })
    }

    @Test fun cumledeki_sayi_ve_soz_yanlis_anlasilmaz() {
        fun ilk(q: String) = Mevzuat.indeks.ara(q).sonuc.first().let { "${it.kanunKodu} ${it.maddeNo}" }
        assertTrue(Mevzuat.indeks.ara("5 yıllık kiracıya ne kadar zam yapılır").sonuc.take(3).any { it.maddeNo == "344" })
        assertEquals("TMK 124", ilk("tmk 124 yaş")); assertEquals("TCK 81", ilk("tck 81 öldürme"))
        assertEquals("TBK 333", ilk("kiracı öldü")); assertEquals("TBK 611", ilk("ölünceye kadar bakma"))
        // Gündelik söz yazım yanlışı sanılmaz, gerçek yanlış düzeltilir.
        assertEquals(null, Mevzuat.indeks.ara("patronum maaşımı ödemiyor").oneri)
        assertTrue(Mevzuat.indeks.ara("tazmnat").oneri != null)
    }

    @Test fun kisa_kelime_baska_kelimeyi_isaretlemez() {
        fun isaretli(m: String, k: List<String>) = vurgula(m, k).let { a -> a.spanStyles.map { a.text.substring(it.start, it.end) } }
        assertEquals(listOf("iş", "işi"), isaretli("Bir iş ve işi isteyen işlem", listOf("is")))
        assertEquals(listOf("Türk Ceza Kanununun", "81. maddesi"), isaretli("Türk Ceza Kanununun 81. maddesi ile 181. maddesi, bu kanun", listOf("turk ceza kanun", "81 madde")))
    }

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
