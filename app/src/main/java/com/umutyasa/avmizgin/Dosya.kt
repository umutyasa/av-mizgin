package com.umutyasa.avmizgin

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TRL = Locale("tr", "TR")
private val ZAMAN_FMT = DateTimeFormatter.ofPattern("d MMM yyyy EEE, HH:mm", TRL)
private val GUN_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", TRL)
private val YESIL = Color(0xFF2E7D5B)
private val KIRMIZI = Color(0xFFC0392B)

private fun zamanYaz(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(ZAMAN_FMT)
private fun gunYaz(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(GUN_FMT)
private fun para(x: Double) = tutarYaz(x)

@Composable
fun DosyaEkrani(vm: VM) {
    var secili by rememberSaveable { mutableStateOf<Long?>(null) }
    var form by remember { mutableStateOf<Dosya?>(null) }
    val dosyalar = vm.dosyalar.collectAsState().value
    val scope = rememberCoroutineScope()
    BackHandler(enabled = secili != null) { secili = null }

    val d = dosyalar.firstOrNull { it.id == secili }
    if (d != null) DosyaDetay(vm, d, { secili = null }, { form = d })
    else DosyaListe(vm, { secili = it }, { form = Dosya(muvekkil = "") })

    form?.let { f ->
        DosyaForm(f, { form = null }) { yeni ->
            scope.launch {
                val id = vm.ddao.dosyaKaydet(yeni)
                if (yeni.id == 0L) secili = id
            }
            form = null
        }
    }
}

@Composable
private fun DosyaListe(vm: VM, ac: (Long) -> Unit, yeni: () -> Unit) {
    val dosyalar = vm.dosyalar.collectAsState().value
    val durusmalar = vm.durusmalar.collectAsState().value
    val tahsilatlar = vm.tahsilatlar.collectAsState().value
    val masraflar = vm.masraflar.collectAsState().value
    val simdi = System.currentTimeMillis()
    val acik = dosyalar.filter { !it.kapali }
    val acikIds = acik.map { it.id }.toSet()
    val gelecek = durusmalar.filter { it.zaman >= simdi && it.dosyaId in acikIds }
    val hafta = gelecek.count { it.zaman - simdi < 7L * 86_400_000 }
    var sablonDlg by remember { mutableStateOf(false) }
    var sablon by remember { mutableStateOf<Sablon?>(null) }
    val bakiye = acik.sumOf { x -> x.ucret + masraflar.filter { it.dosyaId == x.id }.sumOf { it.tutar } - tahsilatlar.filter { it.dosyaId == x.id }.sumOf { it.tutar } }.coerceAtLeast(0.0)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Lacivert, Color(0xFF22345F))))
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Column {
                    Text("Dosyalarım", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    Spacer(Modifier.height(4.dp))
                    Text("Duruşma ve müvekkil bakiyesi takibi", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                }
            }
        }
        item {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ozet("📁", "${acik.size}", "Açık dosya", Modifier.weight(1f))
                Ozet("📅", "$hafta", "7 gün içinde duruşma", Modifier.weight(1f))
                Ozet("💰", para(bakiye), "Toplam bakiye", Modifier.weight(1f))
            }
        }
        item {
            Button(
                onClick = yeni, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Altin, contentColor = Lacivert),
            ) {
                Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Yeni dosya", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(onClick = { sablonDlg = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("📄 Dilekçe şablonları")
            }
        }
        if (gelecek.isNotEmpty()) {
            item { BolumBasligi("📅 Yaklaşan duruşmalar", Altin) }
            items(gelecek.take(5)) { u ->
                val dos = dosyalar.firstOrNull { it.id == u.dosyaId }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)
                        .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface)
                        .clickable { ac(u.dosyaId) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(dos?.muvekkil ?: "", fontWeight = FontWeight.SemiBold)
                        Text(listOf(dos?.mahkeme, u.aciklama).filter { !it.isNullOrBlank() }.joinToString(" · "), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(zamanYaz(u.zaman), fontSize = 12.sp, color = Altin, fontWeight = FontWeight.Medium)
                }
            }
        }
        item { BolumBasligi("📂 Tüm dosyalar", Altin) }
        if (dosyalar.isEmpty()) item {
            Text("Henüz dosya yok. \"Yeni dosya\" ile başla.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(dosyalar, key = { it.id }) { x ->
            val kalan = x.ucret + masraflar.filter { it.dosyaId == x.id }.sumOf { it.tutar } - tahsilatlar.filter { it.dosyaId == x.id }.sumOf { it.tutar }
            val sonraki = durusmalar.firstOrNull { it.dosyaId == x.id && it.zaman >= simdi }
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { ac(x.id) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (x.kapali) "✅" else "📁", fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(x.muvekkil, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            val alt = listOf(x.mahkeme, x.esas).filter { it.isNotBlank() }.joinToString(" · ")
                            if (alt.isNotEmpty()) Text(alt, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (x.ucret > 0 || kalan > 0) Text(
                            if (kalan > 0) para(kalan) else "Ödendi",
                            color = if (kalan > 0) KIRMIZI else YESIL, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        )
                    }
                    if (sonraki != null && !x.kapali) {
                        Spacer(Modifier.height(6.dp))
                        Text("📅 ${zamanYaz(sonraki.zaman)}", fontSize = 12.sp, color = Altin)
                    }
                }
            }
        }
    }
    if (sablonDlg) SablonSecici({ sablonDlg = false }) { sablon = it; sablonDlg = false }
    sablon?.let { DilekceEkrani(Dosya(muvekkil = ""), it) { sablon = null } }
}

