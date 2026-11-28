package com.umutyasa.avmizgin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale

private val TRF = Locale("tr", "TR")

// (başlangıç tarihi, yıllık oran %) — her oran bir sonrakinin başlangıcına kadar geçerlidir.
private val YASAL_FAIZ = listOf(
    LocalDate.of(2006, 1, 1) to 9.0,      // 2005/9831 sayılı BKK
    LocalDate.of(2024, 6, 1) to 24.0,     // 8485 sayılı CK
    LocalDate.of(2026, 7, 31) to 31.0,    // 7589 sayılı Kanun m.10 (3095 s.K. m.1)
)
private val TICARI_TEMERRUT = listOf(      // Mal/hizmet tedarikinde geç ödeme (TTK m.1530), yıllık oran
    LocalDate.of(2024, 1, 1) to 48.0,
    LocalDate.of(2025, 1, 1) to 53.25,
    LocalDate.of(2026, 1, 1) to 43.0,
)

data class FaizSatir(val bas: LocalDate, val bit: LocalDate, val gun: Long, val oran: Double, val tutar: Double)

fun faizHesapla(ana: Double, bas: LocalDate, bit: LocalDate, tablo: List<Pair<LocalDate, Double>>): List<FaizSatir>? {
    if (!bit.isAfter(bas)) return emptyList()
    if (bas.isBefore(tablo.first().first)) return null
    val liste = mutableListOf<FaizSatir>()
    for (i in tablo.indices) {
        val ds = maxOf(bas, tablo[i].first)
        val de = minOf(bit, tablo.getOrNull(i + 1)?.first ?: bit)
        if (de.isAfter(ds)) {
            val g = ChronoUnit.DAYS.between(ds, de)
            liste += FaizSatir(ds, de, g, tablo[i].second, ana * tablo[i].second / 100.0 * g / 365.0)
        }
    }
    return liste
}

private fun para2(x: Double) = String.format(TRF, "%,.2f ₺", x)

@Composable
fun SureAraclari(vm: VM) {
    var mod by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = mod, containerColor = Lacivert, contentColor = Color.White) {
            Tab(mod == 0, { mod = 0 }, text = { Text("Süre hesabı") })
            Tab(mod == 1, { mod = 1 }, text = { Text("Faiz hesabı") })
        }
        Box(Modifier.weight(1f)) { if (mod == 0) SureEkrani(vm) else FaizEkrani() }
    }
}

@Composable
fun TarihSec(etiket: String, gun: LocalDate, degis: (LocalDate) -> Unit) {
    var ac by remember { mutableStateOf(false) }
    OutlinedButton({ ac = true }, Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Event, null); Spacer(Modifier.width(8.dp)); Text("$etiket: ${tarihYaz(gun).substringBefore(",")}")
    }
    if (ac) TarihDialog(gun, { ac = false }) { degis(it); ac = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TarihDialog(gun: LocalDate, kapat: () -> Unit, sec: (LocalDate) -> Unit) {
    val st = rememberDatePickerState(initialSelectedDateMillis = gun.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = kapat,
        confirmButton = {
            TextButton({ st.selectedDateMillis?.let { sec(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: kapat() }) { Text("Tamam") }
        },
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    ) { DatePicker(st) }
}

@Composable
fun FaizEkrani() {
    var ana by rememberSaveable { mutableStateOf("") }
    var bas by rememberSaveable { mutableLongStateOf(LocalDate.now().minusMonths(6).toEpochDay()) }
    var bit by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var tur by rememberSaveable { mutableIntStateOf(0) }
    var oran by rememberSaveable { mutableStateOf("") }
    val b = LocalDate.ofEpochDay(bas); val e = LocalDate.ofEpochDay(bit)
    val anapara = ana.replace(".", "").replace(",", ".").toDoubleOrNull()
    val ozelOran = oran.replace(",", ".").toDoubleOrNull()
    val tablo = when (tur) {
        0 -> YASAL_FAIZ
        1 -> TICARI_TEMERRUT
        else -> ozelOran?.let { listOf(LocalDate.of(1900, 1, 1) to it) }
    }
    val satirlar = if (anapara != null && anapara > 0 && tablo != null) faizHesapla(anapara, b, e, tablo) else emptyList()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Basit faiz hesabı", fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        OutlinedTextField(
            ana, { ana = it.filter { c -> c.isDigit() || c == ',' }.take(15) }, Modifier.fillMaxWidth(),
            label = { Text("Anapara (₺)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        TarihSec("Başlangıç", b) { bas = it.toEpochDay() }
        TarihSec("Bitiş", e) { bit = it.toEpochDay() }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(tur == 0, { tur = 0 }, { Text("Yasal faiz") })
            FilterChip(tur == 1, { tur = 1 }, { Text("Ticari temerrüt") })
            FilterChip(tur == 2, { tur = 2 }, { Text("Özel oran") })
        }
        if (tur == 2) OutlinedTextField(
            oran, { oran = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(6) }, Modifier.fillMaxWidth(),
            label = { Text("Yıllık oran (%)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Text(
            when (tur) {
                0 -> "Yasal faiz (3095 s.K.): 2006–31.5.2024 %9, 1.6.2024–30.7.2026 %24, 31.7.2026'dan itibaren %31. Dönem geçişlerinde oran otomatik bölünür."
                1 -> "Mal ve hizmet tedarikinde geç ödeme temerrüt faizi (TTK m.1530): 2024 %48, 2025 %53,25, 2026 %43. 1.1.2024 öncesi desteklenmiyor."
                else -> "Dönem içinde oran değiştiyse hesabı dönemlere bölerek ayrı ayrı yapın."
            },
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (satirlar == null) {
            Text("Bu tür için seçilen başlangıç tarihi desteklenen oran tablosundan önce.", color = MaterialTheme.colorScheme.error)
        } else if (satirlar.isNotEmpty()) {
            val faiz = satirlar.sumOf { it.tutar }
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Lacivert)) {
                Column(Modifier.padding(18.dp)) {
                    Text("İŞLEMİŞ FAİZ", color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(para2(faiz), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    Text("Anapara + faiz: ${para2(anapara!! + faiz)}", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    satirlar.forEach {
                        Text(
                            "• ${it.bas.dayOfMonth}.${it.bas.monthValue}.${it.bas.year} – ${it.bit.dayOfMonth}.${it.bit.monthValue}.${it.bit.year}: ${it.gun} gün, %${String.format(TRF, "%.2f", it.oran)} → ${para2(it.tutar)}",
                            color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }
        Text(
            "Hesap, yıllık oran × gün sayısı ÷ 365 formülüyle basit faizdir. Oranlar değişebilir; dava ve takip öncesi güncel oranı resmî kaynaktan (Resmî Gazete, TCMB) doğrulayın.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
