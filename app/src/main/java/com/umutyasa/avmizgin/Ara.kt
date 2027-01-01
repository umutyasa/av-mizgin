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

/** @param kanunlar madde numarası verilmeden adı, kısaltması ya da numarası yazılan kanunların kodları */
data class Paket(val sonuc: List<Madde>, val oneri: String?, val ilgili: List<String>, val vurgu: List<String>, val kanunlar: List<String> = emptyList())

private val TRL = Locale("tr", "TR")
private val TIRNAK = Regex("[\"“”„]([^\"“”„]+)[\"“”„]")
/** "5 yıllık kiracı", "14 günde", "2. el": madde numarası değildir. Kanun adı yazıldıysa uygulanmaz ("tmk 124 yaş"). */
private val MIKTAR = Regex("(?<![\\d/])(?:\\d+\\.? ?(?:gun|ay|yil|yas|saat|hafta|dakika|kisi|tl|lira|bin|milyon|kez|kere|taksit|sene)(?!ri)[a-z]*|2\\.? el)(?![a-z])")
private val SAYI = Regex("(?:(ek gecici|gecici|ek|mukerrer|muk)\\.?\\s+(?:madde\\s+)?)?(\\d+(?:/[a-z](?![a-z]))?)")
/** "81/1", "142-2-b", "5.1" yazımlarında maddeden sonraki fıkra ve bent. */
private val FIKRA = Regex("(\\d+(?:/[a-z](?![a-z]))?+)(?:\\s?[/.,-]\\s?(?:\\d+|[a-z](?![a-z])))+")
private val DURAK = setOf(
    "ve", "bir", "ile", "icin", "bu", "da", "de", "mi", "mu", "ne", "nasil", "olan", "gibi", "ama",
    "veya", "ya", "en", "cok", "her", "o", "su", "ki", "ise", "olarak", "hangi", "kadar", "madde", "maddesi", "maddesinin", "md", "m",
    "sayili", "kanun", "kanunu", "kanunun", "kanununun", "fikra", "fikrasi", "bent", "bendi",
)
/**
 * Kanunların aramada tanınan yazımları. Sonu ">" ile biten kısa yazımlar ("iş 17", "medeni 166") yalnız ardından sayı gelirse
 * kanun adı sayılır; tek başına konu kelimesidir.
 */
