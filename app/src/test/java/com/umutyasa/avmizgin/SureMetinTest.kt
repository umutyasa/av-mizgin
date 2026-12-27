package com.umutyasa.avmizgin

import org.junit.Assert.assertTrue
import org.junit.Test

/** Hazır süreler, uygulamadaki kanun metninin kendisiyle karşılaştırılır; kanun değişip metin yenilenince buradan anlaşılır. */
class SureMetinTest {
    private val sayi = mapOf(1 to "bir", 2 to "iki", 3 to "üç", 5 to "beş", 6 to "altı", 7 to "yedi", 10 to "on", 15 to "on ?beş", 30 to "otuz", 60 to "altmış")
    private val birim = listOf("gün(?:dür)?", "hafta(?:dır)?", "ay", "(?:yıl|sene)", "iş ?günü")

    @Test fun her_hazir_sure_kanun_metninde_yazili() {
        for (o in ONAYARLAR) {
            if (o.kod == "HMK" && o.no == "366") continue // temyize cevap: 366, istinafın 347 nci maddesine gönderir
            val metin = isaretsiz(Mevzuat.madde(o.kod, o.no).metin)
            val soz = if (o.kod == "IYUK" && o.no == "7") sayi.getValue(o.n) else "(?<!\\p{L})${sayi.getValue(o.n)} ${birim[o.birim]}(?!\\p{L})"
            assertTrue("${o.ad} (${o.kaynak}): metinde \"$soz\" yok", Regex(soz).containsMatchIn(metin))
        }
        assertTrue("347" in Mevzuat.madde("HMK", "366").metin || "349" in Mevzuat.madde("HMK", "366").metin)
    }

    @Test fun dayanak_maddeler_metinde_var() {
        assertTrue("beşinci günün sonunda" in Mevzuat.madde("TEBLIGAT", "7/a").metin)
        for ((kod, no) in listOf("HMK" to "445", "CMK" to "38/A", "IIK" to "8/a")) assertTrue("$kod $no", "süre gün sonunda biter" in Mevzuat.madde(kod, no).metin)
        assertTrue("elektronik işlemler" in Mevzuat.madde("IYUK", "31").metin)
    }
}
