package com.umutyasa.avmizgin

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeNoException
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * Sanal telefonda gerçek uygulamayı dolaşır, her ekranın görüntüsünü alır.
 * Görüntüler uygulamanın dış klasöründe "ekranlar" altına yazılır; tools/test/ekran.sh bilgisayara çeker.
 */
@RunWith(AndroidJUnit4::class)
class EkranTesti {
    @get:Rule val r = createAndroidComposeRule<MainActivity>()

    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val arg = InstrumentationRegistry.getArguments()
    private val dd = AppDb.get(ctx).dosyaDao()
    private lateinit var vm: VM

    @Before fun hazirla() {
        runBlocking {
            dd.dosyalar().first().forEach { dd.dosyaSil(it.id) }
            dd.durusmalar().first().forEach { dd.durusmaSil(it.id) }
            dd.tahsilatlar().first().forEach { dd.tahsilatSil(it.id) }
            dd.masraflar().first().forEach { dd.masrafSil(it.id) }
            dd.belgeler().first().forEach { dd.belgeSil(it.id) }
            dd.notlar().first().forEach { dd.notSil(it.kod, it.no) }
        }
        r.runOnUiThread { vm = ViewModelProvider(r.activity)[VM::class.java] }
        assertTrue("açılış penceresi görünmeli", vm.acilis)
        r.runOnUiThread { vm.acilis = false; vm.sekme = 0 }
        // İlk açılışta bütün kanunlar yüklenir; yavaş sanal telefonda dakikalar sürebilir.
        r.waitUntil(300_000) { vm.indeksHazir || vm.hata != null }
        assertEquals(null, vm.hata)
    }