@Composable
private fun Ozet(emoji: String, deger: String, etiket: String, mod: Modifier) {
    Card(mod, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(10.dp)) {
            Text(emoji, fontSize = 16.sp)
            Text(deger, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
            Text(etiket, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DosyaDetay(vm: VM, d: Dosya, geri: () -> Unit, duzenle: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val durusmalar = vm.durusmalar.collectAsState().value.filter { it.dosyaId == d.id }
    val tahsilatlar = vm.tahsilatlar.collectAsState().value.filter { it.dosyaId == d.id }
    val masraflar = vm.masraflar.collectAsState().value.filter { it.dosyaId == d.id }
    val belgeler = vm.belgeler.collectAsState().value.filter { it.dosyaId == d.id }
    val toplam = tahsilatlar.sumOf { it.tutar }
    val masrafToplam = masraflar.sumOf { it.tutar }
    val kalan = d.ucret + masrafToplam - toplam
    var masrafDlg by remember { mutableStateOf(false) }
    var belgeEkleniyor by remember { mutableStateOf(false) }
    val dosyaSec = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        u?.let {
            scope.launch {
                belgeEkleniyor = true
                val b = belgeKopyala(ctx, it)
                belgeEkleniyor = false
                if (b == null) Toast.makeText(ctx, "Belge eklenemedi", Toast.LENGTH_SHORT).show()
                else vm.ddao.belgeEkle(Belge(dosyaId = d.id, ad = b.first, dosyaAdi = b.second, zaman = System.currentTimeMillis()))
            }
        }
    }
    var bekleyenFoto by remember { mutableStateOf<String?>(null) }
    val fotoCek = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val dn = bekleyenFoto; bekleyenFoto = null
        if (dn != null) {
            if (ok) scope.launch { vm.ddao.belgeEkle(Belge(dosyaId = d.id, ad = "Fotoğraf " + gunYaz(System.currentTimeMillis()), dosyaAdi = dn, zaman = System.currentTimeMillis())) }
            else java.io.File(belgeKlasor(ctx), dn).delete()
        }
    }
    var durusmaDlg by remember { mutableStateOf(false) }
    var odemeDlg by remember { mutableStateOf(false) }
    var silDlg by remember { mutableStateOf(false) }
    var sablonDlg by remember { mutableStateOf(false) }
    var sablon by remember { mutableStateOf<Sablon?>(null) }
    var silinecek by remember { mutableStateOf<Silinecek?>(null) }
    var bildirimKapali by remember { mutableStateOf(false) }
    var hatirlatmaAni by remember { mutableStateOf<String?>(null) }
    val izinIste = bildirimIzni { acik ->
        if (!acik) bildirimKapali = true
        else Toast.makeText(ctx, hatirlatmaAni?.let { "Hatırlatma: $it" } ?: "Duruşma çok yakın ya da geçmiş, hatırlatma kurulmadı", Toast.LENGTH_LONG).show()
    }
    val simdi = System.currentTimeMillis()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().background(Lacivert).padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(geri) { Icon(Icons.Filled.ArrowBack, "Geri", tint = Color.White) }
            Text(d.muvekkil, Modifier.weight(1f), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            IconButton(duzenle) { Icon(Icons.Filled.Edit, "Düzenle", tint = Altin) }
            IconButton({ silDlg = true }) { Icon(Icons.Filled.Delete, "Sil", tint = Color(0xFFFFB4A9)) }
        }

        if (listOf(d.karsiTaraf, d.mahkeme, d.esas, d.konu, d.notlar).all { it.isBlank() }) Spacer(Modifier.height(16.dp))
        else Card(
            Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Bilgi("Karşı taraf", d.karsiTaraf)
                Bilgi("Mahkeme", d.mahkeme)
                Bilgi("Esas no", d.esas)
                Bilgi("Konu", d.konu)
                if (d.notlar.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text("📝 ${d.notlar}", fontSize = 13.sp) }
            }
        }

        Text("💰 Ücret ve tahsilat", Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.SemiBold, color = Altin)
        Card(
            Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Lacivert),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("KALAN BAKİYE", color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (d.ucret + masrafToplam <= 0) "Ücret girilmedi" else if (kalan > 0) para(kalan) else "Tamamı ödendi",
                    color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
                )
                if (d.ucret + masrafToplam > 0) Text("Ücret ${para(d.ucret)} · Masraf ${para(masrafToplam)} · Tahsil ${para(toplam)}".replace(" ₺", "\u00A0₺"), color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
            }
        }
        BaslikSatir("Ödemeler") { odemeDlg = true }
        if (tahsilatlar.isEmpty()) Text("Ödeme kaydı yok", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        tahsilatlar.forEach { t ->
            KayitSatir("${para(t.tutar)}  ${t.aciklama}".trim(), gunYaz(t.zaman)) {
                silinecek = Silinecek("Ödeme", "${para(t.tutar)} · ${gunYaz(t.zaman)}") { vm.silGeriAl("Ödeme", { vm.ddao.tahsilatSil(t.id) }, { vm.ddao.tahsilatEkle(t) }) }
            }
        }

        BaslikSatir("🧾 Masraflar") { masrafDlg = true }
        if (masraflar.isEmpty()) Text("Masraf kaydı yok", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        masraflar.forEach { t ->
            KayitSatir("${para(t.tutar)}  ${t.aciklama}".trim(), gunYaz(t.zaman)) {
                silinecek = Silinecek("Masraf", "${para(t.tutar)} · ${gunYaz(t.zaman)}") { vm.silGeriAl("Masraf", { vm.ddao.masrafSil(t.id) }, { vm.ddao.masrafEkle(t) }) }
            }
        }

        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("📎 Belgeler", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = Altin)
            TextButton({ dosyaSec.launch("*/*") }) { Text("Dosya") }
            TextButton({
                val dn = "foto_${System.currentTimeMillis()}.jpg"
                val f = java.io.File(belgeKlasor(ctx), dn)
                bekleyenFoto = dn
                fotoCek.launch(androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f))
            }) { Text("Fotoğraf") }
        }
        if (belgeEkleniyor) Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Text("Belge ekleniyor…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        if (belgeler.isEmpty() && !belgeEkleniyor) Text("Belge eklenmedi", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        belgeler.forEach { b ->
            KayitSatir(b.ad, gunYaz(b.zaman), tikla = { belgeAc(ctx, b) }) {
                // Dosyanın kendisi "Geri al" süresi bitince silinir.
                silinecek = Silinecek("Belge", b.ad) {
                    vm.silGeriAl("Belge", { vm.ddao.belgeSil(b.id) }, { vm.ddao.belgeEkle(b) }) { java.io.File(belgeKlasor(ctx), b.dosyaAdi).delete() }
                }
            }
        }

        BaslikSatir("📅 Duruşmalar") { durusmaDlg = true }
        if (durusmalar.isEmpty()) Text("Duruşma eklenmedi", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        durusmalar.forEach { u ->
            KayitSatir(zamanYaz(u.zaman), u.aciklama, gecmis = u.zaman < simdi) {
                silinecek = Silinecek("Duruşma", listOf(zamanYaz(u.zaman), u.aciklama).filter { it.isNotBlank() }.joinToString(" · ")) {
                    vm.silGeriAl("Duruşma", { vm.ddao.durusmaSil(u.id) }, { vm.ddao.durusmaEkle(u) })
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = {
                val dokum = hesapDokumu(d, masraflar, tahsilatlar, kalan)
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, dokum), null))
            },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) { Text("🧾 Hesap dökümünü paylaş") }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { sablonDlg = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Altin, contentColor = Lacivert),
        ) { Text("📄 Dilekçe hazırla", fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { scope.launch { vm.ddao.dosyaKaydet(d.copy(kapali = !d.kapali)) } },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) { Text(if (d.kapali) "Dosyayı yeniden aç" else "Dosyayı kapat (sonuçlandı)") }
        Spacer(Modifier.height(24.dp))
    }

    if (sablonDlg) SablonSecici({ sablonDlg = false }) { sablon = it; sablonDlg = false }
    sablon?.let { DilekceEkrani(d, it) { sablon = null } }
    if (durusmaDlg) DurusmaDialog({ durusmaDlg = false }) { zaman, acik ->
        // Hatırlatmayı duruşma kaydından VM kurar (Hatirlatma.esitle).
        scope.launch { vm.ddao.durusmaEkle(Durusma(dosyaId = d.id, zaman = zaman, aciklama = acik)) }
        hatirlatmaAni = Hatirlatma.durusmaAni(zaman)
        durusmaDlg = false
        izinIste()
    }
    if (odemeDlg) OdemeDialog({ odemeDlg = false }) { tutar, acik ->
        scope.launch { vm.ddao.tahsilatEkle(Tahsilat(dosyaId = d.id, tutar = tutar, zaman = System.currentTimeMillis(), aciklama = acik)) }
        odemeDlg = false
    }
    if (masrafDlg) OdemeDialog({ masrafDlg = false }, "Masraf ekle") { tutar, acik ->
        scope.launch { vm.ddao.masrafEkle(Masraf(dosyaId = d.id, tutar = tutar, zaman = System.currentTimeMillis(), aciklama = acik)) }
        masrafDlg = false
    }
    if (silDlg) AlertDialog(
        onDismissRequest = { silDlg = false },
        title = { Text("Dosya silinsin mi?") },
        text = { Text("${d.muvekkil} dosyası; duruşmaları, ödemeleri, masrafları ve belgeleriyle birlikte kalıcı olarak silinir.") },
        confirmButton = {
            TextButton({
                vm.dosyaSil(d.id)
                silDlg = false; geri()
            }) { Text("Sil", color = KIRMIZI) }
        },
        dismissButton = { TextButton({ silDlg = false }) { Text("Vazgeç") } },
    )
    silinecek?.let { x ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text("${x.tur} silinsin mi?") },
            text = { Text(x.ad) },
            confirmButton = { TextButton({ x.sil(); silinecek = null }) { Text("Sil", color = KIRMIZI) } },
            dismissButton = { TextButton({ silinecek = null }) { Text("Vazgeç") } },
        )
    }
    if (bildirimKapali) BildirimKapaliDialog { bildirimKapali = false }
}

