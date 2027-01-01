package com.umutyasa.avmizgin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private val TRF = Locale("tr", "TR")

private fun para2(x: Double) = String.format(TRF, "%,.2f ₺", x)

@Composable
fun SureAraclari(vm: VM) {
    var mod by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = mod, containerColor = Lacivert, contentColor = Color.White, divider = {},
            // Varsayılan çizgi açık temada lacivert: zeminde kayboluyor, öteki sekme seçili görünüyordu.
            indicator = { yer -> TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(yer[mod]), color = Altin) },
        ) {
            listOf("Süre", "Faiz", "Harç", "Vekâlet").forEachIndexed { i, ad -> Tab(mod == i, { mod = i }, text = { Text(ad, maxLines = 1, softWrap = false) }) }
        }
        Box(Modifier.weight(1f)) {
            when (mod) { 0 -> SureEkrani(vm); 1 -> FaizEkrani(vm); 2 -> HarcEkrani(vm); else -> VekaletEkrani(vm) }
        }
    }
}

/** Kullanıcının girdiği ödemeler ekran dönünce kaybolmasın: gün, tutar, gün, tutar... */
private val ODEME_SAKLA = listSaver<List<Odeme>, Long>({ l -> l.flatMap { listOf(it.gun.toEpochDay(), it.tutar) } }, { l -> l.chunked(2).map { (g, t) -> Odeme(LocalDate.ofEpochDay(g), t) } })

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FaizEkrani(vm: VM, ilkBas: LocalDate = LocalDate.now().minusMonths(6), ilkBit: LocalDate = LocalDate.now()) {
    var ana by rememberSaveable { mutableStateOf("") }
    var bas by rememberSaveable { mutableLongStateOf(ilkBas.toEpochDay()) }
    var bit by rememberSaveable { mutableLongStateOf(ilkBit.toEpochDay()) }
    var tur by rememberSaveable { mutableIntStateOf(0) }
    var oran by rememberSaveable { mutableStateOf("") }
    // Oranı henüz uygulamada olmayan dönem için kullanıcının girdiği oran
    var yeniOran by rememberSaveable(tur) { mutableStateOf("") }
    var odemeler by rememberSaveable(stateSaver = ODEME_SAKLA) { mutableStateOf(emptyList<Odeme>()) }
    var onceAnapara by rememberSaveable { mutableStateOf(false) }
    var odemeDlg by rememberSaveable { mutableStateOf(false) }
    val b = LocalDate.ofEpochDay(bas); val e = LocalDate.ofEpochDay(bit)
    val anapara = tutarAl(ana)
    val turler = FAIZ_TURLERI
    val ozel = tur >= turler.size
    val secilen = if (ozel) oranAl(oran)?.let { ozelFaiz(it) } else turler[tur]
    val hesaplanir = anapara != null && anapara > 0 && secilen != null && e.isAfter(b)
    val sonuc = if (hesaplanir) faizOdemeli(anapara!!, b, e, secilen!!, oranAl(yeniOran), odemeler, onceAnapara) else null
    val oranSonu = if (ozel) null else turler[tur].gecerlilikSonu

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Basit faiz hesabı", fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        TutarGirisi("Anapara (₺)", ana) { ana = it }
        TarihSec("Başlangıç", b) { bas = it.toEpochDay() }
        TarihSec("Bitiş", e) { bit = it.toEpochDay() }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            turler.forEachIndexed { i, t -> FilterChip(tur == i, { tur = i }, { Text(t.ad) }) }
            FilterChip(ozel, { tur = turler.size }, { Text("Özel oran") })
        }
        if (ozel) OranAlani("Yıllık oran (%)", oran) { oran = it }
        Text(
            if (ozel) "Dönem içinde oran değiştiyse hesabı dönemlere bölerek ayrı ayrı yapın." else turler[tur].aciklama,
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (oranSonu != null && e.isAfter(oranSonu.plusDays(1))) Kutu(Modifier.fillMaxWidth(), renk = MaterialTheme.colorScheme.errorContainer) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("⚠️ ${gunKisa(oranSonu.plusDays(1))} sonrasının oranı uygulamada yok", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(
                    "Yeni oran girilmezse o günler hesaba katılmaz. Güncel oranı Merkez Bankası ya da Resmî Gazete'den doğrulayıp yazın.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer,
                )
                OranAlani("Yeni yıllık oran (%)", yeniOran) { yeniOran = it }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            AltBaslik("💰 Arada yapılan ödemeler", Modifier.weight(1f))
            TextButton({ odemeDlg = true }) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Ekle") }
        }
        odemeler.sortedBy { it.gun }.forEach { o ->
            Kutu(Modifier.fillMaxWidth(), kose = 14.dp) {
                Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(tutarYaz(o.tutar), fontWeight = FontWeight.Medium)
                        Text(gunKisa(o.gun) + if (o.gun.isAfter(e)) " · Bitişten sonra, sayılmadı" else "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton({ odemeler = odemeler - o }) { Icon(Icons.Rounded.Close, "Ödemeyi sil", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        if (odemeler.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!onceAnapara, { onceAnapara = false }, { Text("Önce faizden düş") })
                FilterChip(onceAnapara, { onceAnapara = true }, { Text("Anaparadan düş") })
            }
            Text("Gecikmiş borçta kısmi ödeme önce faiz ve giderlere sayılır (TBK 100). Aksi kararlaştırıldıysa anaparayı seçin.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (hesaplanir && sonuc == null) Text("Bu tür için seçilen başlangıç tarihi desteklenen oran tablosundan önce.", color = MaterialTheme.colorScheme.error)
        if (sonuc != null) {
            LacivertKart(Modifier.fillMaxWidth()) {
                Text(if (sonuc.eksik) "İŞLEMİŞ FAİZ (EKSİK)" else "İŞLEMİŞ FAİZ", color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(tutarYaz(sonuc.faiz), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                Text(
                    if (sonuc.odemeler.isEmpty()) "Anapara + faiz: ${tutarYaz(sonuc.toplam)}"
                    else "Kalan borç: ${tutarYaz(sonuc.toplam)} (anapara ${tutarYaz(sonuc.kalanAna)}, faiz ${tutarYaz(sonuc.kalanFaiz)})",
                    color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp,
                )
                if (sonuc.artan > 0) Text("Ödemeler borcu ${tutarYaz(sonuc.artan)} aşıyor.", color = Color(0xFFFFD27A), fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                val bolundu = sonuc.odemeler.isNotEmpty()
                sonuc.satirlar.forEach {
                    Text(
                        "• ${gunKisa(it.bas)} – ${gunKisa(it.bit)}: " + (if (bolundu) "${para2(it.ana)}, " else "") + "${it.gun} gün, " +
                            (it.oran?.let { o -> "${oranYaz(o)} → ${para2(it.tutar)}" } ?: "oran bilinmiyor, hesaba katılmadı"),
                        color = if (it.oran == null) Color(0xFFFFB4A9) else Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
                sonuc.odemeler.forEach {
                    Text("• ${gunKisa(it.gun)} ödeme ${tutarYaz(it.tutar)}: faize ${tutarYaz(it.faize)}, anaparaya ${tutarYaz(it.anaya)}", color = Color(0xFFFFD27A), fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
            SonucIslemleri(vm, "Faiz hesabı ${gunKisa(e)}") { faizDokumu(anapara!!, b, e, if (ozel) "Özel oran ${oranYaz(oranAl(oran)!!)}" else turler[tur].ad, sonuc, onceAnapara) }
        }
        Text(
            "Hesap, yıllık oran × gün sayısı ÷ 365 formülüyle basit faizdir. " + (oranSonu?.let { "Uygulamadaki oran ${gunKisa(it)} tarihine kadar geçerlidir. " } ?: "") + "Dava ve takip öncesi güncel oranı resmî kaynaktan (Resmî Gazete, TCMB) doğrulayın.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (odemeDlg) OdemePenceresi("Ödeme ekle", null, "", maxOf(b, minOf(LocalDate.now(), e)).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), { odemeDlg = false }, aciklamaVar = false) { t, _, z ->
        odemeler = odemeler + Odeme(gunu(z), t); odemeDlg = false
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

/** Hesap ekranlarındaki tutar kutusu; altında nasıl okunduğu yazar. */
@Composable
fun TutarGirisi(etiket: String, deger: String, degis: (String) -> Unit) {
    OutlinedTextField(
        deger, { degis(tutarFiltre(it)) }, Modifier.fillMaxWidth(),
        label = { Text(etiket) }, singleLine = true,
        isError = deger.isNotBlank() && tutarAl(deger) == null,
        supportingText = { TutarIpucu(deger) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}
