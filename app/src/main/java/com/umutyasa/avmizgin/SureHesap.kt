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
val BIRIM_AD = listOf("gün", "hafta", "ay", "yıl")

/** Adli tatilin süreye etkisi yargı koluna göre değişir. */
enum class Yargi(val ad: String, val tatilDayanak: String) {
    HUKUK("Hukuk", "HMK 93"),
    CEZA("Ceza", "CMK 39"),
    IDARE("İdare", "İYUK 8"),
    ICRA("İcra", "İİK 19"),
    YOK("Uzama yok", "HMK 93, CMK 39, İYUK 8"),
}

data class Onayar(val ad: String, val birim: Int, val n: Int, val kod: String, val no: String, val yargi: Yargi)

val SURE_GRUPLARI: List<Triple<String, String, List<Onayar>>> = listOf(
    Triple("📜", "Hukuk (HMK)", listOf(
        Onayar("İstinaf başvurusu", HAFTA, 2, "HMK", "345", Yargi.HUKUK),
        Onayar("Temyiz başvurusu", HAFTA, 2, "HMK", "361", Yargi.HUKUK),
        Onayar("Cevap dilekçesi", HAFTA, 2, "HMK", "127", Yargi.HUKUK),
        Onayar("İstinafa cevap", HAFTA, 2, "HMK", "347", Yargi.HUKUK),
    )),
    Triple("⚖️", "Ceza (CMK)", listOf(
        Onayar("İstinaf başvurusu", HAFTA, 2, "CMK", "273", Yargi.CEZA),
        Onayar("Temyiz başvurusu", HAFTA, 2, "CMK", "291", Yargi.CEZA),
        Onayar("Karara itiraz", HAFTA, 2, "CMK", "268", Yargi.CEZA),
    )),
    Triple("🏛️", "İdare (İYUK)", listOf(
        Onayar("Dava açma (idare mahkemesi)", GUN, 60, "IYUK", "7", Yargi.IDARE),
        Onayar("Dava açma (vergi mahkemesi)", GUN, 30, "IYUK", "7", Yargi.IDARE),
    )),
    Triple("💰", "İcra (İİK)", listOf(
        Onayar("Ödeme emrine itiraz", GUN, 7, "IIK", "62", Yargi.ICRA),
        Onayar("İcra mahkemesine şikâyet", GUN, 7, "IIK", "16", Yargi.ICRA),
        Onayar("Cetvele itiraz", GUN, 7, "IIK", "142", Yargi.ICRA),
        Onayar("İtirazın iptali davası", YIL, 1, "IIK", "67", Yargi.ICRA),
        Onayar("İtirazın kaldırılması", AY, 6, "IIK", "68", Yargi.ICRA),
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

// Diyanet takvimine göre (2025-2027); 2028 tarihleri tahminidir.
private val DINI_TATIL: Map<LocalDate, String> =
    gunler("Ramazan Bayramı", LocalDate.of(2025, 3, 30), 3) +
    gunler("Kurban Bayramı", LocalDate.of(2025, 6, 6), 4) +
    gunler("Ramazan Bayramı", LocalDate.of(2026, 3, 20), 3) +
    gunler("Kurban Bayramı", LocalDate.of(2026, 5, 27), 4) +
    gunler("Ramazan Bayramı", LocalDate.of(2027, 3, 9), 3) +
    gunler("Kurban Bayramı", LocalDate.of(2027, 5, 16), 4) +
    gunler("Ramazan Bayramı", LocalDate.of(2028, 2, 27), 3) +
    gunler("Kurban Bayramı", LocalDate.of(2028, 5, 5), 4)

const val ILK_BILINEN_YIL = 2025
const val SON_BILINEN_YIL = 2027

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
 * @param uzar yalnız hukuk ve idarede, son gün adli tatile rastlarsa sorulur:
 * true = iş adli tatile tabi, süre uzar; false = uzamaz; null = henüz cevaplanmadı.
 * Belirsiz her durumda erken tarih verilir; geç tarih hak kaybı doğurur.
 */
fun sureHesapla(teblig: LocalDate, birim: Int, n: Int, yargi: Yargi, uzar: Boolean?, kaynak: String): SureSonuc {
    val adimlar = mutableListOf("Tebliğ veya öğrenme: ${tarihYaz(teblig)}. Bu gün hesaba katılmaz.")
    val uyarilar = mutableListOf<String>()
    val ham = when (birim) {
        GUN -> teblig.plusDays(n.toLong())
        HAFTA -> teblig.plusWeeks(n.toLong())
        AY -> teblig.plusMonths(n.toLong())
        else -> teblig.plusYears(n.toLong())
    }
    adimlar += "$n ${BIRIM_AD[birim]} sonra: ${tarihYaz(ham)}${if (kaynak.isNotEmpty()) " ($kaynak)" else ""}"

    var d = ham
    val rastliyor = adliTatilde(ham)
    val soru = rastliyor && (yargi == Yargi.HUKUK || yargi == Yargi.IDARE)
    if (rastliyor) when (yargi) {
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
            d = LocalDate.of(ham.year, 9, 4)
            adimlar += "Son gün adli tatile rastlıyor, tatil bitiminden sonra 3 gün uzar: ${tarihYaz(d)} (CMK 331)"
        }
        Yargi.ICRA -> adimlar += "Adli tatil icra sürelerini uzatmaz"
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
    if (yargi == Yargi.CEZA && rastliyor) {
        uyarilar += "Tutuklu işlerde Yargıtay geçmişte uzamayı kabul etmeyen kararlar da verdi (CGK 2018/1-161 E., 2020/243 K.). Risk almamak için ${tarihKisa(tatilKaydir(ham, false))} esas alınabilir."
    }
    if (yargi == Yargi.CEZA && adliTatilde(teblig)) {
        uyarilar += "Tebliğ adli tatil içinde. Yargıtay sürenin tatil bitince başlayacağını kabul ediyor (CGK 2013/4-544 E., 2014/385 K.); burada erken tarih gösteriliyor."
    }
    if (d.year > SON_BILINEN_YIL) {
        uyarilar += "Dini bayram tarihleri ${SON_BILINEN_YIL + 1} için tahminidir, sonrası için tanımlı değildir. Tatil kontrolünü ayrıca yapın."
    } else if (d.year < ILK_BILINEN_YIL) {
        uyarilar += "$ILK_BILINEN_YIL öncesinin dini bayram tarihleri tanımlı değil. Tatil kontrolünü ayrıca yapın."
    }
    val uzarsa = if (soru) tatilKaydir(LocalDate.of(ham.year, 9, 7), false) else null
    return SureSonuc(d, adimlar, uyarilar, soru, uzarsa)
}
