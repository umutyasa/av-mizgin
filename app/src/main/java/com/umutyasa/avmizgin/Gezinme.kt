package com.umutyasa.avmizgin

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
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
                        selected = sekme == i, onClick = { vm.sekmeSec(i) },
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
