package com.umutyasa.avmizgin

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// Düz metinden Word (.docx) belgesi. .docx, içinde birkaç XML dosyası bulunan bir zip'tir; kütüphane gerekmez. app/src/ortakTest altında sınanır.

private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
private const val PAKET = "http://schemas.openxmlformats.org/package/2006"
private const val BELGE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val BAS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
const val WORD_TURU = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

/** XML 1.0'ın kabul etmediği denetim karakterleri atılır; biri bile Word'ün belgeyi "bozuk" saymasına yeter. */
private fun kacis(s: String) = buildString {
    for (c in s) when {
        c == '&' -> append("&amp;"); c == '<' -> append("&lt;"); c == '>' -> append("&gt;")
        c == '\t' || c >= ' ' && c != '\uFFFE' && c != '\uFFFF' -> append(c)
    }
}

private fun parca(s: String, kalin: Boolean = false) = if (s.isEmpty()) "" else "<w:r>${if (kalin) "<w:rPr><w:b/></w:rPr>" else ""}<w:t xml:space=\"preserve\">${kacis(s)}</w:t></w:r>"
private fun paragraf(hiza: String, icerik: String, ek: String = "") = "<w:p><w:pPr>$ek<w:jc w:val=\"$hiza\"/></w:pPr>$icerik</w:p>"

/** "DAVACI : Ayşe", "SONUÇ VE İSTEM : ...": büyük harfli etiket kalın yazılır. */
private val ETIKET = Regex("^([A-ZÇĞİÖŞÜÂÎÛ][A-ZÇĞİÖŞÜÂÎÛ0-9 .,'’()/-]{2,60}?)( ?: ?)(.*)$")
private val MADDE_IMI = Regex("^(?:\\d{1,2}[.)]|-) ")

/** @param dilekce ilk bölüm ortalanır, sondaki imza satırları sağa yaslanır */
fun wordBelgesi(metin: String, dilekce: Boolean): ByteArray {
    val satirlar = metin.replace("\r", "").trim('\n').split('\n').map { it.trimEnd() }
    val basSonu = if (dilekce) satirlar.indexOfFirst { it.isBlank() }.let { if (it < 0) 0 else it } else 1
    // İmza: son boş satırdan sonraki kısa satırlar.
    val imza = if (!dilekce) satirlar.size else satirlar.indexOfLast { it.isBlank() }.let { i -> if (i > basSonu && satirlar.drop(i + 1).all { it.length <= 60 }) i + 1 else satirlar.size }
    val govde = satirlar.mapIndexed { i, s ->
        val e = ETIKET.find(s)
        when {
            s.isBlank() -> "<w:p/>"
            i < basSonu -> paragraf("center", parca(s, kalin = !s.startsWith("(")))
            i >= imza -> paragraf("right", parca(s))
            e != null -> paragraf("both", parca(e.groupValues[1] + e.groupValues[2], kalin = true) + parca(e.groupValues[3]))
            MADDE_IMI.containsMatchIn(s) -> paragraf("both", parca(s), "<w:ind w:left=\"360\" w:hanging=\"360\"/>")
            else -> paragraf("both", parca(s))
        }
    }.joinToString("")
    val cikis = ByteArrayOutputStream()
    ZipOutputStream(cikis).use { z ->
        fun yaz(ad: String, icerik: String) { z.putNextEntry(ZipEntry(ad)); z.write((BAS + icerik).toByteArray()); z.closeEntry() }
        yaz(
            "[Content_Types].xml",
            "<Types xmlns=\"$PAKET/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Override PartName=\"/word/document.xml\" ContentType=\"$WORD_TURU.main+xml\"/>" +
                "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/></Types>",
        )
        yaz("_rels/.rels", "<Relationships xmlns=\"$PAKET/relationships\"><Relationship Id=\"rId1\" Type=\"$BELGE/officeDocument\" Target=\"word/document.xml\"/></Relationships>")
        yaz("word/_rels/document.xml.rels", "<Relationships xmlns=\"$PAKET/relationships\"><Relationship Id=\"rId1\" Type=\"$BELGE/styles\" Target=\"styles.xml\"/></Relationships>")
        // 24 yarım punto = 12 punto; 240 = tek satır aralığı
        yaz(
            "word/styles.xml",
            "<w:styles xmlns:w=\"$W\"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii=\"Times New Roman\" w:hAnsi=\"Times New Roman\" w:cs=\"Times New Roman\" w:eastAsia=\"Times New Roman\"/>" +
                "<w:sz w:val=\"24\"/><w:szCs w:val=\"24\"/><w:lang w:val=\"tr-TR\"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after=\"60\" w:line=\"300\" w:lineRule=\"auto\"/></w:pPr></w:pPrDefault></w:docDefaults>" +
                "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/></w:style></w:styles>",
        )
        // A4, kenarlar 2,5 cm
        yaz("word/document.xml", "<w:document xmlns:w=\"$W\"><w:body>$govde<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1417\" w:right=\"1417\" w:bottom=\"1417\" w:left=\"1417\" w:header=\"708\" w:footer=\"708\" w:gutter=\"0\"/></w:sectPr></w:body></w:document>")
    }
    return cikis.toByteArray()
}
