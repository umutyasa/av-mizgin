package com.umutyasa.avmizgin

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** Dilekçelere yazılan avukat bilgileri. Telefonda ve parolalı yedekte durur. */
data class Profil(val ad: String = "", val baro: String = "", val sicil: String = "", val adres: String = "", val telefon: String = "", val eposta: String = "") {
    val bos: Boolean get() = this == Profil()
    fun yaz(): String = if (bos) "" else JSONObject().put("ad", ad).put("baro", baro).put("sicil", sicil).put("adres", adres).put("telefon", telefon).put("eposta", eposta).toString()

    companion object {
        private const val AD = "profil"
        private fun pref(ctx: Context) = ctx.getSharedPreferences("veri", Context.MODE_PRIVATE)
        fun metni(ctx: Context): String = pref(ctx).getString(AD, "")!!
        fun kaydet(ctx: Context, metin: String) = pref(ctx).edit().putString(AD, metin).apply()
        fun coz(s: String): Profil {
            val o = try { JSONObject(s.ifEmpty { "{}" }) } catch (_: org.json.JSONException) { return Profil() }
            return Profil(o.optString("ad"), o.optString("baro"), o.optString("sicil"), o.optString("adres"), o.optString("telefon"), o.optString("eposta"))
        }
    }
}

private const val NOKTA = "…………………"

/** Şablondaki "Av. …" yerlerine avukatın adını, vekil satırının altına baro, sicil ve adresini yazar. */
fun profilKoy(metin: String, p: Profil): String {
    if (p.ad.isBlank()) return metin
    val ad = p.ad.trim().removePrefix("Av.").trim()
    val ayrinti = listOf(
        listOf(p.baro, if (p.sicil.isBlank()) "" else "Sicil No: ${p.sicil}").filter { it.isNotBlank() }.joinToString(", "),
        p.adres, listOf(p.telefon, p.eposta).filter { it.isNotBlank() }.joinToString(", "),
    ).filter { it.isNotBlank() }.joinToString(", ")
    return metin.replace("VEKİLİ : Av. $NOKTA", "VEKİLİ : Av. $ad" + if (ayrinti.isEmpty()) "" else "\n($ayrinti)").replace("Av. $NOKTA", "Av. $ad")
}

@Composable
fun ProfilAyari(vm: VM) {
    var ac by rememberSaveable { mutableStateOf(false) }
    val p = vm.profil
    Text(if (p.ad.isBlank()) "Adınız, baronuz ve adresiniz dilekçelerdeki boş yerlere kendiliğinden yazılır." else listOf("Av. " + p.ad.removePrefix("Av.").trim(), p.baro).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 14.sp)
    Spacer(Modifier.height(8.dp))
    OutlinedButton({ ac = true }) { Text(if (p.bos) "Bilgileri gir" else "Düzenle") }
    if (ac) {
        val a = remember { mutableStateListOf(p.ad, p.baro, p.sicil, p.adres, p.telefon, p.eposta) }
        val ilk = remember { a.toList() }
        YaziPenceresi("Avukat bilgileri", { ac = false }, "Kaydet", { a.map { it.trim() }.let { vm.profilKaydet(Profil(it[0], it[1], it[2], it[3], it[4], it[5])) }; ac = false }, dolu = a.toList() != ilk) {
            listOf("Ad soyad", "Baro (örn. Ankara Barosu)", "Sicil no", "Adres", "Telefon", "E-posta").forEachIndexed { i, ad ->
                OutlinedTextField(
                    a[i], { a[i] = it }, Modifier.fillMaxWidth(), label = { Text(ad) }, singleLine = i != 3,
                    keyboardOptions = KeyboardOptions(keyboardType = when (i) { 4 -> KeyboardType.Phone; 5 -> KeyboardType.Email; else -> KeyboardType.Text }),
                )
            }
        }
    }
}
