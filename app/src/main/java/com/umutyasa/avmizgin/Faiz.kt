package com.umutyasa.avmizgin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import java.util.Locale

private val TRF = Locale("tr", "TR")

private fun para2(x: Double) = String.format(TRF, "%,.2f ₺", x)

@Composable
fun SureAraclari(vm: VM) {
    var mod by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = mod, containerColor = Lacivert, contentColor = Color.White,
            // Varsayılan çizgi açık temada lacivert: zeminde kayboluyor, öteki sekme seçili görünüyordu.
            indicator = { yer -> TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(yer[mod]), color = Altin) },
        ) {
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

private val FAIZ_TURLERI = listOf(YASAL_FAIZ, AVANS_FAIZI, GEC_ODEME_FAIZI)

private fun gunKisa(d: LocalDate) = "${d.dayOfMonth}.${d.monthValue}.${d.year}"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FaizEkrani(ilkBas: LocalDate = LocalDate.now().minusMonths(6), ilkBit: LocalDate = LocalDate.now()) {
    var ana by rememberSaveable { mutableStateOf("") }
    var bas by rememberSaveable { mutableLongStateOf(ilkBas.toEpochDay()) }
    var bit by rememberSaveable { mutableLongStateOf(ilkBit.toEpochDay()) }
    var tur by rememberSaveable { mutableIntStateOf(0) }
    var oran by rememberSaveable { mutableStateOf("") }
    // Oranı henüz uygulamada olmayan dönem için kullanıcının girdiği oran
    var yeniOran by rememberSaveable(tur) { mutableStateOf("") }
    val b = LocalDate.ofEpochDay(bas); val e = LocalDate.ofEpochDay(bit)
    val anapara = tutarAl(ana)
    val ozel = tur >= FAIZ_TURLERI.size
    val secilen = if (ozel) oranAl(oran)?.let { ozelFaiz(it) } else FAIZ_TURLERI[tur]
    val satirlar = if (anapara != null && anapara > 0 && secilen != null) faizHesapla(anapara, b, e, secilen, oranAl(yeniOran)) else emptyList()
    val oranEksik = !ozel && e.isAfter(ORAN_SONU.plusDays(1))

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Basit faiz hesabı", fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        OutlinedTextField(
            ana, { ana = tutarFiltre(it) }, Modifier.fillMaxWidth(),
            label = { Text("Anapara (₺)") }, singleLine = true,
            isError = ana.isNotBlank() && anapara == null,
            supportingText = { TutarIpucu(ana) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        TarihSec("Başlangıç", b) { bas = it.toEpochDay() }
        TarihSec("Bitiş", e) { bit = it.toEpochDay() }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FAIZ_TURLERI.forEachIndexed { i, t -> FilterChip(tur == i, { tur = i }, { Text(t.ad) }) }
            FilterChip(ozel, { tur = FAIZ_TURLERI.size }, { Text("Özel oran") })
        }
        if (ozel) OranAlani("Yıllık oran (%)", oran) { oran = it }
        Text(
            if (ozel) "Dönem içinde oran değiştiyse hesabı dönemlere bölerek ayrı ayrı yapın." else FAIZ_TURLERI[tur].aciklama,
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (oranEksik) Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("⚠️ ${gunKisa(ORAN_SONU.plusDays(1))} sonrasının oranı uygulamada yok", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(
                    "Yeni oran girilmezse o günler hesaba katılmaz. Güncel oranı Merkez Bankası ya da Resmî Gazete'den doğrulayıp yazın.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer,
                )
                OranAlani("Yeni yıllık oran (%)", yeniOran) { yeniOran = it }
            }
        }

        if (satirlar == null) {
            Text("Bu tür için seçilen başlangıç tarihi desteklenen oran tablosundan önce.", color = MaterialTheme.colorScheme.error)
        } else if (satirlar.isNotEmpty()) {
            val faiz = satirlar.sumOf { it.tutar }
            val eksik = satirlar.any { it.oran == null }
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Lacivert)) {
                Column(Modifier.padding(18.dp)) {
                    Text(if (eksik) "İŞLEMİŞ FAİZ (EKSİK)" else "İŞLEMİŞ FAİZ", color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(para2(faiz), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    Text("Anapara + faiz: ${para2(anapara!! + faiz)}", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    satirlar.forEach {
                        Text(
                            "• ${gunKisa(it.bas)} – ${gunKisa(it.bit)}: ${it.gun} gün, " +
                                (it.oran?.let { o -> "%${String.format(TRF, "%.2f", o)} → ${para2(it.tutar)}" } ?: "oran bilinmiyor, hesaba katılmadı"),
                            color = if (it.oran == null) Color(0xFFFFB4A9) else Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }
        Text(
            "Hesap, yıllık oran × gün sayısı ÷ 365 formülüyle basit faizdir. Uygulamadaki oranlar ${gunKisa(ORAN_SONU)} tarihine kadar geçerlidir; dava ve takip öncesi güncel oranı resmî kaynaktan (Resmî Gazete, TCMB) doğrulayın.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun oranAl(s: String): Double? = s.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 && it < 1000 }

@Composable
private fun OranAlani(etiket: String, deger: String, degis: (String) -> Unit) {
    OutlinedTextField(
        deger, { degis(it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(6)) }, Modifier.fillMaxWidth(),
        label = { Text(etiket) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

/** Tutar alanının altında nasıl okunduğunu gösterir; yanlış okunan tutar kaydedilmeden fark edilir. */
@Composable
fun TutarIpucu(yazilan: String) {
    if (yazilan.isBlank()) return
    val t = tutarAl(yazilan)
    Text(if (t != null) "= ${tutarYaz(t)}" else "Tutar anlaşılamadı. Örnek: 1500,50")
}
