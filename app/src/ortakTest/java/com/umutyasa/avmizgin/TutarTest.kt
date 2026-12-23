package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TutarTest {
    private fun al(s: String, x: Double) = assertEquals(s, x, tutarAl(s)!!, 0.0)

    @Test fun kuruslu_ve_binlikli_yazimlar() {
        al("1500", 1500.0); al("1500,50", 1500.5); al("1.500,50", 1500.5); al("1.500", 1500.0)
        al("1500.50", 1500.5); al("12.5", 12.5); al("1.250.000,75", 1_250_000.75); al("1.250.000", 1_250_000.0)
        al(" 750 ₺", 750.0); al("0,05", 0.05); al(",5", 0.5); al("1500,", 1500.0)
    }

    @Test fun belirsiz_yazim_kabul_edilmez() {
        listOf("", "abc", "1,500", "1,5,0", "1.50.00", "15.0000", "1500,505", "0.500", "-5", "1.5000,20").forEach { assertNull(it, tutarAl(it)) }
    }

    @Test fun gosterim() {
        assertEquals("1.500 ₺", tutarYaz(1500.0))
        assertEquals("1.500,50 ₺", tutarYaz(1500.5))
        assertEquals("0,05 ₺", tutarYaz(0.05))
        assertEquals("1.250.000,75 ₺", tutarYaz(1_250_000.75))
        // 0,1 + 0,2 gibi toplamlarda kuruş kayması görünmez
        assertEquals("0,30 ₺", tutarYaz(0.1 + 0.2))
    }

    @Test fun duzenlemeye_acilan_tutar_ayni_kalir() {
        listOf(1500.0, 1500.5, 0.05, 999_999.99, 1_250_000.0).forEach { assertEquals(it, tutarAl(tutarDuzenle(it))!!, 0.0) }
    }

    @Test fun filtre() = assertEquals("1.500,50", tutarFiltre("1.500,50 ₺a"))
}
