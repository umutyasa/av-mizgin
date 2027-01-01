package com.umutyasa.avmizgin

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToLong

// Faiz hesabının mantığı. Oran tabloları oranlar.json'dadır. Ekran kodu içermez; app/src/ortakTest altında sınanır.

/** Her oran bir sonrakinin başlangıcına, sonuncusu [gecerlilikSonu] gününün sonuna kadar geçerlidir. */
class FaizTuru(
    val ad: String,
    val aciklama: String,
    val donemler: List<Pair<LocalDate, Double>>,
    val gecerlilikSonu: LocalDate?,
)

// Oranların dayanağı: yasal faiz 2026'nın 31 Temmuz'undan beri TCMB reeskont oranının %80'idir (7589 sayılı Kanun m.10).
// Avans faizi 3095 sayılı Kanun m.2/2'ye göre önceki yılın 31 Aralık oranıdır. İkisi de 30 Haziran'daki oran 5 puan ve üstü farklıysa yıl ortasında değişir.
// TTK 1530 oranını TCMB her yıl ocak başında yayımlar.
val FAIZ_TURLERI: List<FaizTuru> get() = Oranlar.v.faizler
val YASAL_FAIZ: FaizTuru get() = FAIZ_TURLERI[0]
val AVANS_FAIZI: FaizTuru get() = FAIZ_TURLERI[1]
val GEC_ODEME_FAIZI: FaizTuru get() = FAIZ_TURLERI[2]

fun ozelFaiz(oran: Double) = FaizTuru("Özel oran", "", listOf(LocalDate.of(1900, 1, 1) to oran), null)

/** @param oran null ise o dönemin oranı uygulamada yok; tutar hesaba katılmamıştır  @param ana faizin işlediği anapara */
data class FaizSatir(val bas: LocalDate, val bit: LocalDate, val gun: Long, val oran: Double?, val tutar: Double, val ana: Double = 0.0)

/**
 * Basit faiz: anapara × oran × gün ÷ 365.
 * Tablonun ilk oranından önce başlayan hesapta null döner.
 * [yeniOran], [FaizTuru.gecerlilikSonu] sonrası için kullanıcının girdiği orandır; girilmezse o günler hesaba katılmaz.
 */
fun faizHesapla(ana: Double, bas: LocalDate, bit: LocalDate, tur: FaizTuru, yeniOran: Double? = null): List<FaizSatir>? {
    if (!bit.isAfter(bas)) return emptyList()
    if (bas.isBefore(tur.donemler.first().first)) return null
    val kesim = tur.gecerlilikSonu?.plusDays(1)
    val donemler: List<Pair<LocalDate, Double?>> = tur.donemler + listOfNotNull(kesim?.let { it to yeniOran })
    val liste = mutableListOf<FaizSatir>()
    for (i in donemler.indices) {
        val ds = maxOf(bas, donemler[i].first)
        val de = minOf(bit, donemler.getOrNull(i + 1)?.first ?: bit)
        if (!de.isAfter(ds)) continue
        val g = ChronoUnit.DAYS.between(ds, de)
        val o = donemler[i].second
        liste += FaizSatir(ds, de, g, o, if (o == null) 0.0 else ana * o / 100.0 * g / 365.0, ana)
    }
    return liste
}

// ---------- Kısmi ödeme ----------

/** Tutar kuruştur. */
data class Odeme(val gun: LocalDate, val tutar: Long)

/** Ödemenin nereye gittiği. */
data class OdemeSatir(val gun: LocalDate, val tutar: Long, val faize: Long, val anaya: Long, val kalanAna: Long)

/**
 * @param satirlar dönem dönem işleyen faiz; anapara ödemeyle azaldıkça satır bölünür
 * @param faiz işleyen faizin toplamı  @param kalanFaiz, @param kalanAna ödemelerden sonra kalan borç  @param artan borcu aşan ödeme
 */
class FaizSonuc(val satirlar: List<FaizSatir>, val odemeler: List<OdemeSatir>, val faiz: Long, val kalanFaiz: Long, val kalanAna: Long, val artan: Long) {
    val eksik: Boolean get() = satirlar.any { it.oran == null }
    val toplam: Long get() = kalanAna + kalanFaiz
}

private fun kurus(tl: Double) = (tl * 100).roundToLong()

