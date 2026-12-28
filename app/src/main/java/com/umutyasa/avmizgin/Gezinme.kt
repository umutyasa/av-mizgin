package com.umutyasa.avmizgin

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun Uygulama(vm: VM = viewModel()) {
    if (!vm.kilitAcildi) { KilitEkrani(vm); return }
    val sekme = vm.sekme
    // Müvekkil bilgisi son uygulamalar görüntüsüne ve ekran görüntüsüne girmesin. Test derlemesinde görüntü alınabilir.
    val pencere = (LocalContext.current as? Activity)?.window
    LaunchedEffect(sekme) {
        if (sekme == Sekme.DOSYALAR && !BuildConfig.DEBUG) pencere?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else pencere?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    // Aramadan madde ya da karar açılınca klavye metnin üstünde kalmasın.
    val odak = LocalFocusManager.current
    LaunchedEffect(vm.aktif >= 0, vm.acikGoster) { if (vm.aktif >= 0 || vm.acikGoster) odak.clearFocus() }
    val aktifMadde = vm.maddeler.getOrNull(vm.aktif)
    LaunchedEffect(aktifMadde?.kanunKodu, aktifMadde?.maddeNo) {
        aktifMadde?.let { vm.sonEkle(it.kanunKodu, it.maddeNo) }
    }
    BackHandler(enabled = vm.geriVar) { vm.geri() }

    Column(Modifier.fillMaxSize().alpha(if (vm.kilitli) 0f else 1f).background(MaterialTheme.colorScheme.background)) {
        // Telefonun üst çubuğunun arkası; sayfa kaysa da lacivert kalır.
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.safeDrawing).background(Lacivert))
        Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            Katmanlar(vm, sekme, aktifMadde)
        }
    }
    if (vm.kilitli) KilitEkrani(vm)
}

private val MENU = listOf(
    Triple("Kanunlar", Icons.Rounded.LibraryBooks, Sekme.KANUNLAR), Triple("Ara", Icons.Rounded.Search, Sekme.ARA), Triple("İçtihat", Icons.Rounded.Gavel, Sekme.ICTIHAT),
    Triple("Hesap", Icons.Rounded.Event, Sekme.HESAP), Triple("Dosyalar", Icons.Rounded.Folder, Sekme.DOSYALAR),
)

/** Bundan geniş ekranda (tablet, yatay telefon) menü sola geçer, liste ile metin yan yana durur. */
private val GENIS = 700.dp

/** Solda liste, sağda [metin]. Metin yokken liste bütün yeri kaplar; metin açılıp kapanırken liste yerinden oynamaz. */
@Composable
fun IkiBolme(metin: (@Composable () -> Unit)?, liste: @Composable () -> Unit) = Row(Modifier.fillMaxSize()) {
    Box(Modifier.weight(if (metin != null) 0.42f else 1f).fillMaxHeight()) { liste() }
    if (metin != null) {
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.weight(0.58f).fillMaxHeight()) { metin() }
    }
}

/** Menüler ve onların üstünde ya da geniş ekranda yanında açılan madde ile karar; en üstte ayar ve site ekranları. */
@Composable
private fun Katmanlar(vm: VM, sekme: Int, aktifMadde: Madde?) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val genis = maxWidth >= GENIS
    SideEffect { vm.genis = genis }
    val ustte: (@Composable () -> Unit)? = if (vm.acikGoster) ({ KararEkrani(vm) }) else if (aktifMadde != null) ({ OkumaEkrani(vm, aktifMadde) }) else null
    Row(Modifier.fillMaxSize()) {
        if (genis) YanMenu(vm, sekme)
        IkiBolme(ustte.takeIf { genis }) {
            Scaffold(
                contentWindowInsets = if (genis) WindowInsets.navigationBars.only(WindowInsetsSides.Bottom) else WindowInsets(0),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(vm.snack) },
                bottomBar = { if (!genis) AltMenu(vm, sekme) },
            ) { p -> SekmeEkrani(vm, sekme, Modifier.padding(p).consumeWindowInsets(p).imePadding().fillMaxSize()) }
        }
    }
    if (!genis) {
        if (aktifMadde != null) OkumaEkrani(vm, aktifMadde)
        if (vm.acikGoster) KararEkrani(vm)
    }
    if (vm.ayarGoster) AyarEkrani(vm)
    Ozel.acik?.let { OzelEkran(vm, it) }
    vm.web?.let { (b, u) -> WebEkrani(b, u) { vm.web = null } }
    // Pencere ayrı katmandır: uygulama kilitliyken kilit ekranının üstüne çıkmasın.
    val ozel = Ozel.bekleyen
    if (Ozel.pencere && ozel != null && !vm.kilitli) { val ctx = LocalContext.current; OzelPencere(ozel) { Ozel.ac(ctx) } }
}

@Composable
private fun AltMenu(vm: VM, sekme: Int) {
    // Menüde beş ad yan yana sığmalı: telefonun yazısı çok büyükse menü yazısı belli bir boyda durur.
    val yazi = (12f * minOf(1f, 1.2f / LocalDensity.current.fontScale)).sp
    NavigationBar(Modifier.shadow(16.dp, ambientColor = Lacivert, spotColor = Lacivert), containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        MENU.forEach { (ad, ikon, i) ->
            NavigationBarItem(selected = sekme == i, onClick = { vm.sekmeSec(i) }, icon = { Icon(ikon, null) }, label = { Text(ad, fontSize = yazi, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) })
        }
    }
}

@Composable
private fun YanMenu(vm: VM, sekme: Int) {
    Surface(Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
        Column(Modifier.fillMaxHeight().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MENU.forEach { (ad, ikon, i) -> NavigationRailItem(selected = sekme == i, onClick = { vm.sekmeSec(i) }, icon = { Icon(ikon, null) }, label = { Text(ad) }) }
        }
    }
}

@Composable
private fun SekmeEkrani(vm: VM, sekme: Int, mod: Modifier) {
    val kanun = if (sekme == Sekme.KANUNLAR) vm.kanunKod else null
    val yerler = rememberSaveableStateHolder()
    Box(mod.belir(kanun ?: sekme, sagdan = kanun != null)) {
        // Listeye dönünce kaldığı yerden sürer. Hesap ve Dosyalar her girişte baştan açılır: eski tarihle hesap yapılmasın.
        if (sekme == Sekme.HESAP) SureAraclari(vm)
        else if (sekme == Sekme.DOSYALAR) DosyaEkrani(vm)
        else yerler.SaveableStateProvider("$sekme $kanun") {
            when {
                kanun != null -> KanunEkrani(vm)
                sekme == Sekme.KANUNLAR -> AnaEkran(vm)
                sekme == Sekme.ARA -> AramaEkrani(vm)
                sekme == Sekme.ICTIHAT -> IctihatEkrani(vm)
                else -> FavoriEkrani(vm)
            }
        }
    }
}
