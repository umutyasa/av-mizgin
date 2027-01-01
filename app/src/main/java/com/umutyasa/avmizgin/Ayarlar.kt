package com.umutyasa.avmizgin

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AyarEkrani(vm: VM) {
    BackHandler { vm.ayarGoster = false }
    Surface(Modifier.fillMaxSize().belir(Unit, sagdan = true), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().altaSigdir()) {
            UstBar("Ayarlar", geri = { vm.ayarGoster = false })
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Kart("🎨 Görünüm") {
                    listOf("Sistem temasını kullan", "Açık tema", "Koyu tema").forEachIndexed { i, ad ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).selectable(vm.tema == i, role = Role.RadioButton) { vm.temaSec(i) }.padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(vm.tema == i, null); Spacer(Modifier.width(12.dp)); Text(ad)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Okuma yazı boyutu: ${vm.punto}", fontSize = 13.sp)
                    Slider(vm.punto.toFloat(), { vm.punto = it.toInt() }, valueRange = 13f..28f, onValueChangeFinished = { vm.kaydetPunto() })
                }
                Kart("🏠 Ana ekran") { Anahtar("Günün sözü ve hukuk bilgisi", "Ana ekranda her gün değişen küçük kart.", vm.gunlukAcik, true) { vm.gunlukAyarla(it) } }
                Kart("⚖️ Avukat bilgileri") { ProfilAyari(vm) }
                Kart("💾 Yedekleme") { Yedekleme(vm) }
                Kart("🔔 Yeni sürüm") { YeniSurum(vm) }
                Kart("🔒 Gizlilik") { Gizlilik(vm) }
                Kart("🛠️ Hata kaydı") { HataKaydi() }
                Kart("ℹ️ Hakkında") {
                    Text("${if (BuildConfig.DENEME) "Av.Mizgin Deneme" else "Av.Mizgin"} · sürüm ${BuildConfig.VERSION_CODE}", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("Kanun metinleri mevzuat.gov.tr'den alınan güncel (konsolide) metinlerdir; her kanunun tarihi kendi sayfasında yazar. Yargıtay kararları resmî karar arama servisinden canlı çekilir.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text("Kanun metinleri, faiz oranları ve tarifeler yeni sürüm beklemeden kendiliğinden yenilenir.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({ vm.veriBak(zorla = true) }, contentPadding = PaddingValues(0.dp)) { Text("Kanun ve oranları denetle") }
                    vm.veriDurumu?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                    Spacer(Modifier.height(4.dp))
                    Text("Bu uygulama hukuki danışmanlık değildir. Süre hesaplamaları yardımcı araçtır; önemli işlemlerde resmî kaynaklardan doğrulayın.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun YeniSurum(vm: VM) {
    val ctx = LocalContext.current
    var izin by remember { mutableStateOf(GuncelBildirim.izinVar(ctx)) }
    LifecycleResumeEffect(Unit) { izin = GuncelBildirim.izinVar(ctx); onPauseOrDispose {} } // telefon ayarlarından dönünce
    val izinIste = bildirimIzni { izin = GuncelBildirim.izinVar(ctx) }
    Anahtar("Yeni sürüm bildirimi", "Günde bir kez bakılır, yeni sürüm çıkınca telefonunuza bildirim gelir.", vm.guncelBildirim, true) {
        vm.guncelBildirimAyarla(it); if (it) izinIste()
    }
    if (vm.guncelBildirim && !izin) {
        Text("Telefonda bu uygulamanın bildirimleri kapalı.", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
        TextButton({ Hatirlatma.bildirimAyarlari(ctx) }, contentPadding = PaddingValues(0.dp)) { Text("Bildirimleri aç") }
    }
    if (vm.guncelBildirim && Hatirlatma.xiaomi) TextButton({ Hatirlatma.otomatikBaslatma(ctx) }, contentPadding = PaddingValues(0.dp)) {
        Text("Xiaomi: otomatik başlatma iznini aç")
    }
}

@Composable
private fun HataKaydi() {
    val ctx = LocalContext.current
    var sayi by remember { mutableIntStateOf(Hata.sayi(ctx)) }
    var goster by remember { mutableStateOf(false) }
    Text(
        if (sayi == 0) "Kayıtlı hata yok. Uygulama bir hata verirse yeri burada saklanır."
        else "$sayi hata kaydı var. Kayıtta müvekkil bilgisi yoktur; siz paylaşmadıkça telefondan çıkmaz.",
        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (sayi > 0) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ goster = true }) { Text("Göster") }
        TextButton({ Hata.sil(ctx); sayi = 0 }) { Text("Sil") }
    }
    if (goster) AlertDialog(
        onDismissRequest = { goster = false },
        title = { Text("Hata kaydı") },
        text = { Text(remember { Hata.metin(ctx) }, Modifier.verticalScroll(rememberScrollState()), fontSize = 11.sp, lineHeight = 15.sp) },
        confirmButton = { TextButton({ metinPaylas(ctx, Hata.metin(ctx), "Av.Mizgin hata kaydı") }) { Text("Paylaş") } },
        dismissButton = { TextButton({ goster = false }) { Text("Kapat") } },
    )
}

@Composable
private fun Kart(baslik: String, icerik: @Composable ColumnScope.() -> Unit) {
    Kutu(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            AltBaslik(baslik)
            Spacer(Modifier.height(8.dp))
            icerik()
        }
    }
}

@Composable
private fun ColumnScope.Yedekleme(vm: VM) {
    val yerSec = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { vm.yedekKaydet(it) }
    val oku = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { vm.geriYukle(it) } }
    var parolaBelirle by remember { mutableStateOf(false) }
    val adim = vm.yedek
    LaunchedEffect(adim) {
        if (adim is VM.YedekAdim.YerSec) {
            vm.yedek = null
            yerSec.launch("av-mizgin-yedek-${LocalDate.now()}.${Yedek.UZANTI}")
        }
    }

    Text(
        "Dosyalar, belgeler, duruşmalar, süreler ve işler, ödemeler, masraflar, avukat bilgileri, kaydedilen kararlar, notlar, favoriler ve süre hatırlatmaları tek bir parolalı dosyaya yazılır. Geri yüklerken telefondaki kayıtlara dokunulmaz, yalnız eksik olanlar eklenir.",
        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    if (adim is VM.YedekAdim.Calisiyor) Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(adim.metin, fontSize = 14.sp)
    } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        AltinDugme({ parolaBelirle = true }) { Text("Yedek al", fontWeight = FontWeight.SemiBold) }
        OutlinedButton({ oku.launch(arrayOf("*/*")) }) { Text("Geri yükle") }
    }
    vm.bildirim?.let { Spacer(Modifier.height(8.dp)); Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
    OtomatikYedek(vm)

    if (parolaBelirle) ParolaBelirleDialog({ parolaBelirle = false }) { parolaBelirle = false; vm.yedekAl(it) }
    when (adim) {
        is VM.YedekAdim.ParolaSor -> ParolaSorDialog(adim.hata, vm::yedekVazgec) { vm.geriYukleAc(adim.uri, it) }
        is VM.YedekAdim.Onay -> GeriYukleDialog(adim.acilan.plan, vm::yedekVazgec) { vm.geriYukleUygula(adim.acilan) }
        else -> {}
    }
}

private val YEDEK_ANI = DateTimeFormatter.ofPattern("d MMMM yyyy, HH.mm", java.util.Locale("tr", "TR"))

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OtomatikYedek(vm: VM) {
    val yerSec = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { vm.otoYedekYer(it) }
    var parola by remember { mutableStateOf(false) }
    val d = vm.otoYedek
    Spacer(Modifier.height(10.dp))
    HorizontalDivider()
    Anahtar(
        "Haftalık otomatik yedek",
        if (!d.acik) "Parolanızı ve yedeğin yazılacağı yeri bir kez seçersiniz; Drive da olabilir. Yedek her hafta aynı dosyanın üzerine yazılır."
        else "${d.yer}\nSon yedek: ${if (d.son > 0) Instant.ofEpochMilli(d.son).atZone(ZoneId.systemDefault()).format(YEDEK_ANI) else "yok"}",
        d.acik, vm.yedek !is VM.YedekAdim.Calisiyor,
    ) { if (it) parola = true else vm.otoYedekKapat() }
    d.hata?.let { Text("⚠️ $it", fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
    if (d.acik) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton({ vm.otoYedekSimdi() }) { Text("Şimdi yedekle") }
        if (d.hata != null) TextButton({ parola = true }) { Text("Yeniden yer seç") }
    }
    if (parola) ParolaBelirleDialog({ parola = false }) { parola = false; vm.otoYedekParola(it); yerSec.launch("av-mizgin-otomatik.${Yedek.UZANTI}") }
}

private const val EN_AZ_PAROLA = 8

@Composable
private fun ParolaBelirleDialog(kapat: () -> Unit, tamam: (String) -> Unit) {
    var p by remember { mutableStateOf("") }
    var tekrar by remember { mutableStateOf("") }
    val hata = when {
        p.length < EN_AZ_PAROLA -> "En az $EN_AZ_PAROLA karakter yazın"
        tekrar.isNotEmpty() && p != tekrar -> "İki parola aynı değil"
        else -> null
    }
    YaziPenceresi("Yedek parolası", kapat, "Devam", { tamam(p) }, hata == null && p == tekrar, p.isNotEmpty()) {
        Text("Parolayı güvenli bir yere not edin. Unutursanız yedek hiçbir şekilde açılamaz.", fontSize = 14.sp)
        ParolaAlani("Parola", p) { p = it }
        ParolaAlani("Parola (tekrar)", tekrar) { tekrar = it }
        Text(hata ?: "", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ParolaSorDialog(hata: String?, kapat: () -> Unit, tamam: (String) -> Unit) {
    var p by remember { mutableStateOf("") }
    YaziPenceresi("Yedeğin parolası", kapat, "Aç", { tamam(p) }, p.isNotEmpty(), p.isNotEmpty()) {
        ParolaAlani("Parola", p) { p = it }
        if (hata != null) Text(hata, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun ParolaAlani(etiket: String, deger: String, degis: (String) -> Unit) {
    var goster by remember { mutableStateOf(false) }
    OutlinedTextField(
        deger, degis, label = { Text(etiket) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (goster) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton({ goster = !goster }) { Icon(if (goster) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (goster) "Parolayı gizle" else "Parolayı göster") }
        },
    )
}

@Composable
private fun GeriYukleDialog(p: YedekPlani, kapat: () -> Unit, tamam: () -> Unit) {
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text("Geri yüklensin mi?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (p.yeni.zaman > 0) Text("Yedek tarihi: " + Instant.ofEpochMilli(p.yeni.zaman).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH.mm")))
                Text("Eklenecek: ${p.yeni.ozet()}", fontWeight = FontWeight.Medium)
                if (p.varOlan > 0) Text("Telefonda zaten olan ${p.varOlan} kayıt değişmeyecek.")
                if (p.farkliNot > 0) Text("${p.farkliNot} madde notu telefonda farklı; telefondaki kalacak.")
                if (p.eksikBelge > 0) Text("${p.eksikBelge} belgenin dosyası yedekte yok, eklenmeyecek.")
            }
        },
        confirmButton = { TextButton(tamam) { Text("Ekle") } },
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
}

@Composable
private fun ColumnScope.Gizlilik(vm: VM) {
    val ctx = LocalContext.current
    val ekranKilidi = ekranKilidiVar(ctx)
    var silinsin by remember { mutableStateOf(false) }
    Anahtar(
        "Uygulama kilidi",
        if (ekranKilidi) "Uygulama telefonunuzun parmak izi ya da ekran kilidiyle açılır." else "Önce telefonunuza ekran kilidi koyun.",
        vm.kilitAcik, ekranKilidi || vm.kilitAcik, vm::kilitAyarla,
    )
    Anahtar("Bildirimde müvekkil adını gizle", "Duruşmada “Yarın duruşmanız var” yazar; süre ve işte yalnız işin adı görünür.", vm.adGizle, true, vm::adGizleAyarla)
    Anahtar(
        "Google yedeği",
        when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.P -> "Android 8 yedeği şifrelemediği için bu telefonda kapalıdır."
            !ekranKilidi -> "Ekran kilidi olmayan telefonda yedek şifrelenemediği için çalışmaz."
            else -> "Kayıtlar telefonun kendi yedeğiyle, ekran kilidinizle şifrelenerek Google hesabınıza gider. Belgeler girmez."
        },
        vm.googleYedek && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P, Build.VERSION.SDK_INT >= Build.VERSION_CODES.P, vm::googleYedekAyarla,
    )
    Spacer(Modifier.height(4.dp))
    TextButton({ silinsin = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error), contentPadding = PaddingValues(0.dp)) { Text("Tüm verileri sil") }

    if (silinsin) OnayPenceresi(
        "Tüm veriler silinsin mi?", "Dosyalar, belgeler, kararlar, notlar, favoriler, hatırlatmalar ve ayarlar bu telefondan silinir, uygulama kapanır. Geri alınamaz. Önce yedek almanız önerilir.",
        "Hepsini sil", { silinsin = false },
    ) { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).clearApplicationUserData() }
}

@Composable
private fun Anahtar(ad: String, aciklama: String, acik: Boolean, etkin: Boolean, degis: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(acik, enabled = etkin, role = Role.Switch, onValueChange = degis).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(ad, fontWeight = FontWeight.Medium)
            Text(aciklama, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(acik, null, enabled = etkin)
    }
}
