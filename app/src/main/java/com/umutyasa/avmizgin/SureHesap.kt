package com.umutyasa.avmizgin

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Süre hesabının mantığı. Ekran kodu içermez; app/src/test altındaki örnek tabloyla her derlemede sınanır.

const val GUN = 0
const val HAFTA = 1
const val AY = 2
const val YIL = 3
const val IS_GUNU = 4
val BIRIM_AD = listOf("gün", "hafta", "ay", "yıl", "iş günü")

/**
 * Adli tatilin süreye etkisi yargı koluna göre değişir.
 * @param tatilDayanak tatile rastlayan son günün kayma kuralı  @param uyap elektronik işlemde sürenin gün sonuna kadar olduğu kural
 */
enum class Yargi(val ad: String, val tatilDayanak: String, val uyap: String?) {
    HUKUK("Hukuk", "HMK 93", "HMK 445"),
    CEZA("Ceza", "CMK 39", "CMK 38/A"),
    IDARE("İdare", "İYUK 8", "İYUK 31, HMK 445"),
    ICRA("İcra", "İİK 19", "İİK 8/a"),
    /** Dava açma, fesih, ret gibi usul kanununda düzenlenmeyen süreler; adli tatil uzatmaz. */
    MADDI("Dava ve hak", "TBK 93", null),
    YOK("Uzama yok", "HMK 93, CMK 39, İYUK 8", null),
}

private const val TEBLIG = "Tebliğ veya öğrenme"

/**
 * @param bas sürenin hangi olaydan başladığı
 * @param tatilde iş adli tatilde de görülüyorsa dayanağı; süre uzatılmaz, soru da sorulmaz
 * @param tebligle yargı tebligatıyla başlayan süre; yalnız bunlarda e-tebligat seçilebilir
 */
data class Onayar(
    val ad: String, val birim: Int, val n: Int, val kod: String, val no: String, val yargi: Yargi,
    val bas: String = TEBLIG, val tatilde: String? = null, val tebligle: Boolean = "ebliğ" in bas,
) {
    val kaynak: String get() = if (kod.isEmpty()) "" else "${kanunBul(kod)?.kisa ?: kod} m.$no"
}

