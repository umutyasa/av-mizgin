package com.umutyasa.avmizgin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import java.util.Locale
import java.util.TreeMap
import kotlin.math.ln
import kotlin.math.min

data class Paket(val sonuc: List<Madde>, val oneri: String?, val ilgili: List<String>, val vurgu: List<String>)

private val TRL = Locale("tr", "TR")
private val TIRNAK = Regex("[\"“”„]([^\"“”„]+)[\"“”„]")
private val SAYI = Regex("(?:(ek gecici|gecici|ek|mukerrer|muk)\\.?\\s+(?:madde\\s+)?)?(\\d+(?:/[a-z])?)")
private val DURAK = setOf(
    "ve", "bir", "ile", "icin", "bu", "da", "de", "mi", "mu", "ne", "nasil", "olan", "gibi", "ama",
    "veya", "ya", "en", "cok", "her", "o", "su", "ki", "ise", "olarak", "hangi", "kadar", "madde", "md", "m",
)
private val KANUN_TOKEN = mapOf(
    "tck" to "TCK", "cmk" to "CMK", "tmk" to "TMK", "tbk" to "TBK", "hmk" to "HMK",
    "iik" to "IIK", "isk" to "ISK", "anayasa" to "ANAYASA", "ttk" to "TTK", "tebligat" to "TEBLIGAT", "sgk" to "SGK", "imk" to "IMK", "infaz" to "INFAZ", "cgtik" to "INFAZ", "arabuluculuk" to "ARABULUCULUK", "vuk" to "VUK", "avukatlik" to "AVUKATLIK", "kmk" to "KMK", "iyuk" to "IYUK", "tkhk" to "TUKETICI", "kvkk" to "KVKK",
)

// Halk dilindeki ifade -> kanundaki terim
private val ES = mapOf(
    "cinayet" to listOf("kasten öldürme"),
    "adam oldur" to listOf("kasten öldürme"),
    "dolandir" to listOf("hile", "aldatma"),
    "darp" to listOf("yaralama"),
    "dovme" to listOf("yaralama"),
    "kovul" to listOf("fesih", "ihbar"),
    "isten cikar" to listOf("fesih", "ihbar"),
    "ise iade" to listOf("feshin geçersizliği"),
    "kira artis" to listOf("kira bedeli"),
    "ev sahibi" to listOf("kiraya veren"),
    "vasiyet" to listOf("ölüme bağlı tasarruf"),
    "tapu" to listOf("taşınmaz", "tescil"),
    "gozalti" to listOf("yakalama"),
    "maas" to listOf("ücret"),
    "fazla mesai" to listOf("fazla çalışma"),
    "mobbing" to listOf("kişiliğin korunması"),
    "senet" to listOf("bono", "kambiyo"),
    "kefil" to listOf("kefalet"),
    "bosanma" to listOf("evlilik birliğinin sarsılması"),
    "tecavuz" to listOf("cinsel saldırı"),
    "cocuk" to listOf("küçük"),
)

/**
 * Metindeki kelimeleri (harf dizilerini) sırayla verir. Bilerek Regex değil: Android'de Regex.findAll her kelimede
 * bütün metni yeniden kopyalar; kanunların dizini kurulurken bu 2,8 GB kopya demekti ve 32 bit telefonda uygulamayı kapatıyordu.
 */
private inline fun kelimeler(s: String, f: (bas: Int, kelime: String) -> Unit) {
    var i = 0
    while (i < s.length) {
        if (!s[i].isLetter()) { i++; continue }
        val b = i
        while (i < s.length && s[i].isLetter()) i++
        f(b, s.substring(b, i))
    }
}

private fun kelimeListesi(s: String): List<String> = ArrayList<String>().also { l -> kelimeler(s) { _, k -> l += k } }

/** Uzunluğu değişmez: Türkçe harfleri ASCII'ye ve küçüğe çevirir. */
fun norm(s: String): String {
    val sb = StringBuilder(s.length)
    for (c in s) {
        sb.append(
            when (val l = c.lowercaseChar()) {
                'ç' -> 'c'; 'ğ' -> 'g'; 'ı' -> 'i'; 'ö' -> 'o'; 'ş' -> 's'; 'ü' -> 'u'
                'â' -> 'a'; 'î' -> 'i'; 'û' -> 'u'; 'İ' -> 'i'
                else -> l
            }
        )
    }
    return sb.toString()
}

/** Ek almış kelimeleri yakalamak için kaba kök (ör. öldürme, öldüren -> oldur). */
fun kok(t: String): String {
    val n = t.length
    val k = when { n <= 4 -> n; n <= 6 -> n - 1; else -> min(n - 2, 6) }
    return t.take(k)
}

private class Gonderi(val i: Int, var baslik: Int, var metin: Int)
private class Kel(val orijinal: String) { val g = ArrayList<Gonderi>() }