/** Silme onayında bekleyen kayıt. */
private class Silinecek(val tur: String, val ad: String, val sil: () -> Unit)

@Composable
private fun Bilgi(etiket: String, deger: String) {
    if (deger.isBlank()) return
    Row { Text(etiket, Modifier.width(100.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(deger, Modifier.weight(1f), fontSize = 14.sp) }
}

@Composable
private fun BaslikSatir(ad: String, ekle: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(ad, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = Altin)
        TextButton(ekle) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Ekle") }
    }
}

@Composable
private fun KayitSatir(ust: String, alt: String, gecmis: Boolean = false, tikla: (() -> Unit)? = null, sil: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface).then(if (tikla != null) Modifier.clickable { tikla() } else Modifier).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(ust, fontWeight = FontWeight.Medium, color = if (gecmis) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            if (alt.isNotBlank()) Text(alt, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(sil) { Icon(Icons.Filled.Close, "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun DosyaForm(d: Dosya, kapat: () -> Unit, kaydet: (Dosya) -> Unit) {
    var muv by remember { mutableStateOf(d.muvekkil) }
    var karsi by remember { mutableStateOf(d.karsiTaraf) }
    var mah by remember { mutableStateOf(d.mahkeme) }
    var esas by remember { mutableStateOf(d.esas) }
    var konu by remember { mutableStateOf(d.konu) }
    var ucret by remember { mutableStateOf(if (d.ucret > 0) tutarDuzenle(d.ucret) else "") }
    var not by remember { mutableStateOf(d.notlar) }
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text(if (d.id == 0L) "Yeni dosya" else "Dosyayı düzenle") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Alan("Müvekkil *", muv) { muv = it }
                Alan("Karşı taraf", karsi) { karsi = it }
                Alan("Mahkeme", mah) { mah = it }
                Alan("Esas no (örn. 2026/123)", esas) { esas = it }
                Alan("Konu", konu) { konu = it }
                TutarAlani("Vekâlet ücreti (₺)", ucret) { ucret = it }
                Alan("Not", not, single = false) { not = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = muv.isNotBlank() && (ucret.isBlank() || tutarAl(ucret) != null),
                onClick = {
                    kaydet(d.copy(
                        muvekkil = muv.trim(), karsiTaraf = karsi.trim(), mahkeme = mah.trim(), esas = esas.trim(),
                        konu = konu.trim(), ucret = tutarAl(ucret) ?: 0.0, notlar = not.trim(),
                    ))
                },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
}

@Composable
private fun Alan(etiket: String, deger: String, tur: KeyboardType = KeyboardType.Text, single: Boolean = true, degis: (String) -> Unit) {
    OutlinedTextField(
        deger, degis, Modifier.fillMaxWidth(), label = { Text(etiket) }, singleLine = single,
        keyboardOptions = KeyboardOptions(keyboardType = tur),
    )
}

@Composable
private fun TutarAlani(etiket: String, deger: String, degis: (String) -> Unit) {
    OutlinedTextField(
        deger, { degis(tutarFiltre(it)) }, Modifier.fillMaxWidth(), label = { Text(etiket) }, singleLine = true,
        isError = deger.isNotBlank() && tutarAl(deger) == null,
        supportingText = { TutarIpucu(deger) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DurusmaDialog(kapat: () -> Unit, tamam: (Long, String) -> Unit) {
    var gun by remember { mutableStateOf(LocalDate.now().plusDays(7)) }
    var saat by remember { mutableStateOf("10:00") }
    var acik by remember { mutableStateOf("") }
    var takvim by remember { mutableStateOf(false) }
    val saatGecerli = Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(saat.trim())
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text("Duruşma ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ takvim = true }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Event, null); Spacer(Modifier.width(8.dp)); Text(gun.format(GUN_FMT))
                }
                Alan("Saat (SS:DD)", saat, KeyboardType.Number) { saat = it.take(5) }
                Alan("Açıklama (örn. tanık dinleme)", acik) { acik = it }
                Text("Bir gün önce saat 09:00'da bildirim gelir.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(enabled = saatGecerli, onClick = {
                val (h, m) = saat.trim().split(":").map { it.toInt() }
                tamam(gun.atTime(h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), acik.trim())
            }) { Text("Ekle") }
        },
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
    if (takvim) {
        val st = rememberDatePickerState(initialSelectedDateMillis = gun.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { takvim = false },
            confirmButton = {
                TextButton({
                    st.selectedDateMillis?.let { gun = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    takvim = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton({ takvim = false }) { Text("Vazgeç") } },
        ) { DatePicker(st) }
    }
}

@Composable
private fun OdemeDialog(kapat: () -> Unit, baslik: String = "Ödeme ekle", tamam: (Double, String) -> Unit) {
    var tutar by remember { mutableStateOf("") }
    var acik by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text(baslik) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TutarAlani("Tutar (₺)", tutar) { tutar = it }
                Alan("Açıklama (örn. 2. taksit)", acik) { acik = it }
            }
        },
        confirmButton = {
            TextButton(enabled = (tutarAl(tutar) ?: 0.0) > 0, onClick = { tutarAl(tutar)?.let { tamam(it, acik.trim()) } }) { Text("Ekle") }
        },
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
}

fun belgeKlasor(ctx: android.content.Context): java.io.File =
    java.io.File(ctx.filesDir, "belgeler").also { it.mkdirs() }

/** Seçilen dosyayı arka planda uygulamanın kendi klasörüne kopyalar. (görünen ad, saklanan ad) döner; olmazsa null. */
suspend fun belgeKopyala(ctx: android.content.Context, uri: android.net.Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
    var hedef: java.io.File? = null
    try {
        var ad = "Belge"
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) ad = c.getString(i) ?: ad
        }
        val dn = "${System.currentTimeMillis()}_" + ad.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val f = java.io.File(belgeKlasor(ctx), dn).also { hedef = it }
        ctx.contentResolver.openInputStream(uri)!!.use { gir -> f.outputStream().use { gir.copyTo(it) } }
        ad to dn
    } catch (e: Exception) {
        hedef?.delete()
        null
    }
}

fun belgeAc(ctx: android.content.Context, b: Belge) {
    try {
        val f = java.io.File(belgeKlasor(ctx), b.dosyaAdi)
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val tur = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, tur).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } catch (e: Exception) {
        Toast.makeText(ctx, "Bu belgeyi açacak uygulama bulunamadı", Toast.LENGTH_SHORT).show()
    }
}

fun hesapDokumu(d: Dosya, masraflar: List<Masraf>, tahsilatlar: List<Tahsilat>, kalan: Double): String {
    val sb = StringBuilder()
    sb.append("HESAP DÖKÜMÜ\n").append(d.muvekkil).append("\n")
    val dosya = listOf(d.mahkeme, d.esas).filter { it.isNotBlank() }.joinToString(" ")
    if (dosya.isNotBlank()) sb.append(dosya).append("\n")
    sb.append("\nVekâlet ücreti: ").append(para(d.ucret)).append("\n")
    if (masraflar.isNotEmpty()) {
        sb.append("\nMasraflar:\n")
        masraflar.sortedBy { it.zaman }.forEach { sb.append("- ").append(gunYaz(it.zaman)).append(" ").append(para(it.tutar)).append(" ").append(it.aciklama).append("\n") }
        sb.append("Masraf toplamı: ").append(para(masraflar.sumOf { it.tutar })).append("\n")
    }
    if (tahsilatlar.isNotEmpty()) {
        sb.append("\nÖdemeler:\n")
        tahsilatlar.sortedBy { it.zaman }.forEach { sb.append("- ").append(gunYaz(it.zaman)).append(" ").append(para(it.tutar)).append(" ").append(it.aciklama).append("\n") }
        sb.append("Ödenen toplam: ").append(para(tahsilatlar.sumOf { it.tutar })).append("\n")
    }
    sb.append("\nKALAN BAKİYE: ").append(if (kalan > 0) para(kalan) else "Yok (tamamı ödendi)")
    return sb.toString()
}
