package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Beklenen tarihler kanun metninden elle çıkarıldı; avukat kontrol tablosu bu örneklerle aynıdır. */
class SureTest {
    private fun g(s: String): LocalDate {
        val (gun, ay, yil) = s.split(".").map { it.toInt() }
        return LocalDate.of(yil, ay, gun)
    }

    private fun son(teblig: String, ad: String, yargi: Yargi, uzar: Boolean? = null, eTebligat: Boolean = false): SureSonuc =
        sureHesapla(g(teblig), ONAYARLAR.single { it.ad == ad && it.yargi == yargi }, uzar, eTebligat)

    private fun bekle(beklenen: String, s: SureSonuc) = assertEquals(g(beklenen), s.son)

    @Test fun hukuk_olagan_sure() {
        bekle("18.1.2027", son("4.1.2027", "İstinaf başvurusu", Yargi.HUKUK))
        bekle("26.10.2026", son("12.10.2026", "Cevap dilekçesi", Yargi.HUKUK))
    }

    @Test fun hukuk_son_gun_hafta_sonu_ve_resmi_tatil() {
        // 15.10.2026 Perşembe + 2 hafta = 29 Ekim
        bekle("30.10.2026", son("15.10.2026", "İstinaf başvurusu", Yargi.HUKUK))
        // 26.9.2026 Cumartesi tebliğ + 2 hafta = 10.10.2026 Cumartesi, pazartesiye kayar
        bekle("12.10.2026", son("26.9.2026", "Temyiz başvurusu", Yargi.HUKUK))
        // 18.12.2026 Cuma + 2 hafta = 1 Ocak Cuma, hafta sonunu da atlayıp pazartesiye kayar
        bekle("4.1.2027", son("18.12.2026", "İstinaf başvurusu", Yargi.HUKUK))
    }

    @Test fun hukuk_son_gun_bayram() {
        // 2027 Ramazan Bayramı 9-11 Mart; 23.2.2027 + 2 hafta = 9 Mart
        bekle("12.3.2027", son("23.2.2027", "İstinaf başvurusu", Yargi.HUKUK))
        // 2027 Kurban Bayramı 16-19 Mayıs; 19 Mayıs aynı zamanda resmî tatil
        bekle("20.5.2027", son("4.5.2027", "Temyiz başvurusu", Yargi.HUKUK))
    }

    @Test fun hukuk_adli_tatilde_soru_sorulur_ve_erken_tarih_gosterilir() {
        val s = son("12.7.2027", "İstinaf başvurusu", Yargi.HUKUK)
        assertTrue(s.soru)
        bekle("26.7.2027", s)
        assertEquals(g("7.9.2027"), s.uzarsa)
    }

    @Test fun hukuk_genel_dava_uzar_HMK_103_isi_uzamaz() {
        bekle("7.9.2027", son("12.7.2027", "İstinaf başvurusu", Yargi.HUKUK, true))
        bekle("26.7.2027", son("12.7.2027", "İstinaf başvurusu", Yargi.HUKUK, false))
        // Cevap verilince soru ekranda kalır ki değiştirilebilsin
        assertTrue(son("12.7.2027", "İstinaf başvurusu", Yargi.HUKUK, false).soru)
    }

    @Test fun hukuk_adli_tatilin_ilk_ve_son_gunu() {
        // 6.7.2027 Salı + 2 hafta = 20 Temmuz (ilk gün, dâhil)
        assertTrue(son("6.7.2027", "Cevap dilekçesi", Yargi.HUKUK).soru)
        // 17.8.2027 Salı + 2 hafta = 31 Ağustos (son gün, dâhil)
        assertTrue(son("17.8.2027", "Cevap dilekçesi", Yargi.HUKUK).soru)
        // 18.8.2027 + 2 hafta = 1 Eylül, uzama yok
        val s = son("18.8.2027", "Cevap dilekçesi", Yargi.HUKUK, true)
        assertFalse(s.soru)
        bekle("1.9.2027", s)
        // 5.7.2027 + 2 hafta = 19 Temmuz, uzama yok
        bekle("19.7.2027", son("5.7.2027", "Cevap dilekçesi", Yargi.HUKUK, true))
    }

    @Test fun hukuk_7_Eylul_hafta_sonuna_rastlarsa_kayar() {
        // 7.9.2025 Pazar
        bekle("8.9.2025", son("10.7.2025", "İstinaf başvurusu", Yargi.HUKUK, true))
    }

    @Test fun hukuk_hafta_sonu_yuzunden_adli_tatile_kayan_gun_erken_gosterilir() {
        // 4.7.2026 Cumartesi + 2 hafta = 18.7.2026 Cumartesi, 20 Temmuz Pazartesi'ye kayar
        val s = son("4.7.2026", "İstinaf başvurusu", Yargi.HUKUK, true)
        bekle("20.7.2026", s)
        assertTrue(s.uyarilar.any { it.contains("tartışmalı") })
    }

