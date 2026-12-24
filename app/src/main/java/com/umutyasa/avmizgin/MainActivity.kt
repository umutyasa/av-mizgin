package com.umutyasa.avmizgin

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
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
import androidx.compose.ui.platform.LocalFocusManager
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
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

private val TR = Locale("tr", "TR")

class VM(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("veri", android.content.Context.MODE_PRIVATE)
    private val db = AppDb.get(app)
    private val dao = db.dao()
    val ddao = db.dosyaDao()
    val dosyalar = ddao.dosyalar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val durusmalar = ddao.durusmalar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val tahsilatlar = ddao.tahsilatlar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    var sayilar by mutableStateOf<Map<String, Int>>(emptyMap())
    var hazir by mutableStateOf(false)
    var hata by mutableStateOf<String?>(null)
    var guncel by mutableStateOf<Surum?>(null)
    var durum by mutableStateOf<String?>(null)

    var kanunKod by mutableStateOf<String?>(null)
    var maddeler by mutableStateOf<List<Madde>>(emptyList())
    var aktif by mutableIntStateOf(-1)
    private var disaridan = false
    var punto by mutableIntStateOf(prefs.getInt("punto", 17))
    var tema by mutableIntStateOf(prefs.getInt("tema", 0))
    var ayarGoster by mutableStateOf(false)
    var ask by mutableStateOf(false)
    var acilis by mutableStateOf(false)
    var bildirim by mutableStateOf<String?>(null)
    val masraflar = ddao.masraflar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val belgeler = ddao.belgeler().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notlar = ddao.notlar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun kaydetPunto() { prefs.edit().putInt("punto", punto).apply() }
    fun temaSec(i: Int) { tema = i; prefs.edit().putInt("tema", i).apply() }
    fun sonTemizle() { son = emptyList(); prefs.edit().remove("son").apply() }
    fun notKaydet(kod: String, no: String, metin: String, renk: Int) = viewModelScope.launch {
        if (metin.isBlank() && renk == 0) ddao.notSil(kod, no)
        else ddao.notKaydet(MaddeNot(kod, no, metin.trim(), renk, System.currentTimeMillis()))
    }
    // ---------- Yedek ----------

    /** Ayarlar ekranındaki yedek işinin o anki adımı; null ise bekleyen iş yok. Sonuç [bildirim]'e yazılır. */
    sealed interface YedekAdim {
        data class Calisiyor(val metin: String) : YedekAdim
        /** Yedek hazır, kaydedilecek yer seçilecek. */
        data object YerSec : YedekAdim
        data class ParolaSor(val uri: Uri, val hata: String? = null) : YedekAdim
        data class Onay(val acilan: Yedek.Acilan) : YedekAdim
    }

    var yedek by mutableStateOf<YedekAdim?>(null)
    private var yedekOzeti: String? = null
    /** Yeni telefonda Google yedeğinden geri gelenlerin özeti; ana ekranda bir kez gösterilir. */
    var otoGelen by mutableStateOf<String?>(null)

    private fun yedekIsi(metin: String, hata: String, f: suspend () -> YedekAdim?) = viewModelScope.launch {
        bildirim = null
        yedek = YedekAdim.Calisiyor(metin)
        yedek = try { f() } catch (e: CancellationException) { throw e } catch (e: Exception) { bildirim = "$hata: ${e.message ?: "bilinmeyen hata"}"; null }
    }

    fun yedekAl(parola: String) = yedekIsi("Yedek hazırlanıyor…", "Yedek alınamadı") {
        yedekOzeti = Yedek.hazirla(getApplication(), parola)
        YedekAdim.YerSec
    }

    /** Dosya seçici açıkken uygulama kapanıp yeniden açılmış olabilir; hazır yedek diskte durduğu için yine kaydedilir. */
    fun yedekKaydet(uri: Uri?) {
        if (uri == null) { Yedek.hazirSil(getApplication()); yedek = null; bildirim = "Yedek kaydedilmedi"; return }
        yedekIsi("Yedek kaydediliyor…", "Yedek kaydedilemedi") {
            Yedek.kaydet(getApplication(), uri)
            bildirim = "Yedek kaydedildi" + (yedekOzeti?.let { ": $it" } ?: "")
            null
        }
    }

    fun geriYukle(uri: Uri) = yedekIsi("Yedek okunuyor…", "Yedek açılamadı, hiçbir şey değişmedi") {
        if (Yedek.parolaliMi(getApplication(), uri)) YedekAdim.ParolaSor(uri) else onayaSun(Yedek.ac(getApplication(), uri, null))
    }

    fun geriYukleAc(uri: Uri, parola: String) = yedekIsi("Yedek açılıyor…", "Yedek açılamadı, hiçbir şey değişmedi") {
        try { onayaSun(Yedek.ac(getApplication(), uri, parola)) } catch (e: ParolaYanlis) { YedekAdim.ParolaSor(uri, e.message) }
    }

    private fun onayaSun(a: Yedek.Acilan): YedekAdim? {
        if (a.plan.yeni.sayi > 0) return YedekAdim.Onay(a)
        Yedek.geciciSil(getApplication())
        bildirim = "Yedekteki kayıtlar bu telefonda zaten var, eklenecek bir şey yok"
        return null
    }

    fun geriYukleUygula(a: Yedek.Acilan) = yedekIsi("Kayıtlar ekleniyor…", "Geri yüklenemedi, hiçbir şey değişmedi") {
        Yedek.uygula(getApplication(), a)
        bildirim = "Geri yüklendi: ${a.plan.yeni.ozet()}"
        null
    }

    fun yedekVazgec() { Yedek.geciciSil(getApplication()); yedek = null }

    // ---------- Gizlilik ----------

    var kilitAcik by mutableStateOf(prefs.getBoolean("kilit", false))
        private set
    /** Uygulama kilitli; telefonun ekran kilidi girilene kadar içerik görünmez. */
    var kilitli by mutableStateOf(kilitAcik)
    /** Bu açılışta kilit en az bir kez açıldı. O zamana kadar ekranlar hiç kurulmaz, sonra kilidin altında durur. */
    var kilitAcildi by mutableStateOf(!kilitAcik)
        private set
    /** Uygulamadan son çıkış. Burada durur; ekran dönünce ya da tema değişince Activity yeniden kurulsa da kilit süresi kaybolmaz. */
    var ayrilis = 0L
    fun kilitAyarla(acik: Boolean) { kilitAcik = acik; prefs.edit().putBoolean("kilit", acik).apply() }
    fun kilidiAc() { kilitli = false; kilitAcildi = true }

    var googleYedek by mutableStateOf(Yedek.otoAcik(app))
        private set
    fun googleYedekAyarla(acik: Boolean) { googleYedek = acik; viewModelScope.launch { Yedek.otoAyarla(getApplication(), acik) } }
    var adGizle by mutableStateOf(Hatirlatma.adGizle(app))
        private set
    fun adGizleAyarla(gizle: Boolean) { adGizle = gizle; Hatirlatma.adGizleAyarla(getApplication(), gizle) }

    /** Dosyayı bütün kayıtlarıyla siler. Kayıtlar tek işlemde gider, belge dosyaları ondan sonra silinir. */
    fun dosyaSil(id: Long) = viewModelScope.launch {
        val belge = ddao.dosyaBelgeleri(id)
        db.withTransaction {
            ddao.dosyaBelgeSil(id); ddao.dosyaMasrafSil(id); ddao.dosyaDurusmaSil(id); ddao.dosyaTahsilatSil(id); ddao.dosyaSil(id)
        }
        withContext(Dispatchers.IO) { belge.forEach { java.io.File(belgeKlasor(getApplication()), it.dosyaAdi).delete() } }
    }

    val snack = SnackbarHostState()

    /** Kaydı siler, 10 saniye "Geri al" sunar. Geri alınmazsa [kalici] çalışır. */
    fun silGeriAl(ad: String, sil: suspend () -> Unit, geriAl: suspend () -> Unit, kalici: () -> Unit = {}) = viewModelScope.launch {
        sil()
        val r = snack.showSnackbar("$ad silindi", "Geri al", duration = SnackbarDuration.Long)
        if (r == SnackbarResult.ActionPerformed) geriAl() else kalici()
    }

    var sekme by mutableIntStateOf(0)
    var web by mutableStateOf<Pair<String, String>?>(null)

    var kSorgu by mutableStateOf("")
    var kSonuc by mutableStateOf<List<Karar>>(emptyList())
    var kToplam by mutableIntStateOf(0)
    private var kSayfa = 0
    var kYukleniyor by mutableStateOf(false)
    var kHata by mutableStateOf<String?>(null)
    var kAranan by mutableStateOf("")
    var kYapildi by mutableStateOf(false)
    var f by mutableStateOf(Filtre())
    var daireler by mutableStateOf<List<Secenek>>(emptyList())
    var sonuclar by mutableStateOf<List<Secenek>>(emptyList())
    var son by mutableStateOf(prefs.getString("son", "")!!.split(",").filter { it.contains("|") })
    var acik by mutableStateOf<KararDetay?>(null)
    var acikGoster by mutableStateOf(false)
    var acikYukleniyor by mutableStateOf(false)
    var acikHata by mutableStateOf<String?>(null)

    var aramaMetni by mutableStateOf("")
    var sonuc by mutableStateOf<List<Madde>>(emptyList())
    var oneri by mutableStateOf<String?>(null)
    var ilgili by mutableStateOf<List<String>>(emptyList())
    var vurgu by mutableStateOf<List<String>>(emptyList())
    var okuVurgu by mutableStateOf<List<String>>(emptyList())
    private var indeks: Indeks? = null
    var indeksHazir by mutableStateOf(false)

    val favoriler = dao.favoriler().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val kayitlar = dao.kararlar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var kIs: Job? = null
    var kBitti by mutableStateOf(false)

    fun kararAra(q: String, devam: Boolean = false) {
        val t = q.trim()
        if (devam) {
            if (kYukleniyor || kBitti) return
        } else {
            if (t.isEmpty() && !f.aktif) return
            // Süren arama bırakılır; ekranda seçili görünen filtre her zaman uygulanmış olur.
            kIs?.cancel()
            kYukleniyor = false; kSayfa = 0; kSonuc = emptyList(); kToplam = 0; kAranan = t; kYapildi = true; kBitti = false
            if (t.isNotEmpty() && t.length < 3) { kHata = "En az 3 harf yaz"; return }
        }
        kYukleniyor = true; kHata = null
        val aranan = kAranan
        val sayfa = kSayfa
        val fl = if (aranan.isBlank() && f.sira == "relevance") f.copy(sira = "tarih_desc") else f
        kIs = viewModelScope.launch {
            try {
                val (liste, toplam) = yargitayAra(aranan, sayfa, fl)
                kararEkle(liste, toplam, sayfa)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                kHata = "Yargıtay sistemine ulaşılamadı"
            }
            kYukleniyor = false
        }
    }

    /** Aynı karar iki sayfada gelebiliyor; liste tekrar eden kaydı kabul etmediği için ayıklanır. */
    fun kararEkle(liste: List<Karar>, toplam: Int, sayfa: Int) {
        kSonuc = (kSonuc + liste).distinctBy { it.id }
        kToplam = toplam
        kSayfa = sayfa + 1
        kBitti = liste.isEmpty() || kSayfa * KARAR_SAYFASI >= minOf(toplam, 1000)
    }

    fun filtreUygula(yeni: Filtre) {
        f = yeni
        if (kSorgu.isBlank() && !yeni.aktif) {
            kIs?.cancel(); kYukleniyor = false
            kSonuc = emptyList(); kYapildi = false; kAranan = ""; kHata = null
            return
        }
        kararAra(kSorgu)
    }

    fun daireSec(id: String) { kSorgu = ""; f = Filtre(daireIds = setOf(id), sira = "tarih_desc"); kararAra("") }

    fun lookupYukle() {
        if (daireler.isNotEmpty() && sonuclar.isNotEmpty()) return
        viewModelScope.launch {
            runCatching { daireler = yargitayListe("/api/daireler/all") }
            runCatching { sonuclar = yargitayListe("/api/ust-karar-turleri/all") }
        }
    }

    fun sonEkle(kod: String, no: String) {
        val a = "$kod|$no"
        son = (listOf(a) + son.filter { it != a }).take(8)
        prefs.edit().putString("son", son.joinToString(",")).apply()
    }

    fun ictihatAra(q: String) { geri(); kSorgu = q; sekme = 2; f = Filtre(); kararAra(q) }

    private var acikIs: Job? = null
    /** Açık kararda sarıyla işaretlenecek kelimeler. Kaydedilen karar aramadan bağımsız açılır, işaretsizdir. */
    var acikVurgu by mutableStateOf<List<String>>(emptyList())

    fun kararAc(k: Karar) {
        acikIs?.cancel()
        acikGoster = true; acik = null; acikHata = null; acikYukleniyor = true
        acikVurgu = aramaKokleri(kAranan)
        acikIs = viewModelScope.launch {
            try { acik = yargitayGetir(k) } catch (e: CancellationException) { throw e } catch (e: Exception) { acikHata = "Karar metni alınamadı" }
            acikYukleniyor = false
        }
    }

    fun kayitAc(k: KararKayit) { acikIs?.cancel(); acikVurgu = emptyList(); acik = k.detay(); acikGoster = true; acikHata = null; acikYukleniyor = false }

    fun kararKapat() { acikIs?.cancel(); acikGoster = false; acik = null }

    fun kararKaydetDegistir(d: KararDetay, kayitli: Boolean) = viewModelScope.launch {
        if (kayitli) dao.kararSil(d.id)
        else dao.kararKaydet(KararKayit(d.id, d.daire, d.esas, d.karar, d.tarih, d.mahkeme, d.sonuc, d.tur, d.metin, System.currentTimeMillis()))
    }

    init {
        Hatirlatma.yenidenKur(app)
        // Duruşma ya da dosya her değiştiğinde hatırlatmalar kayıtlarla eşitlenir.
        viewModelScope.launch {
            combine(ddao.durusmalar(), ddao.dosyalar()) { u, d -> u to d }.collect { (u, d) -> Hatirlatma.esitle(app, u, d) }
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Yedek.geciciSil(app) } // yarım kalmış geri yüklemenin açılmış belgeleri
            otoGelen = runCatching { Yedek.otoIceriAl(app) }.getOrNull()
            // Google yedeğine giren kopya, kayıtlar değiştikçe yenilenir.
            merge(dosyalar, durusmalar, tahsilatlar, masraflar, notlar, favoriler, kayitlar, Hatirlatma.degisim).collectLatest {
                delay(500)
                try { Yedek.otoYaz(app) } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("AvMizgin", "Google kopyası yazılamadı", e) }
            }
        }
        lookupYukle()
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
            .onFailure {
                durum = when (it.message) {
                    "izin" -> "İzin verip tekrar bas"
                    "bozuk" -> "İnen dosya doğrulanamadı, kurulmadı. Tekrar dene"
                    else -> "İndirme hatası"
                }
            }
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
    private val vm: VM by viewModels()
    // Kamera, dosya seçici, paylaşma gibi bir ekranı uygulama kendisi açtıysa dönüşte açılış penceresi çıkmaz.
    private var disaCikti = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disaCikti = savedInstanceState?.getBoolean("disaCikti") ?: false
        setContent { AvTema(vm.tema) { Uygulama(vm) } }
    }

    override fun onStart() {
        super.onStart()
        // Kilit: bir dakikadan uzun ayrılınca yeniden sorulur. Uygulamanın kendi açtığı kamera, dosya seçici gibi ekranlarda on dakika beklenir.
        val gecen = SystemClock.elapsedRealtime() - vm.ayrilis
        if (vm.kilitAcik && vm.ayrilis > 0 && gecen > (if (disaCikti) 600_000 else 60_000)) vm.kilitli = true
        if (!disaCikti) vm.acilis = true
    }

    override fun onResume() {
        super.onResume()
        // onStart'ta değil: paylaşma penceresi ve telefonun kilit sorusu uygulamayı durdurmadan üstüne açılabiliyor, o zaman onStart çalışmaz.
        disaCikti = false
    }

    override fun onStop() {
        super.onStop()
        vm.ayrilis = SystemClock.elapsedRealtime()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Ekran döndürme de yeni bir açılış değildir.
        outState.putBoolean("disaCikti", disaCikti || isChangingConfigurations)
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        disaCikti = true
        @Suppress("DEPRECATION")
        super.startActivityForResult(intent, requestCode, options)
    }
}