private val KANUN_ADLARI: List<Pair<Regex, String>> = listOf(
    "ANAYASA" to "turkiye cumhuriyeti anayasasi|anayasa(?!\\s+mahkeme)|ay>|2709",
    "TCK" to "turk ceza kanunu|ceza kanunu|tck|ceza>|5237",
    "CMK" to "ceza muhakemesi kanunu|ceza muhakemeleri kanunu|cmk|ceza muhakemesi>|5271",
    "INFAZ" to "ceza ve guvenlik tedbirlerinin infazi hakkinda kanun|infaz kanunu|cgtihk|cgtik|infaz>|5275",
    "TMK" to "turk medeni kanunu|medeni kanun|medeni kanunu|tmk|mk>|medeni>|4721",
    "TBK" to "turk borclar kanunu|borclar kanunu|tbk|bk>|borclar>|6098",
    "KMK" to "kat mulkiyeti kanunu|kmk|kat mulkiyeti>|634",
    "TTK" to "turk ticaret kanunu|ticaret kanunu|ttk|ticaret>|6102",
    "VUK" to "vergi usul kanunu|vuk|vergi usul>|213",
    "AVUKATLIK" to "avukatlik kanunu|avukatlik k|avukatlik>|1136",
    "IYUK" to "idari yargilama usulu kanunu|idari yargilama usul kanunu|iyuk|idari yargilama>|2577",
    "TUKETICI" to "tuketicinin korunmasi hakkinda kanun|tuketicinin korunmasi kanunu|tuketici kanunu|tkhk|tuketici>|6502",
    "KVKK" to "kisisel verilerin korunmasi kanunu|kvkk|kvk|6698",
    "HMK" to "hukuk muhakemeleri kanunu|hmk|hukuk muhakemeleri>|6100",
    "IIK" to "icra ve iflas kanunu|icra iflas kanunu|icra kanunu|iik|icra iflas>|icra ve iflas>|icra>|2004",
    "TEBLIGAT" to "tebligat kanunu|tebligat k|tebligat>|7201",
    "ARABULUCULUK" to "hukuk uyusmazliklarinda arabuluculuk kanunu|arabuluculuk kanunu|arabuluculuk>|6325",
    "IMK" to "is mahkemeleri kanunu|is mah k|imk|7036",
    "ISK" to "is kanunu|is k|is>|4857",
    "SGK" to "sosyal sigortalar ve genel saglik sigortasi kanunu|sosyal sigortalar kanunu|ssgssk|sgk>|sosyal sigortalar>|5510",
    "FAIZ" to "kanuni faiz ve temerrut faizine iliskin kanun|kanuni faiz kanunu|faiz kanunu|3095",
    "KABAHATLER" to "kabahatler kanunu|kabahatler k|kabahatler>|5326",
    "AATUHK" to "amme alacaklarinin tahsil usulu hakkinda kanun|amme alacaklari kanunu|aatuhk|6183",
    "TRAFIK" to "karayollari trafik kanunu|trafik kanunu|ktk|trafik>|2918",
    "HARCLAR" to "harclar kanunu|harclar k|harclar>|492",
    "AILE" to "ailenin korunmasi ve kadina karsi siddetin onlenmesine dair kanun|ailenin korunmasi kanunu|ailenin korunmasina dair kanun|6284",
    "MOHUK" to "milletlerarasi ozel hukuk ve usul hukuku hakkinda kanun|milletlerarasi ozel hukuk kanunu|mohuk|5718",
).flatMap { (kod, adlar) -> adlar.split('|').map { it to kod } }.sortedWith(compareBy({ it.first.first().isDigit() }, { -it.first.length })).map { (ad, kod) ->
    // Kesme işaretiyle ya da bitişik gelen ek de kanun adına dâhildir: "tck'nın 81", "borçlar kanununun 49".
    val ek = if (ad.last().isDigit()) "" else "(?:['’][a-z]{1,4}|nun|nin|un|in|nda|na)?"
    val kisa = ad.endsWith(">")
    Regex("(?<![a-z0-9/])" + ad.removeSuffix(">") + ek + "\\.?(?![a-z0-9/])" + if (kisa) "(?=\\s*(?:k\\.?\\s*)?(?:m\\.?|md\\.?|madde)?\\s*(?:(?:ek|gecici|mukerrer|muk)\\.?\\s*)?\\d)" else "") to kod
}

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

private const val BASLIK = 0
private const val UST = 1
private const val METIN = 2

/** Bir kelimenin bir maddede kaç kez geçtiği: başlıkta, üst başlıkta ve metinde. */
private class Gonderi(val i: Int) { val say = IntArray(3) }
private class Kel(val orijinal: String) { val g = ArrayList<Gonderi>() }

/** En çok üç harfli kelimede kök aranmaz ("iş" ile "işlem" ayrıdır); yalnız çekim eki alabilir. */
private val KISA_EK = Regex("(?:l[ae]r)?(?:[iu]|n?[iu]n|[iu]n[iae]|[iu]nd[ae]n?|y?[ae]|y?[iu]|[sn]?[iu]|d[ae]n?|t[ae]n?)?(?:n)?")

class Indeks(private val liste: List<Madde>) {
    private val sozluk = TreeMap<String, Kel>()
    private val metinN: List<String> = liste.map { norm(isaretsiz(it.metin)) }
    private val n = liste.size
    private val boy = IntArray(n)
    private val ortBoy: Double

    init {
        liste.forEachIndexed { i, m -> ekle(i, m.baslik, BASLIK); ekle(i, m.ust, UST); boy[i] = ekle(i, m.metin, METIN) }
        ortBoy = boy.average().coerceAtLeast(1.0)
    }

    private fun ekle(i: Int, s: String, alan: Int): Int {
        var adet = 0
        kelimeler(s) { _, k ->
            val w = norm(k)
            if (w.length < 2) return@kelimeler
            val kel = sozluk.getOrPut(w) { Kel(k.lowercase(TRL)) }
            var g = kel.g.lastOrNull()
            if (g == null || g.i != i) { g = Gonderi(i); kel.g.add(g) }
            g.say[alan]++
            adet++
        }
        return adet
    }