class Indeks(private val liste: List<Madde>) {
    private val sozluk = TreeMap<String, Kel>()
    private val metinN: List<String> = liste.map { norm(isaretsiz(it.metin)) }
    private val n = liste.size

    init {
        liste.forEachIndexed { i, m -> ekle(i, m.baslik, true); ekle(i, m.ust, false); ekle(i, m.metin, false) }
    }

    private fun ekle(i: Int, s: String, baslik: Boolean) {
        kelimeler(s) { _, k ->
            val w = norm(k)
            if (w.length < 2) return@kelimeler
            val kel = sozluk.getOrPut(w) { Kel(k.lowercase(TRL)) }
            var g = kel.g.lastOrNull()
            if (g == null || g.i != i) { g = Gonderi(i, 0, 0); kel.g.add(g) }
            if (baslik) g.baslik++ else g.metin++
        }
    }

    private fun onek(p: String): Collection<Kel> = sozluk.subMap(p, true, p + '\uffff', false).values

    private fun mesafe(a: String, b: String): Int {
        var onceki = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val simdi = IntArray(b.length + 1)
            simdi[0] = i
            for (j in 1..b.length) {
                val m = if (a[i - 1] == b[j - 1]) 0 else 1
                simdi[j] = min(min(simdi[j - 1] + 1, onceki[j] + 1), onceki[j - 1] + m)
            }
            onceki = simdi
        }
        return onceki[b.length]
    }

    /** Yazım hatası: sözlükte en yakın kelimeler. */
    private fun bulanik(t: String): List<String> {
        val sinir = if (t.length >= 7) 2 else 1
        val adaylar = ArrayList<Triple<String, Int, Int>>()
        for ((w, k) in sozluk) {
            if (kotlin.math.abs(w.length - t.length) > sinir) continue
            val d = mesafe(t, w)
            if (d <= sinir) adaylar.add(Triple(w, d, k.g.size))
        }
        return adaylar.sortedWith(compareBy({ it.second }, { -it.third })).take(3).map { it.first }
    }

    private val anahtarlar: List<String> by lazy { liste.map { norm(MaddeDizini.anahtar(it.maddeNo)) } }
    private val baslikN: List<String> by lazy { liste.map { norm(it.baslik) } }

    /** Tırnak içindeki ifadeler birebir (kelime sınırlı) aranır; tırnak dışı kelimeler normal aranır. */
    fun ara(q: String): Paket {
        val ifadeler = TIRNAK.findAll(q).map { norm(it.groupValues[1]).trim().replace(Regex("\\s+"), " ") }.filter { it.length >= 2 }.toList()
        if (ifadeler.isEmpty()) return araSerbest(q)
        val kalip = ifadeler.map { Regex("(?<![\\p{L}\\d])" + Regex.escape(it) + "(?![\\p{L}\\d])") }
        val eslesen = liste.indices.filter { i -> kalip.all { it.containsMatchIn(metinN[i]) || it.containsMatchIn(baslikN[i]) } }
        val serbest = TIRNAK.replace(q, " ")
        val vurgu = ifadeler.flatMap { f -> kelimeListesi(f) }.distinct()
        val toksVar = kelimeListesi(norm(serbest)).any { it.length >= 2 && it !in DURAK }
        val sonuc = if (toksVar) {
            val p = araSerbest(serbest)
            val set = eslesen.map { liste[it] }.toHashSet()
            return Paket(p.sonuc.filter { it in set }, null, emptyList(), (vurgu + p.vurgu).distinct())
        } else eslesen.sortedBy { i -> if (kalip.all { it.containsMatchIn(baslikN[i]) }) 0 else 1 }.take(100).map { liste[it] }
        return Paket(sonuc, null, emptyList(), vurgu)
    }

    private fun araSerbest(q: String): Paket {
        val qn = norm(q).trim()
        // "vuk mükerrer 298" önce Mükerrer 298'i, sonra 298'i getirir
        val sayilar = SAYI.findAll(qn).map { (it.groupValues[1].replace(Regex("^muk$"), "mukerrer") + it.groupValues[2]).filter(Char::isLetterOrDigit) to it.groupValues[2].replace("/", "") }.toList()
        val kanunlar = mutableSetOf<String>()
        var toks = kelimeListesi(qn).filter { it.length >= 2 && it !in DURAK }.distinct()
        if (sayilar.isNotEmpty()) toks = toks.filter { t -> KANUN_TOKEN[t]?.let { kanunlar += it; false } ?: true }
        if (toks.isEmpty() && sayilar.isEmpty()) return Paket(emptyList(), null, emptyList(), emptyList())

        val skor = HashMap<Int, Double>()
        val hit = HashMap<Int, Int>()
        val vurgu = LinkedHashSet<String>()
        val oneri = LinkedHashMap<String, String>()

        fun grup(kels: Collection<Kel>, agirlik: Double, say: Boolean) {
            val uni = HashMap<Int, Double>()
            for (k in kels) for (g in k.g) {
                val s = (if (g.baslik > 0) 3.0 else 0.0) + min(g.metin, 3).toDouble()
                uni[g.i] = (uni[g.i] ?: 0.0) + s
            }
            if (uni.isEmpty()) return
            val idf = ln(n.toDouble() / (uni.size + 1)) + 1.0
            for ((i, s) in uni) {
                skor[i] = (skor[i] ?: 0.0) + s * idf * agirlik
                if (say) hit[i] = (hit[i] ?: 0) + 1
            }
        }

        for (t in toks) {
            var kels: Collection<Kel> = onek(kok(t))
            if (kels.isNotEmpty()) vurgu += kok(t)
            else if (t.length >= 4) {
                val f = bulanik(t)
                if (f.isNotEmpty()) {
                    kels = f.map { sozluk.getValue(it) }
                    oneri[t] = sozluk.getValue(f.first()).orijinal
                    f.forEach { vurgu += kok(it) }
                }
            }
            grup(kels, 1.0, true)
        }

        val ilgili = mutableListOf<String>()
        for ((anahtar, ifadeler) in ES) {
            if (!qn.contains(anahtar)) continue
            for (f in ifadeler) {
                ilgili += f
                for (w in kelimeListesi(norm(f))) {
                    val ks = onek(kok(w))
                    if (ks.isNotEmpty()) { grup(ks, 0.6, false); vurgu += kok(w) }
                }
            }
        }

        val bonus = HashMap<Int, Double>()
        if (sayilar.isNotEmpty()) {
            val tam = sayilar.map { it.first }.toSet()
            val yalin = sayilar.map { it.second }.toSet()
            liste.forEachIndexed { i, m ->
                if (kanunlar.isEmpty() || m.kanunKodu in kanunlar) {
                    val a = anahtarlar[i]
                    val p = if (a in tam) 1.0 else if (a.trimStart { !it.isDigit() } in yalin) 0.5 else return@forEachIndexed
                    bonus[i] = p * if (kanunlar.isEmpty()) 20.0 else 80.0
                }
            }
        }
        if (toks.size >= 2) {
            val ifade = toks.joinToString(" ")
            for (i in skor.keys) if (metinN[i].contains(ifade)) bonus[i] = (bonus[i] ?: 0.0) + 6.0
        }

        val toplam = toks.size.coerceAtLeast(1)
        val tum = HashSet<Int>().apply { addAll(skor.keys); addAll(bonus.keys) }
        val sirali = tum.map { i ->
            val f = 0.35 + 0.65 * (hit[i] ?: 0) / toplam
            i to ((skor[i] ?: 0.0) * f * f + (bonus[i] ?: 0.0))
        }.sortedByDescending { it.second }.take(60).map { liste[it.first] }

        val oneriMetni = if (oneri.isEmpty()) null
        else StringBuilder(q).apply {
            var kayma = 0
            kelimeler(q) { b, k -> oneri[norm(k)]?.let { replace(b + kayma, b + kayma + k.length, it); kayma += it.length - k.length } }
        }.toString().takeIf { it != q }
        return Paket(sirali, oneriMetni, ilgili.distinct(), vurgu.toList())
    }
}

