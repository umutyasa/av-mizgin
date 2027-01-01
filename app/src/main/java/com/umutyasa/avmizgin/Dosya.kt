package com.umutyasa.avmizgin

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TRL = Locale("tr", "TR")
private val ZAMAN_FMT = DateTimeFormatter.ofPattern("d MMM yyyy EEE, HH.mm", TRL)
private val GUN_FMT = DateTimeFormatter.ofPattern("d MMM yyyy", TRL)
private val YESIL = Color(0xFF2E7D5B)
private val KIRMIZI = Color(0xFFC0392B)

private fun zamanYaz(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(ZAMAN_FMT)
private fun gunYaz(ms: Long) = gunYaz(gunu(ms))
private fun gunYaz(g: LocalDate) = g.format(GUN_FMT)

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
    val gorevler = vm.gorevler.collectAsState().value
    val simdi = System.currentTimeMillis()
    val bugun = LocalDate.now()
    val acik = dosyalar.filter { !it.kapali }
    val gelecek = remember(dosyalar, durusmalar, gorevler, simdi / 60_000) { yaklasanlar(durusmalar, gorevler, acik.mapTo(HashSet()) { it.id }, simdi) }
    val hafta = gelecek.count { it.gun < bugun.plusDays(7) }
    val bakiye = remember(dosyalar, masraflar, tahsilatlar) { bakiyeler(dosyalar, masraflar, tahsilatlar) }
    val sonraki = remember(gelecek) { gelecek.groupBy { it.dosyaId }.mapValues { it.value.first() } }
    var ara by rememberSaveable { mutableStateOf("") }
    var suzgec by rememberSaveable { mutableStateOf(DosyaSuzgec.HEPSI) }
    var siraMenu by remember { mutableStateOf(false) }
    var hepsiGelecek by rememberSaveable { mutableStateOf(false) }
    val liste = remember(dosyalar, ara, suzgec, vm.dosyaSira, bakiye, sonraki) { dosyaSirala(dosyalar, ara, suzgec, vm.dosyaSira, bakiye, sonraki.mapValues { it.value.gun }) }
    val fazla = acik.sumOf { bakiye[it.id]?.fazla ?: 0L }
    var sablonDlg by rememberSaveable { mutableStateOf(false) }
    var dilekce by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(vm.sablonIstendi) { if (vm.sablonIstendi) { sablonDlg = true; vm.sablonIstendi = false } }

    // Aramaya başlanınca kutu ekranın başına gelir; yoksa sonuçlar klavyenin altında kalıyor.
    val yer = rememberLazyListState()
    val tumDosyalar = 3 + if (gelecek.isEmpty()) 0 else 1 + (if (hepsiGelecek) gelecek.size else minOf(5, gelecek.size)) + (if (gelecek.size > 5) 1 else 0)
    LaunchedEffect(ara.isNotEmpty()) { if (ara.isNotEmpty()) yer.animateScrollToItem(tumDosyalar) }

    LazyColumn(Modifier.fillMaxSize(), yer, contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            SayfaBasligi("Dosyalarım", "Duruşma, süre, iş ve bakiye takibi")
        }
        item {
            YanYana(
                Modifier.padding(16.dp), { Ozet("📁", "${acik.size}", "Açık dosya", it) }, { Ozet("📅", "$hafta", "7 gün içindeki iş", it) },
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
            item { BolumBasligi("📅 Yaklaşanlar", Altin) }
            items(if (hepsiGelecek) gelecek else gelecek.take(5)) { y -> YaklasanSatir(y, dosyalar.firstOrNull { it.id == y.dosyaId }, bugun) { ac(y.dosyaId) } }
            if (gelecek.size > 5) item {
                TextButton({ hepsiGelecek = !hepsiGelecek }, Modifier.padding(horizontal = 12.dp)) { Text(if (hepsiGelecek) "Daha az göster" else "Hepsini göster (${gelecek.size})") }
            }
        }
        item { BolumBasligi("📂 Tüm dosyalar", Altin) }
        if (dosyalar.isEmpty()) item {
            Text("Henüz dosya yok. \"Yeni dosya\" ile başlayın.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (dosyalar.size > 1) item {
            Column(Modifier.padding(bottom = 4.dp)) {
                AramaKutusu(ara, "Müvekkil, esas no, mahkeme, telefon") { ara = it }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        AssistChip({ siraMenu = true }, { Text("Sıra: ${vm.dosyaSira.ad}") }, trailingIcon = { Icon(Icons.Rounded.ExpandMore, null, Modifier.size(18.dp)) })
                        DropdownMenu(siraMenu, { siraMenu = false }) {
                            DosyaSira.entries.forEach { s -> DropdownMenuItem({ Text(s.ad) }, { vm.dosyaSirala(s); siraMenu = false }, trailingIcon = if (s == vm.dosyaSira) ({ Icon(Icons.Rounded.Check, null) }) else null) }
                        }
                    }
                    DosyaSuzgec.entries.forEach { s -> FilterChip(suzgec == s, { suzgec = s }, { Text(s.ad) }) }
                }
            }
        }
        if (liste.isEmpty() && dosyalar.isNotEmpty()) item {
            Text("Bu aramaya uyan dosya yok.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(liste, key = { it.id }) { x ->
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
                        Text(
                            TUR_EMOJI[u.tur] + " " + if (u.tur == Yaklasan.DURUSMA) zamanYaz(u.ms) else "${gunYaz(u.gun)} · ${u.baslik}",
                            fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (u.gun < bugun) KIRMIZI.okunur() else AltinYazi,
                        )
                    }
                }
            }
        }
        // Sonuç az olsa da kutu başa kayabilsin
        if (ara.isNotEmpty()) item { Spacer(Modifier.fillParentMaxHeight(0.8f)) }
    }
    if (sablonDlg) SablonSecici(vm, YENI_DOSYA, { sablonDlg = false }) { dilekce = it; sablonDlg = false }
    dilekce?.let { a -> DilekceEkrani(vm, YENI_DOSYA, a) { dilekce = it } }
}