    @Test fun ceza_adli_tatilde_uc_gun_uzar() {
        val s = son("12.7.2027", "İstinaf başvurusu", Yargi.CEZA)
        bekle("3.9.2027", s)
        assertFalse(s.soru)
        assertTrue(s.uyarilar.any { it.contains("Tutuklu") && it.contains("26 Temmuz 2027") })
    }

    @Test fun ceza_3_Eylul_hafta_sonuna_rastlarsa_kayar() {
        // 3.9.2028 Pazar
        bekle("4.9.2028", son("10.7.2028", "Temyiz başvurusu", Yargi.CEZA))
    }

    @Test fun ceza_tatil_icinde_teblig_erken_tarihle_uyarir() {
        val s = son("10.8.2027", "Karara itiraz", Yargi.CEZA)
        bekle("3.9.2027", s)
        assertTrue(s.uyarilar.any { it.contains("Tebliğ adli tatil içinde") })
        // 25.8.2027 + 2 hafta = 8 Eylül, tatilden sonra bitiyor
        bekle("8.9.2027", son("25.8.2027", "Karara itiraz", Yargi.CEZA))
    }

    @Test fun idare_60_gun() {
        bekle("4.3.2027", son("3.1.2027", "Dava açma (idare mahkemesi)", Yargi.IDARE))
        // 1.6.2027 + 60 gün = 31 Temmuz, ara vermeye rastlar
        assertTrue(son("1.6.2027", "Dava açma (idare mahkemesi)", Yargi.IDARE).soru)
        bekle("7.9.2027", son("1.6.2027", "Dava açma (idare mahkemesi)", Yargi.IDARE, true))
        // Ara vermeyen tek mahkeme: 31.7.2027 Cumartesi, pazartesiye kayar
        bekle("2.8.2027", son("1.6.2027", "Dava açma (idare mahkemesi)", Yargi.IDARE, false))
    }

    @Test fun icra_adli_tatil_uzatmaz() {
        val s = son("20.7.2027", "Ödeme emrine itiraz", Yargi.ICRA)
        assertFalse(s.soru)
        bekle("27.7.2027", s)
        bekle("2.8.2027", son("24.7.2027", "Ödeme emrine itiraz", Yargi.ICRA))
    }

    @Test fun ay_ve_yil_sonlari() {
        // 31.8.2026 + 6 ay = 28.2.2027 Pazar, 1 Mart Pazartesi'ye kayar
        bekle("1.3.2027", son("31.8.2026", "İtirazın kaldırılması", Yargi.ICRA))
        bekle("4.1.2027", son("2.1.2026", "İtirazın iptali davası", Yargi.ICRA))
    }

    @Test fun e_tebligat_besinci_gunun_sonunda_yapilmis_sayilir() {
        // 4.1.2027 Pazartesi ulaştı, 9 Ocak Cumartesi tebliğ, + 2 hafta = 23 Ocak Cumartesi, pazartesiye kayar
        val s = son("4.1.2027", "İstinaf başvurusu", Yargi.HUKUK, eTebligat = true)
        bekle("25.1.2027", s)
        assertTrue(s.adimlar.first(), "9 Ocak 2027" in s.adimlar.first() && "7/a" in s.adimlar.first())
        // Tebliğle başlamayan sürede seçim dikkate alınmaz
        bekle("11.1.2027", son("4.1.2027", "İhalenin feshi", Yargi.ICRA, eTebligat = true))
        bekle("4.2.2027", son("4.1.2027", "İşe iade için arabulucuya başvuru", Yargi.MADDI, eTebligat = true))
    }

    @Test fun arife_ve_28_Ekim_erken_tarihte_kalir_ve_uyarir() {
        // 21.10.2026 + 7 gün = 28 Ekim Çarşamba
        val s = son("21.10.2026", "Ödeme emrine itiraz", Yargi.ICRA)
        bekle("28.10.2026", s)
        assertTrue(s.uyarilar.single(), "28 Ekim" in s.uyarilar.single() && "13.00" in s.uyarilar.single())
        // 1.3.2027 + 7 gün = 8 Mart Pazartesi, Ramazan Bayramı arifesi
        val r = son("1.3.2027", "Ödeme emrine itiraz", Yargi.ICRA)
        bekle("8.3.2027", r)
        assertTrue(r.uyarilar.single(), "Ramazan Bayramı arifesi" in r.uyarilar.single())
    }

