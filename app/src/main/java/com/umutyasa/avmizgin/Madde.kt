package com.umutyasa.avmizgin

import java.util.Locale

// Madde numarası, metni ve dipnotlarıyla ilgili kurallar. Ekran kodu içermez; app/src/test altında bütün kanunlarla sınanır.

private fun isaretMi(c: Char) = c == '\u202f' || c == '¹' || c == '²' || c == '³' || c == '⁰' || c in '⁴'..'⁹'

/** Dipnot işaretleri (¹²³) çıkarılmış metin. Arama, özet, kopyalama ve paylaşma bunu kullanır. */
fun isaretsiz(t: String): String = if (t.none(::isaretMi)) t else t.filterNot(::isaretMi)

private val ONEKLI = Regex("(Ek Geçici|Geçici|Ek|Mükerrer)( .+)?")

/** Numarasıyla değil adıyla anılan ekler: "1 Sayılı Cetvel" (VUK), "1 Sayılı Liste" (KTK). */
private fun ekMi(no: String) = no.endsWith("Cetvel") || no.endsWith("Liste")

/** "Geçici 3" -> "Geçici Madde 3"; "5711:Geçici 3", 5711 sayılı değişiklik kanununun kendi geçici maddesidir. */
fun maddeEtiket(no: String): String {
    if (':' in no) return no.substringBefore(':') + " s.K. " + maddeEtiket(no.substringAfter(':'))
    ONEKLI.matchEntire(no)?.let { return it.groupValues[1] + " Madde" + it.groupValues[2] }
    return if (no.first().isDigit() && !ekMi(no)) "Madde $no" else no
}

/** Madde listesindeki kutucuğa sığan kısa numara. */
fun maddeKisa(no: String): String = no.substringBefore(" (").replace(':', ' ')
    .replace("Ek Geçici", "EG-").replace("Geçici", "G-").replace("Ek ", "Ek-").replace("Mükerrer ", "M-").replace("- ", "-").removeSuffix("-")
    .replace(" Sayılı Cetvel", ". Cetvel").replace(" Sayılı Liste", ". Liste").replace("Başlangıç", "Baş.")

/** Kanun kısaltmasının yanına yazılan biçim: "TCK m.81", "HMK Geçici 3". */
fun maddeAnilis(no: String): String = if (no.first().isDigit() && ':' !in no && !ekMi(no)) "m.$no" else no.replace(":", " s.K. ")

/**
 * Maddenin ilgili kararları için Yargıtay'a yazılacak söz. Kanun adı ve madde ayrı ayrı tırnaklanır: kararda ikisi de birebir geçmelidir
 * ("Kat Mülkiyeti Kanunu 3. madde" tırnaksızken 121.569, böyle 555 karar buluyor).
 */
fun ictihatSorgusu(kanun: String, no: String): String {
    val ad = "\"" + (if (kanun.endsWith("Anayasası")) "Anayasa" else kanun) + "\""
    return when {
        ':' in no || ekMi(no) || no == "Başlangıç" || no.endsWith(")") -> ad
        else -> "$ad \"${no.substringBefore('-').replaceFirstChar { it.lowercase(java.util.Locale("tr", "TR")) }}" + (if (no.last().isDigit()) "." else "") + " maddesi\""
    }
}

/** Üst çubuğa sığan biçim: "Madde 341", "Mükerrer 298", "5711 s.K. Geçici 3". */
fun ustBaslik(no: String): String = maddeAnilis(no).replace("m.", "Madde ")

/** Kopyalanan ve paylaşılan metin. */
fun paylasMetni(m: Madde, kisa: String): String =
    "$kisa ${maddeEtiket(m.maddeNo)}" + (if (m.baslik.isNotBlank()) " - ${m.baslik}" else "") + "\n\n" + isaretsiz(m.metin)

/**
 * Sürüm 64 ve öncesinde yanlış numarayla duran maddeler: (kanun, eski numara) -> doğru numara.
 * Not ve favoriler, güncellemede ve eski yedek açılırken bununla yerine taşınır.
 */
