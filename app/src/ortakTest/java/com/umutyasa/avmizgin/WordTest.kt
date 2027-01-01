package com.umutyasa.avmizgin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class WordTest {
    private fun parcalar(b: ByteArray): Map<String, String> = ZipInputStream(ByteArrayInputStream(b)).use { z -> generateSequence { z.nextEntry }.associate { it.name to z.readBytes().toString(Charsets.UTF_8) } }
    private fun paragraflar(xml: String): List<String> {
        val d = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray()))
        return d.getElementsByTagName("w:p").let { n -> (0 until n.length).map { n.item(it).textContent } }
    }

    @Test fun her_sablon_eksiksiz_word_belgesi_olur() {
        for (s in SABLONLAR) {
            val metin = doldur(s, Dosya(muvekkil = "Ayşe & <Yılmaz> \"Ltd.\"", karsiTaraf = "Mehmet\u0001 Öz", mahkeme = "Ankara 5. İş Mahkemesi", esas = "2026/1"), 0)
            val p = parcalar(wordBelgesi(metin, dilekce = true))
            assertEquals(setOf("[Content_Types].xml", "_rels/.rels", "word/_rels/document.xml.rels", "word/styles.xml", "word/document.xml"), p.keys)
            p.values.forEach { DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(it.toByteArray())) }
            assertEquals(s.ad, metin.replace("\u0001", "").split('\n').map { it.trimEnd() }, paragraflar(p.getValue("word/document.xml")))
        }
    }

    @Test fun dilekcenin_basi_ortada_imzasi_sagda() {
        val x = parcalar(wordBelgesi("ANKARA 5. İŞ MAHKEMESİ SAYIN HÂKİMLİĞİ'NE\n\nDAVALI : Ayşe\n1. Açıklama\n\nSONUÇ : Davanın reddi.\n\nVekili Av. Zeynep", true)).getValue("word/document.xml")
        fun hiza(yazi: String) = Regex("<w:p>(?:(?!</w:p>).)*?w:jc w:val=\"(\\w+)\"(?:(?!</w:p>).)*?$yazi").find(x)!!.groupValues[1]
        assertEquals(listOf("center", "both", "right"), listOf(hiza("ANKARA"), hiza("Ayşe"), hiza("Vekili Av")))
        assertTrue("<w:b/></w:rPr><w:t xml:space=\"preserve\">DAVALI : " in x)
        assertFalse("imza sayılmamalı", "val=\"right\"" in parcalar(wordBelgesi("BAŞLIK\n\nmetin\n\nson satır", false)).getValue("word/document.xml"))
    }

    @Test fun profil_bos_yerleri_doldurur() {
        val s = SABLONLAR.first { it.ad == "Cevap dilekçesi" }
        val d = Dosya(muvekkil = "Ayşe")
        val m = doldur(s, d, 1, Profil("Av. Zeynep Örnek", "Ankara Barosu", "1234", "Çankaya", "0312 000 00 00"))
        assertTrue(m, "VEKİLİ : Av. Zeynep Örnek\n(Ankara Barosu, Sicil No: 1234, Çankaya, 0312 000 00 00)\n" in m)
        assertTrue(m, m.endsWith("Davalı Vekili Av. Zeynep Örnek"))
        assertEquals(doldur(s, d, 1), doldur(s, d, 1, Profil(baro = "Ankara Barosu")))
    }

    @Test fun kaynak_kunyeleri() {
        val k = KararKayit("k", "Hukuk Genel Kurulu", "2024/1", "2025/2", "05.02.2025", "", "", "", "", 1)
        assertEquals("Yargıtay Hukuk Genel Kurulu'nun 05.02.2025 tarihli, 2024/1 E., 2025/2 K. sayılı kararı", kararKunyesi(k))
        assertEquals("Yargıtay 3. Hukuk Dairesi'nin kararı", kararKunyesi(k.copy(daire = "3. Hukuk Dairesi", esas = "", karar = "", tarih = "")))
        assertEquals("TBK m.49 (Genel olarak):\n“Kusurlu ve hukuka aykırı bir fiille zarar veren öder.”\n", maddeAlintisi(Madde(1, "TBK", "", "49", "Genel olarak", "Kusurlu ve hukuka aykırı¹² bir fiille zarar veren öder.")))
    }

    @Test fun eklenen_kaynak_yaziya_bitismez() {
        val s = "SAYIN HÂKİMLİĞİ'NE\n\nAÇIKLAMALAR :\n1. ……\n2. ……"
        val (a, i) = araya(s, ilkEkYeri(s), "HMK m.127")
        assertEquals("SAYIN HÂKİMLİĞİ'NE\n\nAÇIKLAMALAR :\n1. HMK m.127 ……\n2. ……", a)
        assertEquals("SAYIN HÂKİMLİĞİ'NE\n\nAÇIKLAMALAR :\n1. HMK m.127 TBK m.49 ……\n2. ……", araya(a, i, "TBK m.49").first)
        assertEquals("gereği HMK m.127.", araya("gereği.", 6, "HMK m.127").first)
        assertEquals("(HMK m.127)", araya("()", 1, "HMK m.127").first)
        assertEquals("son satır", 9, ilkEkYeri("başka bir"))
        assertEquals("HMK m.127" to 9, araya("", 0, "HMK m.127"))
    }
}