    @Test fun eski_yillarin_bayramlari() {
        // Ramazan Bayramı 10-12 Nisan 2024 (çarşamba-cuma), ardından hafta sonu
        bekle("15.4.2024", son("3.4.2024", "Ödeme emrine itiraz", Yargi.ICRA))
        // Kurban Bayramı 20-23 Temmuz 2021 (salı-cuma)
        bekle("26.7.2021", son("13.7.2021", "Ödeme emrine itiraz", Yargi.ICRA))
    }

    @Test fun surelerin_durdugu_donemlerde_uyarir() {
        assertTrue(son("9.3.2020", "Ödeme emrine itiraz", Yargi.ICRA).uyarilar.any { "7226" in it })
        assertTrue(son("1.2.2023", "Ödeme emrine itiraz", Yargi.ICRA).uyarilar.any { "120 sayılı" in it })
        assertTrue(son("7.4.2023", "Ödeme emrine itiraz", Yargi.ICRA).uyarilar.isEmpty())
    }

    @Test fun is_gunu_pazar_ve_resmi_tatili_saymaz() {
        // 28.12.2026 Pazartesi: 29, 30, 31 Aralık, 2, 4, 5 Ocak
        val s = son("28.12.2026", "Haklı nedenle derhal fesih", Yargi.MADDI)
        bekle("5.1.2027", s)
        assertTrue(s.uyarilar.single(), "Cumartesi iş günü" in s.uyarilar.single())
        // devamı 6, 7, 8 ve 9 Ocak Cumartesi
        bekle("9.1.2027", son("28.12.2026", "İşe başlamak için işverene başvuru", Yargi.MADDI))
    }

    @Test fun adli_tatilde_de_gorulen_iste_soru_sorulmaz_sure_uzamaz() {
        for ((ad, yargi) in listOf("İhtiyati tedbire itiraz" to Yargi.HUKUK, "Yürütmenin durdurulması kararına itiraz" to Yargi.IDARE)) {
            val s = son("14.7.2027", ad, yargi)
            assertFalse(s.soru)
            bekle("21.7.2027", s)
            assertTrue(s.adimlar.joinToString(), s.adimlar.any { "tatilde de görülür" in it })
        }
        val k = son("12.7.2027", "Kovuşturmaya yer olmadığı kararına itiraz", Yargi.CEZA)
        bekle("26.7.2027", k)
        assertTrue(k.uyarilar.isEmpty())
    }

    @Test fun dava_ve_hak_sureleri_adli_tatilde_uzamaz_tatil_gunu_kayar() {
        // 1.5.2027 + 3 ay = 1 Ağustos Pazar
        val s = son("1.5.2027", "Mirasın reddi", Yargi.MADDI)
        assertFalse(s.soru)
        bekle("2.8.2027", s)
        assertTrue(s.adimlar.first(), s.adimlar.first().startsWith("Ölümün öğrenilmesi: 1 Mayıs 2027"))
        // 31 Ocak + 1 ay = 28 Şubat Pazar
        bekle("1.3.2027", son("31.1.2027", "Kat malikleri kurulu kararının iptali", Yargi.MADDI))
    }

    @Test fun bilinmeyen_yillarda_bayram_uyarisi() {
        assertTrue(son("3.4.2019", "Ödeme emrine itiraz", Yargi.ICRA).uyarilar.any { it.contains("2020 öncesinin") })
        assertTrue(son("3.4.2028", "Ödeme emrine itiraz", Yargi.ICRA).uyarilar.any { it.contains("tahminidir") })
        assertTrue(son("4.1.2027", "Ödeme emrine itiraz", Yargi.ICRA).uyarilar.isEmpty())
    }

    @Test fun hicbir_hazir_surede_belirsizken_gec_tarih_gosterilmez() {
        // Bir yılın her günü için: cevap verilmeden gösterilen tarih, verilebilecek cevapların en erkenidir.
        for (o in ONAYARLAR) for (i in 0L..365L) {
            val t = LocalDate.of(2027, 1, 1).plusDays(i)
            val bos = sureHesapla(t, o, null)
            assertEquals("${o.ad} $t", minOf(sureHesapla(t, o, true).son, sureHesapla(t, o, false).son), bos.son)
            assertTrue("${o.ad} $t tatile denk geldi", tatilAdi(bos.son).let { it == null || it == "Cumartesi" && o.birim == IS_GUNU })
            if (o.tatilde != null || o.yargi !in listOf(Yargi.HUKUK, Yargi.IDARE)) assertFalse("${o.ad} $t", bos.soru)
        }
    }

    @Test fun hazir_surelerin_adlari_grupta_tek() {
        for ((_, grup, l) in SURE_GRUPLARI) assertEquals(grup, l.size, l.map { it.ad }.toSet().size)
    }
}
