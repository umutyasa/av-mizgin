package com.umutyasa.avmizgin

import java.time.LocalDate

// Künye çözümleme ve karar özeti temizliği. Ekran kodu içermez; app/src/ortakTest altında sınanır.
// Kalıplar norm() çıktısında aranır: küçük harf, Türkçe harfsiz, uzunluğu aslıyla aynı.

/** @param daire künyede yazan dairenin norm() biçimi: "12. hukuk dairesi", "ceza genel kurulu" */
class Kunye(val esas: Pair<Int, Int>?, val karar: Pair<Int, Int>?, val kalan: String, val daire: String? = null)

// 2020/1234 ve Genel Kurul yazımı 2017/20-2873, 2017/(13)3-1449
private val NUMARA = Regex("""(?<![0-9/])([0-9]{4})\s*/\s*(?:\(?[0-9]{1,2}\)?\s*[0-9]{0,2}\s*-\s*)?([0-9]{1,7})(?![0-9/]|\s*/)""")
private val ONDE = Regex("""(?:^|[^a-z0-9])(esas|karar|e|k)\s*\.?\s*(?:no|numarasi|sayisi|sayili)?\s*[.:]*\s*$""")
private val ARKADA = Regex("""^\s*(?:sayili\s+)?(esas|karar|e|k)(?![a-z0-9])\s*(?:no|sayili)?\s*\.?""")
private val DAIRE = Regex("""(?<![0-9])([0-9]{1,2})\s*\.?\s*(?:(hd|hukuk dairesi)|cd|ceza dairesi)(?![a-z])""")
private val KURUL = Regex("""(?<![a-z])(?:y?(h|c)gk|(hukuk|ceza) genel kurulu)(?![a-z])""")

private fun daireBul(n: String): String? =
    KURUL.find(n)?.let { (if (it.groupValues[1] == "h" || it.groupValues[2] == "hukuk") "hukuk" else "ceza") + " genel kurulu" }
        ?: DAIRE.find(n)?.let { "${it.groupValues[1].toInt()}. ${if (it.groupValues[2].isNotEmpty()) "hukuk" else "ceza"} dairesi" }

/** Daire listesindeki ad ("(Kapatılan)14. Hukuk Dairesi") künyede yazan daire mi? */
fun daireUyar(ad: String, daire: String): Boolean = norm(ad).replace("(kapatilan)", "").trim() == daire

private val KUNYE_DOLGUSU = listOf(
    Regex("""(?:(?<![a-z])t\s*[.:]\s*)?(?<![0-9])[0-9]{1,2}[./][0-9]{1,2}[./][0-9]{4}(?![0-9])(?:\s*t(?![a-z])\.?)?"""),   // karar tarihi
    Regex("""(?<![0-9])[0-9]{1,2}\s*\.?\s*(?:hd|cd|hukuk dairesi|ceza dairesi)(?![a-z])\s*\.?"""),
    Regex("""(?<![a-z])(?:y?hgk|y?cgk|hukuk genel kurulu|ceza genel kurulu|yargitay|kapatilan|sayili|tarihli|tarih|esas|karar|karari|ve|no)(?![a-z])"""),
    Regex("""(?<![a-z0-9])[tek]\s*[.:](?![a-z])"""),
    Regex("""[.,;:()–—-]+(?=\s|$)"""),
    Regex("""(?:^|(?<=\s))[.,;:()–—-]+"""),
)

/**
 * Künyeyi esas ve karar numarasına ayırır, kalan metni arama kelimesi olarak bırakır.
 * İşaret numaranın önünde de olabilir ("E. 2020/1234 K. 2021/567"), arkasında da ("2020/1234 E., 2021/567 K.").
 * İşaretsiz iki numarada ilki esas, ikincisi karar sayılır.
 */
fun kunyeAyir(q: String): Kunye {
    var metin = q
    var n = norm(q)
    val sonYil = LocalDate.now().year + 1
    val nolar = NUMARA.findAll(n).filter { it.groupValues[1].toInt() in 1950..sonYil }.toList()
    if (nolar.isEmpty()) return Kunye(null, null, q)

    val ondekiler = nolar.map { m -> ONDE.find(n.substring(0, m.range.first)) }
    val arkadakiler = nolar.map { m -> ARKADA.find(n.substring(m.range.last + 1)) }
    val isaretOnde = ondekiler.first() != null

    fun bosalt(r: IntRange) {
        val b = " ".repeat(r.last - r.first + 1)
        metin = metin.replaceRange(r, b)
        n = n.replaceRange(r, b)
    }

    val daire = daireBul(n)
    var esas: Pair<Int, Int>? = null
    var karar: Pair<Int, Int>? = null
    nolar.forEachIndexed { i, m ->
        val no = m.groupValues[1].toInt() to m.groupValues[2].toInt()
        val on = if (isaretOnde) ondekiler[i] else null
        val arka = if (isaretOnde) null else arkadakiler[i]
        when ((on ?: arka)?.groupValues?.get(1)?.first()) {
            'e' -> if (esas == null) esas = no
            'k' -> if (karar == null) karar = no
            else -> if (esas == null) esas = no else if (karar == null) karar = no
        }
        val bas = on?.groups?.get(1)?.range?.first ?: m.range.first
        val son = arka?.let { m.range.last + 1 + it.range.last } ?: m.range.last
        bosalt(bas..son)
    }
    for (re in KUNYE_DOLGUSU) while (true) bosalt(re.find(n)?.range ?: break)
    val kalan = metin.replace(Regex("\\s+"), " ").trim()

    // İşaretsiz tek numara başka kelimelerin arasındaysa künye değil, arama metnidir.
    val isaretVar = ondekiler.any { it != null } || arkadakiler.any { it != null }
    if (!isaretVar && nolar.size == 1 && kalan.isNotEmpty()) return Kunye(null, null, q)
    return Kunye(esas, karar, kalan, daire)
}

