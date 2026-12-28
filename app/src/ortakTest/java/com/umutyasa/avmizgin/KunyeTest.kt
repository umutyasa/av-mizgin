package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KunyeTest {
    private val e = 2020 to 1234
    private val k = 2021 to 567

    private fun bekle(q: String, esas: Pair<Int, Int>?, karar: Pair<Int, Int>?, kalan: String = "") {
        val s = kunyeAyir(q)
        assertEquals("$q esas", esas, s.esas)
        assertEquals("$q karar", karar, s.karar)
        assertEquals("$q kalan", kalan, s.kalan)
    }

    @Test fun yaygin_yazimlar() = listOf(
        "2020/1234 E. 2021/567 K.", "2020/1234 E., 2021/567 K.", "2020/1234 E, 2021/567 K", "2020/1234 Esas 2021/567 Karar",
        "2020/1234 esas, 2021/567 karar", "2020/1234 Esas ve 2021/567 Karar sayılı", "E. 2020/1234 K. 2021/567", "E.2020/1234, K.2021/567",
        "E: 2020/1234 K: 2021/567", "Esas: 2020/1234 Karar: 2021/567", "Esas No: 2020/1234 - Karar No: 2021/567",
        "Esas no 2020/1234, karar no 2021/567", "E. No: 2020/1234, K. No: 2021/567", "K. 2021/567, E. 2020/1234",
        "2020/1234, 2021/567", "2020/1234 2021/567", "2020/1234-2021/567", "2020 / 1234 E. 2021 / 567 K.",
        "12. HD., E. 2020/1234, K. 2021/567, T. 05.02.2021", "Yargıtay 12. Hukuk Dairesi 2020/1234 E., 2021/567 K.",
        "Yargıtay 12. HD 05.02.2021 T., 2020/1234 E., 2021/567 K.", "3. HD 2020/1234 E. 2021/567 K.",
    ).forEach { bekle(it, e, k) }

    @Test fun tek_numara() {
        bekle("2020/1234", e, null)
        bekle("2020/1234 E.", e, null)
        bekle("E. 2020/1234", e, null)
        bekle("2021/567 K.", null, k)
        bekle("K. 2021/567", null, k)
        bekle("karar no: 2021/567", null, k)
        bekle("12. HD 2020/1234", e, null)
    }

    @Test fun kunyedeki_daire() {
        for ((q, d) in listOf(
            "12. HD 2020/1234" to "12. hukuk dairesi", "Yargıtay 3. Ceza Dairesi 2020/1234 E." to "3. ceza dairesi", "9 CD., E. 2020/1234" to "9. ceza dairesi",
            "HGK 2017/20-2873 E., 2017/1449 K." to "hukuk genel kurulu", "Ceza Genel Kurulu 2018/1-161 E." to "ceza genel kurulu", "2020/1234 E." to null, "12. hukuk dairesi kira" to null,
        )) assertEquals(q, d, kunyeAyir(q).daire)
        assertTrue(daireUyar("(Kapatılan)14. Hukuk Dairesi", "14. hukuk dairesi")); assertTrue(daireUyar("(Kapatılan) 13. Hukuk Dairesi", "13. hukuk dairesi"))
        assertTrue(!daireUyar("12. Hukuk Dairesi", "2. hukuk dairesi")); assertTrue(!daireUyar("12. Ceza Dairesi", "12. hukuk dairesi"))
    }

    @Test fun genel_kurul_yazimi() {
        bekle("HGK 2017/20-2873 E., 2017/1449 K.", 2017 to 2873, 2017 to 1449)
        bekle("CGK 2018/1-161 E., 2020/243 K.", 2018 to 161, 2020 to 243)
        bekle("E. 2017/(13)3-1500 K. 2019/77", 2017 to 1500, 2019 to 77)
    }

    @Test fun kunye_disi_metin_korunur() {
        bekle("kira tahliye 2020/1234 E. 2021/567 K.", e, k, "kira tahliye")
        for (q in listOf("kira tahliye", "tck 81", "tck 142/2", "5237/53", "4857 sayılı", "boşanma 2020/1234 sonrası", "99999999999/88888888888", "2020/99999999999")) {
            val s = kunyeAyir(q)
            assertNull(q, s.esas); assertNull(q, s.karar); assertEquals(q, s.kalan)
        }
    }

    @Test fun ozet_temizligi_sariyi_korur() {
        assertEquals(
            "Davacının ${VURGU_AC}kira${VURGU_KAPA} bedeli & faizi",
            temizSnippet("size:12pt\">Davacının <em>kira</em> bedeli &amp; <b>faizi</b><p style=\"mar"),
        )
        assertEquals("düz metin", temizSnippet("düz&nbsp;metin"))
        assertEquals("“ifade” ç", temizSnippet("&ldquo;ifade&rdquo; &#231;"))
        assertTrue(temizSnippet("<em>a</em> <em>b</em>").count { it == VURGU_AC } == 2)
    }

    @Test fun uzun_karar_harf_kaybetmeden_bolunur() {
        val cumle = "Davacı vekili, müvekkilinin alacağının ödenmediğini ileri sürmüştür. "
        val metin = "MAHKEMESİ : Ankara\n\n  " + cumle.repeat(400).trim() + "\n" + "a".repeat(7_000) + "\nSONUÇ: Bozulmasına."
        val l = parcala(metin, 3_000)
        assertTrue(l.all { it.metin.isNotEmpty() && it.metin.length <= 3_001 })
        assertEquals(4, l.count { it.ilk })
        fun yalin(s: String) = s.filterNot { it.isWhitespace() }
        assertEquals(yalin(metin), yalin(l.joinToString("") { it.metin }))
        // Bölünme cümle sonunda olur.
        assertTrue(l.filter { it.metin.startsWith("Davacı") }.let { it.size > 5 && it.all { p -> p.metin.endsWith(".") } })
        assertEquals(listOf("a", "b"), parcala("a\n \nb\n", Int.MAX_VALUE).map { it.metin })
        assertTrue(parcala(" \n", 10).isEmpty())
    }
}
