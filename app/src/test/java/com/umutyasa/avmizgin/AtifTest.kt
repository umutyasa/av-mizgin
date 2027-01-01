package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Madde bağlantıları: her biri var olan ve doğru maddeye gitmeli, sahibi belirsiz atıf bağlantı olmamalı. */
class AtifTest {
    private fun hedefler(kod: String, metin: String, no: String = "9999") =
        atiflar(Madde(0, kod, "", no, "", metin), Mevzuat.dizin).filter { it.hedef != null }.map { "${it.kod} ${it.hedef}" }

    @Test fun kanunun_kendi_maddeleri() {
        assertEquals(listOf("TCK 142"), hedefler("TCK", "142 nci maddede yazılı hâllerde"))
        assertEquals(listOf("SGK 4"), hedefler("SGK", "Bu Kanunun 4 üncü maddesinin birinci fıkrasının (a) bendi"))
        assertEquals(listOf("TTK 476"), hedefler("TTK", "Kanunun 476 ncı maddesi saklıdır."))
        assertEquals(listOf("TCK 81", "TCK 82", "TCK 83"), hedefler("TCK", "81, 82 ve 83 üncü maddelerde"))
        assertEquals(listOf("HMK 343", "HMK 349", "HMK 352"), hedefler("HMK", "343 ilâ 349 ve 352 nci maddeler hükümleri"))
    }

    @Test fun ek_gecici_ve_mukerrer_maddeler() {
        assertEquals(listOf("HMK Geçici 3"), hedefler("HMK", "geçici 3 üncü madde hükmü saklıdır"))
        assertEquals(listOf("VUK Mükerrer 298"), hedefler("HMK", "213 sayılı Vergi Usul Kanununun mükerrer 298 inci maddesi hükümleri uyarınca"))
        assertEquals(listOf("VUK 256", "VUK 257"), hedefler("VUK", "mükerrer 242, 256 ve 257 nci maddelerinde").filter { "ükerrer" !in it })
        assertEquals(listOf("SGK Geçici 2", "SGK Geçici 4"), hedefler("SGK", "Kanunun geçici 2 ve 4 üncü maddeleri"))
        assertEquals(listOf("VUK 53-55"), hedefler("VUK", "54 üncü maddede yazılı"))
        assertEquals(listOf("IIK 68/b"), hedefler("IIK", "68/b maddesi gereğince"))
    }

    @Test fun baska_kanunlar() {
        assertEquals(listOf("TBK 49"), hedefler("HMK", "6098 sayılı Türk Borçlar Kanununun 49 uncu maddesi uyarınca"))
        assertEquals(listOf("TCK 53", "TCK 58"), hedefler("INFAZ", "Türk Ceza Kanununun 53 üncü maddesinin birinci fıkrası ile 58 inci maddesi"))
        assertEquals(listOf("IIK 36"), hedefler("HMK", "İcra ve İflas Kanununun icranın geri bırakılmasıyla ilgili 36 ncı maddesi hükmü saklıdır."))
        assertEquals(listOf("TMK 950", "TMK 954"), hedefler("TTK", "Türk Medenî Kanununun 950 nci maddesi, aynı Kanunun 954 üncü maddesi"))
        // Katalog suçlar: kanunun adı girişte, maddeler alt satırlardadır
        assertEquals(
            listOf("TCK 76", "TCK 77", "TCK 81"),
            hedefler("CMK", "(3) Aşağıdaki suçlarda:\na) 5237 sayılı Türk Ceza Kanununda yer alan;\n1. Soykırım (madde 76, 77),\n2. Kasten öldürme (madde 81),\nb) 6136 sayılı Kanunda tanımlanan silah kaçakçılığı (madde 12) suçları."),
        )
        assertEquals(listOf("TCK 188", "TCK 190"), hedefler("CMK", "(1) Türk Ceza Kanununun;\na) 188 inci maddesinde,\nb) 190 ıncı maddesinde tanımlanan suçlar"))
    }

    @Test fun sahibi_uygulamada_olmayan_ya_da_belirsiz_atif_baglanti_degildir() {
        assertEquals(emptyList<String>(), hedefler("SGK", "5434 sayılı Kanunun 56 ncı maddesinin birinci fıkrasında"))
        assertEquals(emptyList<String>(), hedefler("SGK", "5434 sayılı Kanunun bu Kanunla yürürlükten kaldırılan 5 inci maddesinde"))
        assertEquals(emptyList<String>(), hedefler("TTK", "1992 tarihli Fon Sözleşmesinin 7 nci maddesinin dördüncü paragrafı"))
        assertEquals(emptyList<String>(), hedefler("CMK", "ısrarlı takip suçunda (madde 123/A) ve hakaret suçunda (madde 125)"))
        // 1961 tarihli kanundaki "Türk Ceza Kanunu" yürürlükten kalkmış 765 sayılı Kanundur
        assertEquals(emptyList<String>(), hedefler("VUK", "Türk Ceza Kanununun 230 uncu maddesi"))
        // Değişiklik kanununun geçici maddesinde "bu Kanun" o kanundur
        assertEquals(emptyList<String>(), hedefler("KMK", "Bu Kanunun 5 inci maddesi", "5711:Geçici 1"))
        // Satır başındaki sıra numarası atıf değildir
        assertEquals(listOf("IIK 185"), hedefler("IIK", "30- 185 inci maddesinde değişiklik yapan"))
    }

    @Test fun butun_kanunlarda_her_atif_var_olan_maddeye_gider() {
        val tum = Mevzuat.liste.flatMap { m -> atiflar(m, Mevzuat.dizin).map { m to it } }
        val bagli = tum.filter { it.second.hedef != null }
        assertTrue("bağlantı ${bagli.size}", bagli.size > 4000)
        for ((m, a) in bagli) {
            assertTrue("${m.kanunKodu} ${m.maddeNo}: ${a.kod} ${a.hedef}", a.hedef!! in Mevzuat.dizin.getValue(a.kod).nolar)
            assertTrue(a.bas in 0 until a.son && a.son <= m.metin.length && '\n' !in m.metin.substring(a.bas, a.son))
        }
        // Kanunu belli olduğu hâlde maddesi bulunamayanlar: metinde adı verilmeyen başka bir kanunu anlatıyorlar
        val yok = tum.filter { it.second.hedef == null && it.second.kod != "?" }.map { (m, a) -> "${m.kanunKodu} ${m.maddeNo} -> ${a.kod} ${a.no}" }.distinct()
        assertEquals(listOf("SGK 80 -> SGK 152", "SGK Ek 22 -> SGK ek 68", "INFAZ 108 -> INFAZ 188", "HARCLAR 59 -> HARCLAR ek 2", "KABAHATLER 20 -> KABAHATLER 89", "TRAFIK 7 -> TRAFIK 47/a").sorted(), yok.sorted())
    }
}