/**
 * Kısmi ödemeli faiz. Borçlu temerrütte olduğu için ödeme önce işlemiş faize, artanı anaparaya sayılır (TBK 100);
 * [onceAnapara] seçilirse doğrudan anaparadan düşülür. Başlangıçtan önceki ödeme ilk gün düşülür, bitişten sonraki sayılmaz.
 * Dönem tutarları kuruşa yuvarlanır: ekrandaki satırların toplamı sonucu tutar.
 */
fun faizOdemeli(ana: Long, bas: LocalDate, bit: LocalDate, tur: FaizTuru, yeniOran: Double?, odemeler: List<Odeme>, onceAnapara: Boolean = false): FaizSonuc? {
    var kalanAna = ana
    var kalanFaiz = 0L
    var toplamFaiz = 0L
    var artan = 0L
    var an = bas
    val satir = mutableListOf<FaizSatir>()
    val dusen = mutableListOf<OdemeSatir>()
    fun islet(son: LocalDate): Boolean {
        val l = faizHesapla(kalanAna / 100.0, an, son, tur, yeniOran) ?: return false
        for (s in l) { val t = kurus(s.tutar); kalanFaiz += t; toplamFaiz += t; satir += s.copy(tutar = t / 100.0) }
        if (son.isAfter(an)) an = son
        return true
    }
    for (o in odemeler.filter { it.tutar > 0 && !it.gun.isAfter(bit) }.sortedBy { it.gun }) {
        if (!islet(maxOf(o.gun, bas))) return null
        val faize: Long
        val anaya: Long
        if (onceAnapara) { anaya = minOf(o.tutar, kalanAna); faize = minOf(o.tutar - anaya, kalanFaiz) }
        else { faize = minOf(o.tutar, kalanFaiz); anaya = minOf(o.tutar - faize, kalanAna) }
        kalanFaiz -= faize; kalanAna -= anaya; artan += o.tutar - faize - anaya
        dusen += OdemeSatir(o.gun, o.tutar, faize, anaya, kalanAna)
    }
    if (!islet(bit)) return null
    return FaizSonuc(satir, dusen, toplamFaiz, kalanFaiz, kalanAna, artan)
}

private val FAIZ_TR = Locale("tr", "TR")
fun gunKisa(d: LocalDate) = "${d.dayOfMonth}.${d.monthValue}.${d.year}"
fun oranYaz(o: Double): String = "%" + String.format(FAIZ_TR, "%.2f", o)

/** Paylaşılan ve dosyaya eklenen döküm. */
fun faizDokumu(ana: Long, bas: LocalDate, bit: LocalDate, tur: String, s: FaizSonuc, onceAnapara: Boolean): String = buildString {
    append("FAİZ HESABI\n\n")
    append("Anapara: ${tutarYaz(ana)}\nDönem: ${gunKisa(bas)} – ${gunKisa(bit)}\nFaiz türü: $tur, basit faiz (yıl 365 gün)\n\nİşleyen faiz:\n")
    for (x in s.satirlar) append("- ${gunKisa(x.bas)} – ${gunKisa(x.bit)}: ${tutarYaz(kurus(x.ana))} × ${x.gun} gün × ${x.oran?.let(::oranYaz) ?: "oran bilinmiyor"} = ${if (x.oran == null) "hesaba katılmadı" else tutarYaz(kurus(x.tutar))}\n")
    append("Faiz toplamı: ${tutarYaz(s.faiz)}\n")
    if (s.odemeler.isNotEmpty()) {
        append("\nÖdemeler (${if (onceAnapara) "önce anaparadan düşüldü" else "önce faizden düşüldü, TBK 100"}):\n")
        for (o in s.odemeler) append("- ${gunKisa(o.gun)}: ${tutarYaz(o.tutar)} (faize ${tutarYaz(o.faize)}, anaparaya ${tutarYaz(o.anaya)}, kalan anapara ${tutarYaz(o.kalanAna)})\n")
        append("\nKalan anapara: ${tutarYaz(s.kalanAna)}\nKalan faiz: ${tutarYaz(s.kalanFaiz)}\n")
        if (s.artan > 0) append("Borcu aşan ödeme: ${tutarYaz(s.artan)}\n")
    }
    append("\nTOPLAM: ${tutarYaz(s.toplam)}")
    if (s.eksik) append("\n\nDikkat: Oranı bilinmeyen dönem hesaba katılmadı, sonuç eksiktir.")
}