private const val FAVORI = 3
private const val DOSYALAR = 5

@Composable
fun Uygulama(vm: VM = viewModel()) {
    if (!vm.kilitAcildi) { KilitEkrani(vm); return }
    val sekme = vm.sekme
    // Müvekkil bilgisi son uygulamalar görüntüsüne ve ekran görüntüsüne girmesin. Test derlemesinde görüntü alınabilir.
    val pencere = (LocalContext.current as? Activity)?.window
    LaunchedEffect(sekme) {
        if (sekme == DOSYALAR && !BuildConfig.DEBUG) pencere?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else pencere?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    // Aramadan madde ya da karar açılınca klavye metnin üstünde kalmasın.
    val odak = LocalFocusManager.current
    LaunchedEffect(vm.aktif >= 0, vm.acikGoster) { if (vm.aktif >= 0 || vm.acikGoster) odak.clearFocus() }
    val aktifMadde = vm.maddeler.getOrNull(vm.aktif)
    LaunchedEffect(aktifMadde?.kanunKodu, aktifMadde?.maddeNo) {
        aktifMadde?.let { vm.sonEkle(it.kanunKodu, it.maddeNo) }
    }
    BackHandler(enabled = vm.acikGoster || vm.aktif >= 0 || (sekme == 0 && vm.kanunKod != null) || sekme == FAVORI) {
        when {
            vm.acikGoster -> vm.kararKapat()
            vm.aktif >= 0 || sekme != FAVORI -> vm.geri()
            else -> vm.sekme = 0
        }
    }

    Box(Modifier.fillMaxSize().alpha(if (vm.kilitli) 0f else 1f)) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(vm.snack) },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    listOf(
                        Triple("Kanunlar", Icons.Filled.LibraryBooks, 0),
                        Triple("Ara", Icons.Filled.Search, 1),
                        Triple("İçtihat", Icons.Filled.Gavel, 2),
                        Triple("Hesap", Icons.Filled.Event, 4),
                        Triple("Dosyalar", Icons.Filled.Folder, 5),
                    ).forEach { (ad, ikon, i) ->
                        NavigationBarItem(
                            selected = sekme == i, onClick = { vm.sekme = i },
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
                    2 -> IctihatEkrani(vm)
                    4 -> SureAraclari(vm)
                    5 -> DosyaEkrani(vm)
                    else -> FavoriEkrani(vm)
                }
            }
        }
        if (aktifMadde != null) OkumaEkrani(vm, aktifMadde)
        if (vm.acikGoster) KararEkrani(vm)
        if (vm.ayarGoster) AyarEkrani(vm)
        if (vm.ask) AskEkrani(vm)
        if (vm.acilis) AcilisEkrani { vm.acilis = false }
        vm.web?.let { (b, u) -> WebEkrani(b, u) { vm.web = null } }
    }
    if (vm.kilitli) KilitEkrani(vm)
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
                IconButton(onClick = { vm.ayarGoster = true }, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(Icons.Filled.Settings, "Ayarlar", tint = Color.White)
                }
                Column {
                    Text("Av.Mizgin", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    Spacer(Modifier.height(4.dp))
                    Text("Mevzuat ve içtihat, cebinizde", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
                    .clickable { vm.sekme = 1 }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Text("Madde veya kelime ara (örn. tck 81)", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface).clickable { vm.sekme = FAVORI }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("⭐", fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Text("Favorilerim", Modifier.weight(1f), fontWeight = FontWeight.Medium)
                Text("${vm.favoriler.collectAsState().value.size + vm.kayitlar.collectAsState().value.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { GunlukKartlar() }
        if (vm.guncel != null) item { GuncellemeKarti(vm) }
        vm.otoGelen?.let { ozet ->
            item {
                UyariKarti(
                    "Kayıtlarınız geri geldi", "Google yedeğinden eklendi: $ozet. Bu yedekte belgeler yoktur; parolalı yedeğiniz varsa Ayarlar'dan geri yükleyin.",
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), "Tamam", uyari = false,
                ) { vm.otoGelen = null }
            }
        }
        item { EskiHatirlatmaUyarisi(vm) }
        if (vm.son.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { BolumBasligi("🕘 Son bakılanlar", Altin) }
                    TextButton(onClick = { vm.sonTemizle() }, modifier = Modifier.padding(end = 8.dp, top = 12.dp)) { Text("Temizle", fontSize = 12.sp) }
                }
            }
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    vm.son.forEach { a ->
                        val (kod, no) = a.split("|", limit = 2)
                        val etiket = (kanunBul(kod)?.kisa ?: kod) + " " + (if (no.firstOrNull()?.isDigit() == true) "m.$no" else no)
                        EmojiCipi(kanunBul(kod)?.emoji ?: "📄", etiket) { vm.maddeAc(kod, no) }
                    }
                }
            }
        }
        if (!vm.hazir) item {
            Column(Modifier.padding(16.dp)) {
                Text("Mevzuat hazırlanıyor…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        vm.hata?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) } }
        GRUPLAR.forEach { g ->
            item { BolumBasligi("${g.emoji} ${g.baslik}", g.renk) }
            items(g.kanunlar) { k -> KanunKart(k, g.renk, vm.sayilar[k.kod]) { vm.kanunAc(k.kod) } }
        }
        item { BolumBasligi("📚 İçtihat", Altin) }
        item {
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { vm.sekme = 2 },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    EmojiKutu("⚖️", Altin)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Yargıtay kararları", fontWeight = FontWeight.SemiBold)
                        Text("Daire ve yıla göre canlı arama", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun EmojiKutu(emoji: String, renk: Color) {
    Box(
        Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(renk.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Text(emoji, fontSize = 22.sp) }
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
            EmojiKutu(k.emoji, renk)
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
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SystemUpdate, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(12.dp))
                Text(vm.durum ?: "Yeni sürüm var", Modifier.weight(1f), color = MaterialTheme.colorScheme.onPrimaryContainer)
                Button(onClick = { vm.guncelle() }, enabled = vm.durum?.startsWith("İndiriliyor") != true) { Text("Güncelle") }
            }
            val notlar = vm.guncel?.notlar.orEmpty()
            if (notlar.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Neler değişti", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(notlar, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 12, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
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
            if (k?.kod == "SGK") item {
                EksikUyarisi(
                    "Ek ve geçici maddeler bu sürümde eksik", "Bu kanunun ek ve geçici maddelerinin metni henüz uygulamada yok (örneğin geçici 95). Bu maddeler için resmî metne bakın.",
                    k, Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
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
                            m.baslik.ifBlank { maddeEtiket(m.maddeNo) }, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            m.metin.ifBlank { "⚠️ Metni eksik" }, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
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
    val eksik = m.metin.isBlank()
    val tamMetin = "${k?.kisa ?: m.kanunKodu} ${maddeEtiket(m.maddeNo)}" +
        (if (m.baslik.isNotBlank()) " - ${m.baslik}" else "") + "\n\n" +
        if (eksik) "[Bu maddenin metni uygulamada eksik. Resmî metin: ${k?.let { resmiAdres(it) } ?: "mevzuat.gov.tr"}]" else paragraflar.joinToString("\n")

    val kayitliNot = vm.notlar.collectAsState().value.firstOrNull { it.kod == m.kanunKodu && it.no == m.maddeNo }
    var notMetin by remember(m, kayitliNot?.metin) { mutableStateOf(kayitliNot?.metin ?: "") }
    var notRenk by remember(m, kayitliNot?.renk) { mutableIntStateOf(kayitliNot?.renk ?: 0) }
    var atlaDlg by remember { mutableStateOf(false) }
    var atlaNo by remember { mutableStateOf("") }
    val renkler = listOf(Color.Gray, Color(0xFFE9B800), Color(0xFF2E7D5B), Color(0xFF1F5FA8), Color(0xFFC0392B))

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            UstBar(
                "${k?.kisa ?: m.kanunKodu} · ${maddeEtiket(m.maddeNo)}", k?.ad, geri = { vm.geri() },
            ) {
                IconButton(onClick = {
                    val sorgu = (k?.ad ?: "") + if (m.maddeNo.firstOrNull()?.isDigit() == true) " ${m.maddeNo}. madde" else ""
                    vm.ictihatAra(sorgu)
                }) { Icon(Icons.Filled.Gavel, "İlgili kararlar") }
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
                // Her madde kendi başından açılsın: kaydırma konumu maddeye bağlı.
                val kaydirma = remember(m.id) { androidx.compose.foundation.ScrollState(0) }
                Column(Modifier.fillMaxSize().verticalScroll(kaydirma).padding(horizontal = 20.dp, vertical = 20.dp)) {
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
                    Box(Modifier.size(width = 48.dp, height = 3.dp).clip(RoundedCornerShape(2.dp)).background(if ((kayitliNot?.renk ?: 0) > 0) renkler[kayitliNot!!.renk] else Altin))
                    Spacer(Modifier.height(18.dp))
                    if (eksik) EksikUyarisi("Bu maddenin metni eksik", "Metin resmî kaynaktan tam alınamadı. Bu maddeye dayanmadan önce resmî metne bakın.", k, Modifier.padding(bottom = 14.dp))
                    paragraflar.forEach { p ->
                        val tx = atifli(p, vm.okuVurgu, m.kanunKodu)
                        ClickableText(
                            tx,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = vm.punto.sp, lineHeight = (vm.punto * 1.6f).sp,
                                fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.onBackground,
                            ),
                            onClick = { off ->
                                tx.getStringAnnotations("atif", off, off).firstOrNull()?.let {
                                    val (kk, nn) = it.item.split("|"); vm.maddeAc(kk, nn)
                                }
                            },
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                    Card(
                        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp), shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("📝 Notum", fontWeight = FontWeight.SemiBold, color = Altin)
                            OutlinedTextField(
                                notMetin, { notMetin = it }, Modifier.fillMaxWidth().padding(top = 6.dp),
                                placeholder = { Text("Bu madde için not ekleyin") },
                            )
                            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                renkler.forEachIndexed { i, c ->
                                    Box(
                                        Modifier.size(if (notRenk == i) 30.dp else 24.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                            .background(if (i == 0) c.copy(alpha = 0.35f) else c).clickable { notRenk = i },
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Button(
                                    onClick = { vm.notKaydet(m.kanunKodu, m.maddeNo, notMetin, notRenk); Toast.makeText(ctx, "Not kaydedildi", Toast.LENGTH_SHORT).show() },
                                    enabled = notMetin != (kayitliNot?.metin ?: "") || notRenk != (kayitliNot?.renk ?: 0),
                                ) { Text("Kaydet") }
                            }
                        }
                    }
                }
            }
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.maddeSec(vm.aktif - 1) }, enabled = vm.aktif > 0) { Icon(Icons.Filled.ChevronLeft, "Önceki madde") }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { atlaNo = ""; atlaDlg = true }) { Icon(Icons.Filled.FormatListNumbered, "Maddeye git") }
                    IconButton(onClick = { if (vm.punto > 13) { vm.punto -= 1; vm.kaydetPunto() } }) { Icon(Icons.Filled.Remove, "Küçült") }
                    Text("Aa", fontWeight = FontWeight.Bold)
                    IconButton(onClick = { if (vm.punto < 28) { vm.punto += 1; vm.kaydetPunto() } }) { Icon(Icons.Filled.Add, "Büyüt") }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { vm.maddeSec(vm.aktif + 1) }, enabled = vm.aktif < vm.maddeler.size - 1) { Icon(Icons.Filled.ChevronRight, "Sonraki madde") }
                }
            }
        }
    }
    if (atlaDlg) AlertDialog(
        onDismissRequest = { atlaDlg = false },
        title = { Text("Maddeye git") },
        text = {
            OutlinedTextField(
                atlaNo, { atlaNo = it.take(12) }, singleLine = true, label = { Text("Madde numarası") },
            )
        },
        confirmButton = {
            TextButton({
                val i = vm.maddeler.indexOfFirst { it.maddeNo.equals(atlaNo.trim(), true) }
                if (i >= 0) { vm.maddeSec(i); atlaDlg = false }
                else Toast.makeText(ctx, "Bu numarada madde bulunamadı. Ek, geçici ve mükerrer maddelerin bir kısmı uygulamada ayrı değil; resmî metne bakın.", Toast.LENGTH_LONG).show()
            }) { Text("Git") }
        },
        dismissButton = { TextButton({ atlaDlg = false }) { Text("Vazgeç") } },
    )
}