    /** Aranan kelimenin sözlükteki bütün hâlleri. */
    private fun halleri(t: String): Collection<Kel> =
        if (t.length > 3) onek(kok(t)) else sozluk.subMap(t, true, t + '\uffff', false).filterKeys { KISA_EK.matches(it.substring(t.length)) }.values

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
    private val maddeNolari: Set<String> by lazy { liste.mapTo(HashSet()) { it.maddeNo } }
    private val baslikN: List<String> by lazy { liste.map { norm(it.baslik) } }
    private val ustN: List<String> by lazy { liste.map { norm(it.ust) } }

    /** Her bölüm adının (üst başlığın bir basamağı) ilk maddesi: konu genellikle orada tanımlanır. */
    private val bolumler: List<Pair<String, Int>> by lazy {
        buildList {
            var once = emptyList<String>(); var kanun = ""
            liste.forEachIndexed { i, m ->
                val yol = ustN[i].split('›').map { it.trim() }.filter { it.isNotEmpty() }
                yol.forEachIndexed { b, ad -> if (kanun != m.kanunKodu || once.take(b + 1) != yol.take(b + 1)) add(ad to i) }
                once = yol; kanun = m.kanunKodu
            }
        }
    }

    private val yerler: Map<String, Int> by lazy { HashMap<String, Int>(n * 2).also { y -> liste.forEachIndexed { i, m -> y["${m.kanunKodu} ${m.maddeNo}"] = i } } }

    /** [TERIMLER]: terimin kökleri -> maddelerin sırası. */
    private val terimler: List<Pair<List<String>, List<Int>>> by lazy {
        TERIMLER.flatMap { (adlar, maddeler) ->
            val l = maddeler.mapNotNull { (kod, no) -> yerler["$kod $no"] }
            adlar.map { ad -> kelimeListesi(norm(ad)).filter { it.length >= 2 && it !in DURAK }.map(::kok) to l }
        }
    }

    /** Tırnak içindeki ifadeler birebir (kelime sınırlı) aranır; tırnak dışı kelimeler normal aranır. */
    fun ara(q: String): Paket {
        val ifadeler = TIRNAK.findAll(q).map { norm(it.groupValues[1]).trim().replace(Regex("\\s+"), " ") }.filter { it.length >= 2 }.toList()
        if (ifadeler.isEmpty()) return araSerbest(q).let { it.copy(sonuc = it.sonuc.take(EN_COK)) }
        val kalip = ifadeler.map { Regex("(?<![\\p{L}\\d])" + Regex.escape(it) + "(?![\\p{L}\\d])") }
        val eslesen = liste.indices.filter { i -> kalip.all { it.containsMatchIn(metinN[i]) || it.containsMatchIn(baslikN[i]) } }
        val serbest = TIRNAK.replace(q, " ")
        val vurgu = ifadeler.map(::ifadeKoku)
        if (kelimeListesi(norm(serbest)).any { it.length >= 2 && it !in DURAK } || serbest.any { it.isDigit() }) {
            val p = araSerbest(serbest)
            val set = eslesen.map { liste[it] }.toHashSet()
            return Paket(p.sonuc.filter { it in set }.take(EN_COK), null, emptyList(), (vurgu + p.vurgu).distinct(), p.kanunlar)
        }
        return Paket(eslesen.sortedBy { i -> if (kalip.all { it.containsMatchIn(baslikN[i]) }) 0 else 1 }.take(100).map { liste[it] }, null, emptyList(), vurgu)
    }

    /** Kanun adlarını metinden ayırır: "borçlar kanunu 49" -> (TBK), "49". */
    private fun kanunAyir(qn: String): Pair<List<String>, String> {
        val bulunan = LinkedHashSet<String>()
        var s = qn
        for ((kalip, kod) in KANUN_ADLARI) {
            // Kanun numarası gibi duran sayı, başka bir kanundan sonra geldiyse madde numarasıdır: "ttk 634".
            val m = kalip.find(s) ?: continue
            if (m.value.first().isDigit() && bulunan.isNotEmpty()) continue
            bulunan += kod
            s = s.replaceRange(m.range, " ")
        }
        return bulunan.toList() to s
    }

