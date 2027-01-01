package com.umutyasa.avmizgin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration

/**
 * Metnin [bas] ile [son] (hariç) arasında anılan madde.
 * @param kod atfın bağlı olduğu kanun; uygulamada yoksa ya da belli değilse "?"
 * @param no metinde geçen numara  @param hedef bunun uygulamadaki maddesi; yoksa null, o zaman bağlantı olmaz
 */
data class Atif(val bas: Int, val son: Int, val kod: String, val no: String, val hedef: String?)

private const val HARF = "A-Za-zÇĞİÖŞÜçğıöşüâîû"
private const val SIRA = "(?:inci|ıncı|uncu|üncü|nci|ncı|ncu|ncü)"
private const val ONEK = "(?:(?:[Ee]k [Gg]eçici|[Gg]eçici|[Ee]k|[Mm]ükerrer)\\s+)"
private const val NO = "\\d{1,4}(?:/[$HARF](?![$HARF]))?"
private const val BIR = "$ONEK?$NO(?:\\s*$SIRA(?![$HARF]))?"
private const val ARA = "\\s*(?:,|-|–|(?<=[\\s\\d])(?:ve|veya|veyahut|ila|ilâ|ile)(?=\\s))\\s*"

/** "81, 82 ve 83 üncü maddeleri", "geçici 3 üncü maddenin", "99 uncu ve onu izleyen maddeler" */
private val SAYILI_MADDE = Regex("(?<![\\d/.,$HARF-])((?:$BIR$ARA)*$BIR)(?:\\s+ve\\s+(?:onu\\s+)?(?:devamı|devam eden|müteakip|izleyen|takip eden|sonraki))?\\s+(madde[$HARF]*)")
/** "(madde 79, 80)" */
private val MADDE_SAYI = Regex("(?<![$HARF])($ONEK?)[Mm]adde\\s+($NO(?:$ARA(?:$ONEK?[Mm]adde\\s+)?$NO)*)(?![\\d/])")
private val TEK_NO = Regex("($ONEK?)(?:[Mm]adde\\s+)?($NO)(\\s*$SIRA(?![$HARF]))?")

/** Sahibi belli olmayan ya da uygulamada bulunmayan kanun. */
private const val BASKA = "?"
/** "kanun yolu", "bu maddeyi ihdas eden Kanun" gibi, atfın sahibi sayılmayan geçişler. */
private const val SAHIPSIZ = ""

private class Gecis(val bas: Int, val son: Int, val kod: String, val tamlayan: Boolean)

private val KANUN_SOZU = Regex("(?<![$HARF])(?:Kanunu Meden[iî]|Anayasa|[Kk]anun|Yasa|Kararname|Sözleşme|Yönetmeli[kğ]|Tüzü[kğ]|İçtüzü[kğ]|Statü|Tebliğ|Protokol)([$HARF’']*)")
private val SAYILI = Regex("(\\d{2,5}) sayılı((?:\\s+(?:[A-ZÇĞİÖŞÜ][$HARF’'()]*,?|ve|veya|ile|hakkında|dair|için|ilişkin|olan))*\\s+)$")
private val TAMLAYAN = Regex("(?:lar|ler)?(?:s?[ıiuü])?n?[ıiuü]n") // Kanunun, Kanununun, Sözleşmesinin, Yönetmeliğinin
private val BAGLAC = setOf(
    "ve", "veya", "veyahut", "ile", "ila", "ilâ", "ya", "da", "de", "ayrıca", "mülga", "geçici", "ek", "mükerrer", "mezkûr", "değişik",
    "inci", "ıncı", "uncu", "üncü", "nci", "ncı", "ncu", "ncü", "alt", "son", "ilk", "on", "yirmi", "numaralı", "birinci", "ikinci", "üçüncü", "dördüncü",
    "beşinci", "altıncı", "yedinci", "sekizinci", "dokuzuncu", "onuncu", "sayılı", "hükmü", "hükümleri",
)

private class Belirli(val ad: String, val kod: String, val yalniz: Set<String>? = null)