    private fun ui(f: () -> Unit) { r.runOnUiThread(f); r.waitForIdle() }
    private fun gorunur(metin: String) = r.onAllNodesWithText(metin, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun bekle(metin: String) = r.waitUntil(15_000) { gorunur(metin) }
    private fun tikla(metin: String) = r.onAllNodesWithText(metin).onFirst().performClick()

    private fun cek(ad: String) {
        r.waitForIdle()
        SystemClock.sleep(500)
        val b = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val d = File(ctx.getExternalFilesDir(null), "ekranlar").apply { mkdirs() }
        File(d, "${arg.getString("on") ?: "acik"}_$ad.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }

    private fun ms(gunSonra: Long, saat: Int = 10) =
        LocalDate.now().plusDays(gunSonra).atTime(saat, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun ornekDosya(): Long = runBlocking {
        val id = dd.dosyaKaydet(Dosya(muvekkil = "Ayşe Yılmaz", karsiTaraf = "Örnek Ltd. Şti.", mahkeme = "Ankara 5. İcra Müdürlüğü", esas = "2026/1234", konu = "İşçilik alacağı", ucret = 45_000.5, notlar = "Islah için süre verildi"))
        dd.durusmaEkle(Durusma(dosyaId = id, zaman = ms(12), aciklama = "Tanık dinleme"))
        dd.tahsilatEkle(Tahsilat(dosyaId = id, tutar = 12_500.75, zaman = ms(-20), aciklama = "1. taksit"))
        dd.masrafEkle(Masraf(dosyaId = id, tutar = 1_850.0, zaman = ms(-15), aciklama = "Harç"))
        val f = File(belgeKlasor(ctx), "ornek.txt").apply { writeText("örnek") }
        dd.belgeEkle(Belge(dosyaId = id, ad = "Vekâletname.pdf", dosyaAdi = f.name, zaman = ms(-10)))
        val b = dd.dosyaKaydet(Dosya(muvekkil = "Mehmet Demir", mahkeme = "İzmir 2. Aile Mahkemesi", esas = "2026/77", ucret = 30_000.0))
        dd.tahsilatEkle(Tahsilat(dosyaId = b, tutar = 30_000.0, zaman = ms(-3)))
        id
    }

    private val ornekKarar = Karar("k1", "12. Hukuk Dairesi", "2024/1234", "2025/567", "05.02.2025", "Ankara 5. İcra Hukuk Mahkemesi", "BOZMA", "İcra takibine itiraz", "Alacaklının ${VURGU_AC}kira${VURGU_KAPA} alacağına ilişkin takibinde")

    // ---------- Bütün ekranların görüntüsü ----------

    /** Bir ekran açılmasa da ötekiler denensin; hepsi birlikte bildirilir. */
    private val hatalar = mutableListOf<String>()
    private fun ekran(ad: String, f: () -> Unit) {
        try { f(); cek(ad) } catch (e: Throwable) { hatalar += "$ad: ${e.toString().take(300)}"; cek("HATA_$ad") }
    }

    @Test fun ekranlar() {
        ornekDosya()
        runBlocking { dd.notKaydet(MaddeNot("TMK", "166", "Kusur dağılımına dikkat", 1, 1)) }
        ekran("01_acilis") { ui { vm.acilis = true } }
        ekran("02_ana_ekran") { ui { vm.acilis = false } }
        ekran("03_kanun") { ui { vm.kanunAc("TBK") }; bekle("Kanun No. 6098"); geri() }
        ekran("03_kanun_5510") { ui { vm.kanunAc("SGK") }; bekle("Ek ve geçici maddeler bu sürümde eksik") }
        ekran("04_madde") { ui { vm.maddeAc("TMK", "166") }; bekle("Madde 166") }
        ekran("05_eksik_madde") { ui { vm.maddeAc("SGK", "Geçici 6") }; bekle("Bu maddenin metni eksik") }
        ekran("06_ara") { ui { vm.geri(); vm.kanunKod = null; vm.sekme = 1 }; bekle("Sık arananlar") }
        ekran("07_ara_sonuc") { ui { vm.ara("tck 81") }; bekle("Madde 81") }
        ekran("08_ictihat") {
            ui {
                vm.sekme = 2
                vm.kSorgu = "kira"; vm.kYapildi = true; vm.kAranan = "kira"
                vm.kararEkle(listOf(ornekKarar, ornekKarar.copy(id = "k2", sonuc = "ONAMA", snippet = "Tahliye istemli ${VURGU_AC}kira${VURGU_KAPA} davasında")), 57, 0)
            }
            bekle("57 sonuç")
        }
        ekran("09_yil") { tikla("📅 Yıl"); bekle("Karar yılı") }
        geriTusu()
        ekran("10_karar") {
            r.waitUntil(10_000) { !gorunur("Karar yılı") }
            ui { vm.kayitAc(KararKayit("k1", "12. Hukuk Dairesi", "2024/1234", "2025/567", "05.02.2025", "Ankara 5. İcra Hukuk Mahkemesi", "BOZMA", "İtiraz", "MAHKEMESİ: İcra Hukuk Mahkemesi\n\nTaraflar arasındaki kira alacağı davasında verilen karar incelendi. ".repeat(6), 1)) }
            bekle("2024/1234 E.")
        }
        ekran("11_sure") { ui { vm.kararKapat(); vm.sekme = 4 }; bekle("Süre Hesaplama") }
        ekran("12_faiz") { tikla("Faiz hesabı"); bekle("Basit faiz hesabı") }
        ekran("13_dosyalar") { ui { vm.sekme = 5 }; bekle("Dosyalarım") }
        ekran("14_dosya") { tikla("Ayşe Yılmaz"); bekle("KALAN BAKİYE") }
        ekran("15_dosya_alt") { r.onNodeWithText("📅 Duruşmalar").performScrollTo() }
        ekran("16_dilekce_turu") { r.onNodeWithText("📄 Dilekçe hazırla").performScrollTo().performClick(); bekle("Dilekçe türü") }
        ekran("17_dilekce") { tikla("Ödeme emrine itiraz (icra)"); bekle("ANKARA 5. İCRA MÜDÜRLÜĞÜ'NE") }
        ekran("18_dosya_formu") { geri(); r.onNodeWithContentDescription("Düzenle").performScrollTo().performClick(); bekle("Dosyayı düzenle") }
        ekran("19_favoriler") { tikla("Vazgeç"); ui { vm.sekme = 3 }; bekle("Favoriler") }
        ekran("20_ayarlar") { ui { vm.sekme = 0; vm.ayarGoster = true }; bekle("Yedekleme") }
        assertEquals("", hatalar.joinToString("\n"))
    }

    private fun geri() = ui { r.activity.onBackPressedDispatcher.onBackPressed() }
    /** Telefonun gerçek geri tuşu; açılır pencereler yalnız bunu görür. */
    private fun geriTusu() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        r.waitForIdle()
    }

    // ---------- Süre ve faiz ekranları ----------

    @Test fun sure_adli_tatil_sorusu() {
        ui { r.activity.setContent { AvTema(1) { SureEkrani(vm, LocalDate.of(2027, 7, 12)) } } }
        bekle("EN ERKEN TARİH")
        r.onNodeWithText("26 Temmuz 2027, Pazartesi").performScrollTo().assertIsDisplayed()
        cek("30_sure_soru")
        r.onNodeWithText("Genel dava").performScrollTo().performClick()
        r.onNodeWithText("7 Eylül 2027, Salı").performScrollTo().assertIsDisplayed()
        assertFalse(gorunur("EN ERKEN TARİH"))
        cek("31_sure_uzar")
        r.onNodeWithText("Adli tatilde de görülen iş").performScrollTo().performClick()
        r.onNodeWithText("26 Temmuz 2027, Pazartesi").performScrollTo().assertIsDisplayed()
        // Ceza istinafı: soru yok, 3 Eylül
        r.onAllNodesWithText("İstinaf başvurusu")[1].performScrollTo().performClick()
        r.onNodeWithText("3 Eylül 2027, Cuma").performScrollTo().assertIsDisplayed()
        assertFalse(gorunur("Son gün adli tatile rastlıyor") && gorunur("Dava hangisi?"))
        cek("32_sure_ceza")
    }

    @Test fun faiz_yeni_yilda_uyarir() {
        ui { r.activity.setContent { AvTema(1) { FaizEkrani(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 2, 1)) } } }
        r.onNodeWithText("Anapara (₺)").performTextInput("100000,50")
        bekle("= 100.000,50 ₺"); bekle("sonrasının oranı uygulamada yok"); bekle("İŞLEMİŞ FAİZ (EKSİK)")
        cek("33_faiz_uyari")
        r.onNodeWithText("Yeni yıllık oran (%)").performScrollTo().performTextInput("29,4")
        r.waitUntil(5_000) { !gorunur("(EKSİK)") }
        cek("34_faiz_tamam")
    }

    // ---------- Davranışlar ----------

    @Test fun sonraki_madde_bastan_acilir() {
        ui { vm.maddeAc("TMK", "166") }; bekle("Madde 166")
        r.onNodeWithText("📝 Notum").performScrollTo()
        r.onNodeWithContentDescription("Sonraki madde").performClick()
        r.onNodeWithText("Madde 167").assertIsDisplayed()
    }

    @Test fun favorilerde_geri_tusu_uygulamayi_kapatmaz() {
        ui { vm.sekme = 3 }; bekle("Favoriler")
        geri()
        assertEquals(0, vm.sekme)
        assertFalse(r.activity.isFinishing)
        ui { vm.sekme = 3 }
        r.onNodeWithContentDescription("Geri").performClick()
        assertEquals(0, vm.sekme)
    }

    @Test fun kuruslu_odeme_silme_onayi_ve_geri_alma() {
        val id = runBlocking { dd.dosyaKaydet(Dosya(muvekkil = "Kuruş Testi", ucret = 5_000.0)) }
        ui { vm.sekme = 5 }; bekle("Kuruş Testi"); tikla("Kuruş Testi"); bekle("KALAN BAKİYE")
        r.onAllNodesWithText("Ekle")[0].performScrollTo().performClick(); bekle("Ödeme ekle")
        r.onNodeWithText("Tutar (₺)").performTextInput("1500,50"); bekle("= 1.500,50 ₺"); cek("35_odeme")
        r.onAllNodesWithText("Ekle").onLast().performClick()
        r.waitUntil(5_000) { runBlocking { dd.tahsilatlar().first() }.singleOrNull()?.tutar == 1500.5 }
        bekle("3.499,50 ₺")
        r.onAllNodesWithContentDescription("Sil").onLast().performScrollTo().performClick(); bekle("Ödeme silinsin mi?"); cek("36_silme_onayi")
        assertEquals(1, runBlocking { dd.tahsilatlar().first() }.size)
        r.onAllNodesWithText("Sil").onLast().performClick()
        bekle("Geri al"); cek("37_geri_al")
        r.waitUntil(5_000) { runBlocking { dd.tahsilatlar().first() }.isEmpty() }
        tikla("Geri al")
        r.waitUntil(5_000) { runBlocking { dd.tahsilatlar().first() }.singleOrNull()?.tutar == 1500.5 }
        assertEquals(id, runBlocking { dd.tahsilatlar().first() }.single().dosyaId)
    }

    @Test fun tekrar_eden_karar_uygulamayi_kapatmaz() {
        ui {
            vm.sekme = 2; vm.kYapildi = true; vm.kAranan = "kira"
            vm.kararEkle(List(20) { ornekKarar.copy(id = "a$it") }, 45, 0)
            vm.kararEkle(List(20) { ornekKarar.copy(id = "a${it + 15}") }, 45, 1)
        }
        bekle("45 sonuç")
        assertEquals(35, vm.kSonuc.size)
        assertFalse(vm.kBitti)
        ui { vm.kararEkle(List(5) { ornekKarar.copy(id = "b$it") }, 45, 2) }
        assertTrue(vm.kBitti)
        r.onNode(hasScrollToIndexAction()).performScrollToIndex(38)
        assertFalse(gorunur("Daha fazla göster"))
    }

    /** Yargıtay servisine gerçekten bağlanır. Servise ulaşılamazsa atlanır, sürümü durdurmaz. */
    @Test fun canli_yargitay_aramasi() {
        val soru = "kira tespiti"
        val (liste, toplam) = try {
            runBlocking { yargitayAra(soru, 0, Filtre()) }
        } catch (e: java.io.IOException) {
            println("CANLI ARAMA ATLANDI: $e"); assumeNoException(e); return
        }
        println("CANLI ARAMA: $toplam sonuç, ilk sayfa ${liste.size}")
        assertTrue("toplam $toplam", toplam > 100)
        assertEquals(KARAR_SAYFASI, liste.size)
        assertTrue("özetlerde sarı işaret yok", liste.any { VURGU_AC in it.snippet })
        assertTrue("özette etiket kaldı", liste.none { '<' in it.snippet })
        val k = liste.first()
        val (kunyeyle, _) = runBlocking { yargitayAra("${k.daire} ${k.esas} E. ${k.karar} K.", 0, Filtre()) }
        assertTrue("${k.daire} ${k.esas} E. künyesiyle bulunamadı", kunyeyle.any { it.id == k.id })

        ui { vm.sekme = 2; vm.kSorgu = soru; vm.kararAra(soru) }
        r.waitUntil(40_000) { vm.kSonuc.isNotEmpty() || vm.kHata != null }
        cek("41_canli_arama")
        ui { vm.kararAra(soru, true) }
        r.waitUntil(40_000) { !vm.kYukleniyor }
        assertTrue("ikinci sayfa gelmedi", vm.kSonuc.size > KARAR_SAYFASI)
        ui { vm.kararAc(vm.kSonuc.first()) }
        r.waitUntil(40_000) { !vm.acikYukleniyor }
        assertTrue("karar metni boş", (vm.acik?.metin?.length ?: 0) > 200)
        cek("42_canli_karar")
        ui { vm.kararKapat() }
    }

    @Test fun acilis_penceresi_kendi_actigi_ekrandan_donunce_cikmaz() {
        val s = r.activityRule.scenario
        s.moveToState(Lifecycle.State.CREATED); s.moveToState(Lifecycle.State.RESUMED)
        assertTrue("çıkıp girince açılmalı", vm.acilis)
        ui { vm.acilis = false }
        s.onActivity { it.startActivity(Intent(Settings.ACTION_SETTINGS)) }
        SystemClock.sleep(3000)
        geriTusu()
        r.waitUntil(15_000) { r.activityRule.scenario.state == Lifecycle.State.RESUMED }
        assertFalse("kamera ve dosya seçiciden dönünce açılmamalı", vm.acilis)
        s.recreate()
        r.waitForIdle()
        assertFalse("ekran dönünce açılmamalı", vm.acilis)
    }

    @Test fun durusma_hatirlatmasi_dosyayi_izler() {
        val id = ornekDosya()
        fun durusmalar() = Hatirlatma.liste(ctx).filter { it.durusma }
        r.waitUntil(10_000) { durusmalar().size == 1 }
        assertTrue(durusmalar().single().metin, durusmalar().single().metin == "Yarın duruşma: Ayşe Yılmaz")
        val d = runBlocking { dd.dosyalar().first().first { it.id == id } }
        runBlocking { dd.dosyaKaydet(d.copy(kapali = true)) }
        r.waitUntil(10_000) { durusmalar().isEmpty() }
        runBlocking { dd.dosyaKaydet(d) }
        r.waitUntil(10_000) { durusmalar().size == 1 }
        val u = runBlocking { dd.durusmalar().first().single() }
        runBlocking { dd.durusmaSil(u.id) }
        r.waitUntil(10_000) { durusmalar().isEmpty() }
        runBlocking { dd.durusmaEkle(u) }
        r.waitUntil(10_000) { durusmalar().size == 1 }
        ui { vm.dosyaSil(id) }
        r.waitUntil(10_000) { durusmalar().isEmpty() && runBlocking { dd.belgeler().first() }.isEmpty() }
        r.waitUntil(10_000) { !File(belgeKlasor(ctx), "ornek.txt").exists() }
    }

    // Sürüm 44 yalnız dört alan yazıyordu: zaman, kod, metin, tarih.
    @Test fun eski_hesapla_kurulan_hatirlatma_ana_ekranda_uyarir() {
        val uyari = "1 hatırlatma eski kurallarla kurulmuş"
        val ms = System.currentTimeMillis() + 5 * 86_400_000L
        ctx.getSharedPreferences("hatirlatma", Context.MODE_PRIVATE).edit()
            .putStringSet("liste", setOf("$ms\u0001101\u0001Yarın son gün: İstinaf başvurusu\u00015 Ocak")).commit()
        ui { vm.sekme = 5 }; ui { vm.sekme = 0 }
        bekle(uyari); cek("40_eski_hatirlatma")
        tikla("Hesap ekranını aç"); bekle("Süre Hesaplama")
        r.onNodeWithContentDescription("Hatırlatmayı sil").performScrollTo().performClick()
        ui { vm.sekme = 0 }
        r.waitUntil(5_000) { !gorunur(uyari) }
    }

    @Test fun yedek_dolu_telefona_yazmaz_bos_telefona_yukler() {
        ornekDosya()
        val f = File(ctx.cacheDir, "yedek.json")
        f.writeText("x".repeat(50_000)) // var olan uzun dosyanın üzerine yazma
        ui { vm.yedekYaz(Uri.fromFile(f)) }
        r.waitUntil(10_000) { vm.bildirim?.startsWith("Yedek kaydedildi: 2 dosya, 1 duruşma, 2 ödeme, 1 masraf") == true }
        val once = runBlocking { dd.dosyalar().first() to dd.tahsilatlar().first() }
        ui { vm.yedekOku(Uri.fromFile(f)) }
        r.waitUntil(10_000) { vm.bildirim?.contains("Bu telefonda kayıtlı dosya var") == true }
        assertEquals(once, runBlocking { dd.dosyalar().first() to dd.tahsilatlar().first() })
        once.first.forEach { ui { vm.dosyaSil(it.id) } }
        r.waitUntil(10_000) { runBlocking { dd.dosyaKaydiSayisi() } == 0 }
        val yabanci = File(ctx.cacheDir, "yabanci.json").apply { writeText("{\"a\":1}") }
        ui { vm.yedekOku(Uri.fromFile(yabanci)) }
        r.waitUntil(10_000) { vm.bildirim?.contains("yedeği değil") == true }
        ui { vm.yedekOku(Uri.fromFile(f)) }
        r.waitUntil(10_000) { vm.bildirim?.startsWith("Yedek yüklendi: 2 dosya, 1 duruşma, 2 ödeme, 1 masraf") == true }
        assertEquals(once, runBlocking { dd.dosyalar().first() to dd.tahsilatlar().first() })
        // Yarım kalan yedek hiçbir kaydı değiştirmez
        runBlocking { dd.dosyalar().first() }.forEach { ui { vm.dosyaSil(it.id) } }
        r.waitUntil(10_000) { runBlocking { dd.dosyaKaydiSayisi() } == 0 }
        val bozuk = File(ctx.cacheDir, "bozuk.json").apply { writeText(f.readText().replaceFirst("\"zaman\"", "\"zmn\"")) }
        ui { vm.yedekOku(Uri.fromFile(bozuk)) }
        r.waitUntil(10_000) { vm.bildirim?.contains("hiçbir şey değişmedi") == true }
        assertEquals(0, runBlocking { dd.dosyaKaydiSayisi() })
    }

    @Test fun kanun_yuklemesi_ekrani_dondurmaz() {
        ctx.getSharedPreferences("veri", Context.MODE_PRIVATE).edit().putInt("surum", 0).commit()
        var enUzun = 0L
        var bitti = false
        ui {
            val h = Handler(Looper.getMainLooper())
            var son = SystemClock.uptimeMillis()
            h.post(object : Runnable {
                override fun run() {
                    val s = SystemClock.uptimeMillis()
                    enUzun = maxOf(enUzun, s - son); son = s
                    if (!bitti) h.postDelayed(this, 16)
                }
            })
            r.activity.lifecycleScope.launch { ilkYukleme(ctx, AppDb.get(ctx).dao()); bitti = true }
        }
        r.waitUntil(300_000) { bitti }
        println("en uzun duraklama: $enUzun ms")
        assertTrue("ekran $enUzun ms durdu", enUzun < 1500)
    }

    // tools/test/ekran.sh bu testi bildirimleri kapatarak ayrıca çalıştırır.
    @Test fun bildirim_kapaliyken_soyler() {
        assumeTrue(arg.getString("bildirim") == "kapali")
        assertFalse(Hatirlatma.izinVar(ctx))
        ui { vm.sekme = 4 }; bekle("Süre Hesaplama")
        r.onNodeWithText("Hatırlat").performScrollTo().performClick()
        if (Build.VERSION.SDK_INT >= 33) izinPenceresi("permission_deny_button")
        bekle("Bildirimler kapalı"); cek("38_bildirim_kapali")
        if (Build.VERSION.SDK_INT < 33) return
        tikla("Sonra")
        r.onNodeWithText("Hatırlat").performScrollTo().performClick()
        izinPenceresi("permission_allow_button")
        r.waitUntil(10_000) { Hatirlatma.izinVar(ctx) }
        r.waitForIdle()
        assertFalse(gorunur("Bildirimler kapalı"))
        cek("39_bildirim_acildi")
    }

    /** Android 13 ve üstünün izin penceresindeki düğmeye basar. */
    private fun izinPenceresi(dugme: String) {
        val ua = InstrumentationRegistry.getInstrumentation().uiAutomation
        ua.serviceInfo = ua.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS }
        fun bul(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (n == null || n.viewIdResourceName?.endsWith(dugme) == true) return n
            for (i in 0 until n.childCount) bul(n.getChild(i))?.let { return it }
            return null
        }
        val bitis = SystemClock.uptimeMillis() + 20_000
        while (SystemClock.uptimeMillis() < bitis) {
            if (bul(ua.rootInActiveWindow)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return
            SystemClock.sleep(300)
        }
        fail("izin penceresi çıkmadı: $dugme")
    }

    @Test fun hatirlatma_gosterilince_listeden_duser() {
        assumeTrue(arg.getString("bildirim") != "kapali")
        Hatirlatma.liste(ctx).forEach { Hatirlatma.iptal(ctx, it) }
        val (ok, mesaj) = Hatirlatma.sureKur(ctx, LocalDate.now().plusDays(20), "Deneme süresi")
        assertTrue(mesaj, ok)
        val k = Hatirlatma.liste(ctx).single { !it.durusma }
        assertEquals("Yarın son gün: Deneme süresi", k.metin)
        Hatirlatma.goster(ctx, k)
        assertTrue(Hatirlatma.liste(ctx).none { !it.durusma })
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        r.waitUntil(5_000) { nm.activeNotifications.any { it.id == k.kod } }
        nm.cancelAll()
        assertFalse(Hatirlatma.sureKur(ctx, LocalDate.now().minusDays(1), "Geçmiş").first)
    }
}