    private fun araSerbest(q: String): Paket {
        val qn = norm(q).trim()
        // Yalnız "634" yazıldıysa hem kanun numarası hem madde numarası olabilir: kanun ayrıca gösterilir, maddeler süzülmez.
        val yalinNo = qn.isNotEmpty() && qn.all(Char::isDigit) && qn in maddeNolari
        val (yazilan, kalan) = kanunAyir(qn).let { if (yalinNo) it.first to qn else it }
        val kanunlar = if (yalinNo) emptyList() else yazilan
        val cumle = kanunAyir(norm(Cumle.hazirla(q)).trim()).second
        // "vuk mükerrer 298" önce Mükerrer 298'i, sonra 298'i getirir
        val sayilar = SAYI.findAll(FIKRA.replace(kalan, "$1").let { if (yazilan.isEmpty()) MIKTAR.replace(it, " ") else it }).map { (it.groupValues[1].replace(Regex("^muk$"), "mukerrer") + it.groupValues[2]).filter(Char::isLetterOrDigit) to it.groupValues[2].replace("/", "") }.toList()
        val onekler = setOf("ek", "gecici", "mukerrer", "muk")
        val toks = kelimeListesi(kalan).filter { it.length >= 2 && it !in DURAK && (sayilar.isEmpty() || it !in onekler) }.distinct()
        if (toks.isEmpty() && sayilar.isEmpty() && kanunlar.isEmpty()) return Paket(emptyList(), null, emptyList(), emptyList())
        fun uyar(i: Int) = kanunlar.isEmpty() || liste[i].kanunKodu in kanunlar

        val skor = HashMap<Int, Double>()
        val hit = HashMap<Int, Int>()
        val vurgu = LinkedHashSet<String>()
        val oneri = LinkedHashMap<String, String>()

        /** Bir kelimenin puanı: seyrek kelime ve başlıkta geçiş çok, uzun metinde tek geçiş az sayılır. */
        fun grup(kels: Collection<Kel>, agirlik: Double, say: Boolean) {
            val uni = HashMap<Int, IntArray>()
            for (k in kels) for (g in k.g) uni.getOrPut(g.i) { IntArray(3) }.let { t -> for (a in 0..2) t[a] += g.say[a] }
            if (uni.isEmpty()) return
            val idf = ln((n - uni.size + 0.5) / (uni.size + 0.5) + 1.0)
            for ((i, t) in uni) {
                val tf = min(t[BASLIK], 1) * 5.0 + min(t[UST], 1) * 2.5 + t[METIN] / (0.45 + 0.55 * boy[i] / ortBoy)
                skor[i] = (skor[i] ?: 0.0) + agirlik * idf * tf * 2.2 / (tf + 1.2)
                if (say) hit[i] = (hit[i] ?: 0) + 1
            }
        }

        for (t in toks) {
            var kels = halleri(t)
            if (kels.isNotEmpty()) vurgu += kok(t)
            else if (t.length >= 4 && !Cumle.tanir(t)) {
                val f = bulanik(t)
                if (f.isNotEmpty()) {
                    kels = f.map { sozluk.getValue(it) }
                    oneri[t] = sozluk.getValue(f.first()).orijinal
                    f.forEach { vurgu += kok(it) }
                }
            }
            grup(kels, 1.0, true)
        }

        val sozler = toks.joinToString(" ")
        val ilgili = mutableListOf<String>()
        for ((anahtar, ifadeler) in ES) {
            if (!sozler.contains(anahtar)) continue
            for (f in ifadeler) {
                ilgili += f
                for (w in kelimeListesi(norm(f))) halleri(w).let { ks -> if (ks.isNotEmpty()) { grup(ks, 0.4, false); vurgu += kok(w) } }
            }
        }

        if (toks.size >= 2) for (f in Cumle.kanunDili(cumle)) for (w in kelimeListesi(norm(f))) halleri(w).let { ks -> if (ks.isNotEmpty()) { grup(ks, 0.4, false); vurgu += kok(w) } }

        val toplam = toks.size.coerceAtLeast(1)
        val puan = HashMap<Int, Double>()
        for ((i, s) in skor) if (uyar(i)) {
            // Kelimelerin hepsini taşımayan madde hızla geriler.
            val f = 0.25 + 0.75 * (hit[i] ?: 0) / toplam
            puan[i] = s * f * f
        }
        // Başlığı ya da üst başlığı aranan ifadeden ibaret olan madde, ifadenin yan yana geçtiği madde.
        val kokler = toks.map(::kok)
        for (i in puan.entries.sortedByDescending { it.value }.take(150).map { it.key }) {
            puan[i] = puan.getValue(i) + 5.0 * ortusme(baslikN[i], kokler) + 2.5 * ortusme(ustN[i].substringAfterLast('›'), kokler) + if (kokler.size > 1 && yanYana(metinN[i], kokler)) 3.0 else 0.0
        }

        // Aranan söz bir bölümün adıysa bölümün ilk maddesi öne geçer.
        if (kokler.isNotEmpty()) for ((ad, i) in bolumler) if (uyar(i)) ortusme(ad, kokler).takeIf { it > 0 }?.let { puan[i] = (puan[i] ?: 0.0) + BOLUM * it }

        // Terim cetveli: aramanın tamamı bir terimse maddeleri başa gelir, terim aramanın bir parçasıysa yukarı çıkar.
        if (kokler.isNotEmpty()) {
            val uyan = terimler.mapNotNull { (k, l) -> kapsar(kokler, k).takeIf { it > 0 }?.let { Triple(it, k.size, l) } }
            val enCok = uyan.maxOfOrNull { it.first } ?: 0
            for ((adet, _, l) in uyan) if (adet == enCok) l.filter(::uyar).forEachIndexed { s, i ->
                puan[i] = (puan[i] ?: 0.0) + if (adet == toplam) 1_000.0 - 10 * s else (14.0 * adet / toplam - s).coerceAtLeast(0.0)
            }
        }

        // Cümle: terimin kendisi yazılmadıysa söz kavramlara çevrilir, uyan durumun maddeleri öne geçer.
        if (toks.size >= 2 && puan.values.none { it >= 900 }) for ((yer, p) in Cumle.maddeler(cumle)) {
            val i = yerler["${yer.first} ${yer.second}"] ?: continue
            if (uyar(i)) puan[i] = (puan[i] ?: 0.0) + CUMLE * p
        }

        if (sayilar.isNotEmpty()) {
            liste.forEachIndexed { i, m ->
                if (!uyar(i)) return@forEachIndexed
                val a = anahtarlar[i]
                val tam = sayilar.indexOfFirst { it.first == a }
                val yalin = sayilar.indexOfFirst { it.second == a.trimStart { c -> !c.isDigit() } }
                if (tam < 0 && yalin < 0) return@forEachIndexed
                val p = if (tam >= 0) 1.0 - tam * 0.05 else 0.5 - yalin * 0.05
                puan[i] = (puan[i] ?: 0.0) + p * if (kanunlar.isEmpty()) 15.0 else 3_000.0
            }
        }
        // Yalnız kanun adı yazıldıysa kanun baştan sıralanır.
        val sirali = if (toks.isEmpty() && sayilar.isEmpty()) liste.indices.filter(::uyar) else puan.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key }

