package com.umutyasa.avmizgin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration

private const val SIRA = "(?:inci|ıncı|nci|ncı|uncu|üncü|ncu|ncü)"
private val ATIF_DIS = Regex("(\\d{4}) sayılı[^.;()]{3,90}?(\\d+)\\s*$SIRA\\s+madde")
private val ATIF_IC = Regex("(\\d+)\\s*$SIRA\\s+madde")

/** Metindeki madde atıflarını dokunulabilir hale getirir. Hedef: "KOD|NO". */
fun atifli(p: String, vurgu: List<String>, kod: String, renk: Color = Altin): AnnotatedString {
    val b = AnnotatedString.Builder(vurgula(p, vurgu))
    val kullanilan = mutableListOf<IntRange>()
    fun ekle(r: IntRange, hedef: String) {
        if (kullanilan.any { it.first <= r.last && r.first <= it.last }) return
        kullanilan += r
        b.addStyle(SpanStyle(color = renk, textDecoration = TextDecoration.Underline), r.first, r.last + 1)
        b.addStringAnnotation("atif", hedef, r.first, r.last + 1)
    }
    val tum = GRUPLAR.flatMap { it.kanunlar }
    ATIF_DIS.findAll(p).forEach { m ->
        val k = tum.firstOrNull { it.no == m.groupValues[1] }
        if (k != null) ekle(m.range, k.kod + "|" + m.groupValues[2])
    }
    ATIF_IC.findAll(p).forEach { m ->
        val once = p.substring(maxOf(0, m.range.first - 80), m.range.first)
        val baskaKanun = once.contains("Kanun") || once.contains("sayılı") || once.contains("Anayasa")
        if (!baskaKanun) ekle(m.range, kod + "|" + m.groupValues[1])
    }
    return b.toAnnotatedString()
}