/** Karar metninde sarıyla işaretlenecek kelime kökleri; künye numaraları ve işaretleri dışarıda kalır. */
fun aramaKokleri(q: String): List<String> {
    val metin = kunyeAyir(q).kalan
    return IFADE.findAll(metin).map { ifadeKoku(it.groupValues[1]) }.filter { it.isNotEmpty() }.toList() +
        norm(IFADE.replace(metin, " ")).split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.map { kok(it) }
}

private val IFADE = Regex("[\"“”„]([^\"“”„]+)[\"“”„]")

/** Yalnız tırnaklı ifadelerden oluşan aramanın tırnaksız, daha geniş hâli; tırnak yoksa null. */
fun genisSorgu(q: String): String? =
    if (IFADE.replace(q, "").isBlank() && IFADE.containsMatchIn(q)) IFADE.replace(q, "$1").trim() else null

/** Yargıtay'ın özet metnindeki sarı işaretler, temizlik sırasında kaybolmasın diye bu karakterlerle taşınır. */
const val VURGU_AC = '\uE000'
const val VURGU_KAPA = '\uE001'

private val VARLIK = Regex("&(#[xX]?[0-9a-fA-F]+|[a-zA-Z]+);")
private val ADLI_VARLIK = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
    "rsquo" to "’", "lsquo" to "‘", "rdquo" to "”", "ldquo" to "“", "ndash" to "–", "mdash" to "—", "hellip" to "…",
    "ccedil" to "ç", "Ccedil" to "Ç", "ouml" to "ö", "Ouml" to "Ö", "uuml" to "ü", "Uuml" to "Ü",
    "acirc" to "â", "icirc" to "î", "ucirc" to "û",
)

fun htmlVarlikCoz(s: String): String = VARLIK.replace(s) { m ->
    val v = m.groupValues[1]
    val kod = when {
        v.startsWith("#x") || v.startsWith("#X") -> v.drop(2).toIntOrNull(16)
        v.startsWith("#") -> v.drop(1).toIntOrNull()
        else -> null
    }
    if (kod != null && kod in 1..0xFFFF) kod.toChar().toString() else ADLI_VARLIK[v] ?: m.value
}

/** Özet metnindeki yarım kalmış HTML parçalarını ve etiketleri temizler, sarı işaretleri korur. */
fun temizSnippet(ham: String): String {
    var t = ham.replace("<em>", VURGU_AC.toString(), true).replace("</em>", VURGU_KAPA.toString(), true)
    val gt = t.indexOf('>')
    val lt = t.indexOf('<')
    if (gt >= 0 && (lt < 0 || gt < lt)) t = t.substring(gt + 1)
    t = t.replace(Regex("<[^>]*>"), " ")
    val son = t.lastIndexOf('<')
    if (son >= 0 && t.indexOf('>', son) < 0) t = t.substring(0, son)
    return htmlVarlikCoz(t).replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()
}

// ---------- Karar metni ----------

/** @param ilk paragrafın başı; değilse çok uzun paragrafın, cümle sonundan bölünmüş devamıdır */
class Parca(val metin: String, val ilk: Boolean)

/** Kararı çizilecek parçalara böler. Metinden harf eksilmez; yalnız boş satırlar ve satır uçlarındaki boşluklar gider. */
fun parcala(metin: String, enUzun: Int): List<Parca> = buildList {
    for (p in metin.split('\n').map { it.trim() }.filter { it.isNotEmpty() }) {
        var bas = 0
        while (p.length - bas > enUzun) {
            val sinir = p.lastIndexOf(". ", bas + enUzun).takeIf { it > bas + enUzun / 3 } ?: p.lastIndexOf(' ', bas + enUzun).takeIf { it > bas } ?: (bas + enUzun)
            val son = minOf(sinir + 1, p.length)
            add(Parca(p.substring(bas, son).trim(), bas == 0))
            bas = son
        }
        if (bas < p.length) add(Parca(p.substring(bas).trim(), bas == 0))
    }
}
