package com.umutyasa.avmizgin

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

private val TR = Locale("tr", "TR")

class VM(app: Application) : AndroidViewModel(app) {
    private val dao = AppDb.get(app).dao()
    var sayilar by mutableStateOf<Map<String, Int>>(emptyMap())
    var hazir by mutableStateOf(false)
    var hata by mutableStateOf<String?>(null)
    var guncel by mutableStateOf<Surum?>(null)
    var durum by mutableStateOf<String?>(null)

    var kanunKod by mutableStateOf<String?>(null)
    var maddeler by mutableStateOf<List<Madde>>(emptyList())
    var aktif by mutableIntStateOf(-1)
    private var disaridan = false
    var punto by mutableIntStateOf(17)

    var aramaMetni by mutableStateOf("")
    var sonuc by mutableStateOf<List<Madde>>(emptyList())
    var oneri by mutableStateOf<String?>(null)
    var ilgili by mutableStateOf<List<String>>(emptyList())
    var vurgu by mutableStateOf<List<String>>(emptyList())
    var okuVurgu by mutableStateOf<List<String>>(emptyList())
    private var indeks: Indeks? = null
    var indeksHazir by mutableStateOf(false)

    val favoriler = dao.favoriler().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch { guncel = runCatching { yeniSurumVarMi() }.getOrNull() }
        viewModelScope.launch {
            runCatching {
                ilkYukleme(app, dao)
                sayilar = dao.sayilar().associate { it.kod to it.sayi }
                hazir = true
                val liste = dao.hepsi()
                indeks = withContext(Dispatchers.Default) { Indeks(liste) }
                indeksHazir = true
                if (aramaMetni.isNotBlank()) ara(aramaMetni)
            }.onFailure { hata = "Veri yüklenemedi"; hazir = true }
        }
    }

    fun guncelle() = viewModelScope.launch {
        val s = guncel ?: return@launch
        durum = "İndiriliyor %0"
        runCatching { indirVeKur(getApplication(), s) { durum = "İndiriliyor %$it" } }
            .onSuccess { durum = null }
            .onFailure { durum = if (it.message == "izin") "İzin verip tekrar bas" else "İndirme hatası" }
    }

    fun kanunAc(kod: String) = viewModelScope.launch {
        okuVurgu = emptyList()
        maddeler = dao.kanunMaddeleri(kod); kanunKod = kod; aktif = -1
    }

    fun maddeAc(kod: String, no: String, vurgula: Boolean = false) = viewModelScope.launch {
        okuVurgu = if (vurgula) vurgu else emptyList()
        if (kanunKod != kod || maddeler.isEmpty()) {
            maddeler = dao.kanunMaddeleri(kod)
            disaridan = true
        }
        kanunKod = kod
        aktif = maddeler.indexOfFirst { it.maddeNo == no }
    }

    fun maddeSec(i: Int) { aktif = i }

    fun geri() {
        if (aktif >= 0) {
            aktif = -1
            if (disaridan) { kanunKod = null; disaridan = false }
        } else if (kanunKod != null) kanunKod = null
    }

    fun ara(s: String) = viewModelScope.launch {
        aramaMetni = s
        val ix = indeks
        if (s.isBlank() || ix == null) {
            sonuc = emptyList(); oneri = null; ilgili = emptyList(); vurgu = emptyList(); return@launch
        }
        val p = withContext(Dispatchers.Default) { ix.ara(s) }
        if (aramaMetni == s) { sonuc = p.sonuc; oneri = p.oneri; ilgili = p.ilgili; vurgu = p.vurgu }
    }

    fun favoriDegistir(m: Madde, favori: Boolean) = viewModelScope.launch {
        if (favori) dao.favoriSil(m.kanunKodu, m.maddeNo)
        else dao.favoriEkle(Favori(m.kanunKodu, m.maddeNo, m.baslik, System.currentTimeMillis()))
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AvTema { Uygulama() } }
    }
}

