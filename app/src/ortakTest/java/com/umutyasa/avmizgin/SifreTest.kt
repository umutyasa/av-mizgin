package com.umutyasa.avmizgin

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.random.Random

class SifreTest {
    private val parola = "Çok Gizli İş 42"
    private fun veri(n: Int) = Random(n).nextBytes(n)
    private fun kapat(v: ByteArray, p: String = parola, tekrar: Int = 1000): ByteArray =
        ByteArrayOutputStream().also { o -> SifreliYaz(o, p, tekrar).use { it.write(v) } }.toByteArray()
    private fun ac(b: ByteArray, p: String = parola) = SifreliOku(ByteArrayInputStream(b), p).use { it.readBytes() }
    private inline fun <reified T : IOException> hataBekle(ad: String, f: () -> Unit) {
        try { f() } catch (e: IOException) { assertTrue("$ad: $e", e is T); return }
        fail("$ad: hata bekleniyordu")
    }

    @Test fun her_boyda_geri_acilir() {
        for (n in listOf(0, 1, 65_535, 65_536, 65_537, 131_072, 200_001)) assertArrayEquals("$n bayt", veri(n), ac(kapat(veri(n))))
    }

    @Test fun parca_parca_yazilan_ayni_sonucu_verir() {
        val v = veri(150_000)
        val o = ByteArrayOutputStream()
        SifreliYaz(o, parola, 1000).use { s -> v.toList().chunked(777).forEach { s.write(it.toByteArray()) } }
        assertArrayEquals(v, ac(o.toByteArray()))
    }

    // Asıl tekrar sayısıyla: telefonun şifreleme kitaplığı bu yöntemi tanıyor mu, süre katlanılır mı?
    @Test fun asil_ayarla_acilir() {
        val v = veri(70_000)
        val b = System.nanoTime()
        val o = ByteArrayOutputStream()
        SifreliYaz(o, parola).use { it.write(v) }
        assertArrayEquals(v, ac(o.toByteArray()))
        val ms = (System.nanoTime() - b) / 1_000_000
        println("ŞİFRELEME: kapat ve aç $ms ms")
        assertTrue("$ms ms sürdü", ms < 60_000)
    }

    @Test fun yanlis_parola_acmaz() {
        for (p in listOf("", "çok gizli iş 42", "$parola ")) hataBekle<ParolaYanlis>(p) { ac(kapat(veri(100)), p) }
    }

    @Test fun ayni_harfin_iki_yazimi_ayni_paroladir() {
        assertArrayEquals(veri(10), ac(kapat(veri(10), "\u00fczüm\u0130"), "u\u0308zu\u0308mI\u0307"))
    }

    @Test fun yarim_dosya_fark_edilir() {
        val b = kapat(veri(200_000))
        // Tam parça sınırından kesilse de: 36 bayt başlık + parça başına 65.552 bayt.
        for (n in listOf(b.size - 1, 36 + 2 * 65_552, 36 + 65_552, 36 + 65_552 + 5)) hataBekle<IOException>("$n bayt") { ac(b.copyOf(n)) }
        hataBekle<YedekBozuk>("yalnız imza") { ac(b.copyOf(20)) }
    }

    @Test fun degistirilen_dosya_fark_edilir() {
        val b = kapat(veri(200_000))
        for (i in listOf(14, 30, 40, 70_000, b.size - 1)) {
            val c = b.copyOf(); c[i] = (c[i] + 1).toByte()
            hataBekle<IOException>("$i. bayt") { ac(c) }
        }
        // İki parçanın yeri değiştirilirse
        val c = b.copyOf(); val p = 65_552
        b.copyInto(c, 36, 36 + p, 36 + 2 * p); b.copyInto(c, 36 + p, 36, 36 + p)
        hataBekle<IOException>("yer değişimi") { ac(c) }
        hataBekle<IOException>("sona ekleme") { ac(b + ByteArray(50)) }
    }

    @Test fun yabanci_dosya_reddedilir() {
        hataBekle<YedekDegil>("json") { ac("{\"a\":1}".toByteArray()) }
        hataBekle<YedekDegil>("boş") { ac(ByteArray(0)) }
        val yeni = kapat(veri(10)).also { it[8] = 3 }
        hataBekle<YedekDegil>("yeni biçim") { ac(yeni) }
        assertTrue(parolaliYedekMi(kapat(veri(1)).copyOf(8)))
        assertFalse(parolaliYedekMi("{\"surum\"".toByteArray()))
    }

    @Test fun ayni_veri_iki_kez_ayni_dosyayi_vermez() {
        assertFalse(kapat(veri(50)).contentEquals(kapat(veri(50))))
        assertEquals(36 + 50 + 16, kapat(veri(50)).size)
    }
}