// Numarası yazılmadan adıyla anılan kanunlar. Adı yürürlükten kalkmış eskisiyle aynı olanlar, yalnız kendilerinden sonra çıkan kanunlarda yenisini anlatır.
private val ADIYLA = listOf(
    Belirli("Türk Ceza Kanunu", "TCK", setOf("CMK", "INFAZ", "SGK", "TBK", "TTK", "HMK", "ARABULUCULUK", "TUKETICI", "KVKK", "IMK")),
    Belirli("Türk Ticaret Kanunu", "TTK", setOf("HMK", "ARABULUCULUK", "TUKETICI", "KVKK", "IMK")),
    Belirli("İş Kanunu", "ISK", setOf("TCK", "CMK", "SGK", "TBK", "TTK", "HMK", "ARABULUCULUK", "TUKETICI", "KVKK", "IMK")),
    Belirli("Ceza Muhakemesi Kanunu", "CMK"), Belirli("Türk Medenî Kanunu", "TMK"), Belirli("Türk Medeni Kanunu", "TMK"), Belirli("Türk Borçlar Kanunu", "TBK"),
    Belirli("Hukuk Muhakemeleri Kanunu", "HMK"), Belirli("İdari Yargılama Usulü Kanunu", "IYUK"), Belirli("İdarî Yargılama Usulü Kanunu", "IYUK"),
    Belirli("İcra ve İflas Kanunu", "IIK"), Belirli("İcra ve İflâs Kanunu", "IIK"), Belirli("Vergi Usul Kanunu", "VUK"), Belirli("Tebligat Kanunu", "TEBLIGAT"),
    Belirli("Kat Mülkiyeti Kanunu", "KMK"), Belirli("Harçlar Kanunu", "HARCLAR"), Belirli("Kabahatler Kanunu", "KABAHATLER"), Belirli("Karayolları Trafik Kanunu", "TRAFIK"),
    Belirli("Amme Alacaklarının Tahsil Usulü Hakkında Kanun", "AATUHK"), Belirli("Amme Alacaklarının Tahsil Usulü Hakkında Kanunu", "AATUHK"),
)
private val ANAYASADAN_ONCE = setOf("IIK", "TEBLIGAT", "VUK", "KMK", "AVUKATLIK", "AATUHK", "HARCLAR") // 1961 Anayasasını anlatıyor olabilirler
private val BELIRTEC = setOf("anılan", "mezkûr", "mezkur", "konusu", "geçen", "ilgili", "eski", "yeni", "mülga", "o", "şu", "diğer", "başka", "özel", "bir", "hangi", "sayılı", "hakkında", "dair", "ilişkin")
private val NUMARASIYLA: Map<String, String> by lazy { GRUPLAR.flatMap { it.kanunlar }.associate { it.no to it.kod } }

private fun gecisler(t: String, kendi: String): List<Gecis> {
    val l = ArrayList<Gecis>()
    KANUN_SOZU.findAll(t).forEach { m ->
        val once = t.substring(maxOf(0, m.range.first - 220), m.range.first)
        val ek = m.groupValues[1]
        val soz = m.value.removeSuffix(ek)
        val kanun = soz.equals("kanun", true)
        val kelime = once.trimEnd().takeLastWhile { it.isLetter() || it == 'û' }
        val sayi = SAYILI.find(once)
        val ad = once + soz + if (soz == "Kanun" && ek.startsWith("u")) "u" else ""
        val bilinen = ADIYLA.firstOrNull { ad.endsWith(it.ad) }
        val kod = when {
            kanun && (ek.startsWith("î") || ek.startsWith("i") || ek == "en") || soz == "Anayasa" && ek.startsWith("l") -> SAHIPSIZ // kanunî, kanunen, anayasal
            kelime.equals("bu", true) || kelime == "işbu" -> if (kanun || soz == "Anayasa") kendi else BASKA
            sayi != null -> if (soz == "Kanun") NUMARASIYLA[sayi.groupValues[1]] ?: BASKA else BASKA
            soz == "Anayasa" -> if (kendi in ANAYASADAN_ONCE) BASKA else "ANAYASA"
            bilinen != null -> if (bilinen.yalniz == null || kendi in bilinen.yalniz) bilinen.kod else BASKA
            kelime == "aynı" -> l.lastOrNull { it.kod != SAHIPSIZ }?.kod ?: BASKA
            kelime == "eden" || kelime == "yapan" || soz == "kanun" || soz == "Tebliğ" -> SAHIPSIZ
            // Başında hiçbir belirteç yoksa kanunun kendisidir: "Kanunun 476 ncı maddesi saklıdır."
            soz == "Kanun" && (ek == "un" || !ek.startsWith("u")) && kelime !in BELIRTEC && kelime.firstOrNull()?.isUpperCase() != true && l.none { it.kod != SAHIPSIZ && it.kod != kendi } -> kendi
            else -> BASKA
        }
        l += Gecis(m.range.first, m.range.last + 1, kod, TAMLAYAN.matches(ek.trimStart('’', '\'')))
    }
    return l
}

