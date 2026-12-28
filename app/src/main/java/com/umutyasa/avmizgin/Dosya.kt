package com.umutyasa.avmizgin

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TRL = Locale("tr", "TR")
private val ZAMAN_FMT = DateTimeFormatter.ofPattern("d MMM yyyy EEE, HH.mm", TRL)
private val GUN_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", TRL)
private val YESIL = Color(0xFF2E7D5B)
private val KIRMIZI = Color(0xFFC0392B)

private fun zamanYaz(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(ZAMAN_FMT)
private fun gunYaz(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(GUN_FMT)

@Composable
fun DosyaEkrani(vm: VM) {
    // Açık formun dosya numarası; yeni dosyada 0.
    var form by rememberSaveable { mutableStateOf<Long?>(null) }
    val dosyalar = vm.dosyalar.collectAsState().value
    val scope = rememberCoroutineScope()
    val d = dosyalar.firstOrNull { it.id == vm.dosyaId }
    val detay: (@Composable () -> Unit)? = if (d != null) ({ key(d.id) { DosyaDetay(vm, d, { vm.geri() }, { form = d.id }) } }) else null
    if (vm.genis) IkiBolme(detay) { DosyaListe(vm, { vm.dosyaAc(it) }, { form = 0 }) }
    else if (detay != null) detay()
    else DosyaListe(vm, { vm.dosyaAc(it) }, { form = 0 })

    (if (form == 0L) YENI_DOSYA else dosyalar.firstOrNull { it.id == form })?.let { f ->
        DosyaForm(vm, f, { form = null }) { yeni ->
            scope.launch {
                val id = vm.ddao.dosyaKaydet(yeni)
                if (yeni.id == 0L) vm.dosyaAc(id)
            }
            form = null
        }
    }
}

/** Henüz kaydedilmemiş dosya. Dosyaya bağlı olmayan dilekçelerin taslağı da bununla saklanır. */
val YENI_DOSYA = Dosya(muvekkil = "", eklenme = 0, kimlik = "")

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
    val bakiye = remember(dosyalar, masraflar, tahsilatlar) { bakiyeler(dosyalar, masraflar, tahsilatlar) }
    val sonraki = remember(durusmalar, simdi / 60_000) { durusmalar.filter { it.zaman >= simdi }.groupBy { it.dosyaId }.mapValues { it.value.first() } }
    val fazla = acik.sumOf { bakiye[it.id]?.fazla ?: 0L }
    var sablonDlg by rememberSaveable { mutableStateOf(false) }
    var dilekce by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(vm.sablonIstendi) { if (vm.sablonIstendi) { sablonDlg = true; vm.sablonIstendi = false } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            SayfaBasligi("Dosyalarım", "Duruşma ve müvekkil bakiyesi takibi")
        }
        item {
            YanYana(
                Modifier.padding(16.dp), { Ozet("📁", "${acik.size}", "Açık dosya", it) }, { Ozet("📅", "$hafta", "7 gün içinde duruşma", it) },
                { Ozet("💰", tutarYaz(acik.sumOf { b -> bakiye[b.id]?.kalan ?: 0L }), "Toplam bakiye", it) },
            )
            if (fazla > 0) Text("Fazla ödeme toplamı ${tutarYaz(fazla)}; bakiyeden düşülmedi.", Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            AltinDugme(yeni, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text("Yeni dosya", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(onClick = { sablonDlg = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("📄 Dilekçe şablonları")
            }
        }
        if (gelecek.isNotEmpty()) {
            item { BolumBasligi("📅 Yaklaşan duruşmalar", Altin) }
            items(gelecek.take(5)) { u ->
                val dos = dosyalar.firstOrNull { it.id == u.dosyaId }
                Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { ac(u.dosyaId) }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                            Text(dos?.muvekkil ?: "", fontWeight = FontWeight.SemiBold)
                            Text(listOf(dos?.mahkeme, u.aciklama).filter { !it.isNullOrBlank() }.joinToString(" · "), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(zamanYaz(u.zaman), Modifier.padding(start = 8.dp), fontSize = 12.sp, color = AltinYazi, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { BolumBasligi("📂 Tüm dosyalar", Altin) }
        if (dosyalar.isEmpty()) item {
            Text("Henüz dosya yok. \"Yeni dosya\" ile başlayın.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(dosyalar, key = { it.id }) { x ->
            val b = bakiye[x.id] ?: Bakiye()
            Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { ac(x.id) }) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EmojiResmi(if (x.kapali) "✅" else "📁", 28.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(x.muvekkil, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            val alt = listOf(x.mahkeme, x.esas).filter { it.isNotBlank() }.joinToString(" · ")
                            if (alt.isNotEmpty()) Text(alt, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!b.ucretYok) Text(
                            if (b.kalan > 0) tutarYaz(b.kalan) else if (b.fazla > 0) "${tutarYaz(b.fazla)} fazla" else "Ödendi",
                            color = (if (b.kalan > 0) KIRMIZI else YESIL).okunur(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        )
                    }
                    val u = sonraki[x.id]
                    if (u != null && !x.kapali) {
                        Spacer(Modifier.height(6.dp))
                        Text("📅 ${zamanYaz(u.zaman)}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AltinYazi)
                    }
                }
            }
        }
    }
    if (sablonDlg) SablonSecici(vm, YENI_DOSYA, { sablonDlg = false }) { dilekce = it; sablonDlg = false }
    dilekce?.let { a -> DilekceEkrani(vm, YENI_DOSYA, a) { dilekce = it } }
}

@Composable
private fun Ozet(emoji: String, deger: String, etiket: String, mod: Modifier) {
    Kutu(mod) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
            EmojiResmi(emoji, 24.dp)
            Spacer(Modifier.height(6.dp))
            Text(deger, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(etiket, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DosyaDetay(vm: VM, d: Dosya, geri: () -> Unit, duzenle: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val durusmalar = vm.durusmalar.collectAsState().value.filter { it.dosyaId == d.id }
    val tahsilatlar = vm.tahsilatlar.collectAsState().value.filter { it.dosyaId == d.id }
    val masraflar = vm.masraflar.collectAsState().value.filter { it.dosyaId == d.id }
    val belgeler = vm.belgeler.collectAsState().value.filter { it.dosyaId == d.id }
    val b = Bakiye(d.ucret, masraflar.sumOf { it.tutar }, tahsilatlar.sumOf { it.tutar })
    var masrafDlg by rememberSaveable { mutableStateOf(false) }
    var belgeEkleniyor by remember { mutableStateOf(false) }
    val dosyaSec = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        u?.let {
            scope.launch {
                belgeEkleniyor = true
                val k = belgeKopyala(ctx, it)
                belgeEkleniyor = false
                if (k == null) Toast.makeText(ctx, "Belge eklenemedi", Toast.LENGTH_SHORT).show()
                else vm.ddao.belgeEkle(Belge(dosyaId = d.id, ad = k.first, dosyaAdi = k.second, zaman = System.currentTimeMillis()))
            }
        }
    }
    // Kamera açıkken telefon uygulamayı kapatabilir; dönünce çekilen fotoğraf yine dosyaya eklenir.
    var bekleyenFoto by rememberSaveable { mutableStateOf<String?>(null) }
    val fotoCek = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val dn = bekleyenFoto; bekleyenFoto = null
        if (dn != null) {
            if (ok) scope.launch { vm.ddao.belgeEkle(Belge(dosyaId = d.id, ad = "Fotoğraf " + gunYaz(System.currentTimeMillis()), dosyaAdi = dn, zaman = System.currentTimeMillis())) }
            else java.io.File(belgeKlasor(ctx), dn).delete()
        }
    }
    var durusmaDlg by rememberSaveable { mutableStateOf(false) }
    var odemeDlg by rememberSaveable { mutableStateOf(false) }
    var silDlg by remember { mutableStateOf(false) }
    var sablonDlg by rememberSaveable { mutableStateOf(false) }
    var dilekce by rememberSaveable { mutableStateOf<String?>(null) }
    var silinecek by remember { mutableStateOf<Silinecek?>(null) }
    var bildirimKapali by remember { mutableStateOf(false) }
    var hatirlatmaAni by remember { mutableStateOf<String?>(null) }
    val izinIste = bildirimIzni { acik ->
        if (!acik) bildirimKapali = true
        else Toast.makeText(ctx, hatirlatmaAni?.let { "Hatırlatma: $it" } ?: "Duruşma çok yakın ya da geçmiş, hatırlatma kurulmadı", Toast.LENGTH_LONG).show()
    }
    val simdi = System.currentTimeMillis()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        UstBar(d.muvekkil, geri = geri) {
            IconButton(duzenle) { Icon(Icons.Rounded.Edit, "Düzenle", tint = Altin) }
            IconButton({ silDlg = true }) { Icon(Icons.Rounded.Delete, "Sil", tint = Color(0xFFFFB4A9)) }
        }

        if (listOf(d.karsiTaraf, d.mahkeme, d.esas, d.konu, d.notlar).all { it.isBlank() }) Spacer(Modifier.height(16.dp))
        else Kutu(Modifier.fillMaxWidth().padding(16.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Bilgi("Karşı taraf", d.karsiTaraf)
                Bilgi("Mahkeme", d.mahkeme)
                Bilgi("Esas no", d.esas)
                Bilgi("Konu", d.konu)
                if (d.notlar.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text("📝 ${d.notlar}", fontSize = 13.sp) }
            }
        }

        AltBaslik("💰 Ücret ve tahsilat", Modifier.padding(horizontal = 16.dp))
        LacivertKart(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(if (b.fazla > 0) "FAZLA ÖDEME" else "KALAN BAKİYE", color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                if (b.ucretYok) "Ücret girilmedi" else if (b.kalan > 0) tutarYaz(b.kalan) else if (b.fazla > 0) tutarYaz(b.fazla) else "Tamamı ödendi",
                color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
            )
            if (b != Bakiye()) Text("Ücret ${tutarYaz(b.ucret)} · Masraf ${tutarYaz(b.masraf)} · Tahsil ${tutarYaz(b.tahsilat)}".replace(" ₺", "\u00A0₺"), color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
        }
        BaslikSatir("Ödemeler") { odemeDlg = true }
        if (tahsilatlar.isEmpty()) Text("Ödeme kaydı yok", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        tahsilatlar.forEach { t ->
            KayitSatir("${tutarYaz(t.tutar)}  ${t.aciklama}".trim(), gunYaz(t.zaman)) {
                silinecek = Silinecek("Ödeme", "${tutarYaz(t.tutar)} · ${gunYaz(t.zaman)}") { vm.silGeriAl("Ödeme", { vm.ddao.tahsilatSil(t.id) }, { vm.ddao.tahsilatEkle(t) }) }
            }
        }

        BaslikSatir("🧾 Masraflar") { masrafDlg = true }
        if (masraflar.isEmpty()) Text("Masraf kaydı yok", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        masraflar.forEach { t ->
            KayitSatir("${tutarYaz(t.tutar)}  ${t.aciklama}".trim(), gunYaz(t.zaman)) {
                silinecek = Silinecek("Masraf", "${tutarYaz(t.tutar)} · ${gunYaz(t.zaman)}") { vm.silGeriAl("Masraf", { vm.ddao.masrafSil(t.id) }, { vm.ddao.masrafEkle(t) }) }
            }
        }

        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AltBaslik("📑 Belgeler", Modifier.weight(1f))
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
            onClick = { metinPaylas(ctx, hesapDokumu(d, masraflar, tahsilatlar), "Hesap dökümü ${d.muvekkil}") },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) { Text("🧾 Hesap dökümünü paylaş") }
        Spacer(Modifier.height(8.dp))
        AltinDugme({ sablonDlg = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { Text("📄 Dilekçe hazırla", fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { scope.launch { vm.ddao.dosyaKaydet(d.copy(kapali = !d.kapali)) } },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) { Text(if (d.kapali) "Dosyayı yeniden aç" else "Dosyayı kapat (sonuçlandı)") }
        Spacer(Modifier.height(24.dp))
    }

    if (sablonDlg) SablonSecici(vm, d, { sablonDlg = false }) { dilekce = it; sablonDlg = false }
    dilekce?.let { a -> DilekceEkrani(vm, d, a) { dilekce = it } }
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
    if (silDlg) OnayPenceresi(
        "Dosya silinsin mi?", "${d.muvekkil} dosyası; duruşmaları, ödemeleri, masrafları, belgeleri ve dilekçe taslaklarıyla birlikte kalıcı olarak silinir.",
        "Sil", { silDlg = false },
    ) { vm.dosyaSil(d); geri() }
    silinecek?.let { x -> OnayPenceresi("${x.tur} silinsin mi?", x.ad, "Sil", { silinecek = null }, x.sil) }
    if (bildirimKapali) BildirimKapaliDialog { bildirimKapali = false }
}

/** Silme onayında bekleyen kayıt. */
private class Silinecek(val tur: String, val ad: String, val sil: () -> Unit)

@Composable
private fun Bilgi(etiket: String, deger: String) {
    if (deger.isBlank()) return
    // Etiket sütunu yazıyla birlikte genişler, "Mahkeme" büyük yazıda bölünmez.
    Row { Text(etiket, Modifier.width(if (buyukYazi()) 140.dp else 100.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(deger, Modifier.weight(1f), fontSize = 14.sp) }
}

@Composable
private fun BaslikSatir(ad: String, ekle: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        AltBaslik(ad, Modifier.weight(1f))
        TextButton(ekle) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Ekle") }
    }
}

@Composable
private fun KayitSatir(ust: String, alt: String, gecmis: Boolean = false, tikla: (() -> Unit)? = null, sil: () -> Unit) {
    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), kose = 14.dp, tikla = tikla) {
        Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(ust, fontWeight = FontWeight.Medium, color = if (gecmis) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                if (alt.isNotBlank()) Text(alt, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(sil) { Icon(Icons.Rounded.Close, "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

private val FORM = listOf("Müvekkil *", "Karşı taraf", "Mahkeme", "Esas no (örn. 2026/123)", "Konu", "Vekâlet ücreti (₺)", "Not")
private const val UCRET = 5

private fun alanlar(d: Dosya) = listOf(d.muvekkil, d.karsiTaraf, d.mahkeme, d.esas, d.konu, if (d.ucret > 0) tutarDuzenle(d.ucret) else "", d.notlar)

/** Yazılan her harf taslağa gider; telefon kapansa bile form kaldığı yerden açılır. */
@Composable
private fun DosyaForm(vm: VM, d: Dosya, kapat: () -> Unit, kaydet: (Dosya) -> Unit) {
    val taslaklar = vm.taslaklar ?: return
    val anahtar = "dosya|${d.kimlik}"
    val ilk = remember(d) { alanlar(d) }
    val a = taslaklar[anahtar]?.let { t -> JSONArray(t.metin).let { j -> List(j.length()) { j.getString(it) } } } ?: ilk
    val geriGeldi = rememberSaveable { a != ilk }
    var soru by rememberSaveable { mutableStateOf(false) }
    val gecerli = a[0].isNotBlank() && (a[UCRET].isBlank() || tutarAl(a[UCRET]) != null)
    fun yaz(l: List<String>) = vm.taslakYaz(anahtar, if (l == ilk) null else JSONArray(l).toString())
    fun bitir() {
        val t = a.map { it.trim() }
        // Yeni dosyanın kimliği ve tarihi kaydedildiği anda verilir.
        val temel = if (d.id == 0L) Dosya(muvekkil = "") else d
        kaydet(temel.copy(muvekkil = t[0], karsiTaraf = t[1], mahkeme = t[2], esas = t[3], konu = t[4], ucret = tutarAl(t[UCRET]) ?: 0L, notlar = t[6]))
        vm.taslakYaz(anahtar, null)
    }
    YaziPenceresi(if (d.id == 0L) "Yeni dosya" else "Dosyayı düzenle", { if (a == ilk) kapat() else soru = true }, "Kaydet", { bitir() }, gecerli) {
        if (geriGeldi && a != ilk) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Yarım kalan yazınız geri getirildi.", Modifier.weight(1f), fontSize = 13.sp)
            TextButton({ yaz(ilk) }) { Text("Sil") }
        }
        FORM.forEachIndexed { i, ad ->
            val degis = { x: String -> yaz(a.toMutableList().also { it[i] = x }) }
            if (i == UCRET) TutarAlani(ad, a[i], degis) else Alan(ad, a[i], single = i != FORM.lastIndex, degis = degis)
        }
    }
    if (soru) KaydedilsinMi({ soru = false }, { vm.taslakYaz(anahtar, null); kapat() }, if (gecerli) ({ bitir() }) else null)
}

@Composable
private fun Alan(etiket: String, deger: String, single: Boolean = true, degis: (String) -> Unit) {
    OutlinedTextField(deger, degis, Modifier.fillMaxWidth(), label = { Text(etiket) }, singleLine = single)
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

@Composable
private fun DurusmaDialog(kapat: () -> Unit, tamam: (Long, String) -> Unit) {
    var gun by rememberSaveable { mutableLongStateOf(LocalDate.now().plusDays(7).toEpochDay()) }
    var dakika by rememberSaveable { mutableIntStateOf(10 * 60) }
    var acik by rememberSaveable { mutableStateOf("") }
    val saat = LocalTime.of(dakika / 60, dakika % 60)
    YaziPenceresi(
        "Duruşma ekle", kapat, "Ekle",
        { tamam(LocalDate.ofEpochDay(gun).atTime(saat).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), acik.trim()) }, dolu = acik.isNotEmpty(),
    ) {
        TarihSec("Gün", LocalDate.ofEpochDay(gun)) { gun = it.toEpochDay() }
        SaatSec("Saat", saat) { dakika = it.hour * 60 + it.minute }
        Alan("Açıklama (örn. tanık dinleme)", acik) { acik = it }
        Text("Bir gün önce saat 09.00'da bildirim gelir.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun OdemeDialog(kapat: () -> Unit, baslik: String = "Ödeme ekle", tamam: (Long, String) -> Unit) {
    var tutar by rememberSaveable { mutableStateOf("") }
    var acik by rememberSaveable { mutableStateOf("") }
    YaziPenceresi(baslik, kapat, "Ekle", { tutarAl(tutar)?.let { tamam(it, acik.trim()) } }, (tutarAl(tutar) ?: 0L) > 0, tutar.isNotEmpty() || acik.isNotEmpty()) {
        TutarAlani("Tutar (₺)", tutar) { tutar = it }
        Alan("Açıklama (örn. 2. taksit)", acik) { acik = it }
    }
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
        Hata.yaz(ctx, "Belge eklenirken", e)
        hedef?.delete()
        null
    }
}

/**
 * Yarım kalmış fotoğrafı, kaldırılan açılış penceresinin resmini, geri alma süresi dolunca silinememiş belgeyi, paylaşılan metin dosyasını ve eski kurulum dosyasını siler.
 * Kayıtlarda adı geçen ve son bir günde yazılan dosyaya dokunmaz. Hiç belge kaydı yoksa yalnız boş dosyaları siler: kayıtlar
 * bir nedenle okunamadıysa belgeler gitmesin.
 */
suspend fun artikSil(ctx: android.content.Context, dao: DosyaDao) = withContext(Dispatchers.IO) {
    java.io.File(ctx.filesDir, "mizgin.jpg").delete()
    val dun = System.currentTimeMillis() - 86_400_000L
    val kayitli = dao.belgeListe().mapTo(HashSet()) { it.dosyaAdi }
    belgeKlasor(ctx).listFiles { f -> f.name !in kayitli && f.lastModified() < dun && (kayitli.isNotEmpty() || f.length() == 0L) }?.forEach { it.delete() }
    for (k in listOf("updates", "paylasilan")) java.io.File(ctx.cacheDir, k).listFiles { f -> f.lastModified() < dun }?.forEach { it.delete() }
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
