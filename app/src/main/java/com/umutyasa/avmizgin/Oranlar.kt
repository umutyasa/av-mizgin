package com.umutyasa.avmizgin

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

// Her yıl değişen sayılar: faiz oranları, parasal sınırlar, yargı harçları, avukatlık asgari ücret tarifesi.
// Hepsi src/main/resources/oranlar.json'dadır. Tutarlar kuruş, oranlar yüzdedir; yalnız nispi harç binde, sınırlar TL'dir.

/** @param tutar ve @param oran adıyla okunur; adlar oranlar.json'daki gibidir */
class HarcTarifesi(val yil: Int, val kaynak: String, private val oran: Map<String, Double>, private val tutar: Map<String, Long>) {
    fun tutar(ad: String): Long = tutar.getValue(ad)
    fun oran(ad: String): Double = oran.getValue(ad)
}

/** @param dilimler (dilimin genişliği, yüzde); son dilimin genişliği 0'dır, üst sınırı yoktur  @param merciler (yargı yeri, maktu ücret) */
class UcretTarifesi(val ad: String, val kaynak: String, val dilimler: List<Pair<Long, Double>>, val icraMaktu: Long, val merciler: List<Pair<String, Long>>)

class OranVerisi(
    val surum: Int, val faizler: List<FaizTuru>, val ilkSinirYili: Int, val sinirKaynagi: String, val sinirlar: List<Sinir>,
    val harc: HarcTarifesi, val ucret: UcretTarifesi,
)

object Oranlar {
    /** Uygulamanın içinde gelen veri. Okunamazsa paket bozuktur; hata gizlenmez. */
    val paketteki: OranVerisi by lazy { oku(Oranlar::class.java.getResourceAsStream("/oranlar.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }) }

    @Volatile private var inen: OranVerisi? = null
    val v: OranVerisi get() = inen ?: paketteki

    /** İnternetten gelen veri ancak paketteki veriden yeniyse kullanılır. */
    fun indi(yeni: OranVerisi) { if (yeni.surum > paketteki.surum) inen = yeni }

    /** Testler inen veriyi geri alır. */
    internal fun paketeDon() { inen = null }

    private fun <T> JSONArray.liste(f: (Int) -> T): List<T> = (0 until length()).map(f)
    private fun JSONArray.cift(i: Int): JSONArray = getJSONArray(i)

    fun oku(metin: String): OranVerisi {
        val o = JSONObject(metin)
        val s = o.getJSONObject("sinir")
        val h = o.getJSONObject("harc")
        val u = o.getJSONObject("ucret")
        fun adlar(x: JSONObject) = x.keys().asSequence().toList()
        return OranVerisi(
            o.getInt("surum"),
            o.getJSONArray("faiz").let { a ->
                a.liste { i ->
                    val f = a.getJSONObject(i)
                    FaizTuru(f.getString("ad"), f.getString("aciklama"), f.getJSONArray("donem").let { d -> d.liste { j -> LocalDate.parse(d.cift(j).getString(0)) to d.cift(j).getDouble(1) } }, LocalDate.parse(f.getString("son")))
                }
            },
            s.getInt("ilkYil"), s.getString("kaynak"),
            s.getJSONArray("liste").let { a ->
                a.liste { i ->
                    val x = a.getJSONObject(i)
                    Sinir(x.getString("kod"), x.getJSONArray("maddeler").let { m -> m.liste { j -> m.getString(j) } }, x.getString("konu"), x.getString("kural"), x.getJSONArray("tutar").let { t -> t.liste { j -> t.getInt(j) } })
                }
            },
            HarcTarifesi(h.getInt("yil"), h.getString("kaynak"), h.getJSONObject("oran").let { x -> adlar(x).associateWith { x.getDouble(it) } }, h.getJSONObject("tutar").let { x -> adlar(x).associateWith { x.getLong(it) } }),
            UcretTarifesi(
                u.getString("ad"), u.getString("kaynak"), u.getJSONArray("dilim").let { d -> d.liste { i -> d.cift(i).getLong(0) to d.cift(i).getDouble(1) } },
                u.getLong("icraMaktu"), u.getJSONArray("merci").let { m -> m.liste { i -> m.cift(i).getString(0) to m.cift(i).getLong(1) } },
            ),
        )
    }
}