val SURE_GRUPLARI: List<Triple<String, String, List<Onayar>>> = listOf(
    Triple("📜", "Hukuk (HMK)", listOf(
        Onayar("İstinaf başvurusu", HAFTA, 2, "HMK", "345", Yargi.HUKUK),
        Onayar("İstinafa cevap", HAFTA, 2, "HMK", "347", Yargi.HUKUK),
        Onayar("Temyiz başvurusu", HAFTA, 2, "HMK", "361", Yargi.HUKUK),
        Onayar("Temyize cevap", HAFTA, 2, "HMK", "366", Yargi.HUKUK),
        Onayar("Cevap dilekçesi", HAFTA, 2, "HMK", "127", Yargi.HUKUK),
        Onayar("Cevaba cevap ve ikinci cevap", HAFTA, 2, "HMK", "136", Yargi.HUKUK),
        Onayar("Bilirkişi raporuna itiraz", HAFTA, 2, "HMK", "281", Yargi.HUKUK),
        Onayar("Görevli veya yetkili mahkemeye gönderme talebi", HAFTA, 2, "HMK", "20", Yargi.HUKUK, "Kararın kesinleşmesi (kesin kararda tebliği)"),
        Onayar("İşlemden kaldırılan davanın yenilenmesi", AY, 3, "HMK", "150", Yargi.HUKUK, "Dosyanın işlemden kaldırılması"),
        Onayar("Eski hâle getirme", HAFTA, 2, "HMK", "96", Yargi.HUKUK, "Engelin kalkması"),
        Onayar("İhtiyati tedbire itiraz", HAFTA, 1, "HMK", "394", Yargi.HUKUK, "Tedbirin uygulanması veya tutanağın tebliği", "HMK 103/1-a"),
        Onayar("İhtiyati tedbirden sonra dava açma", HAFTA, 2, "HMK", "397", Yargi.HUKUK, "Tedbirin uygulanmasının istenmesi", "HMK 103/1-a"),
    )),
    Triple("⚖️", "Ceza (CMK)", listOf(
        Onayar("İstinaf başvurusu", HAFTA, 2, "CMK", "273", Yargi.CEZA),
        Onayar("İstinafa cevap", HAFTA, 2, "CMK", "277", Yargi.CEZA),
        Onayar("Temyiz başvurusu", HAFTA, 2, "CMK", "291", Yargi.CEZA),
        Onayar("Temyize cevap", HAFTA, 2, "CMK", "297", Yargi.CEZA),
        Onayar("Karara itiraz", HAFTA, 2, "CMK", "268", Yargi.CEZA),
        Onayar("Kovuşturmaya yer olmadığı kararına itiraz", HAFTA, 2, "CMK", "173", Yargi.CEZA, tatilde = "CMK 331/2"),
    )),
    Triple("🏛️", "İdare (İYUK)", listOf(
        Onayar("Dava açma (idare mahkemesi)", GUN, 60, "IYUK", "7", Yargi.IDARE),
        Onayar("Dava açma (vergi mahkemesi)", GUN, 30, "IYUK", "7", Yargi.IDARE),
        Onayar("Savunma ve cevap dilekçeleri", GUN, 30, "IYUK", "16", Yargi.IDARE),
        Onayar("İstinaf başvurusu", GUN, 30, "IYUK", "45", Yargi.IDARE),
        Onayar("Temyiz başvurusu", GUN, 30, "IYUK", "46", Yargi.IDARE),
        Onayar("İstinafa ve temyize cevap", GUN, 30, "IYUK", "48", Yargi.IDARE),
        Onayar("Yürütmenin durdurulması kararına itiraz", GUN, 7, "IYUK", "27", Yargi.IDARE, tatilde = "İYUK 62"),
        Onayar("İvedi yargılamada dava açma", GUN, 30, "IYUK", "20/A", Yargi.IDARE, tatilde = "İYUK 62"),
        Onayar("İvedi yargılamada temyiz", GUN, 15, "IYUK", "20/A", Yargi.IDARE, tatilde = "İYUK 62"),
        Onayar("Merkezî sınav davası açma", GUN, 10, "IYUK", "20/B", Yargi.IDARE, tatilde = "İYUK 62"),
        Onayar("Merkezî sınav davasında temyiz", GUN, 5, "IYUK", "20/B", Yargi.IDARE, tatilde = "İYUK 62"),
    )),
    Triple("💰", "İcra (İİK)", listOf(
        Onayar("Ödeme emrine itiraz", GUN, 7, "IIK", "62", Yargi.ICRA),
        Onayar("Kambiyo ödeme emrine itiraz ve şikâyet", GUN, 5, "IIK", "168", Yargi.ICRA),
        Onayar("Kira ödeme emrine itiraz", GUN, 7, "IIK", "269", Yargi.ICRA),
        Onayar("Tahliye emrine itiraz", GUN, 7, "IIK", "274", Yargi.ICRA),
        Onayar("İcra mahkemesine şikâyet", GUN, 7, "IIK", "16", Yargi.ICRA),
        Onayar("Haciz ihbarnamesine itiraz (89/1, 89/2)", GUN, 7, "IIK", "89", Yargi.ICRA),
        Onayar("Haciz ihbarnamesine karşı menfi tespit (89/3)", GUN, 15, "IIK", "89", Yargi.ICRA),
        Onayar("İstihkak iddiası", GUN, 7, "IIK", "96", Yargi.ICRA, "Haczin öğrenilmesi"),
        Onayar("Kıymet takdirine şikâyet", GUN, 7, "IIK", "128/a", Yargi.ICRA),
        Onayar("İhalenin feshi", GUN, 7, "IIK", "134", Yargi.ICRA, "İhale"),
        Onayar("Sıra cetveline itiraz (haciz)", GUN, 7, "IIK", "142", Yargi.ICRA),
        Onayar("Sıra cetveline itiraz (iflas)", GUN, 15, "IIK", "235", Yargi.ICRA, "Cetvelin ilanı"),
        Onayar("İhtiyati hacze itiraz", GUN, 7, "IIK", "265", Yargi.ICRA, "Haczin uygulanması veya tutanağın tebliği"),
        Onayar("İhtiyati hacizden sonra takip veya dava", GUN, 7, "IIK", "264", Yargi.ICRA, "Haczin uygulanması veya tutanağın tebliği"),
        Onayar("Borçtan kurtulma davası", GUN, 7, "IIK", "69", Yargi.ICRA, "Geçici kaldırma kararının tefhimi veya tebliği"),
        Onayar("İtirazın kaldırılması", AY, 6, "IIK", "68", Yargi.ICRA, "İtirazın alacaklıya tebliği"),
        Onayar("İtirazın iptali davası", YIL, 1, "IIK", "67", Yargi.ICRA, "İtirazın alacaklıya tebliği"),
        Onayar("İstirdat davası", YIL, 1, "IIK", "72", Yargi.ICRA, "Paranın tamamen ödenmesi"),
        Onayar("Haciz isteme", YIL, 1, "IIK", "78", Yargi.ICRA, "Ödeme emrinin tebliği"),
        Onayar("Satış isteme", YIL, 1, "IIK", "106", Yargi.ICRA, "Haciz"),
        Onayar("İcra mahkemesi kararına istinaf", HAFTA, 2, "IIK", "363", Yargi.ICRA),
        Onayar("İcra mahkemesi işinde temyiz", HAFTA, 2, "IIK", "364", Yargi.ICRA),
    )),
    Triple("👷", "İş", listOf(
        Onayar("İşe iade için arabulucuya başvuru", AY, 1, "ISK", "20", Yargi.MADDI, "Fesih bildiriminin tebliği", tebligle = false),
        Onayar("İşe iade davası", HAFTA, 2, "ISK", "20", Yargi.MADDI, "Arabuluculuk son tutanağı"),
        Onayar("İşe başlamak için işverene başvuru", IS_GUNU, 10, "ISK", "21", Yargi.MADDI, "Kesinleşen kararın tebliği"),
        Onayar("Haklı nedenle derhal fesih", IS_GUNU, 6, "ISK", "26", Yargi.MADDI, "Davranışın öğrenilmesi"),
    )),
    Triple("📚", "Diğer kanunlar", listOf(
        Onayar("Tüketici hakem heyeti kararına itiraz", HAFTA, 2, "TUKETICI", "70", Yargi.MADDI),
        Onayar("Kat malikleri kurulu kararının iptali", AY, 1, "KMK", "33", Yargi.MADDI, "Karar (toplantıya katılmayan için öğrenme)"),
        Onayar("Genel kurul kararının iptali (anonim şirket)", AY, 3, "TTK", "445", Yargi.MADDI, "Karar"),
        Onayar("Mirasın reddi", AY, 3, "TMK", "606", Yargi.MADDI, "Ölümün öğrenilmesi"),
    )),
)
val ONAYARLAR: List<Onayar> = SURE_GRUPLARI.flatMap { it.third }