/** Uygulamadaki kanun metni eksikse uyarır ve resmî metni tarayıcıda açar. */
@Composable
fun EksikUyarisi(baslik: String, aciklama: String, k: Kanun?, mod: Modifier = Modifier) {
    val ctx = LocalContext.current
    UyariKarti(baslik, aciklama, mod, if (k == null) null else "Resmî metni aç (mevzuat.gov.tr)") {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(resmiAdres(k!!)))) }
        catch (_: android.content.ActivityNotFoundException) { Toast.makeText(ctx, "Tarayıcı bulunamadı", Toast.LENGTH_SHORT).show() }
    }
}

/** Eski süre kurallarıyla kurulmuş hatırlatma durdukça ana ekranda görünür: tarihi yanlış olabilir. */
@Composable
private fun EskiHatirlatmaUyarisi(vm: VM) {
    val ctx = LocalContext.current
    val n = remember { Hatirlatma.liste(ctx).count { it.eskiHesap } }
    if (n > 0) UyariKarti(
        "$n hatırlatma eski kurallarla kurulmuş",
        "Süre hesabı düzeltildi, bu hatırlatmaların tarihi yanlış olabilir. Hesap ekranının en altındaki listeden silip süreyi yeniden hesaplayın.",
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), "Hesap ekranını aç",
    ) { vm.sekme = 4 }
}