val TASINAN_MADDE: Map<Pair<String, String>, String> = mapOf(
    ("KMK" to "Geçici 3") to "5711:Geçici 3", ("AVUKATLIK" to "32") to "32-33", ("IMK" to "11") to "11-16",
    ("VUK" to "53") to "53-55", ("VUK" to "56") to "56-62", ("VUK" to "380") to "380-412",
)

private val NUMARA = Regex("(?:ek|geçici|ekgeçici|mükerrer)?\\d+[a-zçğıöşü]?")

/** Bir kanunun madde numaraları. Yazılan ya da metinde geçen numaranın hangi maddede olduğunu bulur. */
class MaddeDizini(val nolar: List<String>) {
    private val anahtarlar = nolar.map(::anahtar)
    private val tam = HashMap<String, Int>()
    private val yalin = HashMap<String, Int>() // Türkçe harf kullanmadan yazılan "309/u" için
    private val aralik = ArrayList<Triple<Int, Int, Int>>() // "53-55" gibi tek kayıtta duran maddeler

    init {
        anahtarlar.forEachIndexed { i, a ->
            tam.putIfAbsent(a, i)
            yalin.putIfAbsent(norm(a), i)
            val u = a.split('-').map { it.toIntOrNull() }
            if (u.size == 2) aralik += Triple(u[0] ?: return@forEachIndexed, u[1] ?: return@forEachIndexed, i)
        }
    }

    /** Maddenin sırası; yoksa -1. "54", 53-55 tek kayıtsa onu bulur. */
    fun bul(no: String): Int = anahtar(no).let { a -> tam[a] ?: aralikta(a)?.third ?: -1 }

    /** Elle yazılan numara için: kanunda öyle bir madde yoksa ve tek bir değişiklik kanununda varsa onu da bulur. */
    fun ara(yazilan: String): Int {
        val a = yazilandan(yazilan)
        if (a.isEmpty()) return -1
        return tam[a] ?: aralikta(a)?.third ?: yalin[norm(a)] ?: nolar.indices.filter { ':' in nolar[it] && anahtarlar[it].substringAfter(':') == a }.singleOrNull() ?: -1
    }

    /** Madde listesini yazılan numaraya göre süzer: "29" 29, 290 ve Mükerrer 298'i, "geçici 1" yalnız geçici maddeleri bulur. Yazılan numara değilse null. */
    fun suz(yazilan: String): Set<Int>? {
        val a = yazilandan(yazilan)
        if (!NUMARA.matches(a)) return null
        val oneksiz = a.first().isDigit()
        return nolar.indices.filterTo(HashSet()) { i ->
            val k = anahtarlar[i].substringAfter(':')
            norm(if (oneksiz) k.trimStart { !it.isDigit() } else k).startsWith(norm(a))
        } + listOfNotNull(aralikta(a)?.third)
    }

    private fun aralikta(a: String) = a.toIntOrNull()?.let { n -> aralik.firstOrNull { n in it.first..it.second } }

    companion object {
        private val TR = Locale("tr", "TR")

        /** "Geçici Madde 3", "geçici 3" ve "GEÇİCİ 3" aynı anahtara iner; "309/ı" ile "309/i" ayrı kalır. */
        fun anahtar(no: String): String = no.lowercase(TR).replace("madde", "").filter { it.isLetterOrDigit() || it == '-' || it == ':' }

        /** Elle yazılanda "md. 5", "m.5", "mük. 298" ve "gecici 3" de tanınır. */
        private fun yazilandan(y: String): String {
            val a = anahtar(y.trim().lowercase(TR).removePrefix("md").removePrefix("m."))
            val onek = a.takeWhile { !it.isDigit() }
            return when (norm(onek)) { "gecici" -> "geçici"; "ekgecici" -> "ekgeçici"; "mukerrer", "muk" -> "mükerrer"; else -> onek } + a.substring(onek.length)
        }
    }
}
