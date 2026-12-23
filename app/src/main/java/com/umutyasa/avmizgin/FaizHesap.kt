package com.umutyasa.avmizgin

import java.time.LocalDate
import java.time.temporal.ChronoUnit

// Faiz hesabının mantığı ve oran tabloları. Ekran kodu içermez; app/src/test altında sınanır.

/** Her oran bir sonrakinin başlangıcına, sonuncusu [gecerlilikSonu] gününün sonuna kadar geçerlidir. */
class FaizTuru(
    val ad: String,
    val aciklama: String,
    val donemler: List<Pair<LocalDate, Double>>,
    val gecerlilikSonu: LocalDate?,
)

/** Oranların bilindiği son gün. Yeni yılın oranları girilince birlikte ilerletilir. */
val ORAN_SONU: LocalDate = LocalDate.of(2026, 12, 31)

val YASAL_FAIZ = FaizTuru(
    "Yasal faiz",
    "3095 sayılı Kanun m.1: 2006'dan 31.5.2024'e kadar %9, 1.6.2024'ten 30.7.2026'ya kadar %24, 31.7.2026'dan itibaren %31. Dönem geçişlerinde oran kendiliğinden bölünür.",
    listOf(
        LocalDate.of(2006, 1, 1) to 9.0,      // 2005/9831 sayılı BKK
        LocalDate.of(2024, 6, 1) to 24.0,     // 8485 sayılı CK
        LocalDate.of(2026, 7, 31) to 31.0,    // 7589 sayılı Kanun m.10: 31.12.2025 reeskont oranının (%38,75) %80'i
    ),
    ORAN_SONU,
)

// 3095 s.K. m.2/2: önceki yılın 31 Aralık avans oranı; 30 Haziran'da fark 5 puan ve üstüyse ikinci yarıda 30 Haziran oranı.
// TCMB avans oranları: 31.12.2017 %9,75 · 29.6.2018 %19,50 · 21.12.2019 %13,75 · 13.6.2020 %10 · 19.12.2020 %16,75 · 31.12.2021 %15,75 ·
// 31.12.2022 %10,75 · 24.6.2023 %16,75 · 23.12.2023 %44,25 · 1.4.2024 %51,75 · 28.12.2024 %49,25 · 8.3.2025 %44,25 · 20.12.2025 %39,75
val AVANS_FAIZI = FaizTuru(
    "Avans faizi",
    "Ticari işlerde temerrüt faizi (3095 sayılı Kanun m.2/2): Merkez Bankası'nın avans oranı. 2024: %44,25 ve ikinci yarı %51,75; 2025: %49,25 ve ikinci yarı %44,25; 2026: %39,75.",
    listOf(
        LocalDate.of(2018, 1, 1) to 9.75,
        LocalDate.of(2018, 7, 1) to 19.5,
        LocalDate.of(2020, 1, 1) to 13.75,
        LocalDate.of(2021, 1, 1) to 16.75,
        LocalDate.of(2022, 1, 1) to 15.75,
        LocalDate.of(2023, 1, 1) to 10.75,
        LocalDate.of(2023, 7, 1) to 16.75,
        LocalDate.of(2024, 1, 1) to 44.25,
        LocalDate.of(2024, 7, 1) to 51.75,
        LocalDate.of(2025, 1, 1) to 49.25,
        LocalDate.of(2025, 7, 1) to 44.25,
        LocalDate.of(2026, 1, 1) to 39.75,
    ),
    ORAN_SONU,
)

val GEC_ODEME_FAIZI = FaizTuru(
    "Geç ödeme (TTK 1530)",
    "Yalnız mal ve hizmet tedarikinde geç ödeme için (TTK m.1530): 2024 %48, 2025 %53,25, 2026 %43. Diğer ticari alacaklarda avans faizi kullanılır.",
    listOf(
        LocalDate.of(2024, 1, 1) to 48.0,
        LocalDate.of(2025, 1, 1) to 53.25,
        LocalDate.of(2026, 1, 1) to 43.0,
    ),
    ORAN_SONU,
)

fun ozelFaiz(oran: Double) = FaizTuru("Özel oran", "", listOf(LocalDate.of(1900, 1, 1) to oran), null)

/** [oran] null ise o dönemin oranı uygulamada yok; tutar hesaba katılmamıştır. */
data class FaizSatir(val bas: LocalDate, val bit: LocalDate, val gun: Long, val oran: Double?, val tutar: Double)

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
        liste += FaizSatir(ds, de, g, o, if (o == null) 0.0 else ana * o / 100.0 * g / 365.0)
    }
    return liste
}
