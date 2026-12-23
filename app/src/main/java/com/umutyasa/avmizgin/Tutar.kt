package com.umutyasa.avmizgin

import java.util.Locale
import kotlin.math.roundToLong

// Para tutarlarının okunması ve yazılması. Ekran kodu içermez; app/src/test altında sınanır.

private val TR_TUTAR = Locale("tr", "TR")

/**
 * Türkçe yazılmış tutarı okur: "1500,50", "1.500,50", "1.500" ve klavyede virgül yoksa "1500.50".
 * Kuruş iki haneden uzunsa ya da yazım belirsizse null döner; yanlış tutar kaydetmektense kabul etmez.
 */
fun tutarAl(s: String): Double? {
    val t = s.trim().replace(" ", "").removeSuffix("₺").removeSuffix("TL")
    if (t.isEmpty() || t.any { !it.isDigit() && it != '.' && it != ',' }) return null
    val tam: String
    val kurus: String
    when {
        t.count { it == ',' } > 1 -> return null
        ',' in t -> {
            tam = t.substringBefore(',')
            kurus = t.substringAfter(',')
            if (!binlikDogru(tam)) return null
        }
        t.count { it == '.' } == 1 && t.substringAfter('.').length in 0..2 -> {
            tam = t.substringBefore('.')
            kurus = t.substringAfter('.')
        }
        else -> {
            tam = t
            kurus = ""
            if (!binlikDogru(tam)) return null
        }
    }
    if (kurus.length > 2 || kurus.any { !it.isDigit() }) return null
    val lira = tam.replace(".", "").ifEmpty { "0" }
    if (lira.length > 12) return null
    return (lira.toLong() * 100 + kurus.padEnd(2, '0').toLong()) / 100.0
}

private fun binlikDogru(s: String): Boolean {
    if ('.' !in s) return true
    val p = s.split('.')
    return p.first().length in 1..3 && !p.first().startsWith("0") && p.drop(1).all { it.length == 3 }
}

/** Yazarken yalnız rakam, nokta ve virgül bırakır. */
fun tutarFiltre(s: String): String = s.filter { it.isDigit() || it == '.' || it == ',' }.take(18)

/** Ekranda gösterim: kuruş varsa "1.500,50 ₺", yoksa "1.500 ₺". */
fun tutarYaz(x: Double): String {
    val kurus = (x * 100).roundToLong()
    return String.format(TR_TUTAR, if (kurus % 100 == 0L) "%,.0f ₺" else "%,.2f ₺", kurus / 100.0)
}

/** Düzenleme alanına konacak yazım: "1500" ya da "1500,50". */
fun tutarDuzenle(x: Double): String {
    val kurus = (x * 100).roundToLong()
    return if (kurus % 100 == 0L) (kurus / 100).toString() else String.format(TR_TUTAR, "%d,%02d", kurus / 100, kurus % 100)
}