/** Metni aranan kelimenin etrafından kısaltır. */
fun parca(metin: String, stems: List<String>, uzunluk: Int = 170): String {
    if (metin.length <= uzunluk) return metin
    var yer = -1
    run { kelimeler(norm(metin)) { b, k -> if (stems.any { k.startsWith(it) }) { yer = b; return@run } } }
    if (yer < 0) return metin.take(uzunluk).trimEnd() + "…"
    var b = (yer - 50).coerceAtLeast(0)
    while (b > 0 && metin[b - 1] != ' ') b--
    val e = (b + uzunluk).coerceAtMost(metin.length)
    return (if (b > 0) "…" else "") + metin.substring(b, e).trim() + (if (e < metin.length) "…" else "")
}

/** Aranan kelimeleri sarıyla işaretler. */
fun vurgula(text: String, stems: List<String>): AnnotatedString = buildAnnotatedString {
    if (stems.isEmpty()) { append(text); return@buildAnnotatedString }
    var son = 0
    kelimeler(norm(text)) { b, k ->
        if (stems.any { k.startsWith(it) }) {
            append(text.substring(son, b))
            withStyle(SpanStyle(background = Color(0xFFFFE066), color = Color.Black)) { append(text.substring(b, b + k.length)) }
            son = b + k.length
        }
    }
    append(text.substring(son))
}