private val SABIT_TATIL = mapOf(
    (1 to 1) to "Yılbaşı", (4 to 23) to "23 Nisan", (5 to 1) to "1 Mayıs",
    (5 to 19) to "19 Mayıs", (7 to 15) to "15 Temmuz", (8 to 30) to "30 Ağustos",
    (10 to 29) to "29 Ekim",
)

private fun gunler(ad: String, ilk: LocalDate, adet: Int) =
    (0 until adet).associate { ilk.plusDays(it.toLong()) to ad }

// Diyanet takvimine göre. İlan edilmemiş yıllar [SON_BILINEN_YIL]'dan sonradır ve sonuçta uyarı çıkar.
private val DINI_TATIL: Map<LocalDate, String> =
    listOf("2020-05-24", "2021-05-13", "2022-05-02", "2023-04-21", "2024-04-10", "2025-03-30", "2026-03-20", "2027-03-09", "2028-02-26")
        .fold(emptyMap<LocalDate, String>()) { m, t -> m + gunler("Ramazan Bayramı", LocalDate.parse(t), 3) } +
    listOf("2020-07-31", "2021-07-20", "2022-07-09", "2023-06-28", "2024-06-16", "2025-06-06", "2026-05-27", "2027-05-16", "2028-05-05")
        .fold(emptyMap<LocalDate, String>()) { m, t -> m + gunler("Kurban Bayramı", LocalDate.parse(t), 4) }

const val ILK_BILINEN_YIL = 2020
const val SON_BILINEN_YIL = 2027

/** Yargı sürelerinin kanunla durduğu dönemler. Hesap bunları katmaz, sonuçta uyarır. */
private val DURMA = listOf(
    Triple(LocalDate.of(2020, 3, 13), LocalDate.of(2020, 6, 15), "13 Mart - 15 Haziran 2020 arasında yargı süreleri salgın nedeniyle durmuştu (7226 s.K. geçici 1)"),
    Triple(LocalDate.of(2023, 2, 6), LocalDate.of(2023, 4, 6), "6 Şubat - 6 Nisan 2023 arasında deprem nedeniyle süreler durmuştu, bazı yerlerde 1 Mayıs'a kadar (120 sayılı CBK)"),
)

