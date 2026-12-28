package com.umutyasa.avmizgin

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

@OptIn(FlowPreview::class)
/** @param durumu telefon uygulamayı arka planda kapatırsa kaldığı yer buradan geri gelir ([konum]) */
class VM(app: Application, durumu: SavedStateHandle) : AndroidViewModel(app) {
    private val eskiKonum: Bundle = durumu.get<Bundle>("konum") ?: Bundle.EMPTY
    private val prefs = app.getSharedPreferences("veri", android.content.Context.MODE_PRIVATE)
    private val db = AppDb.get(app)
    private val kanunlar = CompletableDeferred<KanunDb>()
    private val dao = db.dao()
    val ddao = db.dosyaDao()
    val dosyalar = ddao.dosyalar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val durusmalar = ddao.durusmalar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val tahsilatlar = ddao.tahsilatlar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    /** Kanunlardaki madde numaraları; bağlantılar ve "maddeye git" bununla çalışır. */
    var dizin by mutableStateOf<Map<String, MaddeDizini>>(emptyMap())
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
    var bildirim by mutableStateOf<String?>(null)
    val masraflar = ddao.masraflar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val belgeler = ddao.belgeler().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notlar = ddao.notlar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    fun kaydetPunto() { prefs.edit().putInt("punto", punto).apply() }
    fun temaSec(i: Int) { tema = i; prefs.edit().putInt("tema", i).apply() }
    fun sonTemizle() { son = emptyList(); prefs.edit().remove("son").apply() }

    // ---------- Taslaklar ----------

    /** Kaydedilmemiş yazılar, anahtarıyla. Açılışta okunana kadar null. */
    var taslaklar by mutableStateOf<Map<String, Taslak>?>(null)
        private set
    private val taslakIsi = HashMap<String, Job>()
    /** Ekran kapanıp VM silinse de son yazılan harfler kaydedilsin diye ayrı durur. */
    private val yazici = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private suspend fun taslakOku() { taslaklar = ddao.taslakListe().associateBy { it.anahtar } + (taslaklar ?: emptyMap()) }

    /** Yazılanı saklar; [metin] null ise taslağı siler. */
    fun taslakYaz(anahtar: String, metin: String?) {
        val l = taslaklar ?: emptyMap()
        if (l[anahtar]?.metin == metin) return
        val t = metin?.let { Taslak(anahtar, it, System.currentTimeMillis()) }
        taslaklar = if (t == null) l - anahtar else l + (anahtar to t)
        taslakIsi[anahtar]?.cancel()
        taslakIsi[anahtar] = yazici.launch {
            if (t == null) ddao.taslakSil(anahtar) else { delay(300); ddao.taslakKaydet(t) }
        }
    }

    /** Açık maddenin kaydedilmemiş notu varken başka yere gidilirse önce sorulur; cevaptan sonra bu iş yapılır. */
    var notSorusu by mutableStateOf<(() -> Unit)?>(null)
    private fun nottanCik(f: () -> Unit) {
        val m = maddeler.getOrNull(aktif)
        if (m != null && taslaklar?.containsKey(notAnahtari(m)) == true) notSorusu = f else f()
    }

