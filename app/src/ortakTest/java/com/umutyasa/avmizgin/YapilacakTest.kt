package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class YapilacakTest {
    private val gun = LocalDate.of(2027, 3, 10)
    private fun anlar(once: String, simdi: LocalDateTime, gosterildi: Boolean = false) = hatirlatmaAnlari(gun, onceOku(once), simdi, gosterildi).map { (n, t) -> "$n ${t.dayOfMonth}.${t.monthValue} ${t.hour}" }

    @Test fun hatirlatma_gunleri() {
        assertEquals(listOf(7, 1, 0), onceOku("1,7, 0,1,x,-3"))
        assertEquals("7,1", onceYaz(listOf(1, 7, 1)))
        assertEquals(emptyList<Int>(), onceOku(""))
        assertEquals(listOf("7 3.3 9", "1 9.3 9"), anlar("7,1", LocalDateTime.of(2027, 2, 1, 12, 0)))
        // Geçenler atlanır
        assertEquals(listOf("1 9.3 9"), anlar("7,3,1", LocalDateTime.of(2027, 3, 8, 12, 0)))
        // Hepsi geçtiyse olayın günü denenir; daha önce haber verildiyse denenmez
        assertEquals(listOf("0 10.3 9"), anlar("7,1", LocalDateTime.of(2027, 3, 9, 12, 0)))
        assertEquals(emptyList<String>(), anlar("7,1", LocalDateTime.of(2027, 3, 9, 12, 0), gosterildi = true))
        assertEquals(emptyList<String>(), anlar("7,1", LocalDateTime.of(2027, 3, 10, 9, 0)))
        // Hatırlatma istenmediyse hiçbir zaman kurulmaz
        assertEquals(emptyList<String>(), anlar("", LocalDateTime.of(2027, 3, 1, 12, 0)))
    }

    @Test fun gun_sozleri() {
        assertEquals("Bugün son gün: İstinaf", sozuYenile("3 gün sonra son gün: İstinaf", 0))
        assertEquals("2 gün sonra duruşma: Ayşe", sozuYenile("Yarın duruşma: Ayşe", 2))
        assertEquals("Deneme: çalışıyor", sozuYenile("Deneme: çalışıyor", 1))
        assertEquals(listOf("Bugün", "Yarın", "5 gün kaldı", "2 gün geçti"), listOf(0L, 1L, 5L, -2L).map { kalanYaz(gun.plusDays(it), gun) })
    }

    private fun ms(g: LocalDate, saat: Int) = g.atTime(saat, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val a = Dosya(id = 1, muvekkil = "Zeynep Çelik", esas = "2026/77", telefon = "0532 111 22 33", eklenme = 1, kimlik = "a")
    private val b = Dosya(id = 2, muvekkil = "Ahmet Işık", mahkeme = "Ankara 5. İş", eklenme = 2, kimlik = "b")
    private val c = Dosya(id = 3, muvekkil = "Çiğdem Ak", kapali = true, eklenme = 3, kimlik = "c")

    @Test fun yaklasanlar_siralanir_kapali_ve_biten_girmez() {
        val l = yaklasanlar(
            listOf(Durusma(1, 1, ms(gun, 14), "Tanık"), Durusma(2, 1, ms(gun.minusDays(1), 9), "geçmiş"), Durusma(3, 3, ms(gun.plusDays(1), 9), "kapalı")),
            listOf(Gorev(1, 2, "Harç", gun.minusDays(2).toEpochDay()), Gorev(2, 2, "İstinaf", gun.toEpochDay(), sure = true), Gorev(3, 2, "Biten", gun.toEpochDay(), bitti = true), Gorev(4, 2, "Günsüz")),
            setOf(1, 2), ms(gun, 10),
        )
        assertEquals(listOf("Harç", "İstinaf", "Tanık"), l.map { it.baslik })
        assertEquals(listOf(Yaklasan.IS, Yaklasan.SURE, Yaklasan.DURUSMA), l.map { it.tur })
    }

    @Test fun dosya_arama_suzgec_ve_sira() {
        val bakiye = mapOf(1L to Bakiye(ucret = 100), 2L to Bakiye(ucret = 500), 3L to Bakiye(ucret = 900))
        fun l(ara: String = "", s: DosyaSuzgec = DosyaSuzgec.HEPSI, sira: DosyaSira = DosyaSira.YENI) = dosyaSirala(listOf(a, b, c), ara, s, sira, bakiye, mapOf(1L to gun)).map { it.id }
        assertEquals(listOf(2L, 1L, 3L), l())
        assertEquals(listOf(1L), l("celik"))
        assertEquals(listOf(2L), l("ankara iş"))
        assertEquals(listOf(1L), l("5321112233"))
        assertEquals(listOf(3L), l(s = DosyaSuzgec.KAPALI))
        assertEquals(listOf(2L, 1L, 3L), l(sira = DosyaSira.AD))
        assertEquals(listOf(1L, 2L, 3L), l(sira = DosyaSira.TARIH))
        assertEquals(listOf(2L, 1L, 3L), l(sira = DosyaSira.BAKIYE))
        assertEquals(emptyList<Long>(), l("olmayan"))
    }

    @Test fun telefon_whatsapp_bicimi() {
        assertEquals("905321112233", uluslararasi("0532 111 22 33"))
        assertEquals("905321112233", uluslararasi("532 111 2233"))
        assertEquals("905321112233", uluslararasi("+90 (532) 111 22 33"))
        assertEquals("4915112345678", uluslararasi("0049 151 12345678"))
        assertEquals(null, uluslararasi("444 1 234"))
    }

    @Test fun baska_siteye_giden_baglanti_ayirt_edilir() {
        assertEquals(true, ayniKurum("karararama.danistay.gov.tr", "www.danistay.gov.tr"))
        assertEquals(true, ayniKurum("kararlarbilgibankasi.anayasa.gov.tr", "KararlarBilgiBankasi.anayasa.gov.tr"))
        assertEquals(false, ayniKurum("www.mevzuat.gov.tr", "karararama.danistay.gov.tr"))
        assertEquals(false, ayniKurum("danistay.gov.tr.kotu.com", "karararama.danistay.gov.tr"))
        assertEquals(false, ayniKurum(null, "karararama.danistay.gov.tr"))
    }
}