private val TR_SURE = Locale("tr", "TR")
private val TARIH_FMT = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", TR_SURE)
private val KISA_FMT = DateTimeFormatter.ofPattern("d MMMM yyyy", TR_SURE)

fun tarihYaz(d: LocalDate): String = d.format(TARIH_FMT)
fun tarihKisa(d: LocalDate): String = d.format(KISA_FMT)

fun tatilAdi(d: LocalDate): String? =
    SABIT_TATIL[d.monthValue to d.dayOfMonth] ?: DINI_TATIL[d]
    ?: when (d.dayOfWeek) {
        DayOfWeek.SATURDAY -> "Cumartesi"
        DayOfWeek.SUNDAY -> "Pazar"
        else -> null
    }

/** Saat 13.00'te tatil başlayan günler (2429 s.K. 2): bayram arifeleri ve 28 Ekim. */
fun yarimGun(d: LocalDate): String? = when {
    d.monthValue == 10 && d.dayOfMonth == 28 -> "28 Ekim"
    DINI_TATIL[d] == null -> DINI_TATIL[d.plusDays(1)]?.let { "$it arifesi" }
    else -> null
}

private fun isGunu(d: LocalDate) = d.dayOfWeek != DayOfWeek.SUNDAY && (tatilAdi(d) ?: "Cumartesi") == "Cumartesi"

/** 20 Temmuz ile 31 Ağustos arası, iki gün de dâhil (HMK 102, CMK 331, İYUK 61). */
fun adliTatilde(d: LocalDate): Boolean =
    !d.isBefore(LocalDate.of(d.year, 7, 20)) && !d.isAfter(LocalDate.of(d.year, 8, 31))

/**
 * @param son gösterilecek son gün
 * @param soru son gün adli tatile rastlıyor ve uzayıp uzamadığı davaya bağlı; cevap gelene kadar [son] en erken tarihtir
 * @param uzarsa [soru] varsa "uzar" cevabında son gün
 */
data class SureSonuc(val son: LocalDate, val adimlar: List<String>, val uyarilar: List<String>, val soru: Boolean, val uzarsa: LocalDate? = null)

/**
 * @param baslangic [Onayar.bas] olayının günü; [eTebligat] ise tebligatın elektronik adrese ulaştığı gün
 * @param uzar yalnız hukuk ve idarede, son gün adli tatile rastlarsa sorulur:
 * true = iş adli tatile tabi, süre uzar; false = uzamaz; null = henüz cevaplanmadı.
 * Belirsiz her durumda erken tarih verilir; geç tarih hak kaybı doğurur.
 */