    fun notKaydet(m: Madde, metin: String, renk: Int) = viewModelScope.launch {
        val n = MaddeNot(m.kanunKodu, m.maddeNo, metin.trim(), renk, System.currentTimeMillis())
        val bos = n.metin.isEmpty() && renk == 0
        if (bos) ddao.notSil(n.kod, n.no) else ddao.notKaydet(n)
        // Taslak, ekrandaki not yenilendikten sonra silinir; arada eski not görünmesin.
        notlar.first { l -> l.firstOrNull { it.kod == n.kod && it.no == n.no }.let { if (bos) it == null else it == n } }
        taslakYaz(notAnahtari(m), null)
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
        yedek = try { f() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            if (e !is YedekDegil && e !is YedekBozuk) Hata.yaz(getApplication(), hata, e)
            bildirim = "$hata: ${e.message ?: "bilinmeyen hata"}"; null
        }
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
        taslakOku()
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
    fun dosyaSil(d: Dosya) = viewModelScope.launch {
        val id = d.id
        taslaklar?.keys?.filter { it == "dosya|${d.kimlik}" || it.startsWith("dilekce|${d.kimlik}|") }?.forEach { taslakYaz(it, null) }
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

    var sekme by mutableIntStateOf(eskiKonum.getInt("sekme"))
    var web by mutableStateOf<Pair<String, String>?>(null)

    var kSorgu by mutableStateOf(eskiKonum.getString("kSorgu", ""))
    var kSonuc by mutableStateOf<List<Karar>>(emptyList())
    var kToplam by mutableIntStateOf(0)
    private var kSayfa = 0
    var kYukleniyor by mutableStateOf(false)
    var kHata by mutableStateOf<String?>(null)
    var kAranan by mutableStateOf("")
    var kYapildi by mutableStateOf(false)
    var f by mutableStateOf(Filtre.oku(eskiKonum.getString("filtre")))
    var daireler by mutableStateOf<List<Secenek>>(emptyList())
    var sonuclar by mutableStateOf<List<Secenek>>(emptyList())
    var son by mutableStateOf(prefs.getString("son", "")!!.split(",").filter { it.contains("|") })
    var acik by mutableStateOf<KararDetay?>(null)
    var acikGoster by mutableStateOf(false)
    var acikYukleniyor by mutableStateOf(false)
    var acikHata by mutableStateOf<String?>(null)

    var aramaMetni by mutableStateOf(eskiKonum.getString("arama", ""))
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

    fun ictihatAra(q: String) = nottanCik { kapat(); kSorgu = q; sekme = 2; f = Filtre(); kararAra(q) }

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

    fun kayitAc(k: KararKayit) {
        acikIs?.cancel()
        acikVurgu = emptyList(); acik = null; acikGoster = true; acikHata = null; acikYukleniyor = true
        acikIs = viewModelScope.launch {
            acik = k.copy(metin = dao.kararMetni(k.id)).detay()
            acikYukleniyor = false
        }
    }

    fun kararKapat() { acikIs?.cancel(); acikGoster = false; acik = null }

    fun kararKaydetDegistir(d: KararDetay, kayitli: Boolean) = viewModelScope.launch {
        if (kayitli) dao.kararSil(d.id)
        else dao.kararKaydet(KararKayit(d.id, d.daire, d.esas, d.karar, d.tarih, d.mahkeme, d.sonuc, d.tur, d.metin, System.currentTimeMillis()))
    }

    // ---------- Kaldığı yer ----------

    /** Yalnız düz değerler: güncellemeden sonra eski sürümün sakladığı da okunabilsin. */
    private fun konum() = Bundle().apply {
        putInt("sekme", sekme)
        putString("kanun", kanunKod)
        putString("madde", maddeler.getOrNull(aktif)?.maddeNo)
        putBoolean("disaridan", disaridan)
        putString("arama", aramaMetni)
        putString("kSorgu", kSorgu); putString("filtre", f.yaz())
        if (kYapildi) putString("kAranan", kAranan)
        acik?.takeIf { acikGoster }?.let { putStringArray("karar", arrayOf(it.id, it.daire, it.esas, it.karar, it.tarih, it.mahkeme, it.sonuc, it.tur)) }
    }

    private fun konumaDon() {
        val kod = eskiKonum.getString("kanun")
        if (kod != null && kanunKod == null) viewModelScope.launch {
            maddeler = kanunlar.await().kanun(kod); kanunKod = kod
            aktif = eskiKonum.getString("madde")?.let { dizin[kod]?.bul(it) } ?: -1
            disaridan = eskiKonum.getBoolean("disaridan") && aktif >= 0
        }
        eskiKonum.getString("kAranan")?.let { kararAra(it) }
        eskiKonum.getStringArray("karar")?.takeIf { it.size == 8 }?.let { k ->
            viewModelScope.launch {
                val kayitli = dao.kararBasliklari().firstOrNull { it.id == k[0] }
                if (kayitli != null) kayitAc(kayitli) else kararAc(Karar(k[0], k[1], k[2], k[3], k[4], k[5], k[6], k[7], ""))
            }
        }
    }

    // ---------- Açılış ----------

    init {
        durumu.setSavedStateProvider("konum") { konum() }
        Hatirlatma.yenidenKur(app)
        // Duruşma ya da dosya her değiştiğinde hatırlatmalar kayıtlarla eşitlenir.
        viewModelScope.launch {
            combine(ddao.durusmalar(), ddao.dosyalar()) { u, d -> u to d }.collect { (u, d) -> Hatirlatma.esitle(app, u, d) }
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Yedek.geciciSil(app) } // yarım kalmış geri yüklemenin açılmış belgeleri
            otoGelen = runCatching { Yedek.otoIceriAl(app) }.getOrNull()
            taslakOku()
            launch { runCatching { artikSil(app, ddao) } }
            // Google yedeğine giren kopya, kayıtlar değiştikçe yenilenir. Dilekçe yazılırken her harfte değil, ara verilince.
            merge(
                dosyalar, durusmalar, tahsilatlar, masraflar, notlar, favoriler, kayitlar, Hatirlatma.degisim,
                snapshotFlow { taslaklar }.filterNotNull().drop(1).debounce(5_000),
            ).collectLatest {
                delay(500)
                try { Yedek.otoYaz(app) } catch (e: CancellationException) { throw e } catch (e: Exception) { Hata.yaz(app, "Google kopyası yazılırken", e) }
            }
        }
        lookupYukle()
        viewModelScope.launch { guncel = runCatching { yeniSurumVarMi() }.getOrNull() }
        veriYukle()
        konumaDon()
    }

    /** Kanun dosyasını açar, sonra arama dizinini kurar. Olmazsa [hata] ana ekranda "Tekrar dene" düğmesiyle görünür. */
    fun veriYukle() = viewModelScope.launch {
        hata = null
        val bas = SystemClock.elapsedRealtime()
        try {
            val k = KanunDb.ac(getApplication())
            dizin = k.numaralar().let { n -> withContext(Dispatchers.Default) { n.mapValues { MaddeDizini(it.value) } } }
            kanunlar.complete(k)
            hazir = true
            Log.i("AvMizgin", "SURE kanunlar ${SystemClock.elapsedRealtime() - bas} ms")
            favoriBasliklariniYenile(getApplication(), k, dao)
            val liste = k.hepsi()
            indeks = withContext(Dispatchers.Default) { Indeks(liste) }
            indeksHazir = true
            Log.i("AvMizgin", "SURE arama ${SystemClock.elapsedRealtime() - bas} ms")
            if (aramaMetni.isNotBlank()) ara(aramaMetni)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Hata.yaz(getApplication(), "Kanunlar yüklenirken", e)
            hata = "Telefonda boş yer kalmamış olabilir. Biraz yer açıp tekrar deneyin."
        }
    }

    fun guncelle() = viewModelScope.launch {
        val s = guncel ?: return@launch
        durum = "İndiriliyor %0"
        runCatching { indirVeKur(getApplication(), s) { durum = "İndiriliyor %$it" } }
            .onSuccess { durum = null }
            .onFailure {
                if (it !is IOException && it.message !in setOf("izin", "bozuk")) Hata.yaz(getApplication(), "Güncelleme", it)
                durum = when (it.message) {
                    "izin" -> "İzin verip tekrar bas"
                    "bozuk" -> "İnen dosya doğrulanamadı, kurulmadı. Tekrar dene"
                    else -> "İndirme hatası"
                }
            }
    }

    fun kanunAc(kod: String) = viewModelScope.launch {
        okuVurgu = emptyList(); izler.clear()
        maddeler = kanunlar.await().kanun(kod); kanunKod = kod; aktif = -1
    }

    private class Iz(val kod: String, val no: String, val yer: Int, val disaridan: Boolean, val vurgu: List<String>)

    /** Metindeki atıflarla gidilen yol: geri tuşu önceki maddeye, bırakılan satıra döner. */
    private val izler = ArrayDeque<Iz>()

    /** Açılan maddenin kaydırma konumu; yalnız geri dönülen madde yarıdan açılır. */
    var acilisYeri = 0
        private set

    private suspend fun maddeyeGit(kod: String, no: String, yer: Int = 0) {
        if (kanunKod != kod || maddeler.isEmpty()) {
            maddeler = kanunlar.await().kanun(kod)
            disaridan = true
        }
        kanunKod = kod
        acilisYeri = yer
        aktif = dizin[kod]?.ara(no) ?: -1
    }

    fun maddeAc(kod: String, no: String, vurgula: Boolean = false) = viewModelScope.launch {
        okuVurgu = if (vurgula) vurgu else emptyList()
        izler.clear()
        maddeyeGit(kod, no)
    }

    /** Açık maddenin metnindeki atıfa dokunuldu. @param yer o anki kaydırma konumu */
    fun atifAc(kod: String, no: String, yer: Int) = nottanCik {
        viewModelScope.launch {
            maddeler.getOrNull(aktif)?.let { izler.addLast(Iz(it.kanunKodu, it.maddeNo, yer, disaridan, okuVurgu)) }
            okuVurgu = emptyList()
            maddeyeGit(kod, no)
        }
    }

    fun maddeSec(i: Int) = nottanCik { acilisYeri = 0; aktif = i }

    fun geri() = nottanCik {
        val iz = if (aktif >= 0) izler.removeLastOrNull() else null
        if (iz == null) kapat()
        else viewModelScope.launch {
            maddeyeGit(iz.kod, iz.no, iz.yer)
            disaridan = iz.disaridan; okuVurgu = iz.vurgu
        }
    }

    private fun kapat() {
        izler.clear()
        if (aktif >= 0) {
            aktif = -1
            if (disaridan) { kanunKod = null; disaridan = false }
        } else kanunKod = null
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
    // Kamera, dosya seçici, paylaşma gibi bir ekranı uygulama kendisi açtıysa kilit hemen sorulmaz.
    private var disaCikti = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disaCikti = savedInstanceState?.getBoolean("disaCikti") ?: false
        setContent { AvTema(vm.tema) { Uygulama(vm) } }
        // Android 8 odağı kalkan kutunun yerine ilk kutuya odak verir: maddeden aramaya dönünce klavye kendiliğinden açılırdı.
        if (Build.VERSION.SDK_INT < 28) findViewById<android.view.ViewGroup>(android.R.id.content).apply {
            isFocusableInTouchMode = true
            defaultFocusHighlightEnabled = false // yoksa bütün ekran hafif gri görünür
            descendantFocusability = android.view.ViewGroup.FOCUS_BEFORE_DESCENDANTS
        }
    }

    override fun onStart() {
        super.onStart()
        // Kilit: bir dakikadan uzun ayrılınca yeniden sorulur. Uygulamanın kendi açtığı kamera, dosya seçici gibi ekranlarda on dakika beklenir.
        val gecen = SystemClock.elapsedRealtime() - vm.ayrilis
        if (vm.kilitAcik && vm.ayrilis > 0 && gecen > (if (disaCikti) 600_000 else 60_000)) vm.kilitli = true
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

    Column(Modifier.fillMaxSize().alpha(if (vm.kilitli) 0f else 1f).background(MaterialTheme.colorScheme.background)) {
        // Telefonun üst çubuğunun arkası; sayfa kaysa da lacivert kalır.
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.safeDrawing).background(Lacivert))
        Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            Katmanlar(vm, sekme, aktifMadde)
        }
    }
    if (vm.kilitli) KilitEkrani(vm)
}

