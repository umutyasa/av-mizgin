package com.umutyasa.avmizgin

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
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
    private val md = AppDb.get(ctx).dao()
    private lateinit var vm: VM

    @Before fun hazirla() {
        runBlocking {
            dd.dosyalar().first().forEach { dd.dosyaSil(it.id) }
            dd.durusmalar().first().forEach { dd.durusmaSil(it.id) }
            dd.tahsilatlar().first().forEach { dd.tahsilatSil(it.id) }
            dd.masraflar().first().forEach { dd.masrafSil(it.id) }
            dd.belgeler().first().forEach { dd.belgeSil(it.id) }
            dd.gorevListe().forEach { dd.gorevSil(it.id) }
            dd.notlar().first().forEach { dd.notSil(it.kod, it.no) }
        }
        r.runOnUiThread { vm = ViewModelProvider(r.activity)[VM::class.java] }
        r.runOnUiThread { vm.yereGit(Yer()) }
        // İlk açılışta bütün kanunlar yüklenir; yavaş sanal telefonda dakikalar sürebilir.
        r.waitUntil(300_000) { (vm.indeksHazir || vm.hata != null) && vm.taslaklar != null }
        assertEquals(null, vm.hata)
        ui { vm.taslaklar?.keys?.forEach { vm.taslakYaz(it, null) } }
    }

    private fun ui(f: () -> Unit) { r.runOnUiThread(f); r.waitForIdle() }
    private fun gorunur(metin: String) = r.onAllNodesWithText(metin, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun bekle(metin: String) = r.waitUntil(15_000) { gorunur(metin) }
    private fun tikla(metin: String) = r.onAllNodesWithText(metin).onFirst().performClick()

    /** Açılan klavye ekranı kaydırırken basılan düğme yerinden kayabilir; kaymanın bitmesini bekler. */
    private fun klavyeOtursun() { r.waitForIdle(); SystemClock.sleep(1_000); r.waitForIdle() }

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
        val id = dd.dosyaKaydet(Dosya(muvekkil = "Ayşe Yılmaz", karsiTaraf = "Örnek Ltd. Şti.", mahkeme = "Ankara 5. İcra Müdürlüğü", esas = "2026/1234", konu = "İşçilik alacağı", ucret = 4_500_050, notlar = "Islah için süre verildi", telefon = "0532 000 00 00", eposta = "ayse@ornek.com"))
        dd.durusmaEkle(Durusma(dosyaId = id, zaman = ms(12), aciklama = "Tanık dinleme"))
        dd.gorevKaydet(Gorev(dosyaId = id, baslik = "İstinaf başvurusu", gun = LocalDate.now().plusDays(9).toEpochDay(), sure = true, hatirlat = "3,1", aciklama = "Başlangıç 4 Ocak 2027 · 2 hafta · HMK m.345"))
        dd.gorevKaydet(Gorev(dosyaId = id, baslik = "Bilirkişi ücretini yatır"))
        dd.tahsilatEkle(Tahsilat(dosyaId = id, tutar = 1_250_075, zaman = ms(-20), aciklama = "1. taksit"))
        dd.masrafEkle(Masraf(dosyaId = id, tutar = 185_000, zaman = ms(-15), aciklama = "Harç"))
        val f = File(belgeKlasor(ctx), "ornek.txt").apply { writeText("örnek") }
        dd.belgeEkle(Belge(dosyaId = id, ad = "Vekâletname.pdf", dosyaAdi = f.name, zaman = ms(-10)))
        val b = dd.dosyaKaydet(Dosya(muvekkil = "Mehmet Demir", mahkeme = "İzmir 2. Aile Mahkemesi", esas = "2026/77", ucret = 3_000_000))
        dd.tahsilatEkle(Tahsilat(dosyaId = b, tutar = 3_000_000, zaman = ms(-3)))
        id
    }

    private val ornekKarar = Karar("k1", "12. Hukuk Dairesi", "2024/1234", "2025/567", "05.02.2025", "Ankara 5. İcra Hukuk Mahkemesi", "BOZMA", "İcra takibine itiraz", "Alacaklının ${VURGU_AC}kira${VURGU_KAPA} alacağına ilişkin takibinde")

    // ---------- Bütün ekranların görüntüsü ----------

    /** Bir ekran açılmasa da ötekiler denensin; hepsi birlikte bildirilir. */
    private val hatalar = mutableListOf<String>()
    private fun ekran(ad: String, f: () -> Unit) {
        try { f(); cek(ad); erisim(ad) } catch (e: Throwable) { hatalar += "$ad: ${e.toString().take(300)}"; cek("HATA_$ad") }
    }

    /** Dokunulan her öğenin ekran okuyucuda adı olmalı ve en az 48 dp dokunma alanı bulunmalı. Eksikler günlüğe yazılır, sonda bildirilir. */
    private val erisimEksik = sortedSetOf<String>()
    private fun erisim(ad: String) {
        val yogunluk = ctx.resources.displayMetrics.density
        r.onAllNodes(hasClickAction()).fetchSemanticsNodes(atLeastOneRootRequired = false).forEach { n ->
            fun yazi(d: SemanticsNode): String = d.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString(" ") +
                d.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text } + (d.config.getOrNull(SemanticsProperties.EditableText)?.text ?: "")
            if (n.boundsInRoot.isEmpty) return@forEach // ekranın dışında
            val etiket = (yazi(n) + n.children.joinToString(" ") { yazi(it) }).trim()
            if (etiket.isEmpty()) erisimEksik += "$ad: adsız öğe ${n.boundsInRoot}"
            // Kaydırılan listenin kenarında kesilen öğe ölçülmez.
            val b = n.boundsInRoot
            if (b.width < n.size.width - 1 || b.height < n.size.height - 1) return@forEach
            val (en, boy) = n.touchBoundsInRoot.let { it.width / yogunluk to it.height / yogunluk }
            if (en < 47 || boy < 47) erisimEksik += "$ad: küçük \"${etiket.take(30)}\" ${en.toInt()}x${boy.toInt()}"
        }
    }

    @Test fun ekranlar() {
        ornekDosya()
        runBlocking { dd.notKaydet(MaddeNot("TMK", "166", "Kusur dağılımına dikkat", 1, 1)) }
        ekran("02_ana_ekran") { bekle("Av.Mizgin") }
        ekran("03_kanun") { ui { vm.kanunAc("TBK") }; bekle("Kanun No. 6098") }
        ekran("03_kanun_213") { ui { vm.kanunAc("VUK") }; bekle("Kanun No. 213"); r.onNodeWithText("Madde no veya kelime").performTextInput("298"); r.onNode(hasImeAction(ImeAction.Search)).performImeAction(); bekle("M-298") }
        ekran("03_kanun_492") { ui { vm.kanunAc("HARCLAR") }; bekle("Kanun No. 492") }
        ekran("04_madde") { ui { vm.maddeAc("TMK", "166") }; bekle("Madde 166") }
        ekran("05_madde_sinir") { ui { vm.maddeAc("HMK", "341") }; bekle("İstinaf sınırı (TL)") }
        ekran("05_madde_bent") { ui { vm.maddeAc("CMK", "100") }; bekle("Madde 100"); r.onNodeWithText("Soykırım ve insanlığa karşı", substring = true).performScrollTo() }
        ekran("05_madde_dipnot") { r.onNodeWithText("Dipnotlar (", substring = true).performScrollTo().performClick(); r.onNodeWithText("📝 Notum").performScrollTo() }
        ekran("05_madde_mukerrer") { ui { vm.maddeAc("VUK", "Mükerrer 298") }; bekle("Mükerrer Madde 298") }
        ekran("06_ara") { ui { vm.yereGit(Yer(Sekme.ARA)) }; bekle("Sık arananlar") }
        ekran("07_ara_sonuc") { ui { vm.ara("tck 81") }; bekle("Madde 81") }
        ekran("07_ara_kanun") { ui { vm.ara("borçlar kanunu") }; bekle("Kanunu aç") }
        ekran("07_ara_terim") { ui { vm.ara("kira artışı") }; bekle("Madde 344") }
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
            val k = KararKayit("k1", "12. Hukuk Dairesi", "2024/1234", "2025/567", "05.02.2025", "Ankara 5. İcra Hukuk Mahkemesi", "BOZMA", "İtiraz", "MAHKEMESİ: İcra Hukuk Mahkemesi\n\nTaraflar arasındaki kira alacağı davasında verilen karar incelendi. ".repeat(6), 1)
            runBlocking { md.kararKaydet(k) }
            ui { vm.kayitAc(k.copy(metin = "")) }
            bekle("2024/1234 E.")
        }
        ekran("11_sure") { ui { vm.kararKapat(); vm.sekme = 4 }; bekle("Süre Hesaplama") }
        ekran("11_sure_listesi") { tikla("Değiştir"); bekle("Kambiyo ödeme emrine itiraz ve şikâyet") }
        ekran("12_faiz") { tikla("Faiz"); bekle("Basit faiz hesabı") }
        ekran("12_harc") { tikla("Harç"); bekle("Yargı harçları"); r.onNodeWithText("Dava değeri (₺)").performTextInput("500000"); bekle("8.538,75 ₺") }
        ekran("12_icra") { r.onNodeWithText("İcra takibi").performScrollTo().performClick(); r.onNodeWithText("Takip tutarı (₺)").performTextInput("100000"); bekle("Tahsilde alınan harçlar") }
        ekran("12_vekalet") { tikla("Vekâlet"); bekle("Asgari vekâlet ücreti"); r.onNodeWithText("Dava ya da takip değeri (₺)").performTextInput("1000000"); bekle("158.000 ₺") }
        ekran("13_dosyalar") { ui { vm.sekme = 5 }; bekle("Dosyalarım") }
        ekran("14_dosya") { r.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Ayşe Yılmaz", substring = true)); tikla("Ayşe Yılmaz"); bekle("KALAN BAKİYE") }
        ekran("15_dosya_alt") { r.onNodeWithText("🧾 Masraflar").performScrollTo() }
        ekran("16_dilekce_turu") { r.onNodeWithText("📄 Dilekçe hazırla").performScrollTo().performClick(); bekle("Dilekçe türü") }
        ekran("17_dilekce") { tikla("Ödeme emrine itiraz (icra)"); bekle("ANKARA 5. İCRA MÜDÜRLÜĞÜ'NE") }
        ekran("18_dosya_formu") { geri(); r.onNodeWithContentDescription("Düzenle").performScrollTo().performClick(); bekle("Dosyayı düzenle") }
        ekran("19_favoriler") { tikla("Vazgeç"); ui { vm.sekme = 3 }; bekle("Favoriler") }
        ekran("20_ayarlar") { ui { vm.sekme = 0; vm.ayarGoster = true }; bekle("Yedekleme") }
        ekran("21_ozel_pencere") { ui { vm.ayarGoster = false; Ozel.kur(ctx, ornek, 0); Ozel.bak(ctx) }; bekle("Sonra") }
        ui { Ozel.sil(ctx) }
        erisimEksik.forEach { println("ERISIM $it") }
        assertEquals("", (hatalar + erisimEksik).joinToString("\n"))
    }

    // ---------- Gezinme: geri tuşu her yerde bir önceki ekrana ----------

    @Test fun geri_aramadan_maddeye_ilgili_kararlara_ve_ayni_yoldan_geri() {
        ui { vm.sekmeSec(Sekme.ARA) }; bekle("Sık arananlar")
        ui { vm.ara("kasten öldürme") }; bekle("Madde 81"); tikla("Madde 81"); bekle("TCK · Madde 81")
        tikla("İlgili kararlar"); bekle("Yargıtay kararları · canlı arama")
        assertEquals("\"Türk Ceza Kanunu\" \"81. maddesi\"", vm.kSorgu)
        geri(); bekle("TCK · Madde 81")
        geri(); assertFalse(gorunur("TCK · Madde 81")); assertEquals("kasten öldürme", vm.aramaMetni); assertEquals(Sekme.ARA, vm.sekme)
        geri(); bekle("Mevzuat ve içtihat, cebinizde"); assertFalse(vm.geriVar)
    }

    @Test fun geri_menuden_gecilen_ekranlara_doner() {
        val id = ornekDosya()
        ui { vm.kanunAc("TBK") }; bekle("Kanun No. 6098")
        ui { vm.sekmeSec(Sekme.HESAP) }; bekle("Süre Hesaplama")
        ui { vm.sekmeSec(Sekme.DOSYALAR) }; bekle("Dosyalarım"); tikla("Ayşe Yılmaz"); bekle("KALAN BAKİYE"); assertEquals(id, vm.dosyaId)
        geri(); bekle("Dosyalarım"); geri(); bekle("Süre Hesaplama"); geri(); bekle("Kanun No. 6098")
        geri(); bekle("Mevzuat ve içtihat, cebinizde"); assertFalse(vm.geriVar)
        // Açık sekmeye yeniden basınca başa dönülür
        ui { vm.kanunAc("TBK") }; bekle("Kanun No. 6098"); ui { vm.sekmeSec(Sekme.KANUNLAR) }; bekle("Mevzuat ve içtihat, cebinizde")
    }

    @Test fun geri_onceki_karar_aramasina_doner() {
        ui {
            vm.sekmeSec(Sekme.ICTIHAT); vm.kSorgu = "kira"; vm.kYapildi = true; vm.kAranan = "kira"
            vm.kararEkle(listOf(ornekKarar), 57, 0)
        }
        bekle("57 sonuç")
        ui { vm.maddeAc("KMK", "3") }; bekle("KMK · Madde 3"); tikla("İlgili kararlar"); r.waitUntil(5_000) { vm.kSorgu.startsWith("\"Kat") }
        geri(); bekle("KMK · Madde 3"); geri(); bekle("57 sonuç"); assertEquals("kira", vm.kSorgu); assertEquals(1, vm.kSonuc.size)
    }

    @Test fun bildirime_dokununca_ilgili_yer_acilir() {
        val id = ornekDosya()
        val durusma = runBlocking { dd.durusmalar().first() }.first { it.dosyaId == id }
        ui { vm.maddeAc("TCK", "81") }; bekle("TCK · Madde 81")
        r.activity.startActivity(android.content.Intent(r.activity, MainActivity::class.java).putExtra(Hatirlatma.ANAHTAR, "${Hatirlatma.DURUSMA}${durusma.id}").addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
        bekle("KALAN BAKİYE"); assertEquals(id, vm.dosyaId); assertTrue(vm.aktif < 0)
        ui { vm.bildirimdenAc("${Hatirlatma.SURE}20500:Temyiz") }; bekle("Süre Hesaplama")
        geri(); bekle("Mevzuat ve içtihat, cebinizde")
    }

    @Test fun ana_ekran_gunluk_kart_kapanir_dilekceye_kisayol() {
        ui { vm.gunlukAyarla(true) }; bekle("Biliyor muydunuz?")
        r.onNodeWithContentDescription("Günlük kartı kapat").performClick(); r.waitUntil(5_000) { !gorunur("Biliyor muydunuz?") }
        bekle("Geri al"); tikla("Geri al"); bekle("Biliyor muydunuz?")
        tikla("Dilekçe yaz"); bekle("Dilekçe türü"); assertEquals(Sekme.DOSYALAR, vm.sekme)
    }

    @Test fun arama_kanun_karti_ve_son_aramalar() {
        ui { vm.aramalariTemizle(); vm.sekmeSec(Sekme.ARA); vm.ara("borçlar kanunu") }; bekle("Kanunu aç")
        r.onNodeWithText("Kanunu aç", substring = true).performClick(); bekle("Kanun No. 6098 ·")
        geri(); bekle("Kanunu aç"); ui { vm.ara("kira artışı") }; bekle("Madde 344"); tikla("Madde 344"); bekle("TBK · Madde 344"); geri()
        ui { vm.ara("") }; bekle("Son aramalar"); cek("07_son_aramalar")
        assertEquals(listOf("kira artışı", "borçlar kanunu"), vm.sonAramalar)
        tikla("borçlar kanunu"); bekle("Kanunu aç")
        ui { vm.aramalariTemizle(); vm.ara("") }; bekle("Sık arananlar"); assertFalse(gorunur("Son aramalar"))
    }

    @Test fun not_rengi_ekran_okuyucuda_adiyla_secilir() {
        ui { vm.maddeAc("TCK", "82") }; bekle("TCK · Madde 82")
        r.onNodeWithContentDescription("Not rengi: Yeşil").performScrollTo().performClick().assertIsSelected()
        r.onNodeWithContentDescription("Not rengi: Renksiz").performClick().assertIsSelected()
        // Metindeki atıf, dokunmadan da açılır
        ui { vm.maddeAc("HMK", "366") }; bekle("HMK · Madde 366")
        val eylem = r.onNodeWithText("kıyas yoluyla uygulanır", substring = true).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        ui { eylem.first { it.label == "HMK m.343 aç" }.action() }; bekle("HMK · Madde 343")
    }

    private fun geri() = ui { r.activity.onBackPressedDispatcher.onBackPressed() }
    /** Telefonun gerçek geri tuşu; açılır pencereler yalnız bunu görür. */
    private fun geriTusu() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        r.waitForIdle()
    }

    // ---------- Süre ve faiz ekranları ----------

    @Test fun sure_adli_tatil_sorusu() {
        ui { r.activity.setContent { AvTema(1) { Surface { SureEkrani(vm, LocalDate.of(2027, 7, 12)) } } } }
        bekle("EN ERKEN TARİH")
        r.onNodeWithText("26 Temmuz 2027, Pazartesi").performScrollTo().assertIsDisplayed()
        cek("30_sure_soru")
        r.onNodeWithText("Genel dava").performScrollTo().performClick()
        r.onNodeWithText("7 Eylül 2027, Salı").performScrollTo().assertIsDisplayed()
        assertFalse(gorunur("EN ERKEN TARİH"))
        cek("31_sure_uzar")
        r.onNodeWithText("Adli tatilde de görülen iş").performScrollTo().performClick()
        r.onNodeWithText("26 Temmuz 2027, Pazartesi").performScrollTo().assertIsDisplayed()
        // Ceza istinafı: soru yok, 3 Eylül. İlk yazı seçili sürenin kartı, sonra hukuk, ceza ve idare satırları gelir.
        r.onNodeWithText("Değiştir").performScrollTo().performClick()
        r.onAllNodesWithText("İstinaf başvurusu")[2].performScrollTo().performClick()
        r.onNodeWithText("3 Eylül 2027, Cuma").performScrollTo().assertIsDisplayed()
        assertFalse(gorunur("Son gün adli tatile rastlıyor") && gorunur("Dava hangisi?"))
        cek("32_sure_ceza")
    }

    @Test fun sure_listede_aranir_e_tebligat_bes_gun_ekler() {
        ui { r.activity.setContent { AvTema(1) { Surface { SureEkrani(vm, LocalDate.of(2027, 1, 4)) } } } }
        r.onNodeWithText("18 Ocak 2027, Pazartesi").performScrollTo().assertIsDisplayed()
        r.onNodeWithText("E-tebligat").performScrollTo().performClick()
        r.onNodeWithText("25 Ocak 2027, Pazartesi").performScrollTo().assertIsDisplayed()
        assertTrue(gorunur("Başlangıç: elektronik adrese ulaştığı gün")); cek("32_sure_etebligat")
        r.onNodeWithText("Değiştir").performScrollTo().performClick()
        r.onNodeWithText("Süre ara", substring = true).performTextInput("kambiyo")
        r.waitUntil(5_000) { !gorunur("Bilirkişi raporuna itiraz") }
        cek("32_sure_arama")
        r.onNodeWithText("Kambiyo ödeme emrine itiraz ve şikâyet").performScrollTo().performClick()
        bekle("5 gün · İİK m.168")
        // 9 Ocak tebliğ + 5 gün
        r.onNodeWithText("14 Ocak 2027, Perşembe").performScrollTo().assertIsDisplayed()
        // Tebliğle başlamayan sürede e-tebligat sorulmaz
        r.onNodeWithText("Değiştir").performScrollTo().performClick()
        r.onNodeWithText("Süre ara", substring = true).performTextInput("ihale")
        klavyeOtursun()
        r.onNodeWithText("İhalenin feshi").performScrollTo().performClick()
        r.waitUntil(5_000) { !gorunur("E-tebligat") }
        r.onNodeWithText("11 Ocak 2027, Pazartesi").performScrollTo().assertIsDisplayed()
    }

    @Test fun faiz_yeni_yilda_uyarir() {
        ui { r.activity.setContent { AvTema(1) { Surface { FaizEkrani(vm, LocalDate.of(2027, 6, 1), LocalDate.of(2027, 8, 1)) } } } }
        r.onNodeWithText("Anapara (₺)").performTextInput("100000,50")
        bekle("= 100.000,50 ₺"); bekle("İŞLEMİŞ FAİZ (EKSİK)")
        // Geç ödeme oranı yıllıktır, temmuzda da bellidir
        r.onNodeWithText("Geç ödeme (TTK 1530)").performScrollTo().performClick(); r.waitUntil(5_000) { !gorunur("(EKSİK)") }
        r.onNodeWithText("Yasal faiz").performScrollTo().performClick(); bekle("sonrasının oranı uygulamada yok"); bekle("İŞLEMİŞ FAİZ (EKSİK)")
        cek("33_faiz_uyari")
        r.onNodeWithText("Yeni yıllık oran (%)").performScrollTo().performTextInput("41")
        r.waitUntil(5_000) { !gorunur("(EKSİK)") }
        cek("34_faiz_tamam")
    }

    /** Ara ödeme faizden düşülür; döküm Word belgesi olarak dosyaya eklenir ve açılabilir bir belgedir. */
    @Test fun faiz_ara_odeme_ve_dosyaya_ekleme() {
        val id = runBlocking { dd.dosyaKaydet(Dosya(muvekkil = "Faiz Testi")) }
        ui { vm.sekme = 4 }; bekle("Süre Hesaplama"); tikla("Faiz"); bekle("Basit faiz hesabı")
        r.onNodeWithText("Anapara (₺)").performTextInput("100000"); bekle("İŞLEMİŞ FAİZ")
        r.onNodeWithText("Ekle").performScrollTo().performClick(); bekle("Ödeme ekle")
        r.onNodeWithText("Tutar (₺)").performTextInput("50000"); klavyeOtursun(); r.onAllNodesWithText("Ekle").onLast().performClick()
        bekle("Kalan borç:"); r.onNodeWithText("Anaparadan düş").performScrollTo().performClick(); bekle("anapara 50.000 ₺"); cek("34_faiz_odemeli")
        r.onNodeWithText("Dosyaya ekle").performScrollTo().performClick(); bekle("Hangi dosya?"); cek("34_dosya_sec"); tikla("Faiz Testi")
        r.waitUntil(10_000) { runBlocking { dd.belgeListe() }.isNotEmpty() }
        val b = runBlocking { dd.belgeListe() }.single()
        assertTrue("$b", b.dosyaId == id && b.ad.startsWith("Faiz hesabı") && b.ad.endsWith(".docx"))
        val f = File(belgeKlasor(ctx), b.dosyaAdi)
        java.util.zip.ZipFile(f).use { z -> assertTrue(z.getInputStream(z.getEntry("word/document.xml")).readBytes().toString(Charsets.UTF_8).contains("100.000 ₺")) }
        bekle("Faiz Testi dosyasına eklendi"); tikla("Dosyayı aç"); bekle(b.ad)
        runBlocking { dd.belgeSil(b.id) }; f.delete()
    }

    /** Avukat bilgisi şablona yazılır; madde ve karar imlecin yerine eklenir. */
    @Test fun dilekceye_profil_madde_ve_karar_eklenir() {
        val onceki = vm.profil
        runBlocking { md.kararKaydet(KararKayit("k77", "12. Hukuk Dairesi", "2024/77", "2025/88", "05.02.2025", "Ankara", "BOZMA", "İtiraz", "metin", 1)) }
        try {
            ui { vm.profilKaydet(Profil("Zeynep Örnek", "Ankara Barosu", "1234", "Çankaya/Ankara")) }
            ui { vm.dilekceYaz() }; bekle("Dilekçe türü"); tikla("Cevap dilekçesi"); bekle("DAVALI")
            val anahtar = dilekceAnahtari(YENI_DOSYA, "Cevap dilekçesi")
            assertTrue(gorunur("VEKİLİ : Av. Zeynep Örnek\n(Ankara Barosu, Sicil No: 1234, Çankaya/Ankara)")); cek("58_dilekce_profil")
            r.onNodeWithText("📌 Madde ya da karar ekle").performClick(); bekle("Dilekçeye ekle")
            r.onNodeWithText("Madde no").performTextInput("127"); bekle("Madde 127"); cek("58_madde_ekle"); tikla("Yalnız numarası")
            r.waitUntil(5_000) { vm.taslaklar?.get(anahtar)?.metin?.contains("1. HMK m.127 …") == true }
            r.onNodeWithText("📌 Madde ya da karar ekle").performClick(); bekle("Dilekçeye ekle"); tikla("Kayıtlı karar"); bekle("2024/77 E."); cek("58_karar_ekle")
            r.onNodeWithText("2024/77 E.", substring = true).performClick()
            r.waitUntil(5_000) { vm.taslaklar?.get(anahtar)?.metin?.contains("Yargıtay 12. Hukuk Dairesi'nin 05.02.2025 tarihli, 2024/77 E., 2025/88 K. sayılı kararı") == true }
            r.onNodeWithContentDescription("Paylaş").performClick(); bekle("Word dosyası olarak paylaş"); cek("58_paylas_menusu"); geriTusu()
        } finally { ui { vm.profilKaydet(onceki) }; runBlocking { md.kararSil("k77") } }
    }

    // ---------- Ayrı gelen veri ----------

    private fun ozeti(b: ByteArray) = java.security.MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** Yeni oran ve kanun metni uygulama güncellenmeden gelir; özeti tutmayan, eksik ya da bozuk dosya eski veriye dokunmaz. */
    @Test fun veri_ayri_yenilenir_bozugu_alinmaz() = runBlocking {
        val kanunYeri = Veri.kanunDosya(ctx)
        val pref = ctx.getSharedPreferences("veri", Context.MODE_PRIVATE)
        val kullanilan = pref.getInt("kanunSurum", 0)
        assertTrue("paketteki kanun sürümü yazılmamış", kullanilan >= 20270102)
        try {
            val o = org.json.JSONObject(Oranlar::class.java.getResourceAsStream("/oranlar.json")!!.readBytes().toString(Charsets.UTF_8))
            fun veri() = o.toString().toByteArray()
            o.put("surum", 20991231); o.getJSONObject("harc").getJSONObject("tutar").put("maktu", 99_900)
            assertFalse("özetsiz", Veri.uygula(ctx, "oranlar-20991231.json", veri(), null))
            assertFalse("özeti yanlış", Veri.uygula(ctx, "oranlar-20991231.json", veri(), ozeti("x".toByteArray())))
            assertFalse("adı uymuyor", Veri.uygula(ctx, "oranlar-20991230.json", veri(), ozeti(veri())))
            val kesif = o.getJSONObject("harc").getJSONObject("tutar").remove("istinaf")
            assertFalse("eksik alan", Veri.uygula(ctx, "oranlar-20991231.json", veri(), ozeti(veri())))
            o.getJSONObject("harc").getJSONObject("tutar").put("istinaf", kesif)
            assertEquals(93_570L, Oranlar.v.harc.tutar("maktu"))
            assertTrue(Veri.uygula(ctx, "oranlar-20991231.json", veri(), ozeti(veri())))
            assertEquals(99_900L, Oranlar.v.harc.tutar("maktu"))
            Oranlar.paketeDon(); Veri.yukle(ctx); assertEquals("yeniden açılınca", 99_900L, Oranlar.v.harc.tutar("maktu"))

            val db = File(ctx.cacheDir, "deneme-kanun.db")
            File(ctx.noBackupFilesDir, "kanun-${BuildConfig.VERSION_CODE}.db").copyTo(db, overwrite = true)
            fun gz(): ByteArray = java.io.ByteArrayOutputStream().also { b -> java.util.zip.GZIPOutputStream(b).use { g -> db.inputStream().use { it.copyTo(g) } } }.toByteArray()
            fun degistir(s: String) = android.database.sqlite.SQLiteDatabase.openDatabase(db.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use { it.execSQL(s) }
            degistir("UPDATE ozellik SET deger = 20991231 WHERE ad = 'surum'"); degistir("UPDATE madde SET metin = 'Değişen metin.' WHERE kanunKodu = 'TCK' AND maddeNo = '81'")
            // Uygulamanın tanımadığı bir kanun da gelebilir
            degistir("INSERT INTO madde (id, kanunKodu, kanunAdi, maddeNo, baslik, metin, ust, dipnot) VALUES (999999, 'YENI', 'Yeni Kanun', '1', 'b', 'm', '', '')")
            val iyi = gz()
            val kesik = iyi.copyOf(iyi.size / 2)
            assertFalse("yarım", Veri.uygula(ctx, "kanun-20991231.db.gz", kesik, ozeti(kesik)))
            degistir("CREATE TABLE yedek AS SELECT * FROM madde WHERE kanunKodu = 'KVKK'"); degistir("DELETE FROM madde WHERE kanunKodu = 'KVKK'")
            gz().let { assertFalse("eksik kanun", Veri.uygula(ctx, "kanun-20991231.db.gz", it, ozeti(it))) }
            assertFalse(kanunYeri.exists())
            assertTrue(Veri.uygula(ctx, "kanun-20991231.db.gz", iyi, ozeti(iyi)))
            val k = KanunDb.ac(ctx)
            assertEquals("Değişen metin.", k.kanun("TCK").first { it.maddeNo == "81" }.metin)
            assertEquals(20991231, pref.getInt("kanunSurum", 0)); assertTrue(METIN_BILGI.getValue("TCK").tarih.isNotEmpty())
            assertFalse("YENI" in k.numaralar()); assertTrue(k.hepsi().none { it.kanunKodu == "YENI" })
            // Dosya bozulursa paketteki metne dönülür
            kanunYeri.writeText("bozuk")
            assertTrue(KanunDb.ac(ctx).kanun("TCK").first { it.maddeNo == "81" }.metin.contains("müebbet")); assertFalse(kanunYeri.exists())
        } finally {
            Oranlar.paketeDon(); File(ctx.noBackupFilesDir, "oranlar.json").delete(); kanunYeri.delete(); File(ctx.cacheDir, "deneme-kanun.db").delete()
            pref.edit().putInt("kanunSurum", kullanilan).commit()
        }
    }

    /** Yayındaki kanun dosyasını gerçekten indirir ve kullanır. Sunucuya ulaşılamazsa atlanır. */
    @Test fun canli_veri_indirilir() {
        val pref = ctx.getSharedPreferences("veri", Context.MODE_PRIVATE)
        val kullanilan = pref.getInt("kanunSurum", 0)
        try {
            Veri.kanunDosya(ctx).delete(); pref.edit().putInt("kanunSurum", 0).commit()
            val s = try { runBlocking { Veri.bak(ctx, zorla = true) } } catch (e: java.io.IOException) {
                println("CANLI VERİ ATLANDI: $e"); assertFalse("yayındaki dosya kabul edilmedi: $e", "doğrulanamadı" in "$e"); assumeNoException(e); return
            }
            println("CANLI VERİ: $s, kanun ${Veri.surumu(Veri.kanunDosya(ctx))}")
            assertTrue(s.kanun && Veri.surumu(Veri.kanunDosya(ctx)) >= 20270102)
            assertTrue(runBlocking { KanunDb.ac(ctx).kanun("TCK") }.first { it.maddeNo == "81" }.metin.contains("müebbet"))
            // Aynı veri ikinci kez inmez
            runBlocking { KanunDb.ac(ctx); assertFalse(Veri.bak(ctx, zorla = true).kanun) }
        } finally { Veri.kanunDosya(ctx).delete(); pref.edit().putInt("kanunSurum", kullanilan).remove("veriBakis").commit() }
    }

    /** İlk yedek hemen yazılır, parolayla açılır; dosyaya ulaşılamayınca neden söylenir, ayar kapanınca iz kalmaz. */
    @Test fun haftalik_otomatik_yedek() {
        tamOrnek()
        val kl = File(ctx.cacheDir, "otodeneme").apply { mkdirs() }
        val f = File(kl, "oto.avmyedek")
        fun bitsin() = r.waitUntil(90_000) { vm.yedek !is VM.YedekAdim.Calisiyor }
        try {
            ui { vm.otoYedekParola(parola); vm.otoYedekYer(Uri.fromFile(f)) }; bitsin()
            assertEquals("Otomatik yedek açıldı, ilk yedek yazıldı", vm.bildirim)
            assertTrue(vm.otoYedek.acik && vm.otoYedek.son > 0 && vm.otoYedek.hata == null && f.length() > 500)
            assertFalse("parola açık yazılmış", ctx.getSharedPreferences("otoyedek", Context.MODE_PRIVATE).all.values.any { parola in it.toString() })
            val js = ctx.getSystemService(android.app.job.JobScheduler::class.java)
            assertTrue("günlük iş kurulmadı", js.getPendingJob(OtoYedek.IS) != null)
            assertFalse("haftası dolmadan yazdı", runBlocking { OtoYedek.calistir(ctx) })
            f.delete(); ui { vm.otoYedekSimdi() }; bitsin(); assertTrue("${vm.otoYedek}", vm.otoYedek.hata == null && f.exists())
            ui { vm.ayarGoster = true }; bekle("Avukat bilgileri"); r.onNodeWithText("Şimdi yedekle").performScrollTo(); cek("60_oto_yedek")
            ui { vm.ayarGoster = false }
            // Yedek başka telefonda parolasıyla açılır
            val acilan = runBlocking { Yedek.ac(ctx, Uri.fromFile(f), parola) }; assertEquals(0, acilan.plan.yeni.sayi); Yedek.geciciSil(ctx)
            kl.deleteRecursively(); ui { vm.otoYedekSimdi() }; bitsin()
            assertTrue("${vm.otoYedek}", vm.otoYedek.hata != null && vm.otoYedek.acik)
            assertTrue(vm.otoYedek.sorunlu(vm.otoYedek.son + 15 * 86_400_000L) && !vm.otoYedek.sorunlu(vm.otoYedek.son + 86_400_000L))
            ui { vm.otoYedekKapat() }
            assertTrue(!vm.otoYedek.acik && js.getPendingJob(OtoYedek.IS) == null && ctx.getSharedPreferences("otoyedek", Context.MODE_PRIVATE).all.isEmpty())
        } finally { ui { vm.otoYedekKapat() }; kl.deleteRecursively() }
    }

    /** Bir kez açılan karar internetsiz ve servis kapalıyken de açılır; saklanan karar sayısı sınırlıdır. */
    @Test fun acilan_karar_saklanir() {
        val k = ornekKarar.copy(id = "onbellek-1")
        runBlocking { KararOnbellek.yaz(ctx, KararDetay(k.id, k.daire, k.esas, k.karar, k.tarih, k.mahkeme, k.sonuc, k.tur, "Saklanan karar metni")) }
        ui { vm.kararAc(k) }; bekle("Saklanan karar metni"); geri()
        runBlocking { repeat(155) { KararOnbellek.yaz(ctx, KararDetay("toplu-$it", "", "", "", "", "", "", "", "metin $it")) } }
        assertTrue(File(ctx.cacheDir, "karar").listFiles()!!.size <= 150)
        assertEquals(null, runBlocking { KararOnbellek.oku(ctx, k.copy(id = "hic-acilmadi")) })
        File(ctx.cacheDir, "karar").deleteRecursively()
    }

    // ---------- Davranışlar ----------

    @Test fun sonraki_madde_bastan_acilir() {
        ui { vm.maddeAc("TMK", "166") }; bekle("Madde 166")
        r.onNodeWithText("📝 Notum").performScrollTo()
        r.onNodeWithContentDescription("Sonraki madde").performClick()
        r.onNodeWithText("Madde 167").assertIsDisplayed()
    }

    /** Metnin [soz] geçen yerine gerçekten dokunur. */
    private fun metneDokun(satir: String, soz: String) {
        val dugum = r.onNodeWithText(satir, substring = true).performScrollTo()
        val l = mutableListOf<TextLayoutResult>()
        val duzen = dugum.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!
        ui { duzen(l) }
        val yer = l.first().layoutInput.text.text.indexOf(soz)
        assertTrue("metinde yok: $soz", yer >= 0)
        val nokta = l.first().getBoundingBox(yer).center
        dugum.performTouchInput { click(nokta) }
        r.waitForIdle()
    }

    @Test fun atif_maddeyi_acar_geri_tusu_birakilan_yere_doner() {
        ui { vm.kanunAc("HMK") }; bekle("Kanun No. 6100")
        ui { vm.maddeAc("HMK", "366") }; bekle("Madde 366")
        // Kanunun kendi maddesi
        metneDokun("kıyas yoluyla uygulanır", "343"); bekle("Madde 343")
        geri(); bekle("Madde 366")
        // Başka kanun, oradan bir başkası; geri tuşu aynı yoldan döner
        ui { vm.maddeSec(vm.aktif + 1) }; bekle("Madde 367")
        metneDokun("icranın geri bırakılmasıyla", "36 ncı"); bekle("İİK · Madde 36")
        geri(); bekle("HMK · Madde 367")
        geri(); bekle("Kanun No. 6100")
        assertEquals("HMK", vm.kanunKod)
        // Uzun maddede kaydırılan yere dönülür
        ui { vm.maddeAc("CMK", "100") }; bekle("CMK · Madde 100")
        metneDokun("Hırsızlık (madde 141", "141"); bekle("TCK · Madde 141")
        geri(); bekle("CMK · Madde 100")
        r.onNodeWithText("Hırsızlık (madde 141", substring = true).assertIsDisplayed()
    }

    @Test fun dipnot_ve_maddeye_git() {
        ui { vm.maddeAc("CMK", "100") }; bekle("Madde 100")
        metneDokun("Kasten yaralama (madde 86", "¹⁶")
        r.waitUntil(5_000) { r.onAllNodesWithText("Dipnot").fetchSemanticsNodes().isNotEmpty() }
        cek("05_dipnot_penceresi")
        tikla("Kapat")
        ui { vm.maddeAc("VUK", "1") }; bekle("VUK · Madde 1")
        fun git(no: String) {
            r.onNodeWithContentDescription("Maddeye git").performClick()
            bekle("Madde numarası"); r.onNodeWithText("Madde numarası").performTextInput(no)
            klavyeOtursun()
            tikla("Git")
        }
        git("9999"); bekle("Bu kanunda böyle bir madde yok."); cek("05_maddeye_git")
        tikla("Vazgeç"); r.waitUntil(5_000) { !gorunur("Madde numarası") }
        git("mük. 298"); bekle("VUK · Mükerrer 298")
        git("54"); bekle("VUK · Madde 53-55")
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
        val id = runBlocking { dd.dosyaKaydet(Dosya(muvekkil = "Kuruş Testi", ucret = 500_000)) }
        ui { vm.sekme = 5 }; bekle("Kuruş Testi"); tikla("Kuruş Testi"); bekle("KALAN BAKİYE")
        r.onAllNodesWithText("Ekle")[2].performScrollTo().performClick(); bekle("Ödeme ekle")
        r.onNodeWithText("Tutar (₺)").performTextInput("1500,50"); bekle("= 1.500,50 ₺"); cek("35_odeme")
        r.onAllNodesWithText("Ekle").onLast().performClick()
        r.waitUntil(5_000) { runBlocking { dd.tahsilatlar().first() }.singleOrNull()?.tutar == 150_050L }
        bekle("3.499,50 ₺")
        r.onAllNodesWithContentDescription("Sil").onLast().performScrollTo().performClick(); bekle("Ödeme silinsin mi?"); cek("36_silme_onayi")
        assertEquals(1, runBlocking { dd.tahsilatlar().first() }.size)
        r.onAllNodesWithText("Sil").onLast().performClick()
        bekle("Geri al"); cek("37_geri_al")
        r.waitUntil(5_000) { runBlocking { dd.tahsilatlar().first() }.isEmpty() }
        tikla("Geri al")
        r.waitUntil(5_000) { runBlocking { dd.tahsilatlar().first() }.singleOrNull()?.tutar == 150_050L }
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
        // Yalnız esas numarası ve daire: öteki dairelerin aynı numaralı kararları gelmez.
        val (daireli, _) = runBlocking { yargitayAra("8. CD 2020/1234 E.", 0, Filtre()) }
        assertTrue("$daireli", daireli.isNotEmpty() && daireli.all { it.daire == "8. Ceza Dairesi" })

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

    /** Yedek geri yüklenirken süreler arka planda, duruşmalar ekranda yazılır; biri ötekini silmemeli. */
    @Test fun hatirlatmalar_ayni_anda_yazilinca_kaybolmaz() {
        val dosya = Dosya(id = 900_001, muvekkil = "Yarış")
        val durusma = Durusma(id = 900_001, dosyaId = dosya.id, zaman = ms(40))
        repeat(30) {
            listOf(
                Thread { repeat(10) { i -> Hatirlatma.sureKur(ctx, LocalDate.now().plusDays(60L + i), "Yarış $i") } },
                Thread { Hatirlatma.esitle(ctx, listOf(durusma), listOf(dosya)) },
            ).onEach { it.start() }.forEach { it.join() }
            assertEquals(1, Hatirlatma.liste(ctx).count { it.durusma })
            assertEquals(10, Hatirlatma.sureler(ctx).count { "Yarış" in it.metin })
            Hatirlatma.liste(ctx).filter { it.durusma || "Yarış" in it.metin }.forEach { Hatirlatma.iptal(ctx, it) }
        }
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
        ui { vm.taslakYaz(dilekceAnahtari(d, "Cevap dilekçesi"), "yarım"); vm.dosyaSil(d) }
        r.waitUntil(10_000) { durusmalar().isEmpty() && runBlocking { dd.belgeler().first() }.isEmpty() }
        r.waitUntil(10_000) { !File(belgeKlasor(ctx), "ornek.txt").exists() }
        assertEquals(emptySet<String>(), vm.taslaklar!!.keys)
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

    // ---------- Yedek ----------

    private val parola = "Gizli Şifre 42"
    private fun yedekBitsin() = r.waitUntil(90_000) { vm.yedek !is VM.YedekAdim.Calisiyor }
    private fun yedekAl(f: File): File {
        ui { vm.yedekAl(parola) }; yedekBitsin()
        assertEquals("${vm.bildirim}", VM.YedekAdim.YerSec, vm.yedek)
        f.writeBytes(ByteArray(300_000)) // var olan uzun dosyanın üzerine yazılınca sonu kalmamalı
        ui { vm.yedekKaydet(Uri.fromFile(f)) }; yedekBitsin()
        assertTrue("${vm.bildirim}", vm.bildirim!!.startsWith("Yedek kaydedildi: 2 dosya, 1 duruşma, 2 iş, 2 ödeme, 1 masraf, 1 belge, 1 karar, 1 not, 1 favori, 1 hatırlatma, 1 dilekçe taslağı"))
        return f
    }
    private fun onay(): Yedek.Acilan { yedekBitsin(); return (vm.yedek as? VM.YedekAdim.Onay)?.acilan ?: throw AssertionError("onay beklenirdi: ${vm.yedek} ${vm.bildirim}") }
    private fun kayitlariSil() = runBlocking {
        dd.dosyaListe().forEach { dd.dosyaSil(it.id) }; dd.durusmaListe().forEach { dd.durusmaSil(it.id) }
        dd.tahsilatListe().forEach { dd.tahsilatSil(it.id) }; dd.masrafListe().forEach { dd.masrafSil(it.id) }
        dd.gorevListe().forEach { dd.gorevSil(it.id) }
        dd.belgeListe().forEach { dd.belgeSil(it.id); File(belgeKlasor(ctx), it.dosyaAdi).delete() }
        dd.notListe().forEach { dd.notSil(it.kod, it.no) }
        md.kararListe().forEach { md.kararSil(it.id) }; md.favoriListe().forEach { md.favoriSil(it.kod, it.no) }
        dd.taslakListe().forEach { dd.taslakSil(it.anahtar) }
        Hatirlatma.sureler(ctx).forEach { Hatirlatma.iptal(ctx, it) }
    }

    /** Numaralardan bağımsız görünüm: hangi müvekkilin nesi var. */
    private fun gorunum(): List<String> = runBlocking {
        val k = Yedek.topla(ctx)
        val ad = k.dosya.associate { it.id to it.muvekkil }
        (k.dosya.map { it.copy(id = 0).toString() } + k.durusma.map { "${ad[it.dosyaId]} ${it.copy(id = 0, dosyaId = 0)}" } +
            k.tahsilat.map { "${ad[it.dosyaId]} ${it.copy(id = 0, dosyaId = 0)}" } + k.masraf.map { "${ad[it.dosyaId]} ${it.copy(id = 0, dosyaId = 0)}" } +
            k.gorev.map { "${ad[it.dosyaId]} ${it.copy(id = 0, dosyaId = 0)}" } +
            k.belge.map { "${ad[it.dosyaId]} ${it.ad} ${it.kimlik} ${File(belgeKlasor(ctx), it.dosyaAdi).readText()}" } +
            k.karar.map { it.toString() } + k.not.map { it.toString() } + k.favori.map { it.toString() } + k.hatirlatma.map { it.toString() } + k.taslak.map { it.toString() }).sorted()
    }

    private fun tamOrnek() {
        kayitlariSil(); ornekDosya()
        runBlocking {
            dd.notKaydet(MaddeNot("TMK", "166", "Kusur dağılımı", 1, 5)); md.favoriEkle(Favori("TCK", "81", "Kasten öldürme", 6))
            md.kararKaydet(KararKayit("k9", "3. Hukuk Dairesi", "2024/9", "2025/9", "01.02.2025", "Ankara", "ONAMA", "Alacak", "Karar metni ğüşİ", 7))
            dd.taslakKaydet(Taslak("dilekce||Cevap dilekçesi|1", "Yarım kalan dilekçe", 9)); dd.taslakKaydet(Taslak("not|TMK|166", "1|yedeğe girmez", 9))
        }
        Hatirlatma.sureKur(ctx, LocalDate.now().plusDays(30), "İstinaf başvurusu")
    }

    @Test fun parolali_yedek_bos_telefonda_her_seyi_geri_getirir() {
        tamOrnek()
        val once = gorunum()
        val f = yedekAl(File(ctx.cacheDir, "y.avmyedek"))
        val ham = f.readBytes()
        assertFalse("yedekte ad açık yazılmış", String(ham, Charsets.UTF_8).contains("Ayşe") || String(ham, Charsets.UTF_8).contains("muvekkil"))

        // Aynı telefonda eklenecek bir şey yok.
        ui { vm.geriYukle(Uri.fromFile(f)) }; yedekBitsin()
        assertTrue("${vm.yedek}", vm.yedek is VM.YedekAdim.ParolaSor)
        ui { vm.geriYukleAc(Uri.fromFile(f), parola) }; yedekBitsin()
        assertTrue("${vm.bildirim}", vm.bildirim!!.contains("zaten var"))

        kayitlariSil()
        ui { vm.geriYukleAc(Uri.fromFile(f), "yanlış parola") }; yedekBitsin()
        assertEquals("Parola yanlış ya da dosya bozuk", (vm.yedek as VM.YedekAdim.ParolaSor).hata)
        ui { vm.geriYukleAc(Uri.fromFile(f), parola) }
        val a = onay()
        assertEquals("sormadan ekledi", 0, runBlocking { dd.dosyaListe() }.size)
        ui { vm.ayarGoster = true }; bekle("Geri yüklensin mi?"); cek("52_geri_yukle_onay")
        tikla("Ekle"); yedekBitsin()
        assertTrue("${vm.bildirim}", vm.bildirim!!.startsWith("Geri yüklendi: 2 dosya, 1 duruşma, 2 iş, 2 ödeme"))
        assertEquals(once, gorunum())
        assertTrue("geçici belgeler silinmedi", a.belgeler.values.none { it.exists() })
        ui { vm.ayarGoster = false }
        r.waitUntil(10_000) { Hatirlatma.liste(ctx).any { it.durusma } }
    }

    @Test fun yedek_dolu_telefonda_yalniz_eksigi_ekler() {
        tamOrnek()
        val f = yedekAl(File(ctx.cacheDir, "y2.avmyedek"))
        // Yedekten sonra: bir ödeme silindi, dosya düzenlendi, yeni müvekkil eklendi.
        runBlocking {
            val ayse = dd.dosyaListe().first { it.muvekkil == "Ayşe Yılmaz" }
            dd.dosyaKaydet(ayse.copy(notlar = "telefonda düzenlendi"))
            dd.tahsilatListe().first { it.dosyaId == ayse.id }.let { dd.tahsilatSil(it.id) }
            val z = dd.dosyaKaydet(Dosya(muvekkil = "Zeynep Kaya"))
            dd.tahsilatEkle(Tahsilat(dosyaId = z, tutar = 100, zaman = 1))
        }
        ui { vm.geriYukleAc(Uri.fromFile(f), parola) }
        val a = onay()
        assertEquals("1 ödeme", a.plan.yeni.ozet())
        ui { vm.geriYukleUygula(a) }; yedekBitsin()
        val k = runBlocking { Yedek.topla(ctx) }
        val ad = k.dosya.associate { it.id to it.muvekkil }
        assertEquals(listOf("Ayşe Yılmaz", "Mehmet Demir", "Zeynep Kaya"), k.dosya.map { it.muvekkil }.sorted())
        assertEquals("telefonda düzenlendi", k.dosya.first { it.muvekkil == "Ayşe Yılmaz" }.notlar)
        assertEquals(listOf("Ayşe Yılmaz" to 1_250_075L, "Mehmet Demir" to 3_000_000L, "Zeynep Kaya" to 100L), k.tahsilat.map { ad[it.dosyaId] to it.tutar }.sortedBy { it.first })
    }

    @Test fun eski_parolasiz_yedek_numara_cakissa_da_dogru_musteriye_yazar() {
        kayitlariSil()
        val z = runBlocking { dd.dosyaKaydet(Dosya(muvekkil = "Zeynep Kaya")).also { dd.tahsilatEkle(Tahsilat(dosyaId = it, tutar = 100, zaman = 1)) } }
        val f = File(ctx.cacheDir, "eski.json").apply {
            writeText("""{"surum":1,"dosya":[{"id":$z,"muvekkil":"Ayşe Yılmaz","karsiTaraf":"","mahkeme":"","esas":"","konu":"","ucret":100.5,"kapali":false,"notlar":"","eklenme":77}],
                "durusma":[],"tahsilat":[{"id":1,"dosyaId":$z,"tutar":50.25,"zaman":88,"aciklama":"taksit"}],"masraf":[],"notlar":[],"favori":[]}""")
        }
        ui { vm.geriYukle(Uri.fromFile(f)) }
        val a = onay()
        ui { vm.geriYukleUygula(a) }; yedekBitsin()
        val k = runBlocking { Yedek.topla(ctx) }
        val ad = k.dosya.associate { it.id to it.muvekkil }
        assertEquals(setOf("Zeynep Kaya" to 100L, "Ayşe Yılmaz" to 5_025L), k.tahsilat.map { ad[it.dosyaId] to it.tutar }.toSet())
        ui { vm.geriYukle(Uri.fromFile(f)) }; yedekBitsin()
        assertTrue("ikinci kez ekledi: ${vm.yedek}", vm.yedek == null && vm.bildirim!!.contains("zaten var"))
    }

    @Test fun bozuk_ve_yabanci_dosya_kayitlara_dokunmaz() {
        tamOrnek()
        val f = yedekAl(File(ctx.cacheDir, "y3.avmyedek"))
        val once = gorunum()
        fun dene(ad: String, b: ByteArray, beklenen: String, parolali: Boolean) {
            val x = File(ctx.cacheDir, ad).apply { writeBytes(b) }
            ui { if (parolali) vm.geriYukleAc(Uri.fromFile(x), parola) else vm.geriYukle(Uri.fromFile(x)) }; yedekBitsin()
            val m = vm.bildirim ?: (vm.yedek as? VM.YedekAdim.ParolaSor)?.hata ?: "${vm.yedek}"
            assertTrue("$ad: $m", beklenen in m)
            assertEquals(ad, once, gorunum())
            ui { vm.yedekVazgec() }
        }
        dene("yarim", f.readBytes().copyOf(f.length().toInt() / 2), "bozuk", true)
        dene("yabanci.json", "{\"a\":1}".toByteArray(), "yedeği değil", false)
        dene("foto.jpg", ByteArray(5_000) { it.toByte() }, "yedeği değil", false)
        dene("bos", ByteArray(0), "yedeği değil", false)
        dene("eksik.json", """{"surum":1,"dosya":[{"id":1}]}""".toByteArray(), "bozuk", false)
        dene("yeni.json", """{"surum":9,"dosya":[]}""".toByteArray(), "daha yeni", false)
    }

    @Test fun google_kopyasi_kayitlari_izler_ve_yeni_telefonda_geri_gelir() {
        val f = File(ctx.filesDir, "oto_yedek/kayitlar.json")
        val p = ctx.getSharedPreferences("veri", Context.MODE_PRIVATE)
        tamOrnek()
        r.waitUntil(15_000) { f.exists() && f.readText().let { "Ayşe Yılmaz" in it && "k9" in it && "Kusur dağılımı" in it } }
        assertFalse("belge kaydı girmiş", "Vekâletname" in f.readText())
        // Hatırlatma veritabanında değil; tek başına değişince de kopyaya girmeli.
        Hatirlatma.sureKur(ctx, LocalDate.now().plusDays(40), "Temyiz süresi")
        r.waitUntil(15_000) { "Temyiz süresi" in f.readText() }
        val icerik = f.readText()
        ui { vm.googleYedekAyarla(false) }
        r.waitUntil(5_000) { "Ayşe" !in f.readText() }
        assertEquals("kapatılınca boş kopya kalmalı", 0, Yedek.coz(org.json.JSONObject(f.readText())).sayi)

        kayitlariSil(); SystemClock.sleep(1_500)
        f.writeText(icerik)
        // Aynı telefonda ikinci kez içeri alınmaz: silinen kayıt geri dönmemeli.
        assertEquals(null, runBlocking { Yedek.otoIceriAl(ctx) })
        p.edit().remove("otoBakildi").commit()
        assertTrue(runBlocking { Yedek.otoIceriAl(ctx) }!!.startsWith("2 dosya, 1 duruşma, 2 iş, 2 ödeme, 1 masraf, 1 karar, 1 not, 1 favori"))
        assertEquals(2, runBlocking { dd.dosyaListe() }.size)
        ui { vm.otoGelen = "2 dosya"; vm.sekme = 0 }; bekle("Kayıtlarınız geri geldi"); cek("53_google_geri_geldi")
        tikla("Tamam"); r.waitUntil(5_000) { !gorunur("Kayıtlarınız geri geldi") }
        ui { vm.googleYedekAyarla(true) }
        r.waitUntil(10_000) { "Ayşe" in f.readText() }
    }

    @Test fun yedek_ve_gizlilik_ekrani() {
        ui { vm.ayarGoster = true }; bekle("Yedekleme")
        r.onNodeWithText("Yedek al").performScrollTo().performClick(); bekle("Yedek parolası")
        r.onNodeWithText("Devam").assertIsNotEnabled()
        r.onNodeWithText("Parola").performTextInput("kısa")
        r.onNodeWithText("Devam").assertIsNotEnabled()
        r.onNodeWithText("Parola").performTextInput("uzunparola")
        r.onNodeWithText("Parola (tekrar)").performTextInput("başka")
        bekle("İki parola aynı değil"); cek("50_yedek_parolasi")
        r.onNodeWithText("Devam").assertIsNotEnabled()
        tikla("Vazgeç")
        r.onNodeWithText("Tüm verileri sil").performScrollTo(); cek("51_gizlilik")
        r.onNodeWithText("Tüm verileri sil").performClick(); bekle("Tüm veriler silinsin mi?"); cek("54_veri_sil")
        tikla("Vazgeç")
        // Bu telefonda ekran kilidi yok: kilit açılamaz.
        r.onNodeWithText("Uygulama kilidi").performScrollTo().assertIsNotEnabled()
        ui { vm.ayarGoster = false }
    }

    @Test fun ekran_kilidi_kaldirilmissa_uygulama_disarida_birakmaz() {
        ui { vm.kilitAyarla(true); vm.kilitli = true }
        r.waitUntil(10_000) { !vm.kilitli }
        assertFalse(vm.kilitAcik)
    }

    @Test fun guncelleme_bilgisi_okunur() {
        val y = org.json.JSONObject("""{"body":"- Yenilik\r\n","assets":[{"browser_download_url":"https://x/a.apk","digest":"sha256:ab12"}]}""")
        assertEquals(Surum(9, "https://x/a.apk", "ab12", "- Yenilik"), surum(9, y))
        val eski = org.json.JSONObject("""{"body":null,"assets":[{"browser_download_url":"https://x/a.apk","digest":null}]}""")
        assertEquals(Surum(9, "https://x/a.apk", null, ""), surum(9, eski))
        assertEquals(null, surum(9, org.json.JSONObject("""{"assets":[]}""")))
        ui { vm.guncel = Surum(99, "https://x/a.apk", null, "- Parolalı tam yedek: belgeler de dahil.\n- Uygulama kilidi."); vm.sekme = 0 }
        bekle("Neler değişti"); cek("55_guncelleme_karti")
        ui { vm.guncel = null }
    }

    @Test fun inen_dosya_ozeti_tutmazsa_kurulmaz() {
        val a = File(ctx.cacheDir, "paket.apk").apply { writeText("paket") }
        val adres = a.toURI().toString()
        val ozet = java.security.MessageDigest.getInstance("SHA-256").digest(a.readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals("paket", runBlocking { indir(ctx, Surum(9, adres, ozet, "")) {} }.readText())
        assertEquals("bozuk", runCatching { runBlocking { indir(ctx, Surum(9, adres, "0".repeat(64), "")) {} } }.exceptionOrNull()?.message)
        assertFalse(File(ctx.cacheDir, "updates/update.apk").exists())
    }

    /** İlk açılıştaki gibi kanun dosyası baştan açılır, dizin kurulur; bu sırada ekranın en uzun duraklaması ölçülür. */
    @Test fun kanun_yuklemesi_ekrani_dondurmaz() {
        val f = File(ctx.noBackupFilesDir, "kanun-${BuildConfig.VERSION_CODE}.db")
        assertTrue(f.delete())
        var enUzun = 0L
        var bitti = false
        val bas = SystemClock.uptimeMillis()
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
            vm.veriYukle().invokeOnCompletion { bitti = true }
        }
        r.waitUntil(300_000) { bitti }
        println("SURE kanunlar ve arama ${SystemClock.uptimeMillis() - bas} ms, en uzun duraklama $enUzun ms")
        assertEquals(null, vm.hata)
        assertTrue(f.exists())
        assertTrue("ekran $enUzun ms durdu", enUzun < 700)
    }

    @Test fun kanunlar_acilamazsa_tekrar_denenir() {
        ui { vm.hata = "Telefonda boş yer kalmamış olabilir." }
        bekle("Kanunlar açılamadı"); cek("56_tekrar_dene")
        tikla("Tekrar dene")
        r.waitUntil(60_000) { vm.hata == null && !gorunur("Kanunlar açılamadı") }
    }

    // ---------- Taslaklar ----------

    private fun yenidenKur() { r.activityRule.scenario.recreate(); r.waitForIdle(); r.runOnUiThread { vm = ViewModelProvider(r.activity)[VM::class.java] }; r.waitForIdle() }

    @Test fun yarim_dilekce_kaybolmaz() {
        ornekDosya()
        ui { vm.sekme = 5 }; bekle("Ayşe Yılmaz"); tikla("Ayşe Yılmaz")
        r.onNodeWithText("📄 Dilekçe hazırla").performScrollTo().performClick(); tikla("Temyiz dilekçesi (hukuk)")
        bekle("TEMYİZ EDEN (DAVALI)")
        val alan = hasSetTextAction()
        r.onNode(alan).performTextReplacement("Davalı metni")
        klavyeOtursun()
        tikla("Davacı"); bekle("TEMYİZ EDEN (DAVACI)")
        r.onNode(alan).performTextReplacement("Davacı metni")
        klavyeOtursun()
        tikla("Davalı"); bekle("Davalı metni")
        r.onNode(alan).performClick(); SystemClock.sleep(1_500); cek("60_dilekce_klavye")
        yenidenKur(); bekle("Davalı metni"); cek("60_dilekce_taslak")
        geri(); bekle("KALAN BAKİYE")
        // Kayıt diske de yazıldı mı?
        r.waitUntil(5_000) { runBlocking { dd.taslakListe() }.size == 2 }
        r.onNodeWithText("📄 Dilekçe hazırla").performScrollTo().performClick(); bekle("Devam et"); cek("61_dilekce_devam")
        r.onAllNodesWithText("Taslak, ", substring = true).assertCountEquals(2)
        r.onNodeWithText("Davacı · Taslak", substring = true).performClick(); bekle("Davacı metni")
        tikla("Baştan başla"); r.onAllNodesWithText("Baştan başla").onLast().performClick()
        bekle("TEMYİZ EDEN (DAVACI)")
        r.waitUntil(5_000) { runBlocking { dd.taslakListe() }.size == 1 }
    }

    @Test fun dosya_formu_yazilani_korur_ve_cikarken_sorar() {
        ui { vm.sekme = 5 }; bekle("Dosyalarım"); tikla("Yeni dosya")
        r.onNodeWithText("Konu").performTextInput("Alacak")
        klavyeOtursun()
        r.onAllNodesWithText("Vazgeç").onLast().performClick()
        bekle("Zorunlu alan boş"); tikla("Yazmaya dön")
        r.onNodeWithText("Müvekkil *").performTextInput("Zeynep Kaya")
        klavyeOtursun()
        r.onNodeWithText("Not").performScrollTo().performClick(); SystemClock.sleep(1_500); cek("62_form_klavye")
        yenidenKur(); bekle("Zeynep Kaya")
        // İlk geri tuşu klavyeyi kapatabilir.
        repeat(3) { if (!gorunur("Yazdıklarınız kaydedilsin mi?")) { geriTusu(); SystemClock.sleep(700) } }
        bekle("Yazdıklarınız kaydedilsin mi?"); cek("62_kaydedilsin_mi")
        r.onAllNodesWithText("Kaydet").onLast().performClick()
        bekle("Ücret girilmedi")
        val d = runBlocking { dd.dosyaListe() }.single()
        assertEquals(listOf("Zeynep Kaya", "Alacak"), listOf(d.muvekkil, d.konu)); assertTrue(d.kimlik.length > 10 && d.eklenme > 0)
        assertEquals(emptySet<String>(), vm.taslaklar!!.keys)
        // Var olan dosyada son yazılan kaydedilir.
        r.onNodeWithContentDescription("Düzenle").performScrollTo().performClick()
        r.onNodeWithText("Mahkeme").performTextInput("İzmir"); r.onNodeWithText("İzmir").performTextInput(" 2. Aile")
        klavyeOtursun()
        tikla("Kaydet"); r.waitUntil(5_000) { runBlocking { dd.dosyaListe() }.single().mahkeme == "İzmir 2. Aile" }
        bekle("İzmir 2. Aile"); runBlocking { dd.dosyaKaydet(dd.dosyaListe().single().copy(mahkeme = "")) }
        r.waitUntil(5_000) { !gorunur("İzmir 2. Aile") }
        // Kaydetmeden çıkınca eski hâli kalır.
        r.onNodeWithContentDescription("Düzenle").performScrollTo().performClick()
        r.onNodeWithText("Mahkeme").performTextInput("yanlış")
        SystemClock.sleep(1_000) // klavye açılırken pencere yer değiştiriyor
        r.onAllNodesWithText("Vazgeç").onLast().performClick(); bekle("Yazdıklarınız kaydedilsin mi?"); tikla("Kaydetme")
        r.waitUntil(5_000) { !gorunur("Dosyayı düzenle") }
        assertEquals("", runBlocking { dd.dosyaListe() }.single().mahkeme)
        // Telefon kapanmış gibi: diskte duran taslakla form dolu açılır.
        ui { vm.taslakYaz("dosya|", org.json.JSONArray(listOf("Yarım", "", "", "", "", "", "")).toString()) }
        geri(); bekle("Dosyalarım"); tikla("Yeni dosya"); bekle("Yarım kalan yazınız geri getirildi."); cek("63_yarim_form")
    }

    @Test fun kaydedilmeyen_not_sorulur() {
        ui { vm.maddeAc("TCK", "81") }; bekle("TCK · Madde 81")
        fun alan(yazi: String = "Bu madde için not ekleyin") = r.onNode(hasSetTextAction() and hasText(yazi)).performScrollTo()
        alan().performTextInput("Emsal bak")
        klavyeOtursun()
        r.onNodeWithContentDescription("Sonraki madde").performClick(); bekle("Yazdıklarınız kaydedilsin mi?")
        tikla("Yazmaya dön"); assertTrue(gorunur("TCK · Madde 81") && gorunur("Emsal bak"))
        geri(); bekle("Yazdıklarınız kaydedilsin mi?"); tikla("Kaydetme")
        r.waitUntil(5_000) { vm.aktif < 0 }
        ui { vm.maddeAc("TCK", "81") }; bekle("TCK · Madde 81"); assertFalse(gorunur("Emsal bak"))
        alan().performTextInput("Kalıcı not")
        klavyeOtursun()
        r.onNodeWithContentDescription("Sonraki madde").performClick(); bekle("Yazdıklarınız kaydedilsin mi?")
        r.onAllNodesWithText("Kaydet").onLast().performClick(); bekle("TCK · Madde 82")
        r.waitUntil(5_000) { runBlocking { dd.notListe() }.singleOrNull()?.metin == "Kalıcı not" && vm.taslaklar!!.isEmpty() }
        ui { vm.maddeSec(vm.aktif - 1) }; bekle("Kalıcı not")
        // Kaydet düğmesi de notu yazar, taslak bırakmaz.
        alan("Kalıcı not").performTextReplacement("Düzeltilmiş not"); klavyeOtursun(); r.onAllNodesWithText("Kaydet").onFirst().performScrollTo().performClick()
        r.waitUntil(5_000) { runBlocking { dd.notListe() }.single().metin == "Düzeltilmiş not" && vm.taslaklar!!.isEmpty() }
        ui { vm.maddeSec(vm.aktif + 1) }; bekle("TCK · Madde 82")
    }

    // ---------- Tutar, tarih, saat ----------

    @Test fun fazla_odeme_ayri_gorunur() {
        ornekDosya()
        runBlocking { val m = dd.dosyaListe().first { it.muvekkil == "Mehmet Demir" }; dd.tahsilatEkle(Tahsilat(dosyaId = m.id, tutar = 1_000_000, zaman = ms(-1))) }
        ui { vm.sekme = 5 }
        // 45.000,50 + 1.850 - 12.500,75; Mehmet'in fazla ödediği 10.000 düşülmez
        bekle("34.349,75 ₺"); bekle("Fazla ödeme toplamı 10.000 ₺")
        r.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("10.000 ₺ fazla", substring = true)); cek("64_fazla_odeme")
        r.onNodeWithText("Mehmet Demir").performClick(); bekle("FAZLA ÖDEME"); cek("65_fazla_odeme_detay")
    }

    /** Süre ekranından dosyaya: kayıt, hatırlatmalar, düzeltme, bitirme. */
    @Test fun sure_dosyaya_kaydedilir_duzeltilir_ve_biter() {
        val id = runBlocking { dd.dosyaKaydet(Dosya(muvekkil = "Süre Testi", mahkeme = "Ankara 3. Aile")) }
        fun isler() = Hatirlatma.liste(ctx).filter { it.gorev }
        ui { vm.sekme = 5 }; bekle("Süre Testi"); tikla("Süre Testi"); bekle("Süre ya da iş eklenmedi"); cek("80_bos_dosya")
        r.onNodeWithText("Bu dosya için süre hesapla").performScrollTo().performClick(); bekle("Süre Testi dosyası için"); cek("81_sure_dosya")
        r.onNodeWithText("Kaydet ve hatırlat").performScrollTo().performClick(); bekle("Dosya: Süre Testi"); cek("82_sure_kaydet")
        tikla("Kaydet")
        r.waitUntil(10_000) { runBlocking { dd.gorevListe() }.isNotEmpty() }
        val g = runBlocking { dd.gorevListe() }.single()
        assertTrue("$g", g.dosyaId == id && g.sure && g.hatirlat == "3,1" && g.aciklama.startsWith("Başlangıç ") && g.aciklama.endsWith("HMK m.345"))
        r.waitUntil(10_000) { isler().size == 2 }
        assertTrue(isler()[0].metin, isler()[0].metin == "3 gün sonra son gün: ${g.baslik} · Süre Testi" && isler()[1].metin.startsWith("Yarın son gün: "))
        bekle("Süre Süre Testi dosyasına kaydedildi"); tikla("Dosyayı aç"); bekle("gün kaldı"); cek("83_dosyada_sure")
        // Düzeltme: gün öncesi seçimi değişince hatırlatmalar da değişir
        r.onNodeWithText("⏳ ${g.baslik}", substring = true).performScrollTo().performClick(); bekle("Süreyi düzenle"); cek("84_sure_duzenle")
        tikla("3 gün önce"); tikla("1 hafta önce"); r.onAllNodesWithText("Kaydet").onLast().performClick()
        r.waitUntil(10_000) { runBlocking { dd.gorevListe() }.single().hatirlat == "7,1" }
        r.waitUntil(10_000) { isler().map { it.metin.substringBefore(" son gün") } == listOf("7 gün sonra", "Yarın") }
        // Bitince hatırlatma kalkar, kayıt durur
        r.onNodeWithContentDescription("Bitti olarak işaretle", substring = true).performScrollTo().performClick()
        r.waitUntil(10_000) { runBlocking { dd.gorevListe() }.single().bitti && isler().isEmpty() }
        cek("85_sure_bitti")
        // Bildirimden dosyaya
        ui { vm.sekmeSec(Sekme.KANUNLAR); vm.bildirimdenAc("${Hatirlatma.GOREV}${g.id}") }; bekle("Süreler ve işler")
        assertEquals(id, vm.dosyaId)
    }

    @Test fun is_eklenir_odeme_tarihi_ve_durusma_duzeltilir() {
        runBlocking { val x = dd.dosyaKaydet(Dosya(muvekkil = "Düzeltme Testi", ucret = 1_000_000)); dd.durusmaEkle(Durusma(dosyaId = x, zaman = ms(5), aciklama = "İlk")); dd.tahsilatEkle(Tahsilat(dosyaId = x, tutar = 100_000, zaman = ms(-4), aciklama = "Peşin")) }
        ui { vm.sekme = 5 }; bekle("Düzeltme Testi"); r.onAllNodesWithText("Düzeltme Testi").onFirst().performScrollTo().performClick(); bekle("KALAN BAKİYE")
        r.onAllNodesWithText("Ekle")[1].performScrollTo().performClick(); bekle("İş ekle")
        r.onNodeWithText("Yapılacak iş", substring = true).performTextInput("Harcı yatır"); klavyeOtursun(); tikla("Günsüz"); cek("86_is_ekle")
        r.onAllNodesWithText("Ekle").onLast().performClick()
        r.waitUntil(10_000) { runBlocking { dd.gorevListe() }.singleOrNull()?.let { it.baslik == "Harcı yatır" && it.gun == 0L && it.hatirlat == "" } == true }
        r.onNodeWithText("Peşin", substring = true).performScrollTo().performClick(); bekle("Ödemeyi düzenle")
        r.onNodeWithText("Tutar (₺)").performTextReplacement("2500,50"); cek("87_odeme_duzenle"); tikla("Kaydet")
        r.waitUntil(10_000) { runBlocking { dd.tahsilatListe() }.single().let { it.tutar == 250_050L && it.zaman == ms(-4) && it.aciklama == "Peşin" } }
        bekle("7.499,50 ₺")
        r.onNodeWithText("İlk", substring = true).performScrollTo().performClick(); bekle("Duruşmayı düzenle"); cek("88_durusma_duzenle")
        r.onNodeWithText("Açıklama", substring = true).performTextReplacement("Keşif"); klavyeOtursun(); tikla("Kaydet")
        r.waitUntil(10_000) { runBlocking { dd.durusmaListe() }.single().let { it.aciklama == "Keşif" && it.zaman == ms(5) } }
        bekle("Keşif")
    }

    @Test fun dosya_listesi_aranir_suzulur_siralanir() {
        ornekDosya(); runBlocking { dd.dosyaKaydet(Dosya(muvekkil = "Çiğdem Ak", kapali = true)) }
        ui { vm.sekme = 5 }; bekle("Yaklaşanlar"); cek("89_dosya_listesi")
        fun liste(ad: String) = r.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(ad, substring = true))
        liste("Sıra: "); r.onNodeWithText("Müvekkil, esas no", substring = true).performTextInput("aile"); r.waitUntil(5_000) { !gorunur("Çiğdem Ak") }
        // Sonuç, kaydırmadan ve klavye açıkken görünür
        klavyeOtursun(); r.onNodeWithText("Mehmet Demir").assertIsDisplayed(); cek("90_dosya_arama")
        r.onNodeWithContentDescription("Temizle").performClick(); r.onNode(hasImeAction(ImeAction.Search)).performImeAction(); klavyeOtursun(); r.onNode(hasText("Kapalı") and hasClickAction()).performScrollTo().performClick(); liste("Çiğdem Ak"); r.waitUntil(5_000) { !gorunur("Mehmet Demir") }
        r.onNode(hasText("Hepsi") and hasClickAction()).performScrollTo().performClick(); r.onNodeWithText("Sıra: ", substring = true).performScrollTo().performClick(); tikla("Müvekkil adı")
        r.waitUntil(5_000) { vm.dosyaSira == DosyaSira.AD }; cek("91_dosya_sirali")
        ui { vm.dosyaSirala(DosyaSira.YENI) }
    }

    @Test fun durusma_saati_kadrandan_secilir() {
        runBlocking { dd.dosyaKaydet(Dosya(muvekkil = "Saat Testi")) }
        ui { vm.sekme = 5 }; bekle("Saat Testi"); tikla("Saat Testi")
        r.onAllNodesWithText("Ekle")[0].performScrollTo().performClick(); bekle("Duruşma ekle"); cek("66_durusma_ekle")
        r.onNodeWithText("Saat: 10.00").performClick(); r.waitForIdle(); cek("67_saat")
        r.onNodeWithContentDescription("14 ", substring = true).performClick(); r.waitForIdle()
        tikla("Tamam"); bekle("Saat: 14.00")
        r.onNodeWithText("Gün: ", substring = true).performClick(); r.waitForIdle(); cek("68_tarih"); tikla("Tamam")
        r.onNodeWithText("Açıklama", substring = true).performTextInput("Tanık")
        klavyeOtursun()
        r.onAllNodesWithText("Ekle").onLast().performClick()
        r.waitUntil(5_000) { runBlocking { dd.durusmaListe() }.isNotEmpty() }
        val u = runBlocking { dd.durusmaListe() }.single()
        assertEquals(LocalDate.now().plusDays(7).atTime(14, 0), java.time.Instant.ofEpochMilli(u.zaman).atZone(ZoneId.systemDefault()).toLocalDateTime())
        assertEquals("Tanık", u.aciklama)
    }

    // ---------- Büyük kayıtlar ----------

    @Test fun dev_karar_acilir_saklanir_dosya_olarak_paylasilir() {
        val paragraf = "Davacı vekili, müvekkilinin alacağının ödenmediğini ileri sürerek davanın kabulünü istemiştir. ".repeat(12).trim()
        val metin = List(2_400) { "$it. $paragraf" }.joinToString("\n") // 2,7 milyon harf: tek satır sınırının üstünde
        val k = KararKayit("dev", "Hukuk Genel Kurulu", "2024/1", "2025/1", "01.02.2025", "Ankara", "BOZMA", "Alacak", metin, 1)
        runBlocking { md.kararKaydet(k); assertEquals(metin, md.kararMetni("dev")); assertEquals(1, Yedek.topla(ctx).karar.count { it.metin == metin }) }
        r.waitUntil(10_000) { vm.kayitlar.value.any { it.id == "dev" } }
        ui { vm.sekme = 3 }; bekle("Hukuk Genel Kurulu")
        val bas = SystemClock.uptimeMillis()
        tikla("Hukuk Genel Kurulu"); bekle("0. Davacı vekili")
        println("SURE dev karar ${SystemClock.uptimeMillis() - bas} ms")
        r.onAllNodes(hasScrollToIndexAction()).onLast().performScrollToIndex(1_200); bekle("1199. Davacı vekili"); cek("69_dev_karar")
        ui { metinPaylas(r.activity, metin, "Hukuk Genel Kurulu, 2024/1 E.") }
        val f = File(ctx.cacheDir, "paylasilan/Hukuk_Genel_Kurulu_2024_1_E.txt")
        assertTrue("${f.parentFile?.list()?.toList()}", f.length() > 2_700_000)
        SystemClock.sleep(2_000); cek("70_paylas"); geriTusu()
        runBlocking { md.kararSil("dev") }
    }

    @Test fun ikiyuz_dosya_ikibin_odeme() {
        runBlocking {
            for (i in 1..200) {
                val id = dd.dosyaKaydet(Dosya(muvekkil = "Müvekkil $i", mahkeme = "Ankara $i. İş Mahkemesi", ucret = 10_000_00, eklenme = i.toLong()))
                repeat(10) { dd.tahsilatEkle(Tahsilat(dosyaId = id, tutar = 100_10, zaman = ms(-it.toLong()))) }
                dd.durusmaEkle(Durusma(dosyaId = id, zaman = ms(i.toLong())))
            }
        }
        r.waitUntil(30_000) { vm.tahsilatlar.value.size == 2_000 && vm.durusmalar.value.size == 200 }
        val bas = SystemClock.uptimeMillis()
        // 200 × (10.000 - 10 × 100,10)
        ui { vm.sekme = 5 }; bekle("1.799.800 ₺")
        r.onNode(hasScrollToIndexAction()).performScrollToIndex(180)
        r.waitForIdle()
        println("SURE 200 dosya ${SystemClock.uptimeMillis() - bas} ms"); cek("71_ikiyuz_dosya")
    }

    // ---------- Hata kaydı ve temizlik ----------

    @Test fun hata_kaydinda_muvekkil_bilgisi_yoktur() {
        Hata.sil(ctx)
        Hata.yaz(ctx, "Deneme", IllegalStateException("Ayşe Yılmaz 45.000", android.database.sqlite.SQLiteException("INSERT Mehmet Demir")))
        val m = Hata.metin(ctx)
        assertTrue(m, "IllegalStateException" in m && "sebebi: android.database.sqlite.SQLiteException" in m && "EkranTesti" in m && "Deneme" in m)
        assertFalse(m, "Ayşe" in m || "45.000" in m || "Mehmet" in m)
        repeat(25) { Hata.yaz(ctx, "Deneme $it", RuntimeException()); SystemClock.sleep(3) }
        assertEquals(20, Hata.sayi(ctx))
        ui { vm.ayarGoster = true }; r.onNodeWithText("🛠️ Hata kaydı").performScrollTo(); bekle("20 hata kaydı var"); cek("72_hata_kaydi")
        r.onNodeWithText("Göster").performScrollTo().performClick(); bekle("java.lang.RuntimeException"); cek("73_hata_metni"); tikla("Kapat")
        r.onNodeWithText("Sil").performScrollTo().performClick(); bekle("Kayıtlı hata yok")
        ui { vm.ayarGoster = false }
    }

    @Test fun artik_dosyalar_silinir_belgeler_durur() {
        ornekDosya()
        val eski = System.currentTimeMillis() - 3 * 86_400_000L
        fun dosya(yer: File, ad: String, eskiMi: Boolean, icerik: String = "x") = File(yer.apply { mkdirs() }, ad).apply { writeText(icerik); if (eskiMi) assertTrue(setLastModified(eski)) }
        val b = belgeKlasor(ctx)
        val kayitli = File(b, "ornek.txt").apply { setLastModified(eski) }
        val resim = dosya(ctx.filesDir, "mizgin.jpg", false)
        val yarim = dosya(b, "foto_1.jpg", true); val yeni = dosya(b, "foto_2.jpg", false); val apk = dosya(File(ctx.cacheDir, "updates"), "update.apk", true)
        runBlocking { artikSil(ctx, dd) }
        assertEquals(listOf(true, false, true, false, false), listOf(kayitli, yarim, yeni, apk, resim).map { it.exists() })
        // Belge kaydı hiç yoksa dolu dosyaya dokunulmaz.
        runBlocking { dd.belgeListe().forEach { dd.belgeSil(it.id) }; val bos = dosya(b, "foto_3.jpg", true, ""); artikSil(ctx, dd); assertFalse(bos.exists()) }
        assertTrue(kayitli.exists())
        yeni.delete(); kayitli.delete()
    }

    // tools/test/ekran.sh bu testi bildirimleri kapatarak ayrıca çalıştırır.
    @Test fun bildirim_kapaliyken_soyler() {
        assumeTrue(arg.getString("bildirim") == "kapali")
        assertFalse(Hatirlatma.izinVar(ctx))
        // İzin hiç verilmemişse ana ekran nedenini söyleyip sorar; Android 13 öncesinde izin sorulmaz.
        assertEquals(Build.VERSION.SDK_INT >= 33, gorunur("Yeni sürüm çıkınca haber verelim mi?"))
        if (Build.VERSION.SDK_INT >= 33) cek("37_bildirim_sor")
        ui { vm.ayarGoster = true }; bekle("Telefonda bu uygulamanın bildirimleri kapalı"); r.onNodeWithText("Bildirimleri aç").performScrollTo(); cek("37_ayar_bildirim"); ui { vm.ayarGoster = false }
        ui { vm.sekme = 4 }; bekle("Süre Hesaplama")
        r.onNodeWithText("Kaydet ve hatırlat").performScrollTo().performClick(); bekle("Süreyi kaydet"); tikla("Kaydet")
        if (Build.VERSION.SDK_INT >= 33) izinPenceresi("permission_deny_button")
        bekle("Bildirimler kapalı"); cek("38_bildirim_kapali")
        if (Build.VERSION.SDK_INT < 33) return
        tikla("Sonra")
        r.onNodeWithText("Kaydet ve hatırlat").performScrollTo().performClick(); bekle("Süreyi kaydet"); tikla("Kaydet")
        izinPenceresi("permission_allow_button")
        r.waitUntil(10_000) { Hatirlatma.izinVar(ctx) }
        r.waitForIdle()
        assertFalse(gorunur("Bildirimler kapalı"))
        cek("39_bildirim_acildi")
        ui { vm.sekmeSec(Sekme.KANUNLAR) }; bekle("haber verelim mi"); tikla("Haber ver"); r.waitUntil(5_000) { !gorunur("haber verelim mi") }
        assertTrue(vm.guncelBildirim)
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

        // Duruşmada müvekkil adı bildirime yazılmaz; ayardan açılabilir.
        fun durusma(gizle: Boolean): String {
            Hatirlatma.adGizleAyarla(ctx, gizle)
            Hatirlatma.goster(ctx, Hatirlatma.Kayit(0, 555, "Yarın duruşma: Ayşe Yılmaz", "5 Ocak 2027 Salı, 10.30", "durusma:999", LocalDate.now().plusDays(1).toEpochDay()))
            r.waitUntil(5_000) { nm.activeNotifications.any { it.id == 555 } }
            val n = nm.activeNotifications.single { it.id == 555 }.notification
            nm.cancelAll()
            r.waitUntil(5_000) { nm.activeNotifications.none { it.id == 555 } }
            return n.extras.getCharSequence("android.title").toString() + "|" + n.extras.getCharSequence("android.text")
        }
        assertEquals("Yarın duruşma: Ayşe Yılmaz|5 Ocak 2027 Salı, 10.30", durusma(false))
        assertEquals("Yarın duruşmanız var|5 Ocak 2027 Salı, 10.30", durusma(true))
    }

    @Test fun yeni_surum_bildirimi_bir_kez_gelir_ve_karti_acar() {
        assumeTrue(arg.getString("bildirim") != "kapali")
        val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
        val js = ctx.getSystemService(android.app.job.JobScheduler::class.java)
        fun bildirim() = nm.activeNotifications.firstOrNull { it.tag == GuncelBildirim.ETIKET }?.notification
        val pref = ctx.getSharedPreferences("guncelleme", Context.MODE_PRIVATE)
        try {
            // Günlük bakış kurulu, ayardan kapanıp açılıyor
            assertTrue(js.getPendingJob(GuncelBildirim.IS)!!.run { isPeriodic && isPersisted && intervalMillis == 86_400_000L })
            ui { vm.guncelBildirimAyarla(false) }; assertEquals(null, js.getPendingJob(GuncelBildirim.IS))
            val s = Surum(90_001, "", null, "- Cümleyle arama güçlendi\n- İkinci satır")
            GuncelBildirim.ekranda = false
            GuncelBildirim.goster(ctx, s); SystemClock.sleep(1_000); assertEquals(null, bildirim())
            ui { vm.guncelBildirimAyarla(true) }; assertTrue(js.getPendingJob(GuncelBildirim.IS) != null)

            // Uygulama ekrandayken gelmez, kapalıyken bir kez gelir
            GuncelBildirim.ekranda = true; GuncelBildirim.goster(ctx, s); SystemClock.sleep(1_000); assertEquals(null, bildirim())
            GuncelBildirim.ekranda = false; GuncelBildirim.goster(ctx, s); r.waitUntil(5_000) { bildirim() != null }
            val n = bildirim()!!
            assertEquals("Yeni sürüm hazır|Güncellemek için dokunun", "${n.extras.getCharSequence("android.title")}|${n.extras.getCharSequence("android.text")}")
            assertEquals("Güncellemek için dokunun.\nCümleyle arama güçlendi", n.extras.getCharSequence("android.bigText").toString())
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("cmd statusbar expand-notifications").close()
            SystemClock.sleep(2_500); cek("41_guncelleme_bildirimi")
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("cmd statusbar collapse").close(); SystemClock.sleep(1_500)
            GuncelBildirim.kaldir(ctx); r.waitUntil(5_000) { bildirim() == null }
            GuncelBildirim.goster(ctx, s); SystemClock.sleep(1_000); assertEquals("aynı sürüm ikinci kez bildirildi", null, bildirim())

            // Gerçek sunucudaki son deneme sürümü, eski kurulu sürüme göre yenidir. Sunucuya ulaşılamazsa atlanır.
            pref.edit().remove("bildirilen").commit()
            val ulasildi = try { runBlocking { GuncelBildirim.bak(ctx, 1) }; println("CANLI GÜNCELLEME geldi"); true } catch (e: java.io.IOException) { println("CANLI GÜNCELLEME ulaşılamadı: $e"); false }
            if (ulasildi) { r.waitUntil(5_000) { bildirim() != null }; assertTrue(pref.getInt("bildirilen", 0) in 90..90_000) }

            // Dokununca başka yerdeyken bile ana ekranın başındaki kart görünür
            ui { vm.guncel = s; vm.ayarGoster = true; vm.maddeAc("TCK", "81") }; bekle("TCK · Madde 81")
            n.contentIntent.send()
            r.waitUntil(15_000) { !vm.ayarGoster && vm.aktif < 0 }
            bekle("Yeni sürüm var"); r.onNodeWithText("Güncelle").assertIsDisplayed(); cek("42_guncelleme_karti")
        } finally {
            GuncelBildirim.kaldir(ctx); pref.edit().clear().commit()
            ui { vm.guncel = null; vm.ayarGoster = false; vm.guncelBildirimAyarla(true) }
        }
    }

    private val ornek = org.json.JSONObject(mapOf(
        "bildirimBaslik" to "Örnek bildirim", "bildirimMetin" to "Örnek m. 1 – Örnek başlık", "kanun" to "Örnek Kanun", "kisa" to "ÖRN", "ust" to "Örnek bölüm",
        "no" to "1", "baslik" to "Örnek başlık", "tarih" to "Kabul tarihi: 1.1.2026", "dip" to "Örnek dipnot.",
        "metin" to "(1) Birinci fıkra örneği, birkaç satır sürsün diye biraz uzun yazıldı.\n(2) İkinci fıkra.\n# Örnek kararlar\n> Örnek Daire\n> Esas: 1/1\n> Karar: 1/2\nKarar özeti.\n# Liste\n* Bir\n* İki\n~ İmza satırı",
    )).toString()

    @Test fun ozel_ileti_bir_kez_bildirilir_karti_durur() {
        assumeTrue(arg.getString("bildirim") != "kapali")
        val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
        fun bildirim() = nm.activeNotifications.firstOrNull { it.tag == Ozel.ETIKET }?.notification
        try {
            // Vakti gelmeden görünmez; gelince alarm bildirimi bir kez gönderir
            ui { vm.sekmeSec(Sekme.KANUNLAR); Ozel.kur(ctx, ornek, System.currentTimeMillis() + 3_600_000); Ozel.bildir(ctx) }
            SystemClock.sleep(1_000); assertEquals(null, bildirim()); assertFalse(gorunur("Örnek bildirim"))
            ui { Ozel.kur(ctx, ornek, System.currentTimeMillis() + 5_000) }
            r.waitUntil(180_000) { bildirim() != null }
            assertEquals("Örnek bildirim|Örnek m. 1 – Örnek başlık", bildirim()!!.extras.run { "${getCharSequence("android.title")}|${getCharSequence("android.text")}" })
            // Madde açılana kadar her girişte ortada pencere çıkar; "Sonra" yalnız o girişi geçer, kart durur
            bekle("Sonra"); cek("43_ozel_pencere"); tikla("Sonra"); r.waitUntil(5_000) { !gorunur("Sonra") }
            bekle("Maddeyi aç"); cek("43_ozel_kart")
            ui { Ozel.bildir(ctx) }; bekle("Sonra")

            // Bildirime dokununca madde düzeninde açılır; aramada ve son bakılanlarda yer almaz
            bildirim()!!.contentIntent.send()
            bekle("ÖRN · Madde 1"); r.waitUntil(5_000) { bildirim() == null }; SystemClock.sleep(600); cek("44_ozel_ust")
            r.onNodeWithText("Örnek dipnot.").performScrollTo(); SystemClock.sleep(400); cek("44_ozel_alt")
            geri(); r.waitUntil(5_000) { !gorunur("ÖRN · Madde 1") }
            ui { vm.ara("örnek başlık") }; SystemClock.sleep(1_500); assertTrue(vm.sonuc.none { it.baslik == "Örnek başlık" }); ui { vm.ara("") }
            ui { Ozel.bildir(ctx) }; SystemClock.sleep(800); assertEquals("ikinci kez bildirildi", null, bildirim()); assertFalse("okununca pencere yine çıktı", gorunur("Sonra"))

            // Yeni sürüm metni değiştirirse okunmuş madde yeni metni gösterir, yeniden bildirilmez
            ui { Ozel.yenile(ctx, ornek.replace("İkinci fıkra.", "Değişen fıkra."), 0); Ozel.bildir(ctx) }
            SystemClock.sleep(800); assertEquals("değişen metin yeniden bildirildi", null, bildirim()); assertFalse(gorunur("Sonra"))

            // Kart okunduktan sonra da durur ve yeniden açar; silinince geriye bir şey kalmaz
            bekle("Örnek bildirim"); tikla("Maddeyi aç"); bekle("ÖRN · Madde 1"); bekle("Kabul tarihi: 1.1.2026"); bekle("(2) Değişen fıkra."); geri()
            ui { Ozel.sil(ctx) }
            r.waitUntil(5_000) { !gorunur("Örnek bildirim") }
            assertTrue(ctx.getSharedPreferences("ozel", Context.MODE_PRIVATE).all.isEmpty())
        } finally { ui { Ozel.sil(ctx) } }
    }
}