/** Kanunun adıyla madde numarası arasında yalnız başka numaralar, fıkra ve bentler var mı: "... Kanununun 5 inci maddesinin (a) bendi ile 7 nci maddesi" */
private fun bitisik(ara: String): Boolean = ara.split(' ', ',', '(', ')', '\n', '-', '–', ':', ';', '/', '“', '”', '"').all { k ->
    k.isEmpty() || k in BAGLAC || k.length <= 2 || k.all(Char::isDigit) || listOf("madde", "fıkra", "bend", "bent", "cümle", "paragraf").any { k.startsWith(it) }
}

private val ILGI = Regex("(?:ilgili|ilişkin|ait|dair)\\s+$")
private val SATIR_BASI = listOf(Regex("\\(\\d+\\)"), Regex("[a-zçğıöşü]{1,2}\\)"), Regex("[A-ZÇĞİÖŞÜ]\\)"), Regex("\\d+\\."), Regex("\\d+\\)"), Regex("\\d+ ?[-–]"), Regex("[IVX]+ ?[-–.]"), Regex("[a-zçğıöşü] ?[-–]"), Regex("[-–•]"))

/** Her satırın bağlı olduğu üst satırlar: "a)" bendinin girişi, içinde bulunduğu fıkradır. */
private fun girisler(satirlar: List<String>): List<List<Int>> {
    val yigin = ArrayList<Pair<Int, Int>>() // tür, satır
    return satirlar.mapIndexed { i, s ->
        val tur = SATIR_BASI.indexOfFirst { r -> r.find(s)?.range?.first == 0 }
        val yer = yigin.indexOfFirst { it.first == tur }
        while (yer >= 0 && yigin.size > yer) yigin.removeAt(yigin.size - 1)
        if (tur <= 0) yigin.clear()
        val ust = yigin.map { it.second }
        yigin += tur to i
        ust
    }
}

/** Satırların girinti basamağı: "(1)" ve giriş cümlesi 0, altındaki "a)" 1, onun altındaki "1." 2. */
fun girintiler(satirlar: List<String>): List<Int> = girisler(satirlar).map { ust ->
    ust.count { i -> satirlar[i].let { s -> SATIR_BASI.any { r -> r.find(s)?.range?.first == 0 } || isaretsiz(s).trimEnd().lastOrNull() in listOf(':', ';', ',') } }
}

/**
 * Metindeki madde atıfları. "5 inci maddede" kanunun kendi maddesidir; "5 inci maddesinde" ise bir kanuna bağlıdır, sahibi
 * bulunamazsa ya da hedef madde uygulamada yoksa bağlantı verilmez: yanlış maddeye götürmektense hiç götürmemek yeğdir.
 * @param dizin uygulamadaki kanunların madde numaraları
 */
