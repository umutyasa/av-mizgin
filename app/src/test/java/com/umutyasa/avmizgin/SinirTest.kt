package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SinirTest {
    /** 2025, 2026 ve 2027 yeniden değerleme oranları, on binde. */
    private val oran = listOf(4393, 2549, 2783)

    @Test fun her_yilin_tutari_oranla_artar_bin_liranin_altindakiler_atilir() {
        for (s in SINIRLAR) {
            assertEquals(s.konu, oran.size + 1, s.tutar.size)
            for (i in oran.indices)
                assertEquals("${s.kod} ${s.maddeler} ${ILK_SINIR_YILI + i + 1}", s.tutar[i] * (10_000L + oran[i]) / 10_000 / 1000 * 1000, s.tutar[i + 1].toLong())
        }
    }

    @Test fun sinirin_maddesi_metinde_var_ve_lira_iceriyor() {
        for (s in SINIRLAR) for (n in s.maddeler) if (n != "201")
            assertTrue("${s.kod} $n", Regex("(?i)lira").containsMatchIn(Mevzuat.madde(s.kod, n).metin))
        assertEquals("İstinaf sınırı", sinirBul("HMK", "341")?.konu)
        assertEquals(null, sinirBul("HMK", "345"))
    }
}
