package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DilekceTest {
    @Test fun icra_basligi_bir_kez_yazilir() {
        val icra = SABLONLAR.first { "icra" in it.ad }
        for (m in listOf("Ankara 5. İcra Müdürlüğü", "Ankara 5. İcra Dairesi", "Ankara 5. icra müd.", "ANKARA 5. İCRA MÜDÜRLÜĞÜ", "Ankara 5.", "Ankara 5. İcra")) {
            val ilk = doldur(icra, Dosya(muvekkil = "A", mahkeme = m), 0).lineSequence().first()
            assertEquals(m, "ANKARA 5. İCRA MÜDÜRLÜĞÜ'NE", ilk)
        }
        assertTrue(doldur(icra, Dosya(muvekkil = "A"), 0).startsWith("………"))
    }

    @Test fun butun_sablonlarda_yer_tutucu_kalmaz() {
        val d = Dosya(muvekkil = "Ayşe Yılmaz", karsiTaraf = "B Ltd.", mahkeme = "İzmir 2. Asliye Hukuk Mahkemesi", esas = "2026/12", konu = "Alacak")
        for (s in SABLONLAR) for (sifat in 0..1) {
            val t = doldur(s, d, sifat)
            assertFalse(s.ad, Regex("\\{[A-Z]+\\}").containsMatchIn(t))
            assertTrue(s.ad, "Ayşe Yılmaz" in t)
        }
    }
}