/** Menüler ve onların üstünde açılan madde, karar, ayar ve site ekranları. */
@Composable
private fun Katmanlar(vm: VM, sekme: Int, aktifMadde: Madde?) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(vm.snack) },
        bottomBar = {
            NavigationBar(Modifier.shadow(16.dp, ambientColor = Lacivert, spotColor = Lacivert), containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                listOf(
                    Triple("Kanunlar", Icons.Rounded.LibraryBooks, 0),
                    Triple("Ara", Icons.Rounded.Search, 1),
                    Triple("İçtihat", Icons.Rounded.Gavel, 2),
                    Triple("Hesap", Icons.Rounded.Event, 4),
                    Triple("Dosyalar", Icons.Rounded.Folder, 5),
                ).forEach { (ad, ikon, i) ->
                    NavigationBarItem(
                        selected = sekme == i, onClick = { vm.sekme = i },
                        icon = { Icon(ikon, ad) }, label = { Text(ad) },
                    )
                }
            }
        },
    ) { p ->
        val kanun = if (sekme == 0) vm.kanunKod else null
        val yerler = rememberSaveableStateHolder()
        Box(Modifier.padding(p).consumeWindowInsets(p).imePadding().fillMaxSize().belir(kanun ?: sekme, sagdan = kanun != null)) {
            // Listeye dönünce kaldığı yerden sürer. Hesap ve Dosyalar her girişte baştan açılır: eski tarihle hesap yapılmasın.
            if (sekme == 4) SureAraclari(vm)
            else if (sekme == 5) DosyaEkrani(vm)
            else yerler.SaveableStateProvider("$sekme $kanun") {
                when {
                    kanun != null -> KanunEkrani(vm)
                    sekme == 0 -> AnaEkran(vm)
                    sekme == 1 -> AramaEkrani(vm)
                    sekme == 2 -> IctihatEkrani(vm)
                    else -> FavoriEkrani(vm)
                }
            }
        }
    }
    if (aktifMadde != null) OkumaEkrani(vm, aktifMadde)
    if (vm.acikGoster) KararEkrani(vm)
    if (vm.ayarGoster) AyarEkrani(vm)
    vm.web?.let { (b, u) -> WebEkrani(b, u) { vm.web = null } }
}

