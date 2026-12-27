package com.umutyasa.avmizgin

// Kanun metninde ilk günkü tutarıyla duran, her yıl yeniden değerleme oranıyla artan parasal sınırlar.
// Yeni yılın tutarı, VUK Genel Tebliği yayımlanınca (kasım sonu) listelerin sonuna eklenir; hesap kuralını SinirTest denetler.

const val ILK_SINIR_YILI = 2024
const val SINIR_KAYNAGI = "2027 tutarları: yeniden değerleme oranı %27,83 (VUK Genel Tebliği 599, RG 24.11.2026/33440)."

/** @param kural hangi yılın tutarının uygulandığı ve dayanağı  @param tutar [ILK_SINIR_YILI]'ndan başlayarak yıl yıl, TL */
class Sinir(val kod: String, val maddeler: List<String>, val konu: String, val kural: String, vararg val tutar: Int)

private const val DAVA_HMK = "Davanın açıldığı yılın tutarı uygulanır (HMK ek 1)."
private const val DAVA_IYUK = "Davanın açıldığı yılın tutarı uygulanır (İYUK ek 1)."
private const val DAVA_IIK = "Şikâyetin yapıldığı veya davanın açıldığı yılın tutarı uygulanır (İİK ek 1)."

val SINIRLAR = listOf(
    Sinir("HMK", listOf("200", "201"), "Senetle ispat sınırı", "Hukuki işlemin yapıldığı yılın tutarı uygulanır (HMK ek 1).", 23_450, 33_000, 41_000, 52_000),
    Sinir("HMK", listOf("341"), "İstinaf sınırı", DAVA_HMK, 28_250, 40_000, 50_000, 63_000),
    Sinir("HMK", listOf("362"), "Temyiz sınırı", DAVA_HMK, 378_290, 544_000, 682_000, 871_000),
    Sinir("HMK", listOf("369"), "Temyizde duruşma sınırı", DAVA_HMK, 567_520, 816_000, 1_023_000, 1_307_000),
    Sinir("IIK", listOf("363"), "İstinaf sınırı", DAVA_IIK, 66_090, 95_000, 119_000, 152_000),
    Sinir("IIK", listOf("364"), "Temyiz sınırı", DAVA_IIK, 378_290, 544_000, 682_000, 871_000),
    Sinir("IYUK", listOf("17"), "Duruşma sınırı", DAVA_IYUK, 270_000, 388_000, 486_000, 621_000),
    Sinir("IYUK", listOf("45"), "İstinaf sınırı", DAVA_IYUK, 31_000, 44_000, 55_000, 70_000),
    Sinir("IYUK", listOf("46"), "Temyiz sınırı", DAVA_IYUK, 920_000, 1_324_000, 1_661_000, 2_123_000),
    Sinir("TUKETICI", listOf("68"), "Tüketici hakem heyeti sınırı", "Başvurunun yapıldığı yılın tutarı uygulanır (TKHK 68/4).", 104_000, 149_000, 186_000, 237_000),
)

fun sinirBul(kod: String, no: String): Sinir? = SINIRLAR.firstOrNull { it.kod == kod && no in it.maddeler }