fun sureHesapla(baslangic: LocalDate, s: Onayar, uzar: Boolean?, eTebligat: Boolean = false): SureSonuc {
    val adimlar = mutableListOf<String>()
    val uyarilar = mutableListOf<String>()
    val yargi = s.yargi
    val teblig = if (eTebligat && s.tebligle) baslangic.plusDays(5) else baslangic
    adimlar += if (teblig != baslangic) "Elektronik adrese ulaştı: ${tarihYaz(baslangic)}. İzleyen beşinci günün sonunda tebliğ edilmiş sayılır: ${tarihYaz(teblig)} (Tebligat K. 7/a). Bu gün hesaba katılmaz."
        else "${s.bas}: ${tarihYaz(teblig)}. Bu gün hesaba katılmaz."
    val ham = when (s.birim) {
        GUN -> teblig.plusDays(s.n.toLong())
        HAFTA -> teblig.plusWeeks(s.n.toLong())
        AY -> teblig.plusMonths(s.n.toLong())
        YIL -> teblig.plusYears(s.n.toLong())
        else -> generateSequence(teblig.plusDays(1)) { it.plusDays(1) }.filter(::isGunu).elementAt(s.n - 1)
    }
    adimlar += "${s.n} ${BIRIM_AD[s.birim]} sonra: ${tarihYaz(ham)}${if (s.kaynak.isNotEmpty()) " (${s.kaynak})" else ""}"
    if (s.birim == IS_GUNU) {
        uyarilar += "Cumartesi iş günü sayıldı. İş yerinde cumartesi çalışılmıyorsa süre daha geç biter; erken tarih gösteriliyor."
        return SureSonuc(ham, adimlar, uyarilar + takvimUyarilari(teblig, ham), false)
    }

    var d = ham
    val rastliyor = adliTatilde(ham)
    val soru = rastliyor && s.tatilde == null && (yargi == Yargi.HUKUK || yargi == Yargi.IDARE)
    if (rastliyor && s.tatilde != null) adimlar += "Son gün adli tatile rastlıyor ama bu iş tatilde de görülür; süre uzatılmadı, erken tarih gösteriliyor (${s.tatilde})"
    else if (rastliyor) when (yargi) {
        Yargi.HUKUK, Yargi.IDARE -> {
            val yeni = LocalDate.of(ham.year, 9, 7)
            val kural = if (yargi == Yargi.HUKUK) "HMK 104" else "İYUK 8/3"
            when (uzar) {
                true -> {
                    d = yeni
                    adimlar += "Son gün adli tatile rastlıyor, tatil bitiminden sonra ${if (yargi == Yargi.HUKUK) "1 hafta" else "7 gün"} uzar: ${tarihYaz(yeni)} ($kural)"
                }
                false -> adimlar += "Son gün adli tatile rastlıyor ama " +
                    (if (yargi == Yargi.HUKUK) "bu iş adli tatilde de görülür, süre uzamaz (HMK 103)" else "mahkeme çalışmaya ara vermiyor, süre uzamaz (İYUK 61/1)")
                null -> {}
            }
        }
        Yargi.CEZA -> {
            d = LocalDate.of(ham.year, 9, 3)
            adimlar += "Son gün adli tatile rastlıyor, tatil bitiminden sonra 3 gün uzar: ${tarihYaz(d)} (CMK 331)"
        }
        Yargi.ICRA -> adimlar += "Adli tatil icra sürelerini uzatmaz"
        Yargi.MADDI -> adimlar += "Adli tatil bu süreyi uzatmaz"
        Yargi.YOK -> {}
    }

    fun tatilKaydir(b: LocalDate, yaz: Boolean): LocalDate {
        var x = b
        while (true) {
            val t = tatilAdi(x) ?: return x
            val yeni = x.plusDays(1)
            if (yaz) adimlar += "$t tatil, ertesi güne kayar: ${tarihYaz(yeni)} (${yargi.tatilDayanak})"
            x = yeni
        }
    }
    d = tatilKaydir(d, true)

    if (!rastliyor && adliTatilde(d) && (yargi == Yargi.HUKUK || yargi == Yargi.CEZA || yargi == Yargi.IDARE)) {
        uyarilar += "Son gün tatil yüzünden adli tatilin içine kaydı. Uzayıp uzamayacağı tartışmalı olabilir; erken tarih gösteriliyor."
    }
    if (yargi == Yargi.CEZA && rastliyor && s.tatilde == null) {
        uyarilar += "Tutuklu işlerde Yargıtay geçmişte uzamayı kabul etmeyen kararlar da verdi (CGK 2018/1-161 E., 2020/243 K.). Risk almamak için ${tarihKisa(tatilKaydir(ham, false))} esas alınabilir."
    }
    if (yargi == Yargi.CEZA && adliTatilde(teblig) && s.tatilde == null) {
        uyarilar += "Tebliğ adli tatil içinde. Yargıtay sürenin tatil bitince başlayacağını kabul ediyor (CGK 2013/4-544 E., 2014/385 K.); burada erken tarih gösteriliyor."
    }
    val uzarsa = if (soru) tatilKaydir(LocalDate.of(ham.year, 9, 7), false) else null
    return SureSonuc(d, adimlar, uyarilar + takvimUyarilari(teblig, d), soru, uzarsa)
}

private fun takvimUyarilari(teblig: LocalDate, son: LocalDate): List<String> = listOfNotNull(
    yarimGun(son)?.let { "Son gün $it; saat 13.00'te resmî tatil başlıyor. İşlemi öğleden önce tamamlayın." },
    DURMA.firstOrNull { (ilk, bitis, _) -> !teblig.isAfter(bitis) && !son.isBefore(ilk) }?.let { "${it.third}. Hesap bunu katmaz; ayrıca kontrol edin." },
    if (son.year > SON_BILINEN_YIL) "Dini bayram tarihleri ${SON_BILINEN_YIL + 1} için tahminidir, sonrası için tanımlı değildir. Tatil kontrolünü ayrıca yapın."
    else if (son.year < ILK_BILINEN_YIL) "$ILK_BILINEN_YIL öncesinin dini bayram tarihleri tanımlı değil. Tatil kontrolünü ayrıca yapın." else null,
)
