package com.umutyasa.avmizgin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class Kanun(val kod: String, val kisa: String, val ad: String, val no: String, val ikon: ImageVector)
data class Grup(val baslik: String, val renk: Color, val kanunlar: List<Kanun>)

val GRUPLAR = listOf(
    Grup("Anayasa Hukuku", Color(0xFF8E2C3A), listOf(
        Kanun("ANAYASA", "Anayasa", "Türkiye Cumhuriyeti Anayasası", "2709", Icons.Filled.AccountBalance),
    )),
    Grup("Ceza Hukuku", Color(0xFF1F5FA8), listOf(
        Kanun("TCK", "TCK", "Türk Ceza Kanunu", "5237", Icons.Filled.Gavel),
        Kanun("CMK", "CMK", "Ceza Muhakemesi Kanunu", "5271", Icons.Filled.Balance),
    )),
    Grup("Medeni ve Borçlar Hukuku", Color(0xFF2E7D5B), listOf(
        Kanun("TMK", "TMK", "Türk Medeni Kanunu", "4721", Icons.Filled.FamilyRestroom),
        Kanun("TBK", "TBK", "Türk Borçlar Kanunu", "6098", Icons.Filled.Description),
    )),
    Grup("Usul ve İcra Hukuku", Color(0xFF7A4FB0), listOf(
        Kanun("HMK", "HMK", "Hukuk Muhakemeleri Kanunu", "6100", Icons.Filled.MenuBook),
        Kanun("IIK", "İİK", "İcra ve İflas Kanunu", "2004", Icons.Filled.Receipt),
    )),
    Grup("İş Hukuku", Color(0xFFC46A1A), listOf(
        Kanun("ISK", "İş K.", "İş Kanunu", "4857", Icons.Filled.Work),
    )),
)

fun kanunBul(kod: String): Kanun? = GRUPLAR.flatMap { it.kanunlar }.firstOrNull { it.kod == kod }
fun grupRengi(kod: String): Color = GRUPLAR.firstOrNull { g -> g.kanunlar.any { it.kod == kod } }?.renk ?: Lacivert

fun maddeEtiket(no: String): String = when {
    no.startsWith("Geçici ") -> "Geçici Madde " + no.removePrefix("Geçici ")
    no.startsWith("Ek ") -> "Ek Madde " + no.removePrefix("Ek ")
    else -> "Madde $no"
}
