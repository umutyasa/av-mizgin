package com.umutyasa.avmizgin

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

// Para tutarlarının okunması, yazılması, dosya bakiyesi ve hesap dökümü. Bütün tutarlar kuruştur (Long). Ekran kodu içermez; app/src/ortakTest altında sınanır.

private val TR_TUTAR = Locale("tr", "TR")

/**
 * Türkçe yazılmış tutarı okur: "1500,50", "1.500,50", "1.500" ve klavyede virgül yoksa "1500.50".
 * Kuruş iki haneden uzunsa ya da yazım belirsizse null döner; yanlış tutar kaydetmektense kabul etmez.
 */
fun tutarAl(s: String): Long? {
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
    return lira.toLong() * 100 + kurus.padEnd(2, '0').toLong()
}

private fun binlikDogru(s: String): Boolean {
    if ('.' !in s) return true
    val p = s.split('.')
    return p.first().length in 1..3 && !p.first().startsWith("0") && p.drop(1).all { it.length == 3 }
}

/** Yazarken yalnız rakam, nokta ve virgül bırakır. */
fun tutarFiltre(s: String): String = s.filter { it.isDigit() || it == '.' || it == ',' }.take(18)

/** Ekranda gösterim: kuruş varsa "1.500,50 ₺", yoksa "1.500 ₺". */
fun tutarYaz(kurus: Long): String =
    String.format(TR_TUTAR, "%,d", kurus / 100) + (if (kurus % 100 == 0L) "" else String.format(TR_TUTAR, ",%02d", kurus % 100)) + " ₺"

/** Düzenleme alanına konacak yazım: "1500" ya da "1500,50". */
fun tutarDuzenle(kurus: Long): String =
    if (kurus % 100 == 0L) (kurus / 100).toString() else String.format(TR_TUTAR, "%d,%02d", kurus / 100, kurus % 100)

/** Sürüm 70 ve öncesinin lira olarak yazılmış tutarı; veritabanı geçişi ([M8_9]) ile aynı yuvarlar. */
fun lirayiKurusa(lira: Double): Long = (lira * 100).roundToLong()

/** Bir dosyanın para durumu. */
data class Bakiye(val ucret: Long = 0, val masraf: Long = 0, val tahsilat: Long = 0) {
    /** Ücret de masraf da girilmemişse, ödeme alınmış olsa bile borç ya da fazla ödeme söylenemez. */
    val ucretYok: Boolean get() = ucret + masraf == 0L
    val kalan: Long get() = maxOf(0L, ucret + masraf - tahsilat)
    val fazla: Long get() = if (ucretYok) 0L else maxOf(0L, tahsilat - ucret - masraf)
}

/** Dosya numarası -> bakiye. Toplamlar bakiyelerin kendisinden alınır; bir müvekkilin fazla ödemesi ötekinin borcunu azaltmaz. */
fun bakiyeler(dosyalar: List<Dosya>, masraflar: List<Masraf>, tahsilatlar: List<Tahsilat>): Map<Long, Bakiye> {
    val m = HashMap<Long, Long>()
    val t = HashMap<Long, Long>()
    for (x in masraflar) m[x.dosyaId] = (m[x.dosyaId] ?: 0L) + x.tutar
    for (x in tahsilatlar) t[x.dosyaId] = (t[x.dosyaId] ?: 0L) + x.tutar
    return dosyalar.associate { it.id to Bakiye(it.ucret, m[it.id] ?: 0L, t[it.id] ?: 0L) }
}

private val DOKUM_GUNU = DateTimeFormatter.ofPattern("d MMM yyyy", TR_TUTAR)
private fun dokumGunu(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DOKUM_GUNU)

/** Müvekkile gönderilecek hesap dökümü. */
fun hesapDokumu(d: Dosya, masraflar: List<Masraf>, tahsilatlar: List<Tahsilat>): String = buildString {
    val b = Bakiye(d.ucret, masraflar.sumOf { it.tutar }, tahsilatlar.sumOf { it.tutar })
    append("HESAP DÖKÜMÜ\n").append(d.muvekkil).append("\n")
    val dosya = listOf(d.mahkeme, d.esas).filter { it.isNotBlank() }.joinToString(" ")
    if (dosya.isNotBlank()) append(dosya).append("\n")
    append("\nVekâlet ücreti: ").append(tutarYaz(d.ucret)).append("\n")
    if (masraflar.isNotEmpty()) {
        append("\nMasraflar:\n")
        masraflar.sortedBy { it.zaman }.forEach { append("- ${dokumGunu(it.zaman)} ${tutarYaz(it.tutar)} ${it.aciklama}".trimEnd()).append("\n") }
        append("Masraf toplamı: ").append(tutarYaz(b.masraf)).append("\n")
    }
    if (tahsilatlar.isNotEmpty()) {
        append("\nÖdemeler:\n")
        tahsilatlar.sortedBy { it.zaman }.forEach { append("- ${dokumGunu(it.zaman)} ${tutarYaz(it.tutar)} ${it.aciklama}".trimEnd()).append("\n") }
        append("Ödenen toplam: ").append(tutarYaz(b.tahsilat)).append("\n")
    }
    append("\n").append(
        if (b.fazla > 0) "FAZLA ÖDEME: ${tutarYaz(b.fazla)}"
        else if (b.ucretYok) "KALAN BAKİYE: Ücret girilmedi"
        else "KALAN BAKİYE: " + if (b.kalan > 0) tutarYaz(b.kalan) else "Yok (tamamı ödendi)"
    )
}
