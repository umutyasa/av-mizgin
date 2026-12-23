package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Madde bağlantılarının bugünkü durumu; hedefsiz bağlantı sayısı artarsa durur. Aşama 3'te sıfıra inecek. */
class AtifTest {
    private fun hedefler(metin: String, kod: String) =
        atifli(metin, emptyList(), kod).let { a -> a.getStringAnnotations("atif", 0, a.length).map { it.item } }

    @Test fun kanun_ici_ve_kanunlar_arasi_atif() {
        assertEquals(listOf("TCK|142"), hedefler("142 nci maddede yazılı hâllerde", "TCK"))
        assertEquals(listOf("TBK|49"), hedefler("6098 sayılı Türk Borçlar Kanununun 49 uncu maddesi uyarınca", "HMK"))
    }

    @Test fun hedefsiz_baglanti_artmaz() {
        val var_ = Mevzuat.liste.map { "${it.kanunKodu}|${it.maddeNo}" }.toSet()
        val tum = Mevzuat.liste.flatMap { hedefler(it.metin, it.kanunKodu) }
        assertTrue("bağlantı sayısı ${tum.size}", tum.size > 2000)
        val yok = tum.filter { it !in var_ }
        assertTrue("hedefsiz ${yok.size}: ${yok.take(20)}", yok.size <= 12)
    }
}
