package com.umutyasa.avmizgin

import android.app.Activity
import android.app.Application
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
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
    private val eskiYer: Yer = eskiKonum.getString("yer")?.let(Yer::oku) ?: Yer(eskiKonum.getInt("sekme"))
    private val prefs = app.getSharedPreferences("veri", android.content.Context.MODE_PRIVATE)
    private val db = AppDb.get(app)
    private val kanunlar = CompletableDeferred<KanunDb>()
    private val dao = db.dao()
    val ddao = db.dosyaDao()
    val dosyalar = ddao.dosyalar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val durusmalar = ddao.durusmalar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val tahsilatlar = ddao.tahsilatlar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val gorevler = ddao.gorevler().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    /** Kanunlardaki madde numaraları; bağlantılar ve "maddeye git" bununla çalışır. */
    var dizin by mutableStateOf<Map<String, MaddeDizini>>(emptyMap())
    var hazir by mutableStateOf(false)
    var hata by mutableStateOf<String?>(null)
    var guncel by mutableStateOf<Surum?>(null)
    var durum by mutableStateOf<String?>(null)

    /** Kanunlar sekmesinde açık kanun ve maddeleri. */
    var kanunKod by mutableStateOf<String?>(null)
    var kanunMaddeleri by mutableStateOf<List<Madde>>(emptyList())
    /** Üstte açık madde: [maddeler] içinde [aktif] sırada; kapalıyken -1. Hangi sekmeden açılırsa açılsın kendi kanununu taşır. */
    var maddeler by mutableStateOf<List<Madde>>(emptyList())
    var aktif by mutableIntStateOf(-1)
    var punto by mutableIntStateOf(prefs.getInt("punto", 17))
    var tema by mutableIntStateOf(prefs.getInt("tema", 0))
    var ayarGoster by mutableStateOf(false)
    var bildirim by mutableStateOf<String?>(null)
    val masraflar = ddao.masraflar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val belgeler = ddao.belgeler().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notlar = ddao.notlar().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    /** Ana ekrandaki günün sözü ve bilgisi kartı. */
    var gunlukAcik by mutableStateOf(prefs.getBoolean("gunluk", true))
        private set
    fun gunlukAyarla(acik: Boolean) { gunlukAcik = acik; prefs.edit().putBoolean("gunluk", acik).apply() }
    fun gunlukKapat() {
        gunlukAyarla(false)
        viewModelScope.launch { if (snack.showSnackbar("Kart kapatıldı, Ayarlar'dan açabilirsiniz", "Geri al", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) gunlukAyarla(true) }
    }
    fun kaydetPunto() { prefs.edit().putInt("punto", punto).apply() }
    fun temaSec(i: Int) { tema = i; prefs.edit().putInt("tema", i).apply() }
    fun aramaSakla() {
        val a = aramaMetni.trim().replace('\n', ' ')
        if (a.length < 2) return
        sonAramalar = (listOf(a) + sonAramalar.filter { norm(it) != norm(a) }).take(8)
        prefs.edit().putString("sonAramalar", sonAramalar.joinToString("\n")).apply()
    }
    fun aramalariTemizle() { sonAramalar = emptyList(); prefs.edit().remove("sonAramalar").apply() }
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
        profil = Profil.coz(Profil.metni(getApplication()))
        bildirim = "Geri yüklendi: ${a.plan.yeni.ozet()}"
        null
    }

    /** Haftalık yedeğin durumu; Ayarlar'da ve sorun varsa ana ekranda görünür. */
    var otoYedek by mutableStateOf(OtoYedek.durum(app))
        private set
    /** Yer seçilene kadar bekleyen parola. */
    private var otoParola: String? = null
    fun otoYedekParola(p: String) { otoParola = p }
    fun otoYedekYer(uri: Uri?) {
        val p = otoParola; otoParola = null
        if (uri == null || p == null) { if (uri != null) bildirim = "Uygulama kapandığı için parola kayboldu, yeniden deneyin"; return }
        yedekIsi("İlk yedek yazılıyor…", "Otomatik yedek açılamadı") {
            OtoYedek.ac(getApplication(), uri, p)
            otoYedek = OtoYedek.durum(getApplication()); bildirim = "Otomatik yedek açıldı, ilk yedek yazıldı"; null
        }
    }
    fun otoYedekKapat() { OtoYedek.kapat(getApplication()); otoYedek = OtoYedek.durum(getApplication()) }
    fun otoYedekSimdi() = yedekIsi("Yedek yazılıyor…", "Yedek yazılamadı") {
        val oldu = OtoYedek.calistir(getApplication(), zorla = true)
        otoYedek = OtoYedek.durum(getApplication()); bildirim = if (oldu) "Yedek yazıldı" else null; null
    }

    /** Kanun metni ve oranların ayrı güncellemesi. [durum]: Ayarlar'da gösterilen söz. */
    var veriDurumu by mutableStateOf<String?>(null)
        private set
    fun veriBak(zorla: Boolean = false) = viewModelScope.launch {
        if (zorla) veriDurumu = "Bakılıyor…"
        val app = getApplication<Application>()
        try {
            Veri.yukle(app)
            val s = Veri.bak(app, zorla)
            if (zorla) veriDurumu = when { s.kanun -> "Yeni kanun metinleri indi. Uygulamayı kapatıp açınca görünür."; s.oran -> "Oranlar ve tutarlar yenilendi."; else -> "Kanunlar ve oranlar güncel." }
            else if (s.kanun) snack.showSnackbar("Yeni kanun metinleri indi, uygulama yeniden açılınca görünür")
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            if (e !is IOException) Hata.yaz(app, "Veri güncellemesi", e)
            if (zorla) veriDurumu = "Bakılamadı. İnternet bağlantınızı kontrol edip tekrar deneyin."
        }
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
    var guncelBildirim by mutableStateOf(GuncelBildirim.acik(app))
        private set
    fun guncelBildirimAyarla(acik: Boolean) { guncelBildirim = acik; GuncelBildirim.ayarla(getApplication(), acik) }
    /** Ana ekrandaki "yeni sürüm çıkınca haber verelim mi" kartı; bir kez cevaplanır. */
    var bildirimSor by mutableStateOf(GuncelBildirim.sorulsunMu(app))
        private set
    fun bildirimSoruldu(istiyor: Boolean) {
        bildirimSor = false; GuncelBildirim.soruldu(getApplication())
        if (!istiyor) guncelBildirimAyarla(false)
    }
    /** Ana ekran listesi başa kaydırılsın: güncelleme kartı en üsttedir. */
    var basaDon by mutableStateOf(false)
    fun adGizleAyarla(gizle: Boolean) { adGizle = gizle; Hatirlatma.adGizleAyarla(getApplication(), gizle) }

    /** Dosyayı bütün kayıtlarıyla siler. Kayıtlar tek işlemde gider, belge dosyaları ondan sonra silinir. */
    fun dosyaSil(d: Dosya) = viewModelScope.launch {
        val id = d.id
        taslaklar?.keys?.filter { it == "dosya|${d.kimlik}" || it.startsWith("dilekce|${d.kimlik}|") }?.forEach { taslakYaz(it, null) }
        val belge = ddao.dosyaBelgeleri(id)
        db.withTransaction {
            ddao.dosyaBelgeSil(id); ddao.dosyaMasrafSil(id); ddao.dosyaDurusmaSil(id); ddao.dosyaTahsilatSil(id); ddao.dosyaGorevSil(id); ddao.dosyaSil(id)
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

    var sekme by mutableIntStateOf(eskiYer.sekme)
    var dosyaSira by mutableStateOf(DosyaSira.entries.getOrElse(prefs.getInt("dosyaSira", 0)) { DosyaSira.YENI })
        private set
    fun dosyaSirala(s: DosyaSira) { dosyaSira = s; prefs.edit().putInt("dosyaSira", s.ordinal).apply() }
    /** Dosyalar sekmesinde açık dosya. */
    var dosyaId by mutableStateOf(eskiYer.dosya)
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
    /** Arama sekmesinde sonucu açılan ya da klavyeden onaylanan son sözler. Telefonda kalır, yedeğe girmez. */
    var sonAramalar by mutableStateOf(prefs.getString("sonAramalar", "")!!.split("\n").filter { it.isNotBlank() })
        private set
    var bulunanKanunlar by mutableStateOf<List<Kanun>>(emptyList())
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
            if (t.isNotEmpty() && t.length < 3) { kHata = "En az 3 harf yazın"; return }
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
        kararAramasi()?.let { a -> kOnbellek.remove(a.drop(1)); kOnbellek[a.drop(1)] = KararSayfalari(kSonuc, kToplam, kSayfa, kBitti) }
        while (kOnbellek.size > 5) kOnbellek.remove(kOnbellek.keys.first())
    }

    private class KararSayfalari(val sonuc: List<Karar>, val toplam: Int, val sayfa: Int, val bitti: Boolean)
    /** Son aramaların gelen sayfaları: geri dönülen arama yeniden sorulmadan görünür. */
    private val kOnbellek = LinkedHashMap<List<String>, KararSayfalari>()
    private fun kararAramasi(): List<String>? = if (kYapildi) listOf(kSorgu, kAranan, f.yaz()) else null

    private fun kararAramasinaDon(a: List<String>) {
        if (a.size != 3 || a == kararAramasi()) return
        kIs?.cancel()
        kSorgu = a[0]; f = Filtre.oku(a[2])
        val h = kOnbellek[a.drop(1)] ?: run { kararAra(a[1]); return }
        kYukleniyor = false; kHata = null; kYapildi = true; kAranan = a[1]
        kSonuc = h.sonuc; kToplam = h.toplam; kSayfa = h.sayfa; kBitti = h.bitti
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

    /** Açık maddenin ilgili kararları. @param kaydirma maddenin o anki satırı; geri tuşu oraya döner */
    fun ictihatAra(q: String, kaydirma: Int = 0) = nottanCik { gec(kaydirma) { { aktif = -1; kSorgu = q; sekme = Sekme.ICTIHAT; f = Filtre(); kararAra(q) } } }

    private var acikIs: Job? = null
    private var acikKunye: List<String>? = null
    /** Açık kararda sarıyla işaretlenecek kelimeler. Kaydedilen karar aramadan bağımsız açılır, işaretsizdir. */
    var acikVurgu by mutableStateOf<List<String>>(emptyList())

    fun kararAc(k: Karar) = gec(degistir = true) { { kararYukle(k) } }
    fun kayitAc(k: KararKayit) = gec(degistir = true) { { kayitYukle(k) } }

    private fun kararYukle(k: Karar) {
        acikIs?.cancel()
        acikKunye = listOf(k.id, k.daire, k.esas, k.karar, k.tarih, k.mahkeme, k.sonuc, k.tur)
        acikGoster = true; acik = null; acikHata = null; acikYukleniyor = true
        acikVurgu = aramaKokleri(kAranan)
        acikIs = viewModelScope.launch {
            try { acik = KararOnbellek.oku(getApplication(), k) ?: yargitayGetir(k).also { KararOnbellek.yaz(getApplication(), it) } } catch (e: CancellationException) { throw e } catch (e: Exception) { acikHata = "Karar metni alınamadı" }
            acikYukleniyor = false
        }
    }

    private fun kayitYukle(k: KararKayit) {
        acikIs?.cancel()
        acikKunye = listOf(k.id, k.daire, k.esas, k.karar, k.tarih, k.mahkeme, k.sonuc, k.tur)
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
        putString("yer", simdi().yaz())
        putStringArray("yol", yol.duraklar.map { it.yaz() }.toTypedArray())
        putString("arama", aramaMetni)
        putString("kSorgu", kSorgu); putString("filtre", f.yaz())
        if (kYapildi) putString("kAranan", kAranan)
    }

    private fun konumaDon() {
        eskiKonum.getString("kAranan")?.let { kararAra(it) }
        if (eskiYer != Yer(eskiYer.sekme)) don(eskiYer.copy(arama = null))
    }

    // ---------- Gezinme ----------

    private var yol by mutableStateOf(Yol(eskiKonum.getStringArray("yol").orEmpty().mapNotNull(Yer::oku)))
    private var gezIs: Job? = null
    /** Geniş ekranda liste ile metin yan yana durur. */
    var genis by mutableStateOf(false)

    /** Açılan maddenin kaydırma konumu; yalnız geri dönülen madde yarıdan açılır. */
    var acilisYeri = 0
        private set

    private fun simdi(kaydirma: Int = 0): Yer {
        val m = maddeler.getOrNull(aktif)
        return Yer(
            sekme, kanunKod, m?.kanunKodu, m?.maddeNo, if (m == null) 0 else kaydirma, if (m == null) emptyList() else okuVurgu,
            dosyaId, acikKunye.takeIf { acikGoster }, kararAramasi(),
        )
    }

    private suspend fun maddeleri(kod: String): List<Madde> = when (kod) {
        kanunMaddeleri.firstOrNull()?.kanunKodu -> kanunMaddeleri
        maddeler.firstOrNull()?.kanunKodu -> maddeler
        else -> kanunlar.await().kanun(kod)
    }

    /**
     * Yeni bir yere geçer; bulunulan yer yola eklenir. Süren geçiş bırakılır.
     * @param hazirla gereken metni okur ve geçişi yapan işi verir; gidilecek yer yoksa null
     * @param degistir geniş ekranda listeden başka bir şey seçildi: yandaki metin değişir, yol uzamaz
     */
    private fun gec(kaydirma: Int = 0, degistir: Boolean = false, hazirla: suspend () -> (() -> Unit)?) {
        gezIs?.cancel()
        gezIs = viewModelScope.launch {
            val uygula = hazirla() ?: return@launch
            if (!(degistir && genis && (aktif >= 0 || acikGoster || (sekme == Sekme.DOSYALAR && dosyaId != null)))) yol = yol.ekle(simdi(kaydirma))
            uygula()
        }
    }

    /** Geniş ekranda listeye dokunulurken yanda kaydedilmemiş not olabilir. */
    private fun nottanGec(degistir: Boolean = false, hazirla: suspend () -> (() -> Unit)?) = nottanCik { gec(degistir = degistir, hazirla = hazirla) }

    val geriVar: Boolean get() = !yol.bos || sekme != Sekme.KANUNLAR || kanunKod != null || aktif >= 0 || acikGoster

    /** Bir önceki yere döner. Yol boşsa üstteki kapanır, o da yoksa ana ekrana gidilir. */
    fun geri() = nottanCik {
        val (y, kalan) = yol.geri() ?: (when {
            acikGoster -> simdi().copy(karar = null)
            aktif >= 0 -> simdi().copy(maddeKod = null, madde = null, vurgu = emptyList())
            else -> Yer()
        } to yol)
        yol = kalan
        don(y)
    }

    private fun don(y: Yer) {
        gezIs?.cancel()
        gezIs = viewModelScope.launch {
            val okunan = y.maddeKod?.let { maddeleri(it) }
            if (y.kanun != kanunKod) { kanunMaddeleri = y.kanun?.let { maddeleri(it) }.orEmpty(); kanunKod = y.kanun }
            sekme = y.sekme; dosyaId = y.dosya
            if (okunan != null) { maddeler = okunan; okuVurgu = y.vurgu; acilisYeri = y.kaydirma }
            aktif = if (okunan == null) -1 else dizin[y.maddeKod]?.bul(y.madde.orEmpty()) ?: -1
            if (y.sekme == Sekme.ICTIHAT) y.arama?.let(::kararAramasinaDon)
            val k = y.karar
            if (k == null) { if (acikGoster) kararKapat() }
            else if (k.size == 8 && !(acikGoster && k == acikKunye)) {
                val kayitli = dao.kararBasliklari().firstOrNull { it.id == k[0] }
                if (kayitli != null) kayitYukle(kayitli) else kararYukle(Karar(k[0], k[1], k[2], k[3], k[4], k[5], k[6], k[7], ""))
            }
        }
    }

    /** Alt menüden geçiş. Açık sekmeye yeniden basılınca sekmenin başına dönülür. */
    fun sekmeSec(i: Int) = nottanCik {
        gezIs?.cancel()
        yol = yol.sekmeye(i, simdi())
        aktif = -1
        if (acikGoster) kararKapat()
        if (i == sekme && i == Sekme.KANUNLAR) kanunKod = null
        if (i == Sekme.DOSYALAR) dosyaId = null
        sureDosya = null
        sekme = i
    }

    /** Yolu silip doğrudan bir yere gider (bildirimden açılış). */
    fun yereGit(y: Yer) = nottanCik { yol = Yol(); don(y) }

    fun dosyaAc(id: Long) = gec(degistir = true) { { dosyaId = id } }

    /** Bildirime dokunuldu: dosyadaki kaydın hatırlatması dosyasını, süre hatırlatması hesap ekranını, yeni sürüm ana ekrandaki kartı açar. */
    fun bildirimdenAc(anahtar: String) {
        if (anahtar == Ozel.ANAHTAR) { ayarGoster = false; Ozel.ac(getApplication()) }
        else if (anahtar == GuncelBildirim.ANAHTAR) { ayarGoster = false; yereGit(Yer()); guncelBak(basaDon = true) }
        else if (anahtar.startsWith(Hatirlatma.SURE)) yereGit(Yer(Sekme.HESAP))
        else if (anahtar.startsWith(Hatirlatma.DURUSMA) || anahtar.startsWith(Hatirlatma.GOREV)) viewModelScope.launch {
            val id = anahtar.substringAfter(':').toLongOrNull()
            val dosya = if (anahtar.startsWith(Hatirlatma.GOREV)) ddao.gorevListe().firstOrNull { it.id == id }?.dosyaId else ddao.durusmaListe().firstOrNull { it.id == id }?.dosyaId
            yereGit(Yer(Sekme.DOSYALAR, dosya = dosya))
        }
    }

    /** Ana ekrandaki kısayol: Dosyalar açılınca şablon listesi de açılır. */
    var sablonIstendi by mutableStateOf(false)
    fun dilekceYaz() { sekmeSec(Sekme.DOSYALAR); sablonIstendi = true }

    /** Süre ekranı bu dosya için açıldı: hesaplanan süre ona kaydedilir. Menüden açılınca boştur. */
    var sureDosya by mutableStateOf<Long?>(null)
    var profil by mutableStateOf(Profil.coz(Profil.metni(app)))
        private set
    fun profilKaydet(p: Profil) { profil = p; Profil.kaydet(getApplication(), p.yaz()); viewModelScope.launch { runCatching { Yedek.otoYaz(getApplication()) } } }

    /** Metni Word belgesi olarak dosyanın belgelerine ekler. */
    fun belgeYaz(d: Dosya, ad: String, metin: String, dilekce: Boolean) = viewModelScope.launch {
        val simdi = System.currentTimeMillis()
        val dn = "${simdi}_word.docx"
        try { withContext(Dispatchers.IO) { java.io.File(belgeKlasor(getApplication()), dn).writeBytes(wordBelgesi(metin, dilekce)) } }
        catch (e: IOException) { Hata.yaz(getApplication(), "Belge yazılırken", e); snack.showSnackbar("Belge eklenemedi. Telefonda yer kalmamış olabilir."); return@launch }
        ddao.belgeEkle(Belge(dosyaId = d.id, ad = "$ad.docx", dosyaAdi = dn, zaman = simdi))
        if (sekme == Sekme.DOSYALAR && dosyaId == d.id) snack.showSnackbar("Belgelere eklendi")
        else if (snack.showSnackbar("${d.muvekkil} dosyasına eklendi", "Dosyayı aç", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) nottanCik { gec { { sekme = Sekme.DOSYALAR; dosyaId = d.id } } }
    }

    /** Dilekçeye eklenecek madde; yoksa null. */
    suspend fun maddeBul(kod: String, no: String): Madde? = dizin[kod]?.ara(no)?.takeIf { it >= 0 }?.let { maddeleri(kod).getOrNull(it) }

    fun sureHesapla(dosya: Long) { sekmeSec(Sekme.HESAP); sureDosya = dosya }

    /** Hesaplanan süreyi dosyanın işlerine ekler; "Dosyayı aç" ile dosyaya gidilir. */
    fun sureKaydet(g: Gorev, mesaj: String) = viewModelScope.launch {
        ddao.gorevKaydet(g)
        if (snack.showSnackbar(mesaj, "Dosyayı aç", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) nottanCik { gec { { sekme = Sekme.DOSYALAR; dosyaId = g.dosyaId } } }
    }

    fun kanunAc(kod: String) = nottanGec { val l = maddeleri(kod); { kanunMaddeleri = l; kanunKod = kod; aktif = -1; sekme = Sekme.KANUNLAR } }

    /** Kanunlar sekmesindeki listeden madde seçildi. */
    fun listedenAc(i: Int) = nottanGec(degistir = true) { { okuVurgu = emptyList(); acilisYeri = 0; maddeler = kanunMaddeleri; aktif = i } }

    fun maddeAc(kod: String, no: String, vurgula: Boolean = false) = nottanCik { maddeyeGec(kod, no, if (vurgula) vurgu else emptyList(), degistir = true) }

    /** Açık maddenin metnindeki atıfa dokunuldu. @param yer o anki kaydırma konumu */
    fun atifAc(kod: String, no: String, yer: Int) = nottanCik { maddeyeGec(kod, no, emptyList(), yer) }

    private fun maddeyeGec(kod: String, no: String, isaret: List<String>, kaydirma: Int = 0, degistir: Boolean = false) = gec(kaydirma, degistir) {
        val l = maddeleri(kod)
        val i = dizin[kod]?.ara(no) ?: -1
        if (i < 0) null else ({ okuVurgu = isaret; acilisYeri = 0; maddeler = l; aktif = i })
    }

    /** Önceki ve sonraki madde, "maddeye git": yol uzamaz, geri tuşu listeye döner. */
    fun maddeSec(i: Int) = nottanCik { acilisYeri = 0; aktif = i }

    // ---------- Açılış ----------

    init {
        durumu.setSavedStateProvider("konum") { konum() }
        Hatirlatma.yenidenKur(app)
        // Duruşma, iş ya da dosya her değiştiğinde hatırlatmalar kayıtlarla eşitlenir.
        viewModelScope.launch {
            combine(ddao.durusmalar(), ddao.dosyalar(), ddao.gorevler()) { u, d, g -> Triple(u, d, g) }.collect { (u, d, g) -> Hatirlatma.esitle(app, u, d, g) }
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Yedek.geciciSil(app) } // yarım kalmış geri yüklemenin açılmış belgeleri
            otoGelen = runCatching { Yedek.otoIceriAl(app) }.getOrNull()
            profil = Profil.coz(Profil.metni(app))
            taslakOku()
            launch { runCatching { artikSil(app, ddao) } }
            // Google yedeğine giren kopya, kayıtlar değiştikçe yenilenir. Dilekçe yazılırken her harfte değil, ara verilince.
            merge(
                dosyalar, durusmalar, gorevler, tahsilatlar, masraflar, notlar, favoriler, kayitlar, Hatirlatma.degisim,
                snapshotFlow { taslaklar }.filterNotNull().drop(1).debounce(5_000),
            ).collectLatest {
                delay(500)
                try { Yedek.otoYaz(app) } catch (e: CancellationException) { throw e } catch (e: Exception) { Hata.yaz(app, "Google kopyası yazılırken", e) }
            }
        }
        lookupYukle()
        guncelBak()
        GuncelBildirim.kur(app)
        veriBak()
        OtoYedek.kur(app)
        viewModelScope.launch { delay(20_000); if (OtoYedek.durum(app).acik) { OtoYedek.calistir(app); otoYedek = OtoYedek.durum(app) } }
        viewModelScope.launch { Ozel.basla(app) }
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
            launch(Dispatchers.Default) { Cumle.maddeler("kira artisi") } // ilk cümle aramasında bekletmesin
            Log.i("AvMizgin", "SURE arama ${SystemClock.elapsedRealtime() - bas} ms")
            if (aramaMetni.isNotBlank()) ara(aramaMetni)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Hata.yaz(getApplication(), "Kanunlar yüklenirken", e)
            hata = "Telefonda boş yer kalmamış olabilir. Biraz yer açıp tekrar deneyin."
        }
    }

    /** Yeni sürüm varsa ana ekrandaki kart çıkar. */
    private fun guncelBak(basaDon: Boolean = false) = viewModelScope.launch {
        runCatching { yeniSurumVarMi() }.getOrNull()?.let { guncel = it; GuncelBildirim.kaldir(getApplication()) }
        if (basaDon) this@VM.basaDon = true
    }

    fun guncelle() = viewModelScope.launch {
        val s = guncel ?: return@launch
        durum = "İndiriliyor %0"
        runCatching { indirVeKur(getApplication(), s) { durum = "İndiriliyor %$it" } }
            .onSuccess { durum = null }
            .onFailure {
                if (it !is IOException && it.message !in setOf("izin", "bozuk")) Hata.yaz(getApplication(), "Güncelleme", it)
                durum = when (it.message) {
                    "izin" -> "İzin verip yeniden dokunun"
                    "bozuk" -> "İnen dosya doğrulanamadı, kurulmadı. Tekrar deneyin"
                    else -> "İndirme hatası"
                }
            }
    }

    fun ara(s: String) = viewModelScope.launch {
        aramaMetni = s
        val ix = indeks
        if (s.isBlank() || ix == null) {
            sonuc = emptyList(); oneri = null; ilgili = emptyList(); vurgu = emptyList(); bulunanKanunlar = emptyList(); return@launch
        }
        val p = withContext(Dispatchers.Default) { ix.ara(s) }
        if (aramaMetni == s) { sonuc = p.sonuc; oneri = p.oneri; ilgili = p.ilgili; vurgu = p.vurgu; bulunanKanunlar = p.kanunlar.mapNotNull(::kanunBul) }
    }

    fun favoriDegistir(m: Madde, favori: Boolean) = viewModelScope.launch {
        if (favori) dao.favoriSil(m.kanunKodu, m.maddeNo)
        else dao.favoriEkle(Favori(m.kanunKodu, m.maddeNo, m.baslik, System.currentTimeMillis()))
    }
}
