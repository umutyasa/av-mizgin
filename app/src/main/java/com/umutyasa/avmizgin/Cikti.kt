package com.umutyasa.avmizgin

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

// Word çıktısı ve hesap sonuçlarının paylaşılması, dosyaya eklenmesi.

/** Dosya adında kullanılamayan karakterler atılır. */
private fun dosyaAdi(ad: String) = ad.replace(Regex("[^\\p{L}\\d .-]+"), " ").replace(Regex("\\s+"), " ").trim(' ', '.').take(80).ifEmpty { "Belge" }

private fun wordUri(ctx: Context, ad: String, metin: String, dilekce: Boolean): Uri {
    val f = File(File(ctx.cacheDir, "paylasilan").apply { mkdirs() }, dosyaAdi(ad) + ".docx")
    f.writeBytes(wordBelgesi(metin, dilekce))
    return FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
}

fun wordPaylas(ctx: Context, ad: String, metin: String, dilekce: Boolean) {
    val uri = wordUri(ctx, ad, metin, dilekce)
    val i = Intent(Intent.ACTION_SEND).setType(WORD_TURU).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    i.clipData = ClipData.newRawUri(ad, uri)
    ctx.startActivity(Intent.createChooser(i, null))
}

fun wordAc(ctx: Context, ad: String, metin: String, dilekce: Boolean) =
    uygulamaAc(ctx, Intent(Intent.ACTION_VIEW).setDataAndType(wordUri(ctx, ad, metin, dilekce), WORD_TURU).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Word belgesi açacak uygulama bulunamadı. Paylaş ile gönderebilirsiniz.")

/** "Paylaş" düğmesinin menüsü. */
@Composable
fun CiktiMenusu(acik: Boolean, kapat: () -> Unit, ad: String, metin: () -> String, dilekce: Boolean, dosyaya: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    DropdownMenu(acik, kapat) {
        DropdownMenuItem({ Text("Word dosyası olarak paylaş") }, { kapat(); wordPaylas(ctx, ad, metin(), dilekce) })
        DropdownMenuItem({ Text("Word'de aç") }, { kapat(); wordAc(ctx, ad, metin(), dilekce) })
        DropdownMenuItem({ Text("Metin olarak paylaş") }, { kapat(); metinPaylas(ctx, metin(), ad) })
        if (dosyaya != null) DropdownMenuItem({ Text("Dosyanın belgelerine ekle") }, { kapat(); dosyaya() })
    }
}

/** Hesap sonucunun altındaki iki düğme: paylaş ve dosyaya ekle. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SonucIslemleri(vm: VM, ad: String, metin: () -> String) {
    val dosyalar = vm.dosyalar.collectAsState().value
    var menu by remember { mutableStateOf(false) }
    var secim by rememberSaveable { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            OutlinedButton({ menu = true }) { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Paylaş") }
            CiktiMenusu(menu, { menu = false }, ad, metin, dilekce = false)
        }
        if (dosyalar.any { !it.kapali }) OutlinedButton({ secim = true }) { Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Dosyaya ekle") }
    }
    if (secim) DosyaSecPenceresi(dosyalar, { secim = false }) { d -> secim = false; vm.belgeYaz(d, ad, metin(), dilekce = false) }
}