// ---------- Ana ekran ----------

@Composable
fun AnaEkran(vm: VM) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Box {
                Box(Modifier.padding(bottom = 27.dp)) {
                    SayfaBasligi("Av.Mizgin", "Mevzuat ve içtihat, cebinizde", buyuk = true, altBosluk = 24.dp) {
                        IconButton(onClick = { vm.ayarGoster = true }) { Icon(Icons.Rounded.Settings, "Ayarlar", tint = Color.White) }
                    }
                }
                Kutu(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp), kose = 18.dp, tikla = { vm.sekme = 1 }) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = AltinYazi)
                        Spacer(Modifier.width(10.dp))
                        Text("Madde veya kelime ara (örn. tck 81)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Kutu(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), tikla = { vm.sekme = FAVORI }) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    EmojiResmi("⭐", 26.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Favorilerim", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${vm.favoriler.collectAsState().value.size + vm.kayitlar.collectAsState().value.size}", fontWeight = FontWeight.Bold, color = AltinYazi)
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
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
                        val etiket = (kanunBul(kod)?.kisa ?: kod) + " " + maddeAnilis(no)
                        EmojiCipi(kanunBul(kod)?.emoji ?: "📄", etiket) { vm.maddeAc(kod, no) }
                    }
                }
            }
        }
        if (!vm.hazir && vm.hata == null) item {
            Column(Modifier.padding(16.dp)) {
                Text("Mevzuat hazırlanıyor…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        vm.hata?.let { item { UyariKarti("Kanunlar açılamadı", it, Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), "Tekrar dene") { vm.veriYukle() } } }
        GRUPLAR.forEach { g ->
            item { BolumBasligi("${g.emoji} ${g.baslik}", g.renk) }
            items(g.kanunlar) { k -> KanunKart(k, g.renk, vm.dizin[k.kod]?.nolar?.size) { vm.kanunAc(k.kod) } }
        }
        item { BolumBasligi("📚 İçtihat", Altin) }
        item {
            Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { vm.sekme = 2 }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    EmojiKutu("⚖️", Altin)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Yargıtay kararları", fontWeight = FontWeight.SemiBold)
                        Text("Daire ve yıla göre canlı arama", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun KanunKart(k: Kanun, renk: Color, sayi: Int?, tikla: () -> Unit) {
    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = tikla) {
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
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun GuncellemeKarti(vm: VM) {
    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), renk = MaterialTheme.colorScheme.primaryContainer, kenar = AltinYazi.copy(alpha = 0.5f)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SystemUpdate, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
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
fun AramaKutusu(deger: String, ipucu: String, degisti: (String) -> Unit) {
    OutlinedTextField(
        value = deger, onValueChange = degisti, singleLine = true,
        placeholder = { Text(ipucu) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = if (deger.isNotEmpty()) ({
            IconButton(onClick = { degisti("") }) { Icon(Icons.Rounded.Close, "Temizle") }
        }) else null,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    )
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
    Kutu(mod.fillMaxWidth(), renk = if (uyari) r.errorContainer else r.primaryContainer, kenar = yazi.copy(alpha = 0.18f)) {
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
fun KanunEtiketi(kod: String) {
    val renk = grupRengi(kod).okunur()
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(renk.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(kanunBul(kod)?.kisa ?: kod, color = renk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AramaEkrani(vm: VM) {
    Column(Modifier.fillMaxSize()) {
        UstBar("Ara", "Tüm kanunlarda madde ve kelime")
        AramaKutusu(vm.aramaMetni, "Örn. kasten öldürme, tck 81, \"polise mukavemet\"") { vm.ara(it) }
        if (!vm.indeksHazir && vm.hata == null) Text("Arama hazırlanıyor…", Modifier.padding(horizontal = 20.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            vm.sonuc.isEmpty() -> BosDurum(R.drawable.b_buyutec, "Sonuç bulunamadı", "Farklı bir kelime deneyin.")
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(vm.sonuc) { m ->
                    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { vm.maddeAc(m.kanunKodu, m.maddeNo, true) }) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                KanunEtiketi(m.kanunKodu)
                                Spacer(Modifier.width(8.dp))
                                Text(maddeEtiket(m.maddeNo), fontWeight = FontWeight.SemiBold)
                            }
                            if (m.baslik.isNotBlank()) Text(vurgula(m.baslik, vm.vurgu), Modifier.padding(top = 4.dp), fontWeight = FontWeight.Medium)
                            Text(
                                vurgula(parca(remember(m) { isaretsiz(m.metin) }, vm.vurgu), vm.vurgu), Modifier.padding(top = 4.dp), fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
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