fun atiflar(m: Madde, dizin: Map<String, MaddeDizini>): List<Atif> {
    // Değişiklik kanununun kendi geçici maddesinde "bu Kanun" o kanundur, uygulamada yoktur.
    val kendi = if (':' in m.maddeNo || "s.K." in m.maddeNo) BASKA else m.kanunKodu
    val ham = m.metin.split('\n')
    val basi = IntArray(ham.size).also { b -> for (i in 1 until b.size) b[i] = b[i - 1] + ham[i - 1].length + 1 }
    val giris = girisler(ham)
    // Satır başındaki sıra numarası atıf sanılmasın: "17- 114, 115 ve 116 ncı maddelerinde"
    val satirlar = ham.map { s -> SATIR_BASI.firstNotNullOfOrNull { r -> r.find(s)?.takeIf { it.range.first == 0 } }?.let { " ".repeat(it.value.length) + s.substring(it.value.length) } ?: s }
    val gecis = satirlar.map { gecisler(it, kendi) }
    val sonuc = ArrayList<Atif>()

    satirlar.forEachIndexed { i, s ->
        /** Atıftan önceki kanun geçişleri, yakından uzağa; her biriyle atıf arasındaki metin. */
        fun oncekiler(yer: Int): Sequence<Pair<Gecis, String>> = sequence {
            gecis[i].asReversed().filter { it.son <= yer }.forEach { yield(it to s.substring(it.son, yer)) }
            for (u in giris[i].asReversed()) gecis[u].asReversed().forEach { yield(it to satirlar[u].substring(it.son) + " " + s.substring(0, yer)) }
        }
        fun ekle(numaralar: String, bas: Int, son: Int, sahip: String, ilkOnek: String = "") {
            var onek = ilkOnek
            val hepsi = TEK_NO.findAll(numaralar).toList()
            hepsi.forEachIndexed { j, n ->
                if (n.groupValues[1].isNotEmpty()) onek = n.groupValues[1]
                val no = onek + n.groupValues[2]
                val hedef = dizin[sahip]?.let { d -> d.bul(no).takeIf { it >= 0 }?.let { d.nolar[it] } }
                val bitis = if (j == hepsi.lastIndex) son else bas + n.range.last + 1
                if (sahip != m.kanunKodu || hedef != m.maddeNo) sonuc += Atif(basi[i] + bas + n.range.first, basi[i] + bitis, sahip, no, hedef)
                // "geçici 3 ve 4 üncü" ikisi de geçici, "geçici 3 üncü ve 4 üncü" ve "mükerrer 242, 256" yalnız ilki
                if (n.groupValues[3].isNotEmpty() || onek.startsWith("mük", true)) onek = ""
            }
        }
        SAYILI_MADDE.findAll(s).forEach { g ->
            val yer = g.range.first
            val iyelik = g.groupValues[2].let { it.startsWith("maddesi") || it.startsWith("maddeleri") && it != "maddelerin" }
            val once = oncekiler(yer).toList()
            val yakin = once.firstOrNull()
            val tamlayan = once.firstOrNull { it.first.tamlayan && it.first.kod != SAHIPSIZ }
            val sahip = when {
                yakin != null && yakin.first.tamlayan && bitisik(yakin.second) -> yakin.first.kod.ifEmpty { BASKA }
                tamlayan == null || tamlayan.first.kod == kendi -> kendi
                // "İcra ve İflas Kanununun icranın geri bırakılmasıyla ilgili 36 ncı maddesi"
                iyelik && tamlayan == yakin && tamlayan.second.none { it in ",;.:" } && ILGI.containsMatchIn(tamlayan.second) -> tamlayan.first.kod
                !iyelik && tamlayan.second.any { it in ",;.:" } -> kendi
                else -> BASKA
            }
            ekle(g.groupValues[1], yer, g.range.last + 1, sahip)
        }
        MADDE_SAYI.findAll(s).forEach { g ->
            val yer = g.range.first
            if (sonuc.any { it.bas - basi[i] <= g.range.last && it.son - basi[i] > yer }) return@forEach
            val sahip = oncekiler(yer).map { it.first.kod }.firstOrNull { it != SAHIPSIZ } ?: if (kendi == "TCK") kendi else BASKA
            ekle(g.value, yer, g.range.last + 1, sahip, g.groupValues[1])
        }
    }
    return sonuc.sortedBy { it.bas }
}

private val DIPNOT_ISARETI = Regex("[¹²³⁰⁴⁵⁶⁷⁸⁹]+")

/** Metnin [bas] konumundan başlayan satırını ([p]) sarı işaretler ve dokunulabilir atıf ("atif": "KOD|NO") ile dipnotlarla ("dipnot": "12") hazırlar. */
fun atifli(p: String, bas: Int, atiflar: List<Atif>, vurgu: List<String>, renk: Color): AnnotatedString {
    val b = AnnotatedString.Builder(vurgula(p, vurgu))
    for (x in atiflar) if (x.hedef != null && x.bas >= bas && x.son <= bas + p.length) {
        b.addStyle(SpanStyle(color = renk, textDecoration = TextDecoration.Underline), x.bas - bas, x.son - bas)
        b.addStringAnnotation("atif", x.kod + "|" + x.hedef, x.bas - bas, x.son - bas)
    }
    DIPNOT_ISARETI.findAll(p).forEach { n ->
        b.addStyle(SpanStyle(color = renk), n.range.first, n.range.last + 1)
        b.addStringAnnotation("dipnot", n.value.map { "⁰¹²³⁴⁵⁶⁷⁸⁹".indexOf(it) }.joinToString(""), n.range.first, n.range.last + 1)
    }
    return b.toAnnotatedString()
}