        val oneriMetni = if (oneri.isEmpty()) null
        else StringBuilder(q).apply {
            var kayma = 0
            kelimeler(q) { b, k -> oneri[norm(k)]?.let { replace(b + kayma, b + kayma + k.length, it); kayma += it.length - k.length } }
        }.toString().takeIf { it != q }
        return Paket(sirali.map { liste[it] }, oneriMetni, ilgili.distinct(), vurgu.toList(), if (yalinNo || sayilar.isEmpty()) yazilan else emptyList())
    }

    /** Metnin kelimelerinden kaçı aranıyor (0-1), aranan bütün kelimeler içindeyse; değilse 0. */
    private fun ortusme(metin: String, kokler: List<String>): Double {
        if (metin.isEmpty() || kokler.isEmpty()) return 0.0
        val l = kelimeListesi(metin).filter { it.length >= 2 && it !in DURAK }
        if (l.isEmpty() || !kokler.all { k -> l.any { it.startsWith(k) } }) return 0.0
        return l.count { w -> kokler.any { w.startsWith(it) } }.toDouble() / l.size
    }

    private fun yanYana(metin: String, kokler: List<String>): Boolean {
        var s = 0
        kelimeler(metin) { _, w ->
            s = if (w.startsWith(kokler[s])) s + 1 else if (w.startsWith(kokler[0])) 1 else 0
            if (s == kokler.size) return true
        }
        return false
    }

    /** Terimin bütün kelimeleri aranıyorsa kaç arama kelimesini karşıladığı, değilse 0. Yazılmakta olan son kelime de tanınır. */
    private fun kapsar(aranan: List<String>, terim: List<String>): Int {
        if (terim.isEmpty()) return 0
        fun ayni(a: String, t: String) = a == t || (min(a.length, t.length) >= 4 && (a.startsWith(t) || t.startsWith(a)))
        if (!terim.all { t -> aranan.any { ayni(it, t) } }) return 0
        return aranan.count { a -> terim.any { ayni(a, it) } }
    }

    private companion object { const val EN_COK = 60; const val BOLUM = 6.0; const val CUMLE = 60.0 }
}

