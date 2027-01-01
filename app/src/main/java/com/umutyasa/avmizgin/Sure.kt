package com.umutyasa.avmizgin

import android.widget.Toast
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

// Süre ekranı. Hesabın kendisi ve hazır süreler SureHesap.kt'de, hatırlatmalar Hatirlatma.kt'de.

private val OZEL_YARGI = listOf(Yargi.YOK, Yargi.HUKUK, Yargi.CEZA, Yargi.IDARE)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SureEkrani(vm: VM, ilkTeblig: LocalDate = LocalDate.now()) {
    val ctx = LocalContext.current
    var gun by rememberSaveable { mutableLongStateOf(ilkTeblig.toEpochDay()) }
    var eTebligat by rememberSaveable { mutableStateOf(false) }
    var sec by rememberSaveable { mutableIntStateOf(0) }
    var listeAcik by rememberSaveable { mutableStateOf(false) }
    var ozN by rememberSaveable { mutableStateOf("15") }
    var ozB by rememberSaveable { mutableIntStateOf(GUN) }
    var ozY by rememberSaveable { mutableIntStateOf(0) }
    // Tarih ya da süre değişince adli tatil sorusu yeniden cevaplanır.
    var uzar by rememberSaveable(gun, eTebligat, sec, ozN, ozB, ozY) { mutableStateOf<Boolean?>(null) }
    var takvim by remember { mutableStateOf(false) }

    val baslangic = LocalDate.ofEpochDay(gun)
    val hazir = ONAYARLAR.getOrNull(sec)
    val o = hazir ?: ozN.toIntOrNull()?.takeIf { it in 1..999 }?.let { Onayar("Özel süre", ozB, it, "", "", OZEL_YARGI[ozY]) }
    val sonuc = o?.let { sureHesapla(baslangic, it, uzar, eTebligat) }
    val baslik = hazir?.ad ?: "Özel süre"

    val degisim = Hatirlatma.degisim.collectAsState().value
    val hatirlatmalar = remember(degisim) { Hatirlatma.liste(ctx) }
    val dosyalar = vm.dosyalar.collectAsState().value
    val dosya = dosyalar.firstOrNull { it.id == vm.sureDosya }
    var kaydetDlg by rememberSaveable { mutableStateOf(false) }
    var bildirimKapali by remember { mutableStateOf(false) }
    /** Hatırlatma kurulabildi mi ve kullanıcıya ne denecek; izin sorusunun cevabından sonra gösterilir. */
    var kurulan by remember { mutableStateOf(false to "") }
    val izinSor = bildirimIzni { acik -> if (kurulan.first && !acik) bildirimKapali = true else Toast.makeText(ctx, kurulan.second, Toast.LENGTH_LONG).show() }
    fun kaydet(d: Dosya?, ad: String, hatirlat: String) {
        val s = sonuc ?: return
        if (o == null) return
        val onceler = onceOku(hatirlat)
        if (d == null) kurulan = Hatirlatma.sureKur(ctx, s.son, ad, onceler)
        else {
            val dayanak = listOf("Başlangıç ${tarihYaz(baslangic).substringBefore(",")}" + if (eTebligat && o.tebligle) " (e-tebligat)" else "", "${o.n} ${BIRIM_AD[o.birim]}", o.kaynak)
            vm.sureKaydet(Gorev(dosyaId = d.id, baslik = ad, gun = s.son.toEpochDay(), sure = true, hatirlat = hatirlat, aciklama = dayanak.filter { it.isNotBlank() }.joinToString(" · ")), "Süre ${d.muvekkil} dosyasına kaydedildi")
            kurulan = Hatirlatma.gelecekler(s.son, onceler).let { (it != null) to (it?.let { g -> "Hatırlatma: $g" } ?: "Süre çok yakın ya da geçmiş, hatırlatma kurulamadı") }
        }
        if (onceler.isNotEmpty()) izinSor()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SayfaBasligi("Süre Hesaplama", "Tatil ve adli tatil dava türüne göre hesaplanır")
        if (dosya != null) Kutu(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), kose = 14.dp) {
            Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("📁 ${dosya.muvekkil} dosyası için", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                IconButton({ vm.sureDosya = null }) { Icon(Icons.Rounded.Close, "Dosyadan ayır", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }

        AltBaslik("⏳ Hangi süre?", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp))
        Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp), kenar = Altin, kenarKalinligi = 1.5.dp, tikla = { listeAcik = !listeAcik }) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(baslik, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(hazir?.let { "${it.n} ${BIRIM_AD[it.birim]} · ${it.kaynak}" } ?: "Süreyi aşağıya girin", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (listeAcik) "Kapat" else "Değiştir", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AltinYazi)
                Icon(if (listeAcik) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = AltinYazi)
            }
        }
        if (listeAcik) SureListesi(sec) { sec = it; listeAcik = false }

        val bas = if (eTebligat && o?.tebligle != false) "elektronik adrese ulaştığı gün" else (o?.bas ?: "Tebliğ veya öğrenme").replaceFirstChar { it.lowercase(Locale("tr", "TR")) }
        AltBaslik("📅 Başlangıç: $bas", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp))
        Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp), tikla = { takvim = true }) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Event, null, tint = AltinYazi)
                Spacer(Modifier.width(10.dp))
                Text(tarihYaz(baslangic), fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
        if (o?.tebligle != false) Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!eTebligat, { eTebligat = false }, { Text("Elden, postayla") })
            FilterChip(eTebligat, { eTebligat = true }, { Text("E-tebligat") })
        }

        if (hazir == null) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    ozN, { ozN = it.filter(Char::isDigit).take(3) },
                    Modifier.width(76.dp), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BIRIM_AD.forEachIndexed { i, b -> FilterChip(ozB == i, { ozB = i }, { Text(b) }) }
                }
            }
            if (ozB != IS_GUNU) {
                Text("Adli tatil uzaması", Modifier.padding(start = 16.dp, top = 6.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OZEL_YARGI.forEachIndexed { i, y -> FilterChip(ozY == i, { ozY = i }, { Text(y.ad) }) }
                }
            }
        }

        if (o != null && sonuc != null) {
            if (sonuc.soru) AdliTatilSorusu(o.yargi, uzar) { uzar = it }
            SonucKarti(sonuc, o.yargi, belirsiz = sonuc.soru && uzar == null)
            AltinDugme({ kaydetDlg = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Icon(Icons.Rounded.Notifications, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kaydet ve hatırlat", fontWeight = FontWeight.SemiBold)
            }
            FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ takvimeEkle(ctx, "Son gün: $baslik" + (dosya?.let { " (${it.muvekkil})" } ?: ""), sonuc.son, "", o.kaynak) }) { Text("Takvime ekle") }
                if (hazir != null) OutlinedButton(onClick = { vm.maddeAc(hazir.kod, hazir.no) }) { Text("Maddeyi aç") }
            }
        } else {
            Text("Geçerli bir süre girin.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        }

        Text(
            "Bu hesaplama yardımcı araçtır; tebliğ şekli ve özel kanun hükümleri sonucu değiştirebilir. Önemli süreleri mutlaka ayrıca doğrulayın.",
            Modifier.padding(16.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        KuruluHatirlatmalar(hatirlatmalar, { bildirimKapali = true }) { Hatirlatma.iptal(ctx, it) }
        Spacer(Modifier.height(24.dp))
    }

    if (kaydetDlg && sonuc != null) SureKaydetPenceresi(dosyalar, dosya, baslik, sonuc.son, { kaydetDlg = false }) { d, ad, h -> kaydetDlg = false; kaydet(d, ad, h) }
    if (bildirimKapali) BildirimKapaliDialog { bildirimKapali = false }
    if (takvim) TarihDialog(baslangic, { takvim = false }) { gun = it.toEpochDay(); takvim = false }
}

/** Sürenin adı, bağlanacağı dosya ve hatırlatma günleri. Dosya seçilmezse yalnız hatırlatma kurulur. */
@Composable
private fun SureKaydetPenceresi(dosyalar: List<Dosya>, ilkDosya: Dosya?, ilkAd: String, son: LocalDate, kapat: () -> Unit, tamam: (Dosya?, String, String) -> Unit) {
    var ad by rememberSaveable { mutableStateOf(ilkAd) }
    var dosyaId by rememberSaveable { mutableStateOf(ilkDosya?.id) }
    var hatirlat by rememberSaveable { mutableStateOf("3,1") }
    var secim by rememberSaveable { mutableStateOf(false) }
    val dosya = dosyalar.firstOrNull { it.id == dosyaId }
    YaziPenceresi("Süreyi kaydet", kapat, "Kaydet", { tamam(dosya, ad.trim(), hatirlat) }, ad.isNotBlank() && (dosya != null || hatirlat.isNotEmpty()), ad != ilkAd) {
        Text("Son gün ${tarihYaz(son)}", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(ad, { ad = it }, Modifier.fillMaxWidth(), label = { Text("Süre") }, singleLine = true)
        if (dosyalar.any { !it.kapali }) {
            OutlinedButton({ secim = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(dosya?.let { "Dosya: ${it.muvekkil}" } ?: "Dosya seç") }
            if (dosya != null) TextButton({ dosyaId = null }) { Text("Dosyaya bağlama") }
        }
        if (dosya == null) Text("Dosya seçilmezse yalnız hatırlatma kurulur.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HatirlatmaSec(hatirlat) { hatirlat = it }
    }
    if (secim) DosyaSecPenceresi(dosyalar, { secim = false }) { dosyaId = it.id; secim = false }
}

/** Hazır süreler; arama kutusu ad, kanun ve madde numarasına bakar. */
@Composable
private fun SureListesi(sec: Int, secildi: (Int) -> Unit) {
    var ara by rememberSaveable { mutableStateOf("") }
    val odak = LocalFocusManager.current
    val sozler = remember(ara) { norm(ara).split(' ').filter { it.isNotEmpty() } }
    fun uyar(grup: String, x: Onayar) = norm("$grup ${x.ad} ${x.kaynak} ${x.n} ${BIRIM_AD[x.birim]}").let { m -> sozler.all { it in m } }
    fun bitir(i: Int) { odak.clearFocus(); secildi(i) }
    Column(Modifier.padding(top = 6.dp)) {
        AramaKutusu(ara, "Süre ara: kambiyo, işe iade, tedbir") { ara = it }
        var sayi = 0
        SURE_GRUPLARI.forEach { (emoji, ad, liste) ->
            val uyan = liste.filter { uyar(ad, it) }
            sayi += uyan.size
            if (uyan.isNotEmpty()) AltBaslik("$emoji $ad", Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp))
            uyan.forEach { x ->
                val i = ONAYARLAR.indexOf(x)
                SureSatir(x.ad, "${x.n} ${BIRIM_AD[x.birim]}", sec == i) { bitir(i) }
            }
        }
        if (sayi == 0) Text("Listede yok. Özel süreyi seçip kendiniz girebilirsiniz.", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AltBaslik("✏️ Diğer", Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp))
        SureSatir("Özel süre", "kendiniz girin", sec >= ONAYARLAR.size) { bitir(ONAYARLAR.size) }
    }
}

/** Son gün adli tatile rastlayınca sorulur; cevap verilene kadar ekranda en erken tarih durur. */
@Composable
private fun AdliTatilSorusu(yargi: Yargi, uzar: Boolean?, sec: (Boolean) -> Unit) {
    val hukuk = yargi == Yargi.HUKUK
    Kutu(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp), kose = 18.dp, kenar = Altin, kenarKalinligi = 1.5.dp) {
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).selectable(secili, role = Role.RadioButton, onClick = tikla).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(secili, null, Modifier.padding(12.dp))
        Column(Modifier.weight(1f)) {
            Text(ad, fontWeight = FontWeight.Medium)
            Text(aciklama, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SonucKarti(sonuc: SureSonuc, yargi: Yargi, belirsiz: Boolean) {
    val kalan = ChronoUnit.DAYS.between(LocalDate.now(), sonuc.son)
    LacivertKart(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(if (belirsiz) "EN ERKEN TARİH" else "SON GÜN", color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(tarihYaz(sonuc.son), color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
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
        Text("Mesai saati bitimine kadar" + (yargi.uyap?.let { ", UYAP'tan gün sonuna kadar ($it)" } ?: ""), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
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
        Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), kose = 14.dp) {
            Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text((if (k.eskiHesap) "⚠️ " else "") + (if (k.durusma) "Duruşma: " else if (" yapılacak: " in k.metin) "İş: " else "Son gün: ") + k.ad, fontWeight = FontWeight.Medium)
                    val an = Instant.ofEpochMilli(k.ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                    Text("${k.tarih} · Bildirim ${tarihKisa(an)}, 09.00", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (k.kayittan) Spacer(Modifier.width(12.dp))
                else IconButton({ sil(k) }) { Icon(Icons.Rounded.Close, "Hatırlatmayı sil", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
    if (liste.any { it.kayittan }) Text(
        "Dosyadaki duruşma, süre ve işlerin hatırlatmaları kayda bağlıdır; kayıt silinince ya da dosya kapatılınca kalkar.",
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
    val r = MaterialTheme.colorScheme
    Kutu(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).semantics { selected = secili; role = Role.RadioButton }, kose = 14.dp, renk = if (secili) r.secondaryContainer else r.surface,
        kenar = if (secili) Altin else r.outlineVariant, kenarKalinligi = if (secili) 1.5.dp else 1.dp, tikla = tikla,
    ) {
        Row(Modifier.padding(start = 4.dp, end = 14.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(secili, null, Modifier.padding(14.dp))
            Text(ad, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(sure, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
    }
}
