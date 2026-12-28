package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Geri tuşunun yolu: her satır, kullanıcının gittiği yerler ve geri bastıkça gördükleri. */
class YolTest {
    private val ev = Yer()
    private val tbk = Yer(kanun = "TBK")
    private val tbk49 = tbk.copy(maddeKod = "TBK", madde = "49", kaydirma = 320)
    private val ara = Yer(Sekme.ARA)
    private val ara81 = ara.copy(maddeKod = "TCK", madde = "81", vurgu = listOf("olum"))
    private val kararlar = Yer(Sekme.ICTIHAT, arama = listOf("\"Türk Ceza Kanunu\" \"81. maddesi\"", "x", "||||relevance"))

    private fun geriler(y: Yol): List<Yer> = generateSequence(y.geri()) { it.second.geri() }.map { it.first }.toList()

    @Test fun liste_madde_atif_geri_ayni_satira_doner() {
        val yol = Yol().ekle(ev).ekle(tbk).ekle(tbk49)
        assertEquals(listOf(tbk49, tbk, ev), geriler(yol))
        assertEquals(320, yol.geri()!!.first.kaydirma)
    }

    @Test fun aramadan_maddeye_ilgili_karara_ve_geri() =
        assertEquals(listOf(kararlar, ara81, ara, ev), geriler(Yol().ekle(ev).ekle(ara).ekle(ara81).ekle(kararlar)))

    @Test fun menuden_gecilen_sekme_yolda_bir_kez_durur() {
        var yol = Yol(); var simdi = ev
        fun git(y: Yer) { yol = yol.sekmeye(y.sekme, simdi); simdi = y }
        repeat(5) { git(ara); git(kararlar); git(ev) }
        assertEquals(listOf(kararlar, ara), geriler(yol))
        git(ara); assertEquals(listOf(ev, kararlar), geriler(yol))
    }

    @Test fun acik_sekmeye_yeniden_basinca_o_sekmenin_yolu_silinir() =
        assertEquals(listOf(kararlar), geriler(Yol(listOf(kararlar, tbk, tbk49)).sekmeye(Sekme.KANUNLAR, tbk)))

    @Test fun ayni_yer_ust_uste_eklenmez_ve_yol_uzamaz() {
        assertEquals(1, Yol().ekle(ev).ekle(ev).duraklar.size)
        val uzun = (1..100).fold(Yol()) { y, i -> y.ekle(tbk.copy(maddeKod = "TBK", madde = "$i")) }
        assertEquals(30, uzun.duraklar.size); assertEquals("100", uzun.duraklar.last().madde)
    }

    @Test fun saklanan_yer_aynen_okunur() {
        for (y in listOf(ev, tbk49, ara81, kararlar, Yer(Sekme.DOSYALAR, dosya = 7), Yer(Sekme.ICTIHAT, karar = listOf("1", "", "2020/1", "", "", "", "", "")), kararlar.copy(arama = listOf("", "", "3,5||||tarih_desc"))))
            assertEquals(y, Yer.oku(y.yaz()))
        assertNull(Yer.oku("")); assertNull(Yer.oku("bozuk")); assertTrue(Yol().bos)
    }
}