/**
 * Tırnak içinde aranan ifadenin işaretlenecek biçimi: "81. maddesi" -> "81 madde". İşaretlemede kelimeler yan yana aranır,
 * böylece "Türk Ceza Kanunu" arandığında metindeki her "kanun" sarıya boyanmaz.
 */
fun ifadeKoku(ifade: String): String = Regex("[a-z]+|\\d+").findAll(norm(ifade)).joinToString(" ") { if (it.value[0].isDigit()) it.value else kok(it.value) }

/** İşaretlenecek yerler. @param kokler kelime kökleri; içinde boşluk olan, yan yana aranan bir ifadedir ([ifadeKoku]) */
private fun isaretYerleri(n: String, kokler: List<String>): List<IntRange> {
    val (ifade, tek) = kokler.filter { it.isNotBlank() }.partition { ' ' in it || it[0].isDigit() }
    val l = ArrayList<IntRange>()
    if (tek.isNotEmpty()) kelimeler(n) { b, k ->
        if (tek.any { k.startsWith(it) && (it.length > 3 || KISA_EK.matches(k.substring(it.length))) }) l += b until b + k.length
    }
    for (f in ifade) {
        val kalip = f.split(' ').joinToString("[^a-z0-9]+") { if (it[0].isDigit()) "$it(?!\\d)" else if (it.length < 3) "$it(?![a-z])" else "$it[a-z]*" }
        Regex("(?<![a-z0-9])$kalip").findAll(n).forEach { l += it.range }
    }
    if (ifade.isEmpty()) return l
    // Üst üste binen işaretler birleşir.
    val b = ArrayList<IntRange>()
    for (r in l.sortedBy { it.first }) if (b.isNotEmpty() && r.first <= b.last().last) b[b.size - 1] = b.last().first..maxOf(b.last().last, r.last) else b += r
    return b
}

/** Metni aranan kelimenin etrafından kısaltır. */
fun parca(metin: String, stems: List<String>, uzunluk: Int = 170): String {
    if (metin.length <= uzunluk) return metin
    val yer = isaretYerleri(norm(metin), stems).firstOrNull()?.first ?: return metin.take(uzunluk).trimEnd() + "…"
    var b = (yer - 50).coerceAtLeast(0)
    while (b > 0 && metin[b - 1] != ' ') b--
    val e = (b + uzunluk).coerceAtMost(metin.length)
    return (if (b > 0) "…" else "") + metin.substring(b, e).trim() + (if (e < metin.length) "…" else "")
}

/** Aranan kelimeleri sarıyla işaretler. */
fun vurgula(text: String, stems: List<String>): AnnotatedString = buildAnnotatedString {
    if (stems.isEmpty()) { append(text); return@buildAnnotatedString }
    var son = 0
    for (r in isaretYerleri(norm(text), stems)) {
        append(text.substring(son, r.first))
        withStyle(SpanStyle(background = Color(0xFFFFE066), color = Color.Black)) { append(text.substring(r.first, r.last + 1)) }
        son = r.last + 1
    }
    append(text.substring(son))
}
