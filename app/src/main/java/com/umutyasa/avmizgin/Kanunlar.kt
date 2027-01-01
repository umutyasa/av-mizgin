package com.umutyasa.avmizgin

import androidx.compose.ui.graphics.Color

/** @param not resmî metinden eksik bir yer varsa kanunun sayfasında söylenir */
data class Kanun(val kod: String, val kisa: String, val ad: String, val no: String, val emoji: String, val not: String = "")
data class Grup(val baslik: String, val emoji: String, val renk: Color, val kanunlar: List<Kanun>)

val GRUPLAR = listOf(
    Grup("Anayasa Hukuku", "🏛️", Color(0xFF8E2C3A), listOf(
        Kanun("ANAYASA", "Anayasa", "Türkiye Cumhuriyeti Anayasası", "2709", "🇹🇷"),
    )),
    Grup("Ceza Hukuku", "⚖️", Color(0xFF1F5FA8), listOf(
        Kanun("TCK", "TCK", "Türk Ceza Kanunu", "5237", "🔨"),
        Kanun("CMK", "CMK", "Ceza Muhakemesi Kanunu", "5271", "📋"),
        Kanun("INFAZ", "CGTİK", "Ceza ve Güvenlik Tedbirlerinin İnfazı Hakkında Kanun", "5275", "⛓️"),
        Kanun("KABAHATLER", "Kabahatler K.", "Kabahatler Kanunu", "5326", "🚯"),
    )),
    Grup("Medeni ve Borçlar Hukuku", "🏠", Color(0xFF2E7D5B), listOf(
        Kanun("TMK", "TMK", "Türk Medeni Kanunu", "4721", "👨‍👩‍👧"),
        Kanun("TBK", "TBK", "Türk Borçlar Kanunu", "6098", "🤝"),
        Kanun("KMK", "KMK", "Kat Mülkiyeti Kanunu", "634", "🏘️"),
        Kanun("AILE", "6284", "Ailenin Korunması ve Kadına Karşı Şiddetin Önlenmesine Dair Kanun", "6284", "💜"),
        Kanun("FAIZ", "3095", "Kanuni Faiz ve Temerrüt Faizine İlişkin Kanun", "3095", "📈"),
    )),
    Grup("Ticaret Hukuku", "🏢", Color(0xFF0E7C86), listOf(
        Kanun("TTK", "TTK", "Türk Ticaret Kanunu", "6102", "🏢"),
    )),
    Grup("Vergi Hukuku", "💼", Color(0xFF8A5A00), listOf(
        Kanun("VUK", "VUK", "Vergi Usul Kanunu", "213", "💼"),
        Kanun("AATUHK", "AATUHK", "Amme Alacaklarının Tahsil Usulü Hakkında Kanun", "6183", "🧾"),
        Kanun("HARCLAR", "Harçlar K.", "Harçlar Kanunu", "492", "🏦", "Kanuna ekli (1)-(9) sayılı tarifeler burada yok. 2027 yargı harçları: Hesap › Harç."),
    )),
    Grup("Avukatlık", "🎓", Color(0xFF6B4F2A), listOf(
        Kanun("AVUKATLIK", "Avukatlık K.", "Avukatlık Kanunu", "1136", "🎓"),
    )),
    Grup("İdare Hukuku", "🏛️", Color(0xFF5A6B2E), listOf(
        Kanun("IYUK", "İYUK", "İdari Yargılama Usulü Kanunu", "2577", "🏛️"),
        Kanun("TRAFIK", "KTK", "Karayolları Trafik Kanunu", "2918", "🚦"),
    )),
    Grup("Tüketici ve Veri", "🛒", Color(0xFFB0426B), listOf(
        Kanun("TUKETICI", "TKHK", "Tüketicinin Korunması Hakkında Kanun", "6502", "🛒"),
        Kanun("KVKK", "KVKK", "Kişisel Verilerin Korunması Kanunu", "6698", "🔒"),
    )),
    Grup("Usul ve İcra Hukuku", "📜", Color(0xFF7A4FB0), listOf(
        Kanun("HMK", "HMK", "Hukuk Muhakemeleri Kanunu", "6100", "📑"),
        Kanun("IIK", "İİK", "İcra ve İflas Kanunu", "2004", "💰"),
        Kanun("TEBLIGAT", "Tebligat K.", "Tebligat Kanunu", "7201", "✉️"),
        Kanun("ARABULUCULUK", "Arabuluculuk", "Hukuk Uyuşmazlıklarında Arabuluculuk Kanunu", "6325", "🕊️"),
        Kanun("MOHUK", "MÖHUK", "Milletlerarası Özel Hukuk ve Usul Hukuku Hakkında Kanun", "5718", "🌍"),
    )),
    Grup("İş Hukuku", "👷", Color(0xFFC46A1A), listOf(
        Kanun("ISK", "İş K.", "İş Kanunu", "4857", "🧰"),
        Kanun("IMK", "İş Mah. K.", "İş Mahkemeleri Kanunu", "7036", "🏭"),
        Kanun("SGK", "5510", "Sosyal Sigortalar ve Genel Sağlık Sigortası Kanunu", "5510", "🛡️"),
    )),
)

private val TERTIP = mapOf("2004" to 3, "7201" to 3, "213" to 4, "6183" to 3)

/** Kanunun mevzuat.gov.tr'deki resmî sayfası. */
fun resmiAdres(k: Kanun) = "https://www.mevzuat.gov.tr/mevzuat?MevzuatNo=${k.no}&MevzuatTur=1&MevzuatTertip=${TERTIP[k.no] ?: 5}"

fun kanunBul(kod: String): Kanun? = GRUPLAR.flatMap { it.kanunlar }.firstOrNull { it.kod == kod }
fun grupRengi(kod: String): Color = GRUPLAR.firstOrNull { g -> g.kanunlar.any { it.kod == kod } }?.renk ?: Lacivert

fun String.bas(): String = replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale("tr", "TR")) else it.toString() }
