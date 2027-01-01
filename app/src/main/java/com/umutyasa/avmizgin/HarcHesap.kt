package com.umutyasa.avmizgin

import kotlin.math.roundToLong

// Yargı harcı ve vekâlet ücreti hesabı. Tutarlar kuruştur, tarifeler oranlar.json'dadır. Ekran kodu içermez; app/src/ortakTest altında sınanır.

data class HarcSatir(val ad: String, val tutar: Long, val aciklama: String = "")

enum class DavaKonusu(val ad: String) { PARA("Konusu para"), OLUM("Ölüm, yaralanma tazminatı"), MAKTU("Konusu para değil") }

private fun yuzde(tutar: Long, oran: Double) = (tutar * oran / 100).roundToLong()

/** Nispi karar ve ilam harcı; maktu harçtan az olamaz. */
fun nispiHarc(t: HarcTarifesi, deger: Long): Long = maxOf((deger * t.oran("nispi") / 1000).roundToLong(), t.tutar("maktu"))

/**
 * Dava açılırken ödenen harçlar. Nispi harcın dörtte biri, ölüm ve yaralanma tazminatında yirmide biri peşin alınır (Harçlar K. 28/a);
 * mahkemeler peşin kısımda da maktu harcın altına inmez.
 */
fun davaHarci(t: HarcTarifesi, sulh: Boolean, konu: DavaKonusu, deger: Long): List<HarcSatir> = listOf(
    HarcSatir("Başvurma harcı", t.tutar(if (sulh) "basvurmaSulh" else "basvurmaAsliye")),
    when (konu) {
        DavaKonusu.MAKTU -> HarcSatir("Karar ve ilam harcı, maktu", t.tutar("maktu"))
        else -> {
            val p = (deger * t.oran("nispi") / 1000 * t.oran(if (konu == DavaKonusu.OLUM) "pesinOlum" else "pesin") / 100).roundToLong()
            HarcSatir("Peşin karar ve ilam harcı", maxOf(p, t.tutar("maktu")), if (p < t.tutar("maktu")) "En az tutar uygulandı" else if (konu == DavaKonusu.OLUM) "Nispi harcın yirmide biri" else "Nispi harcın dörtte biri")
        }
    },
    HarcSatir("Vekâletname sureti harcı", t.tutar("vekaletSureti")),
)

/** @param hukmedilen aleyhine para hükmedilen davalı başvuruyorsa hükmedilen tutar; davacı başvuruyorsa ya da dava reddedilmişse null */
fun kanunYoluHarci(t: HarcTarifesi, temyiz: Boolean, hukmedilen: Long?): List<HarcSatir> {
    val p = hukmedilen?.let { (it * t.oran("nispi") / 1000 * t.oran("pesin") / 100).roundToLong() } ?: 0L
    return listOf(
        HarcSatir(if (temyiz) "Temyiz yoluna başvurma harcı" else "İstinaf yoluna başvurma harcı", t.tutar(if (temyiz) "temyiz" else "istinaf")),
        HarcSatir("Karar harcı", maxOf(p, t.tutar("maktu")), if (p > t.tutar("maktu")) "Hükmedilen tutarın nispi harcının dörtte biri" else "Maktu"),
    )
}

/** İcra takibi başlatırken. Peşin harç ilamlı takipte alınmaz; sonunda tahsil harcından düşülür (Harçlar K. 29). */
fun icraAcilisHarci(t: HarcTarifesi, alacak: Long, ilamli: Boolean): List<HarcSatir> = listOfNotNull(
    HarcSatir("İcraya başvurma harcı", t.tutar("icraBasvurma")),
    if (ilamli) null else HarcSatir("Peşin harç", yuzde(alacak, t.oran("icraPesin")), "Alacağın binde 5'i"),
    HarcSatir("Vekâletname sureti harcı", t.tutar("vekaletSureti")),
)

enum class TahsilAsamasi(val ad: String, val oran: String) {
    ONCE("Hacizden önce", "tahsilOnce"), HACIZ("Hacizden sonra, satıştan önce", "tahsilHaciz"), SATIS("Satışla", "tahsilSatis"), MAAS("Maaş haczi", "tahsilMaas")
}

fun tahsilHarci(t: HarcTarifesi, tutar: Long, a: TahsilAsamasi): Long = yuzde(tutar, t.oran(a.oran))
fun cezaeviHarci(t: HarcTarifesi, tutar: Long): Long = yuzde(tutar, t.oran("cezaevi"))

// ---------- Vekâlet ücreti ----------

/** Bir dilimin katkısı: bu dilime düşen tutar, oran, ücret. */
data class UcretDilimi(val tutar: Long, val oran: Double, val ucret: Long)

fun ucretDilimleri(t: UcretTarifesi, deger: Long): List<UcretDilimi> {
    val l = mutableListOf<UcretDilimi>()
    var kalan = deger
    for ((genislik, oran) in t.dilimler) {
        if (kalan <= 0) break
        val x = if (genislik == 0L) kalan else minOf(kalan, genislik)
        l += UcretDilimi(x, oran, yuzde(x, oran))
        kalan -= x
    }
    return l
}

/** @param neden sonucu belirleyen kural */
data class UcretSonuc(val ucret: Long, val nispi: Long, val dilimler: List<UcretDilimi>, val neden: String)

/**
 * Tarifeye göre asgari ücret: dilimlerle hesaplanır, yargı yerinin maktu ücretinden az olamaz, hüküm altına alınan tutarı da geçemez (AAÜT m.13).
 * @param deger konusu para olmayan işte 0
 */
fun vekaletUcreti(t: UcretTarifesi, deger: Long, maktu: Long): UcretSonuc {
    if (deger <= 0) return UcretSonuc(maktu, 0, emptyList(), "Konusu para olmayan işte maktu ücret uygulanır.")
    val d = ucretDilimleri(t, deger)
    val n = d.sumOf { it.ucret }
    return when {
        maxOf(n, maktu) > deger -> UcretSonuc(deger, n, d, "Maktu ücret ${tutarYaz(maktu)}, ancak ücret asıl alacağı geçemez (AAÜT m.13).")
        n < maktu -> UcretSonuc(maktu, n, d, "Dilimlerle bulunan ${tutarYaz(n)}, maktu ücretin altında kaldığı için maktu ücret uygulandı (AAÜT m.13).")
        else -> UcretSonuc(n, n, d, "Dilimlerle hesaplandı.")
    }
}

/** Paylaşılan ve dosyaya eklenen döküm. */
fun harcDokumu(baslik: String, girdi: List<String>, satirlar: List<HarcSatir>, toplamAdi: String, kaynak: String): String = buildString {
    append(baslik).append("\n\n")
    girdi.forEach { append(it).append("\n") }
    if (girdi.isNotEmpty()) append("\n")
    satirlar.forEach { append("- ${it.ad}: ${tutarYaz(it.tutar)}${if (it.aciklama.isEmpty()) "" else " (${it.aciklama})"}\n") }
    append("\n").append(toplamAdi).append(": ").append(tutarYaz(satirlar.sumOf { it.tutar })).append("\n\nKaynak: ").append(kaynak)
}
