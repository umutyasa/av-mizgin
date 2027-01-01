package com.umutyasa.avmizgin

// Kanun metninde ilk günkü tutarıyla duran, her yıl yeniden değerleme oranıyla artan parasal sınırlar.
// Yeni yılın tutarı, VUK Genel Tebliği yayımlanınca (kasım sonu) oranlar.json'a eklenir; hesap kuralını SinirTest denetler.

/** @param kural hangi yılın tutarının uygulandığı ve dayanağı  @param tutar [ILK_SINIR_YILI]'ndan başlayarak yıl yıl, TL */
class Sinir(val kod: String, val maddeler: List<String>, val konu: String, val kural: String, val tutar: List<Int>)

val ILK_SINIR_YILI: Int get() = Oranlar.v.ilkSinirYili
val SINIR_KAYNAGI: String get() = Oranlar.v.sinirKaynagi
val SINIRLAR: List<Sinir> get() = Oranlar.v.sinirlar

fun sinirBul(kod: String, no: String): Sinir? = SINIRLAR.firstOrNull { it.kod == kod && no in it.maddeler }
