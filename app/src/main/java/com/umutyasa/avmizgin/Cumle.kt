package com.umutyasa.avmizgin

import kotlin.math.ln

/**
 * Cümle gibi yazılan aramayı kavramlara çevirir: "patronum maaşımı ödemiyor" -> isveren, ucret, ode, ode! (ödememe).
 * [DURUMLAR] ile [TERIMLER] de aynı kavramlara çevrilir; ortak kavramı çok olan durumun maddeleri öne çıkar.
 * Kelimeler norm() biçimindedir. Hukuki sonuç doğurmaz, yalnız yol gösterir.
 */
object Cumle {
    private const val I = "[iu]"
    private const val A = "[ae]"
    private const val AD = "(?:l${A}r)?(?:$I?m$I?z?|$I?n$I?z?|s?$I|l${A}r$I)?(?:n?${I}n|[yn]?$I|[yn]?$A|n?[dt]${A}n?|y?l$A|n?c$A)?(?:ki)?(?:y?(?:d$I|s$A|m${I}s|ken))?(?:[dt]${I}r)?(?:l${A}r)?(?:y?${I}[mz]|s${I}n(?:${I}z)?)?"
    private const val CATI = "(?:$I?l|$I?n|[dt]${I}r|$I?t|$I?s){0,2}"
    private const val ZAMAN = "(?:$I?yor|[dt]$I|m${I}s|y?${A}c$A[kg]|[aeiu]?r|z|s$A|m${A}l$I|y?$A|m${A}kt$A)"
    private const val FIIL = "$CATI(?:y?${A}bil|y?$A(?=m))?(?:m[aeiu])?$ZAMAN{0,3}(?:y?${I}[mz]|[mnk]|s${I}n(?:${I}z)?|n${I}z|l${A}r)?(?:[dt]$I|s$A)?[mnk]?"
    private const val ORTAC = "$CATI(?:y?${A}bil|y?$A(?=m))?(?:m[aeiu])?(?:y?${A}n|[dt]$I[kg]|y?${A}c$A[kg]|m$A|m${A}k|y?${I}p|y?${A}r${A}k|y?${I}nc$A|r?ken|m${A}d${A}n|y?${I}s)$AD"
    private val AD_EKI = Regex(AD)
    private val FIIL_EKI = Regex("$FIIL|$ORTAC")
    private val OLUMSUZ = Regex("$CATI(?:y?$A)?(?:m${I}yor|m${A}z|m${A}d$I|m${A}y$A[nc]|m${A}m$A|m${A}d${A}n|m${A}s$A|m${A}m${I}s).*")

    /** Kök -> kavramlar. Sonu "-" olan kökler fiildir. */
    private val adlar = HashMap<String, List<String>>()
    private val fiiller = HashMap<String, List<String>>()
    private val kaliplar: List<Pair<Regex, String>>
    private val bos: Set<String>

    init {
        val k = ArrayList<Pair<Regex, String>>()
        for (s in SOZLUK.lines()) {
            if (':' !in s) continue
            val kavram = s.substringBefore(':').trim().split(' ')
            for (w in s.substringAfter(':').trim().split(' ')) if (w.isNotEmpty()) {
                if (w.endsWith("-")) fiiller[w.dropLast(1)] = kavram else adlar[w] = kavram
            }
        }
        for (s in KALIPLAR.lines()) if ("=>" in s) k += Regex("(?<![a-z])(?:" + s.substringBefore("=>").trim() + ")") to " " + s.substringAfter("=>").trim() + " "
        kaliplar = k
        bos = BOS.split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()
    }

    /** Bir kelimenin kökü ve kavramları; sözlükte yoksa null. En uzun kök kazanır: "kiracım" kira değil kiracıdır. */
    private fun bul(w: String): List<String>? {
        for (i in w.length downTo 2) {
            val kok = w.substring(0, i); val ek = w.substring(i)
            val kokler = if (ek.isEmpty()) listOf(kok) else when (kok.last()) { 'g' -> listOf(kok, kok.dropLast(1) + "k"); 'b' -> listOf(kok, kok.dropLast(1) + "p"); 'd' -> listOf(kok, kok.dropLast(1) + "t"); else -> listOf(kok) }
            for (x in kokler) {
                adlar[x]?.let { if (ek.isEmpty() || AD_EKI.matches(ek)) return it }
                if (x == kok || kok.last() == 'd') fiiller[x]?.let { if (ek.isEmpty() || FIIL_EKI.matches(ek)) return if (OLUMSUZ.matches(ek)) it + it.map { c -> "$c!" } else it }
            }
        }
        return null
    }

    private val OLDU = Regex("(?<![\\p{L}])öl(?!ünceye)(?:dü(?!r)|en|ün|ür|müş|ü(?!\\p{L})|üm(?=ü|den|ün))\\p{L}*")

    /** norm() "öldü" ile "oldu"yu aynı yazar; anlam karışmasın diye önce ayrılır. */
    fun hazirla(s: String): String = OLDU.replace(s.lowercase(java.util.Locale("tr"))) { if (it.value == "ölü") "olu" else "vefat" }

    private val AYIR = Regex("[^a-z0-9]+")

    /** Gündelik sözlükte var mı. Varsa yazım yanlışı sayılmaz: "patron" kanunlarda geçmese de "patent" değildir. */
    fun tanir(w: String) = w in bos || bul(w) != null