@Composable
private fun UyariKarti(baslik: String, aciklama: String, mod: Modifier, dugme: String?, uyari: Boolean = true, tikla: () -> Unit) {
    val r = MaterialTheme.colorScheme
    val yazi = if (uyari) r.onErrorContainer else r.onPrimaryContainer
    Card(mod.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = if (uyari) r.errorContainer else r.primaryContainer)) {
        Column(Modifier.padding(14.dp)) {
            Text("${if (uyari) "⚠️" else "✅"} $baslik", fontWeight = FontWeight.SemiBold, color = yazi)
            Spacer(Modifier.height(4.dp))
            Text(aciklama, fontSize = 13.sp, color = yazi)
            if (dugme != null) TextButton(tikla, contentPadding = PaddingValues(0.dp)) { Text(dugme) }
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
        AramaKutusu(vm.aramaMetni, "Örn. kasten öldürme, tck 81, \"polise mukavemet\"") { vm.ara(it) }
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
            vm.aramaMetni.isBlank() -> AramaOnerileri(vm)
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
                                vurgula(parca(m.metin, vm.vurgu).ifBlank { "⚠️ Metni eksik" }, vm.vurgu), Modifier.padding(top = 4.dp), fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AramaOnerileri(vm: VM) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        BolumBasligi("📚 Sık arananlar", Altin)
        FlowRow(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "⚖️" to "kasten öldürme", "🔢" to "tck 81", "💼" to "kıdem tazminatı", "📄" to "boşanma",
                "🏠" to "kira artışı", "⏳" to "zamanaşımı", "🔒" to "haciz", "👷" to "işe iade",
            ).forEach { (e, q) -> EmojiCipi(e, q.replace("tck", "TCK").bas()) { vm.ara(q) } }
        }
        BolumBasligi("ℹ️ Kullanım ipuçları", Altin)
        listOf(
            "🔢 Kanun kısaltması ve madde numarası yazarak doğrudan maddeye gidebilirsiniz (örn. TCK 81, TBK 49).",
            "✍️ Yazım hatası olsa dahi arama en yakın sonuçları ve önerileri getirir.",
            "🗣️ Günlük dille yazılan ifadeler ilgili kanun terimleriyle eşleştirilir (örn. cinayet, kefil).",
            "🟨 Bulunan ifadeler metin içinde sarı renkle işaretlenir.",
        ).forEach {
            Text(it, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