private val TUR_EMOJI = listOf("📅", "⏳", "📌")

@Composable
private fun YaklasanSatir(y: Yaklasan, d: Dosya?, bugun: LocalDate, tikla: () -> Unit) {
    val gecti = y.gun < bugun
    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), kenar = if (gecti) KIRMIZI.okunur() else MaterialTheme.colorScheme.outlineVariant, tikla = tikla) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            EmojiResmi(TUR_EMOJI[y.tur], 26.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(d?.muvekkil ?: "", fontWeight = FontWeight.SemiBold)
                val alt = if (y.tur == Yaklasan.DURUSMA) listOf("Duruşma", d?.mahkeme, y.baslik) else if (y.tur == Yaklasan.SURE) listOf("Son gün: ${y.baslik}") else listOf(y.baslik)
                Text(alt.filter { !it.isNullOrBlank() }.joinToString(" · "), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                Text(if (y.ms > 0) zamanYaz(y.ms) else gunYaz(y.gun), fontSize = 12.sp, color = AltinYazi, fontWeight = FontWeight.Bold)
                Text(kalanYaz(y.gun, bugun), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (gecti) KIRMIZI.okunur() else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DosyaDetay(vm: VM, d: Dosya, geri: () -> Unit, duzenle: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val durusmalar = vm.durusmalar.collectAsState().value.filter { it.dosyaId == d.id }
    val tahsilatlar = vm.tahsilatlar.collectAsState().value.filter { it.dosyaId == d.id }
    val masraflar = vm.masraflar.collectAsState().value.filter { it.dosyaId == d.id }
    val belgeler = vm.belgeler.collectAsState().value.filter { it.dosyaId == d.id }
    val gorevler = vm.gorevler.collectAsState().value.filter { it.dosyaId == d.id }
    val b = Bakiye(d.ucret, masraflar.sumOf { it.tutar }, tahsilatlar.sumOf { it.tutar })
    // Açık pencerenin kaydı: null kapalı, 0 yeni kayıt.
    var masrafDlg by rememberSaveable { mutableStateOf<Long?>(null) }
    var gorevDlg by rememberSaveable { mutableStateOf<Long?>(null) }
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
    var durusmaDlg by rememberSaveable { mutableStateOf<Long?>(null) }
    var odemeDlg by rememberSaveable { mutableStateOf<Long?>(null) }
    var silDlg by remember { mutableStateOf(false) }
    var sablonDlg by rememberSaveable { mutableStateOf(false) }
    var dilekce by rememberSaveable { mutableStateOf<String?>(null) }
    var silinecek by remember { mutableStateOf<Silinecek?>(null) }
    var bildirimKapali by remember { mutableStateOf(false) }
    var hatirlatmaAni by remember { mutableStateOf<String?>(null) }
    val izinIste = bildirimIzni { acik ->
        if (!acik) bildirimKapali = true
        else Toast.makeText(ctx, hatirlatmaAni?.let { "Hatırlatma: $it" } ?: "Gün çok yakın ya da geçmiş, hatırlatma kurulmadı", Toast.LENGTH_LONG).show()
    }
    val simdi = System.currentTimeMillis()
    val bugun = LocalDate.now()
    /** Hatırlatmayı VM kayıttan kurar (Hatirlatma.esitle); burada izin sorulur ve günü söylenir. */
    fun haberVer(gun: LocalDate, hatirlat: String) {
        if (hatirlat.isEmpty()) return
        hatirlatmaAni = Hatirlatma.gelecekler(gun, onceOku(hatirlat))
        izinIste()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        UstBar(d.muvekkil, geri = geri) {
            IconButton(duzenle) { Icon(Icons.Rounded.Edit, "Düzenle", tint = Altin) }
            IconButton({ silDlg = true }) { Icon(Icons.Rounded.Delete, "Sil", tint = Color(0xFFFFB4A9)) }
        }

        if (listOf(d.karsiTaraf, d.mahkeme, d.esas, d.konu, d.notlar, d.telefon, d.eposta).all { it.isBlank() }) Spacer(Modifier.height(8.dp))
        else Kutu(Modifier.fillMaxWidth().padding(16.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Bilgi("Karşı taraf", d.karsiTaraf)
                Bilgi("Mahkeme", d.mahkeme)
                Bilgi("Esas no", d.esas)
                Bilgi("Konu", d.konu)
                Bilgi("Telefon", d.telefon)
                Bilgi("E-posta", d.eposta)
                if (d.telefon.isNotBlank() || d.eposta.isNotBlank()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (d.telefon.isNotBlank()) AssistChip({ telefonAra(ctx, d.telefon) }, { Text("Ara") }, leadingIcon = { Icon(Icons.Rounded.Call, null, Modifier.size(18.dp)) })
                    uluslararasi(d.telefon)?.let { no -> AssistChip({ whatsappYaz(ctx, no) }, { Text("WhatsApp") }, leadingIcon = { Icon(Icons.Rounded.Chat, null, Modifier.size(18.dp)) }) }
                    if (d.eposta.isNotBlank()) AssistChip({ epostaYaz(ctx, d.eposta) }, { Text("E-posta yaz") }, leadingIcon = { Icon(Icons.Rounded.Mail, null, Modifier.size(18.dp)) })
                }
                if (d.notlar.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text("📝 ${d.notlar}", fontSize = 13.sp) }
            }
        }

        BaslikSatir("📅 Duruşmalar") { durusmaDlg = 0 }
        if (durusmalar.isEmpty()) Text("Duruşma eklenmedi", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        durusmalar.forEach { u ->
            KayitSatir(zamanYaz(u.zaman), listOf(u.aciklama, if (u.zaman >= simdi) kalanYaz(gunu(u.zaman), bugun) else "").filter { it.isNotBlank() }.joinToString(" · "), gecmis = u.zaman < simdi, tikla = { durusmaDlg = u.id }) {
                silinecek = Silinecek("Duruşma", listOf(zamanYaz(u.zaman), u.aciklama).filter { it.isNotBlank() }.joinToString(" · ")) {
                    vm.silGeriAl("Duruşma", { vm.ddao.durusmaSil(u.id) }, { vm.ddao.durusmaEkle(u) })
                }
            }
        }

        BaslikSatir("⏳ Süreler ve işler") { gorevDlg = 0 }
        if (gorevler.isEmpty()) Text("Süre ya da iş eklenmedi", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        gorevler.forEach { g ->
            GorevSatir(g, bugun, { scope.launch { vm.ddao.gorevKaydet(g.copy(bitti = !g.bitti)) } }, { gorevDlg = g.id }) {
                silinecek = Silinecek(if (g.sure) "Süre" else "İş", g.baslik) { vm.silGeriAl(if (g.sure) "Süre" else "İş", { vm.ddao.gorevSil(g.id) }, { vm.ddao.gorevKaydet(g) }) }
            }
        }
        TextButton({ vm.sureHesapla(d.id) }, Modifier.padding(horizontal = 8.dp)) { Text("Bu dosya için süre hesapla") }

        AltBaslik("💰 Ücret ve tahsilat", Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
        LacivertKart(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(if (b.fazla > 0) "FAZLA ÖDEME" else "KALAN BAKİYE", color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                if (b.ucretYok) "Ücret girilmedi" else if (b.kalan > 0) tutarYaz(b.kalan) else if (b.fazla > 0) tutarYaz(b.fazla) else "Tamamı ödendi",
                color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif,
            )
            if (b != Bakiye()) Text("Ücret ${tutarYaz(b.ucret)} · Masraf ${tutarYaz(b.masraf)} · Tahsil ${tutarYaz(b.tahsilat)}".replace(" ₺", "\u00A0₺"), color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
        }
        BaslikSatir("Ödemeler") { odemeDlg = 0 }
        if (tahsilatlar.isEmpty()) Text("Ödeme kaydı yok", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        tahsilatlar.forEach { t ->
            KayitSatir("${tutarYaz(t.tutar)}  ${t.aciklama}".trim(), gunYaz(t.zaman), tikla = { odemeDlg = t.id }) {
                silinecek = Silinecek("Ödeme", "${tutarYaz(t.tutar)} · ${gunYaz(t.zaman)}") { vm.silGeriAl("Ödeme", { vm.ddao.tahsilatSil(t.id) }, { vm.ddao.tahsilatEkle(t) }) }
            }
        }

        BaslikSatir("🧾 Masraflar") { masrafDlg = 0 }
        if (masraflar.isEmpty()) Text("Masraf kaydı yok", Modifier.padding(horizontal = 16.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        masraflar.forEach { t ->
            KayitSatir("${tutarYaz(t.tutar)}  ${t.aciklama}".trim(), gunYaz(t.zaman), tikla = { masrafDlg = t.id }) {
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
    durusmaDlg?.let { id ->
        DurusmaPenceresi(d, durusmalar.firstOrNull { it.id == id }, { durusmaDlg = null }) { u ->
            durusmaDlg = null
            scope.launch { vm.ddao.durusmaEkle(u) }
            haberVer(gunu(u.zaman), u.hatirlat)
        }
    }
    gorevDlg?.let { id ->
        GorevPenceresi(d, gorevler.firstOrNull { it.id == id }, { gorevDlg = null }) { g ->
            gorevDlg = null
            scope.launch { vm.ddao.gorevKaydet(g) }
            if (!g.bitti) haberVer(LocalDate.ofEpochDay(g.gun), g.hatirlat)
        }
    }
    odemeDlg?.let { id ->
        val e = tahsilatlar.firstOrNull { it.id == id }
        OdemePenceresi(if (e == null) "Ödeme ekle" else "Ödemeyi düzenle", e?.tutar, e?.aciklama ?: "", e?.zaman ?: simdi, { odemeDlg = null }) { tutar, acik, zaman ->
            odemeDlg = null
            scope.launch { vm.ddao.tahsilatEkle((e ?: Tahsilat(dosyaId = d.id, tutar = 0, zaman = 0)).copy(tutar = tutar, aciklama = acik, zaman = zaman)) }
        }
    }
    masrafDlg?.let { id ->
        val e = masraflar.firstOrNull { it.id == id }
        OdemePenceresi(if (e == null) "Masraf ekle" else "Masrafı düzenle", e?.tutar, e?.aciklama ?: "", e?.zaman ?: simdi, { masrafDlg = null }) { tutar, acik, zaman ->
            masrafDlg = null
            scope.launch { vm.ddao.masrafEkle((e ?: Masraf(dosyaId = d.id, tutar = 0, zaman = 0)).copy(tutar = tutar, aciklama = acik, zaman = zaman)) }
        }
    }
    if (silDlg) OnayPenceresi(
        "Dosya silinsin mi?", "${d.muvekkil} dosyası; duruşmaları, süreleri ve işleri, ödemeleri, masrafları, belgeleri ve dilekçe taslaklarıyla birlikte kalıcı olarak silinir.",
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

/** Dosyanın süresi ya da işi: soldaki kutu işaretlenince biter, hatırlatması kalkar. */
@Composable
private fun GorevSatir(g: Gorev, bugun: LocalDate, bitir: () -> Unit, tikla: () -> Unit, sil: () -> Unit) {
    val gun = g.gun.takeIf { it > 0 }?.let(LocalDate::ofEpochDay)
    val gecti = !g.bitti && gun != null && gun < bugun
    val soluk = MaterialTheme.colorScheme.onSurfaceVariant
    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), kose = 14.dp, kenar = if (gecti) KIRMIZI.okunur() else MaterialTheme.colorScheme.outlineVariant, tikla = tikla) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(g.bitti, { bitir() }, Modifier.semantics { contentDescription = if (g.bitti) "Bitti: ${g.baslik}" else "Bitti olarak işaretle: ${g.baslik}" })
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text((if (g.sure) "⏳ " else "") + g.baslik, fontWeight = FontWeight.Medium, color = if (g.bitti) soluk else MaterialTheme.colorScheme.onSurface, textDecoration = if (g.bitti) TextDecoration.LineThrough else null)
                if (gun != null) Text(
                    (if (g.sure) "Son gün " else "") + gunYaz(gun) + if (g.bitti) "" else " · ${kalanYaz(gun, bugun)}",
                    fontSize = 12.sp, fontWeight = if (gecti) FontWeight.Bold else null, color = if (gecti) KIRMIZI.okunur() else soluk,
                )
                if (g.sure && g.aciklama.isNotBlank()) Text(g.aciklama, fontSize = 12.sp, color = soluk)
            }
            IconButton(sil) { Icon(Icons.Rounded.Close, "Sil", tint = soluk) }
        }
    }
}