    /** Sözün kavramları. Sözlükte olmayan kelime "?kelime" olarak kalır, boş sözler ("nasıl", "ne yapmalıyım") atılır. */
    internal fun coz(n: String): Set<String> {
        var s = " " + AYIR.replace(n, " ").trim() + " "
        val l = LinkedHashSet<String>()
        for ((r, c) in kaliplar) if (r.containsMatchIn(s)) { s = r.replace(s, " "); c.trim().split(' ').forEach { l += it } }
        for (w in s.split(' ')) {
            if (w.length < 2 || w in bos) continue
            val b = bul(w)
            if (b != null) { b.forEach { if (it[0] != '-') l += it } }
            else if (w.length >= 3 && w[0].isLetter()) l += "?" + w
        }
        // Bağlam: kiracının çıkması tahliyedir, işçinin çıkarılması fesih, ortağın çıkması ayrılma.
        if ("cik" in l || "tasin" in l || ("istifa" in l && "kiraci" in l)) {
            if (l.any { it == "kiraci" || it == "kiralayan" || it == "kira" || it == "otur" || it == "ev" }) { l -= "cik"; l -= "tasin"; l -= "istifa"; l += "tahliye" }
            else if (l.any { it == "isci" || it == "isveren" || it == "is" }) { l -= "cik"; l += "fesih" }
        }
        if ("otur" in l && "tahliye" in l) l += "kiraci"
        if ("kaybol" in l && YAKINLAR.any { it in l }) { l -= "kaybol"; l += "olum" }
        return l
    }

    /** Söylenmese de anlaşılan kavramlar: ev sahibi varsa kiracı da vardır. Tek adımdır, zincirlenmez. */
    private fun imalar(q: Set<String>): Set<String> = q.flatMapTo(HashSet()) { IMA[it].orEmpty() }.apply { removeAll(q) }

    private class Durum(val kavram: Set<String>, val maddeler: List<Pair<String, String>>)

    private val durumlar: List<Durum> by lazy {
        val d = DURUMLAR.lines().filter { '=' in it }.map { s ->
            s.substringBefore('=').split(',').map { it.trim() } to s.substringAfter('=').split(',').map { x -> x.trim().substringBefore(' ') to x.trim().substringAfter(' ') }
        }
        (d + TERIMLER).flatMap { (adlar, m) -> adlar.map { a -> Durum(coz(norm(hazirla(a))).mapTo(LinkedHashSet()) { if (it[0] == '?') "?" + kok(it.drop(1)) else it }, m) } }.filter { it.kavram.isNotEmpty() }
    }

    /** Sözlükte olmayan arama kelimesi, durumlarda geçen en uzun ortak köküne bağlanır: "bahçeme" -> "bahçe". */
    private fun bagla(k: String): String {
        if (k[0] != '?') return k
        for (i in k.length downTo 5) k.substring(0, i).let { if (it in agirlik) return it }
        return k.take(4).takeIf { it in agirlik && AD_EKI.matches(k.drop(4)) } ?: k
    }

    private val agirlik: Map<String, Double> by lazy {
        val say = HashMap<String, Int>()
        for (d in durumlar) for (k in d.kavram) say[k] = (say[k] ?: 0) + 1
        say.mapValues { (k, v) -> (if (k.endsWith("!")) 0.6 else 1.0) * ln(1.0 + durumlar.size / (v + 3.0)) }
    }

    /**
     * Cümleye uyan maddeler, 0-1 arası puanla. Durumun bütün kavramları cümlede olmalı ya da ağırlıkça çoğu;
     * cümlenin karşılanmayan kavramı çoksa puan düşer.
     */
    fun maddeler(n: String): Map<Pair<String, String>, Double> {
        val q = coz(n).mapTo(LinkedHashSet(), ::bagla)
        val toplam = q.sumOf { agirlik[it] ?: BILINMEYEN }
        if (toplam == 0.0) return emptyMap()
        val ima = imalar(q)
        val sonuc = HashMap<Pair<String, String>, Double>()
        for (d in durumlar) {
            val ortak = d.kavram.sumOf { if (it in q) agirlik.getValue(it) else 0.0 }
            if (ortak == 0.0) continue
            val t = (ortak + IMA_PAYI * d.kavram.sumOf { if (it in ima) agirlik.getValue(it) else 0.0 }) / d.kavram.sumOf { agirlik.getValue(it) }
            if (t < ESIK) continue
            val p = t * t * t * (TABAN + (1 - TABAN) * ortak / toplam)
            d.maddeler.forEachIndexed { i, m -> val x = p * (1 - 0.04 * i); if (x > (sonuc[m] ?: 0.0)) sonuc[m] = x }
        }
        return sonuc
    }

    /** Cümlede geçen gündelik sözlerin kanundaki karşılıkları; metin aramasına eklenir. */
    fun kanunDili(n: String): List<String> = coz(n).mapNotNull { KANUN_DILI[it] }.flatten().distinct()

    private val YAKINLAR = listOf("baba", "anne", "es", "cocuk", "kardes", "yakin")
    private const val BILINMEYEN = 1.2
    private const val IMA_PAYI = 0.85
    private const val ESIK = 0.68
    private const val TABAN = 0.12
}
