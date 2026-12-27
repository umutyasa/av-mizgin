package com.umutyasa.avmizgin

import java.io.File

/** Uygulamanın kanun verisini testler için okur. Dosyanın biçimi sabit olduğu için küçük bir JSON okuyucu yeterli. */
object Mevzuat {
    val liste: List<Madde> by lazy {
        var id = 0
        (JsonOku(File("src/main/assets/mevzuat.json").readText()).deger() as List<*>).flatMap { k ->
            k as Map<*, *>
            (k["maddeler"] as List<*>).map { m ->
                m as Map<*, *>
                Madde(++id, k["kod"] as String, k["ad"] as String, m["no"] as String, m["baslik"] as String, m["metin"] as String, m["ust"] as String? ?: "", m["dipnot"] as String? ?: "")
            }
        }
    }
    val indeks by lazy { Indeks(liste) }
    val dizin: Map<String, MaddeDizini> by lazy { liste.groupBy { it.kanunKodu }.mapValues { (_, l) -> MaddeDizini(l.map { it.maddeNo }) } }
    fun madde(kod: String, no: String): Madde = liste.first { it.kanunKodu == kod && it.maddeNo == no }
}

private class JsonOku(private val s: String) {
    private var i = 0
    private fun bosluk() { while (i < s.length && s[i].isWhitespace()) i++ }
    fun deger(): Any? {
        bosluk()
        return when (s[i]) {
            '[' -> { i++; val l = ArrayList<Any?>(); while (true) { bosluk(); if (s[i] == ']') { i++; break }; if (s[i] == ',') i++; l += deger() }; l }
            '{' -> { i++; val m = HashMap<String, Any?>(); while (true) { bosluk(); if (s[i] == '}') { i++; break }; if (s[i] == ',') { i++; bosluk() }; val k = metin(); bosluk(); i++; m[k] = deger() }; m }
            '"' -> metin()
            else -> { val b = i; while (i < s.length && s[i] !in ",]}\n ") i++; s.substring(b, i) }
        }
    }
    private fun metin(): String {
        val b = StringBuilder(); i++
        while (s[i] != '"') {
            if (s[i] == '\\') {
                i++
                when (val c = s[i]) { 'n' -> b.append('\n'); 't' -> b.append('\t'); 'r' -> b.append('\r'); 'u' -> { b.append(s.substring(i + 1, i + 5).toInt(16).toChar()); i += 4 }; else -> b.append(c) }
            } else b.append(s[i])
            i++
        }
        i++
        return b.toString()
    }
}
