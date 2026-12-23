package com.umutyasa.avmizgin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

// Süre ekranı. Hesabın kendisi SureHesap.kt'de, hatırlatmalar Hatirlatma.kt'de.

private val OZEL_YARGI = listOf(Yargi.YOK, Yargi.HUKUK, Yargi.CEZA, Yargi.IDARE)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SureEkrani(vm: VM, ilkTeblig: LocalDate = LocalDate.now()) {
    val ctx = LocalContext.current
    var gun by rememberSaveable { mutableLongStateOf(ilkTeblig.toEpochDay()) }
    var sec by rememberSaveable { mutableIntStateOf(0) }
    var ozN by rememberSaveable { mutableStateOf("15") }
    var ozB by rememberSaveable { mutableIntStateOf(GUN) }
    var ozY by rememberSaveable { mutableIntStateOf(0) }
    // Tarih ya da süre değişince adli tatil sorusu yeniden cevaplanır.
    var uzar by rememberSaveable(gun, sec, ozN, ozB, ozY) { mutableStateOf<Boolean?>(null) }
    var takvim by remember { mutableStateOf(false) }

    val teblig = LocalDate.ofEpochDay(gun)
    val ozel = sec >= ONAYARLAR.size
    val o = ONAYARLAR.getOrNull(sec)
    val n = if (ozel) ozN.toIntOrNull()?.takeIf { it in 1..999 } else o?.n
    val birim = if (ozel) ozB else (o?.birim ?: GUN)
    val yargi = if (ozel) OZEL_YARGI[ozY] else (o?.yargi ?: Yargi.YOK)
    val kaynak = o?.let { "${it.kod.replace("IIK", "İİK").replace("IYUK", "İYUK")} m.${it.no}" } ?: ""
    val sonuc = n?.let { sureHesapla(teblig, birim, it, yargi, uzar, if (ozel) "" else kaynak) }
    val baslik = if (ozel) "Özel süre" else (o?.ad ?: "")

    var hatirlatmalar by remember { mutableStateOf(Hatirlatma.liste(ctx)) }
    var bildirimKapali by remember { mutableStateOf(false) }
    val hatirlat = bildirimIzni { acik ->
        sonuc?.let {
            val (kuruldu, mesaj) = Hatirlatma.sureKur(ctx, it.son, baslik)
            hatirlatmalar = Hatirlatma.liste(ctx)
            if (kuruldu && !acik) bildirimKapali = true else Toast.makeText(ctx, mesaj, Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Lacivert, Color(0xFF22345F))))
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Column {
                Text("Süre Hesaplama", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                Spacer(Modifier.height(4.dp))
                Text("Tatil ve adli tatil dava türüne göre hesaplanır", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            }
        }

        Text("📅 Tebliğ / öğrenme tarihi", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
            fontWeight = FontWeight.SemiBold, color = Altin)
        OutlinedCard(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable { takvim = true },
            shape = RoundedCornerShape(14.dp),
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Event, null, tint = Altin)
                Spacer(Modifier.width(10.dp))
                Text(tarihYaz(teblig), fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }

        SURE_GRUPLARI.forEach { (emoji, ad, liste) ->
            Text("$emoji $ad", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
                fontWeight = FontWeight.SemiBold, color = Altin)
            liste.forEach { x ->
                val i = ONAYARLAR.indexOf(x)
                SureSatir(x.ad, "${x.n} ${BIRIM_AD[x.birim]}", sec == i) { sec = i }
            }
        }
        Text("✏️ Diğer", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
            fontWeight = FontWeight.SemiBold, color = Altin)
        SureSatir("Özel süre", "kendin gir", ozel) { sec = ONAYARLAR.size }
        if (ozel) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    ozN, { ozN = it.filter(Char::isDigit).take(3) },
                    Modifier.width(90.dp), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                BIRIM_AD.forEachIndexed { i, b ->
                    FilterChip(ozB == i, { ozB = i }, { Text(b) })
                }
            }
            Text("Adli tatil uzaması", Modifier.padding(start = 16.dp, top = 6.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OZEL_YARGI.forEachIndexed { i, y -> FilterChip(ozY == i, { ozY = i }, { Text(y.ad) }) }
            }
        }

        if (sonuc != null) {
            if (sonuc.soru) AdliTatilSorusu(yargi, uzar) { uzar = it }
            SonucKarti(sonuc, belirsiz = sonuc.soru && uzar == null)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = hatirlat,
                    colors = ButtonDefaults.buttonColors(containerColor = Altin, contentColor = Lacivert),
                ) {
                    Icon(Icons.Filled.Notifications, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hatırlat")
                }
                if (o != null) OutlinedButton(onClick = { vm.maddeAc(o.kod, o.no) }) { Text("Maddeyi aç") }
            }
        } else {
            Text("Geçerli bir süre girin.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        }

        Text(
            "Bu hesaplama yardımcı araçtır; e-tebligat, resmî tatil, tebliğ şekli ve özel kanun hükümleri sonucu değiştirebilir. Önemli süreleri mutlaka ayrıca doğrulayın.",
            Modifier.padding(16.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        KuruluHatirlatmalar(hatirlatmalar, { bildirimKapali = true }) { Hatirlatma.iptal(ctx, it); hatirlatmalar = Hatirlatma.liste(ctx) }
        Spacer(Modifier.height(24.dp))
    }

    if (bildirimKapali) BildirimKapaliDialog { bildirimKapali = false }
    if (takvim) {
        val st = rememberDatePickerState(
            initialSelectedDateMillis = teblig.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { takvim = false },
            confirmButton = {
                TextButton({
                    st.selectedDateMillis?.let {
                        gun = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    takvim = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton({ takvim = false }) { Text("Vazgeç") } },
        ) { DatePicker(st) }
    }
}

/** Son gün adli tatile rastlayınca sorulur; cevap verilene kadar ekranda en erken tarih durur. */
@Composable
private fun AdliTatilSorusu(yargi: Yargi, uzar: Boolean?, sec: (Boolean) -> Unit) {
    val hukuk = yargi == Yargi.HUKUK
    Card(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, Altin),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("Son gün adli tatile rastlıyor", fontWeight = FontWeight.Bold)
            Text(if (hukuk) "Dava hangisi?" else "Mahkeme çalışmaya ara veriyor mu?", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Cevap(uzar == true, if (hukuk) "Genel dava" else "Evet, ara veriyor", "Süre uzar") { sec(true) }
            Cevap(
                uzar == false,
                if (hukuk) "Adli tatilde de görülen iş" else "Hayır, tek mahkemeli yer",
                if (hukuk) "İşçi, nafaka, velayet, vesayet, çekişmesiz yargı ve ivedi işler (HMK 103). Süre uzamaz" else "Bölge idare mahkemesinin bulunduğu il dışında tek idare ya da vergi mahkemesi (İYUK 61/1). Süre uzamaz",
            ) { sec(false) }
        }
    }
}

@Composable
private fun Cevap(secili: Boolean, ad: String, aciklama: String, tikla: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = tikla).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(secili, onClick = tikla)
        Column(Modifier.weight(1f)) {
            Text(ad, fontWeight = FontWeight.Medium)
            Text(aciklama, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SonucKarti(sonuc: SureSonuc, belirsiz: Boolean) {
    val kalan = ChronoUnit.DAYS.between(LocalDate.now(), sonuc.son)
    Card(
        Modifier.fillMaxWidth().padding(16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Lacivert),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(if (belirsiz) "EN ERKEN TARİH" else "SON GÜN", color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(tarihYaz(sonuc.son), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            Spacer(Modifier.height(2.dp))
            Text(
                when {
                    kalan > 0 -> "$kalan gün kaldı"
                    kalan == 0L -> "Bugün son gün!"
                    else -> "Süre ${-kalan} gün önce doldu"
                },
                color = if (kalan in 0..3) Color(0xFFFFB4A9) else Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.SemiBold,
            )
            if (belirsiz && sonuc.uzarsa != null) {
                Text("Süre uzuyorsa son gün: ${tarihYaz(sonuc.uzarsa)}. Yukarıdaki soruyu cevaplayın.", color = Color(0xFFFFD27A), fontSize = 13.sp)
            }
            Text("Mesai saati bitimine kadar", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp))
            sonuc.adimlar.forEach {
                Text("• $it", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
            sonuc.uyarilar.forEach {
                Spacer(Modifier.height(8.dp))
                Text("⚠️ $it", color = Color(0xFFFFD27A), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun KuruluHatirlatmalar(liste: List<Hatirlatma.Kayit>, izinUyar: () -> Unit, sil: (Hatirlatma.Kayit) -> Unit) {
    val ctx = LocalContext.current
    BolumBasligi("🔔 Kurulu hatırlatmalar", Altin)
    if (liste.any { it.eskiHesap }) Text(
        "⚠️ Süre kuralları düzeltildi. ⚠️ işaretli hatırlatmalar eski hesapla kuruldu; silip süreyi yeniden hesaplayın.",
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.error,
    )
    if (liste.isEmpty()) Text("Kurulu hatırlatma yok", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    liste.forEach { k ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface).padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text((if (k.eskiHesap) "⚠️ " else "") + (if (k.durusma) "Duruşma: " else "Son gün: ") + k.ad, fontWeight = FontWeight.Medium)
                val an = Instant.ofEpochMilli(k.ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                Text("${k.tarih} · Bildirim ${tarihKisa(an)}, 09.00", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (k.durusma) Spacer(Modifier.width(12.dp))
            else IconButton({ sil(k) }) { Icon(Icons.Filled.Close, "Hatırlatmayı sil", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    if (liste.any { it.durusma }) Text(
        "Duruşma hatırlatmaları dosyadaki duruşmaya bağlıdır; duruşma silinince ya da dosya kapatılınca kalkar.",
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TextButton(
        { if (Hatirlatma.izinVar(ctx)) { Hatirlatma.denemeKur(ctx); Toast.makeText(ctx, "Uygulamayı kapatın, bir dakika sonra deneme bildirimi gelmeli", Toast.LENGTH_LONG).show() } else izinUyar() },
        Modifier.padding(horizontal = 8.dp),
    ) { Text("Bildirimi dene") }
    if (Hatirlatma.xiaomi) TextButton({ Hatirlatma.otomatikBaslatma(ctx) }, Modifier.padding(horizontal = 8.dp)) {
        Text("Xiaomi: otomatik başlatma iznini aç")
    }
}

@Composable
private fun SureSatir(ad: String, sure: String, secili: Boolean, tikla: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = tikla),
        shape = RoundedCornerShape(12.dp),
        color = if (secili) Altin.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (secili) 1.5.dp else 0.dp, if (secili) Altin else Color.Transparent),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(secili, onClick = tikla)
            Text(ad, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(sure, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
    }
}