@Composable
fun Uygulama(vm: VM = viewModel()) {
    var sekme by rememberSaveable { mutableIntStateOf(0) }
    val aktifMadde = vm.maddeler.getOrNull(vm.aktif)
    BackHandler(enabled = vm.aktif >= 0 || (sekme == 0 && vm.kanunKod != null)) { vm.geri() }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    listOf(
                        Triple("Kanunlar", Icons.Filled.LibraryBooks, 0),
                        Triple("Ara", Icons.Filled.Search, 1),
                        Triple("Favoriler", Icons.Filled.Star, 2),
                    ).forEach { (ad, ikon, i) ->
                        NavigationBarItem(
                            selected = sekme == i, onClick = { sekme = i },
                            icon = { Icon(ikon, ad) }, label = { Text(ad) },
                        )
                    }
                }
            },
        ) { p ->
            Box(Modifier.padding(p).fillMaxSize()) {
                when (sekme) {
                    0 -> if (vm.kanunKod != null) KanunEkrani(vm) else AnaEkran(vm)
                    1 -> AramaEkrani(vm)
                    else -> FavoriEkrani(vm)
                }
            }
        }
        if (aktifMadde != null) OkumaEkrani(vm, aktifMadde)
    }
}

// ---------- Ana ekran ----------

@Composable
fun AnaEkran(vm: VM) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Lacivert, Color(0xFF22345F))))
                    .padding(horizontal = 20.dp, vertical = 28.dp)
            ) {
                Icon(
                    Icons.Filled.Balance, null, tint = Altin,
                    modifier = Modifier.size(96.dp).align(Alignment.CenterEnd).alpha(0.25f),
                )
                Column {
                    Text("Av.Mizgin", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    Spacer(Modifier.height(4.dp))
                    Text("Mevzuat ve içtihat, cebinizde", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                }
            }
        }
        if (vm.guncel != null) item { GuncellemeKarti(vm) }
        if (!vm.hazir) item {
            Column(Modifier.padding(16.dp)) {
                Text("Mevzuat hazırlanıyor…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        vm.hata?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) } }
        GRUPLAR.forEach { g ->
            item { BolumBasligi(g.baslik, g.renk) }
            items(g.kanunlar) { k -> KanunKart(k, g.renk, vm.sayilar[k.kod]) { vm.kanunAc(k.kod) } }
        }
        item { BolumBasligi("İçtihat", Altin) }
        item {
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IkonKutu(Icons.Filled.Schedule, Altin)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Yargıtay ve emsal kararlar", fontWeight = FontWeight.SemiBold)
                        Text("Çok yakında", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun BolumBasligi(ad: String, renk: Color) {
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 16.dp).clip(RoundedCornerShape(2.dp)).background(renk))
        Spacer(Modifier.width(8.dp))
        Text(ad, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun IkonKutu(ikon: ImageVector, renk: Color) {
    Box(
        Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(renk.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Icon(ikon, null, tint = renk) }
}

@Composable
fun KanunKart(k: Kanun, renk: Color, sayi: Int?, tikla: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable(onClick = tikla),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IkonKutu(k.ikon, renk)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(k.ad, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "Kanun No. ${k.no}" + (sayi?.let { " · $it madde" } ?: ""),
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun GuncellemeKarti(vm: VM) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SystemUpdate, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(12.dp))
            Text(vm.durum ?: "Yeni sürüm var", Modifier.weight(1f), color = MaterialTheme.colorScheme.onPrimaryContainer)
            Button(onClick = { vm.guncelle() }, enabled = vm.durum?.startsWith("İndiriliyor") != true) { Text("Güncelle") }
        }
    }
}

// ---------- Kanun ekranı ----------

@Composable
fun UstBar(baslik: String, alt: String? = null, geri: (() -> Unit)? = null, aksiyonlar: @Composable RowScope.() -> Unit = {}) {
    Surface(color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (geri != null) IconButton(onClick = geri) { Icon(Icons.Filled.ArrowBack, "Geri") }
            else Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(baslik, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (alt != null) Text(alt, fontSize = 12.sp, modifier = Modifier.alpha(0.8f), maxLines = 1)
            }
            aksiyonlar()
        }
    }
}

@Composable
fun AramaKutusu(deger: String, ipucu: String, degisti: (String) -> Unit) {
    OutlinedTextField(
        value = deger, onValueChange = degisti, singleLine = true,
        placeholder = { Text(ipucu) },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = if (deger.isNotEmpty()) ({
            IconButton(onClick = { degisti("") }) { Icon(Icons.Filled.Close, "Temizle") }
        }) else null,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
fun KanunEkrani(vm: VM) {
    val k = kanunBul(vm.kanunKod ?: "")
    val renk = grupRengi(vm.kanunKod ?: "")
    var q by rememberSaveable { mutableStateOf("") }
    val liste = remember(vm.maddeler, q) {
        val t = q.trim().lowercase(TR)
        if (t.isEmpty()) vm.maddeler.withIndex().toList()
        else if (t.all { it.isDigit() }) vm.maddeler.withIndex().filter { it.value.maddeNo.startsWith(t) }
        else vm.maddeler.withIndex().filter {
            it.value.baslik.lowercase(TR).contains(t) || it.value.metin.lowercase(TR).contains(t)
        }
    }
    Column(Modifier.fillMaxSize()) {
        UstBar(k?.ad ?: "", "Kanun No. ${k?.no ?: ""} · ${vm.maddeler.size} madde", geri = { vm.geri() })
        AramaKutusu(q, "Madde no veya kelime") { q = it }
        LazyColumn(Modifier.fillMaxSize()) {
            items(liste, key = { it.index }) { (i, m) ->
                Row(
                    Modifier.fillMaxWidth().clickable { vm.okuVurgu = emptyList(); vm.maddeSec(i) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.widthIn(min = 52.dp).clip(RoundedCornerShape(10.dp)).background(renk.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            m.maddeNo.replace("Geçici ", "G-").replace("Ek ", "Ek-"),
                            color = renk, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            m.baslik.ifBlank { "Madde ${m.maddeNo}" }, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            m.metin, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

// ---------- Okuma ekranı ----------

@Composable
fun OkumaEkrani(vm: VM, m: Madde) {
    val k = kanunBul(m.kanunKodu)
    val ctx = LocalContext.current
    val pano = LocalClipboardManager.current
    val favori = vm.favoriler.collectAsState().value.any { it.kod == m.kanunKodu && it.no == m.maddeNo }
    val paragraflar = remember(m) { m.metin.split(Regex("(?=\\(\\d+\\))")).map { it.trim() }.filter { it.isNotEmpty() } }
    val tamMetin = "${k?.kisa ?: m.kanunKodu} ${maddeEtiket(m.maddeNo)}" +
        (if (m.baslik.isNotBlank()) " - ${m.baslik}" else "") + "\n\n" + paragraflar.joinToString("\n")

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            UstBar(
                "${k?.kisa ?: m.kanunKodu} · ${maddeEtiket(m.maddeNo)}", k?.ad, geri = { vm.geri() },
            ) {
                IconButton(onClick = { vm.favoriDegistir(m, favori) }) {
                    Icon(if (favori) Icons.Filled.Star else Icons.Filled.StarBorder, "Favori", tint = if (favori) Altin else Color.White)
                }
                IconButton(onClick = {
                    pano.setText(AnnotatedString(tamMetin))
                    Toast.makeText(ctx, "Kopyalandı", Toast.LENGTH_SHORT).show()
                }) { Icon(Icons.Filled.ContentCopy, "Kopyala") }
                IconButton(onClick = {
                    ctx.startActivity(Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tamMetin), null,
                    ))
                }) { Icon(Icons.Filled.Share, "Paylaş") }
            }
            SelectionContainer(Modifier.weight(1f)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp)) {
                    Text(
                        (k?.ad ?: "").uppercase(TR), fontSize = 11.sp, letterSpacing = 1.sp,
                        color = Altin, fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        maddeEtiket(m.maddeNo), fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.primary,
                    )
                    if (m.baslik.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(m.baslik, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.size(width = 48.dp, height = 3.dp).clip(RoundedCornerShape(2.dp)).background(Altin))
                    Spacer(Modifier.height(18.dp))
                    paragraflar.forEach { p ->
                        Text(
                            vurgula(p, vm.okuVurgu), fontSize = vm.punto.sp, lineHeight = (vm.punto * 1.6f).sp,
                            fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { vm.maddeSec(vm.aktif - 1) }, enabled = vm.aktif > 0) {
                        Icon(Icons.Filled.ChevronLeft, null); Text("Önceki")
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { if (vm.punto > 13) vm.punto -= 1 }) { Icon(Icons.Filled.Remove, "Küçült") }
                    Text("Aa", fontWeight = FontWeight.Bold)
                    IconButton(onClick = { if (vm.punto < 28) vm.punto += 1 }) { Icon(Icons.Filled.Add, "Büyüt") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { vm.maddeSec(vm.aktif + 1) }, enabled = vm.aktif < vm.maddeler.size - 1) {
                        Text("Sonraki"); Icon(Icons.Filled.ChevronRight, null)
                    }
                }
            }
        }
    }
}

// ---------- Arama ve favoriler ----------

@Composable
fun BosDurum(ikon: ImageVector, baslik: String, alt: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(ikon, null, Modifier.size(64.dp), tint = Altin.copy(alpha = 0.7f))
        Spacer(Modifier.height(12.dp))
        Text(baslik, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(alt, fontSize = 14.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun KanunEtiketi(kod: String) {
    val renk = grupRengi(kod)
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(renk.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(kanunBul(kod)?.kisa ?: kod, color = renk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AramaEkrani(vm: VM) {
    Column(Modifier.fillMaxSize()) {
        UstBar("Ara", "Tüm kanunlarda madde ve kelime")
        AramaKutusu(vm.aramaMetni, "Örn. kasten öldürme, tazminat, tck 81") { vm.ara(it) }
        if (!vm.indeksHazir) Text("Arama hazırlanıyor…", Modifier.padding(horizontal = 20.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        vm.oneri?.let { o ->
            Row(Modifier.fillMaxWidth().clickable { vm.ara(o) }.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text("Bunu mu demek istediniz: ", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(o, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (vm.ilgili.isNotEmpty()) Text(
            "İlgili terimler: " + vm.ilgili.joinToString(", "), Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when {
            vm.aramaMetni.isBlank() -> BosDurum(Icons.Filled.Search, "Kanunlarda ara", "Kelime yazdıkça tüm kanunların maddelerinde sonuç listelenir.")
            vm.sonuc.isEmpty() -> BosDurum(Icons.Filled.SearchOff, "Sonuç bulunamadı", "Farklı bir kelime deneyin.")
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(vm.sonuc) { m ->
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { vm.maddeAc(m.kanunKodu, m.maddeNo, true) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                KanunEtiketi(m.kanunKodu)
                                Spacer(Modifier.width(8.dp))
                                Text(maddeEtiket(m.maddeNo), fontWeight = FontWeight.SemiBold)
                            }
                            if (m.baslik.isNotBlank()) Text(vurgula(m.baslik, vm.vurgu), Modifier.padding(top = 4.dp), fontWeight = FontWeight.Medium)
                            Text(
                                vurgula(parca(m.metin, vm.vurgu), vm.vurgu), Modifier.padding(top = 4.dp), fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FavoriEkrani(vm: VM) {
    val liste = vm.favoriler.collectAsState().value
    Column(Modifier.fillMaxSize()) {
        UstBar("Favoriler", "${liste.size} madde")
        if (liste.isEmpty()) BosDurum(Icons.Filled.StarBorder, "Henüz favori yok", "Madde ekranındaki yıldıza basarak sık baktığın maddeleri buraya ekle.")
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(liste) { f ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { vm.maddeAc(f.kod, f.no) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                KanunEtiketi(f.kod)
                                Spacer(Modifier.width(8.dp))
                                Text(maddeEtiket(f.no), fontWeight = FontWeight.SemiBold)
                            }
                            if (f.baslik.isNotBlank()) Text(f.baslik, Modifier.padding(top = 4.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.Star, null, tint = Altin)
                    }
                }
            }
        }
    }
}
