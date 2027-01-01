package com.umutyasa.avmizgin

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

// Dosyadaki tarihler ve dosya listesinin düzeni. Ekran ve telefon işi içermez; app/src/ortakTest altında sınanır.

// ---------- Hatırlatma günleri ----------

/** Hatırlatmanın olaydan kaç gün önce geleceği; kayıtta "7,1" biçiminde durur, boş ise hatırlatma yoktur. */
val ONCE_SECENEK = listOf(7 to "1 hafta önce", 3 to "3 gün önce", 1 to "1 gün önce", 0 to "Aynı gün")

fun onceOku(s: String): List<Int> = s.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 0..365 }.distinct().sortedDescending()
fun onceYaz(l: Collection<Int>): String = l.distinct().sortedDescending().joinToString(",")

/** Bildirim metninin başındaki söz. */
fun gunSozu(kalan: Int): String = when (kalan) { 0 -> "Bugün"; 1 -> "Yarın"; else -> "$kalan gün sonra" }

private val SOZ = Regex("^(?:Bugün|Yarın|\\d+ gün sonra) ")
/** Geç gösterilen hatırlatmada söz bugüne göre düzeltilir. */
fun sozuYenile(metin: String, kalan: Int): String = metin.replaceFirst(SOZ, gunSozu(kalan) + " ")

/**
 * Hatırlatmaların geleceği anlar: seçilen günlerin 09.00'u, geçmişte kalanlar atlanır.
 * Seçilenlerin hepsi geçmişse ve daha önce hiç gösterilmediyse olayın günü 09.00 denenir.
 */
fun hatirlatmaAnlari(gun: LocalDate, onceler: List<Int>, simdi: LocalDateTime, gosterildi: Boolean = false): List<Pair<Int, LocalDateTime>> {
    val l = onceler.distinct().sortedDescending().map { it to gun.minusDays(it.toLong()).atTime(9, 0) }.filter { it.second.isAfter(simdi) }
    if (l.isNotEmpty() || onceler.isEmpty() || gosterildi) return l
    return listOf(0 to gun.atTime(9, 0)).filter { it.second.isAfter(simdi) }
}

// ---------- Yaklaşan işler ----------

fun gunu(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

fun kalanYaz(gun: LocalDate, bugun: LocalDate): String {
    val k = ChronoUnit.DAYS.between(bugun, gun)
    return when { k == 0L -> "Bugün"; k == 1L -> "Yarın"; k > 0 -> "$k gün kaldı"; else -> "${-k} gün geçti" }
}

/** Dosyanın tarihli bir işi: duruşma, hesaplanmış süre ya da kullanıcının yazdığı iş. @param ms duruşmanın saati; ötekilerde 0 */
data class Yaklasan(val dosyaId: Long, val gun: LocalDate, val ms: Long, val baslik: String, val tur: Int) {
    companion object { const val DURUSMA = 0; const val SURE = 1; const val IS = 2 }
}

/** Açık dosyaların gelecek duruşmaları ile bitmemiş işleri, en yakını önce. Günü geçtiği hâlde bitmemiş iş de durur. */
fun yaklasanlar(durusmalar: List<Durusma>, gorevler: List<Gorev>, acik: Set<Long>, simdi: Long): List<Yaklasan> =
    (durusmalar.filter { it.zaman >= simdi && it.dosyaId in acik }.map { Yaklasan(it.dosyaId, gunu(it.zaman), it.zaman, it.aciklama, Yaklasan.DURUSMA) } +
        gorevler.filter { !it.bitti && it.gun > 0 && it.dosyaId in acik }.map { Yaklasan(it.dosyaId, LocalDate.ofEpochDay(it.gun), 0, it.baslik, if (it.sure) Yaklasan.SURE else Yaklasan.IS) })
        .sortedWith(compareBy({ it.gun }, { it.ms }))

// ---------- Dosya listesi ----------

enum class DosyaSira(val ad: String) { YENI("En yeni"), AD("Müvekkil adı"), TARIH("Yaklaşan tarih"), BAKIYE("Kalan bakiye") }
enum class DosyaSuzgec(val ad: String) { HEPSI("Hepsi"), ACIK("Açık"), KAPALI("Kapalı"), BORCLU("Bakiyesi olan") }

/** Kapanan dosya her sıralamada altta kalır. @param sonraki dosya numarası -> en yakın işin günü */
fun dosyaSirala(
    dosyalar: List<Dosya>, ara: String, suzgec: DosyaSuzgec, sira: DosyaSira, bakiye: Map<Long, Bakiye>, sonraki: Map<Long, LocalDate>,
): List<Dosya> {
    val sozler = norm(ara).split(' ').filter { it.isNotEmpty() }
    val rakam = ara.filter(Char::isDigit)
    fun uyar(d: Dosya): Boolean {
        val m = norm("${d.muvekkil} ${d.karsiTaraf} ${d.mahkeme} ${d.esas} ${d.konu} ${d.notlar} ${d.eposta}")
        return sozler.all { it in m } || (rakam.length >= 4 && rakam in d.telefon.filter(Char::isDigit))
    }
    val l = dosyalar.filter {
        uyar(it) && when (suzgec) {
            DosyaSuzgec.HEPSI -> true
            DosyaSuzgec.ACIK -> !it.kapali
            DosyaSuzgec.KAPALI -> it.kapali
            DosyaSuzgec.BORCLU -> (bakiye[it.id]?.kalan ?: 0L) > 0
        }
    }
    val duzen: Comparator<Dosya> = when (sira) {
        DosyaSira.YENI -> compareByDescending { it.eklenme }
        DosyaSira.AD -> compareBy(java.text.Collator.getInstance(java.util.Locale("tr", "TR"))) { it.muvekkil }
        DosyaSira.TARIH -> compareBy { sonraki[it.id] ?: LocalDate.MAX }
        DosyaSira.BAKIYE -> compareByDescending { bakiye[it.id]?.kalan ?: 0L }
    }
    return l.sortedWith(compareBy<Dosya> { it.kapali }.then(duzen))
}

/** WhatsApp'ın istediği biçim: ülke koduyla, yalnız rakam. Türkiye numarası başında 0 ile de yazılır. Anlaşılmayan numarada null. */
fun uluslararasi(telefon: String): String? {
    val r = telefon.filter(Char::isDigit)
    return when {
        telefon.trim().startsWith("+") || r.startsWith("00") -> r.removePrefix("00").takeIf { it.length in 8..15 }
        r.length == 10 -> "90$r"
        r.length == 11 && r.startsWith("0") -> "90" + r.drop(1)
        r.length == 12 && r.startsWith("90") -> r
        else -> null
    }
}
