package com.umutyasa.avmizgin

/** Alt menünün sekmeleri. Favoriler menüde yoktur, ana ekrandan açılır. */
object Sekme { const val KANUNLAR = 0; const val ARA = 1; const val ICTIHAT = 2; const val FAVORI = 3; const val HESAP = 4; const val DOSYALAR = 5 }

/**
 * Uygulamada bir yer: hangi sekme, hangi kanun, üstünde açık madde ya da karar.
 * @param kanun Kanunlar sekmesinde açık kanun
 * @param maddeKod @param madde üstte açık madde
 * @param kaydirma maddenin bırakılan satırı
 * @param karar üstte açık kararın künyesi ([Karar] alanları)
 * @param arama İçtihat sekmesindeki arama: yazılan, aranan, süzgeç
 */
data class Yer(
    val sekme: Int = Sekme.KANUNLAR, val kanun: String? = null,
    val maddeKod: String? = null, val madde: String? = null, val kaydirma: Int = 0, val vurgu: List<String> = emptyList(),
    val dosya: Long? = null, val karar: List<String>? = null, val arama: List<String>? = null,
) {
    /** Telefon uygulamayı kapatırsa saklanan biçim; [oku] geri çevirir. */
    fun yaz(): String = listOf(sekme, kanun, maddeKod, madde, kaydirma, vurgu.joinToString(IC), dosya, karar?.joinToString(IC), arama?.joinToString(IC))
        .joinToString(DIS) { it?.toString()?.let { s -> "+$s" } ?: "" }

    companion object {
        private const val DIS = "\u001F"
        private const val IC = "\u001E"

        fun oku(s: String): Yer? {
            val a = s.split(DIS).map { if (it.isEmpty()) null else it.drop(1) }
            if (a.size != 9) return null
            return Yer(
                a[0]?.toIntOrNull() ?: return null, a[1], a[2], a[3], a[4]?.toIntOrNull() ?: 0, a[5].orEmpty().split(IC).filter { it.isNotEmpty() },
                a[6]?.toLongOrNull(), a[7]?.split(IC), a[8]?.split(IC),
            )
        }
    }
}

/**
 * Geri tuşunun izlediği yol. Yeni bir yere geçmeden önce bulunulan yer eklenir, geri tuşu sonuncuya döner.
 * Bir sekmeye menüden geçilince o sekmenin eski durakları silinir; böylece yol uzamaz ve geri tuşu aynı ekranlarda dolanmaz.
 */
data class Yol(val duraklar: List<Yer> = emptyList()) {
    val bos: Boolean get() = duraklar.isEmpty()
    fun ekle(y: Yer): Yol = if (duraklar.lastOrNull() == y) this else Yol((duraklar + y).takeLast(EN_COK))
    fun sekmeye(i: Int, simdi: Yer): Yol = Yol(duraklar.filter { it.sekme != i }).let { if (simdi.sekme == i) it else it.ekle(simdi) }
    fun geri(): Pair<Yer, Yol>? = duraklar.lastOrNull()?.let { it to Yol(duraklar.dropLast(1)) }

    private companion object { const val EN_COK = 30 }
}
