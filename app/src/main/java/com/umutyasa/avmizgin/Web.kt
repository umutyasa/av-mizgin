package com.umutyasa.avmizgin

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private fun tarayicidaAc(ctx: Context, u: Uri) = uygulamaAc(ctx, Intent(Intent.ACTION_VIEW, u), "Bu bağlantıyı açacak uygulama bulunamadı")

/** "karararama.danistay.gov.tr" ile "www.danistay.gov.tr" aynı kurumdur: kurum adı ve sonrası karşılaştırılır. */
fun ayniKurum(a: String?, b: String?): Boolean {
    fun kurum(h: String) = h.lowercase(java.util.Locale.ROOT).split('.').takeLast(if (h.endsWith(".tr")) 3 else 2)
    return a != null && b != null && kurum(a) == kurum(b)
}

/** Sayfadaki belgeyi İndirilenler klasörüne indirir. Android 9 ve öncesinde depolama izni istememek için tarayıcıya bırakılır. */
private fun belgeIndir(ctx: Context, sayfa: String?, url: String, tarayici: String?, konum: String?, tur: String?) {
    val u = Uri.parse(url)
    if (u.scheme != "https" && u.scheme != "http") { Toast.makeText(ctx, "Bu belge yalnız tarayıcıda iner", Toast.LENGTH_LONG).show(); sayfa?.let { tarayicidaAc(ctx, Uri.parse(it)) }; return }
    if (Build.VERSION.SDK_INT < 29) { tarayicidaAc(ctx, u); return }
    val ad = URLUtil.guessFileName(url, konum, tur)
    try {
        ctx.getSystemService(DownloadManager::class.java).enqueue(
            DownloadManager.Request(u).setTitle(ad).setMimeType(tur).addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url).orEmpty()).addRequestHeader("User-Agent", tarayici.orEmpty())
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED).setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, ad)
        )
        Toast.makeText(ctx, "İndiriliyor: $ad. İndirilenler klasöründe bulabilirsiniz.", Toast.LENGTH_LONG).show()
    } catch (e: RuntimeException) { Hata.yaz(ctx, "Belge indirilirken", e); tarayicidaAc(ctx, u) }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebEkrani(baslik: String, url: String, kapat: () -> Unit) {
    var wv by remember { mutableStateOf<WebView?>(null) }
    var yukleniyor by remember { mutableStateOf(true) }
    var hazir by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf(false) }
    var ilerleme by remember { mutableStateOf(0) }
    var adres by remember { mutableStateOf(url) }
    val ctx = LocalContext.current
    LaunchedEffect(yukleniyor) {
        if (!yukleniyor) { kotlinx.coroutines.delay(1200); hazir = true }
    }
    BackHandler { if (wv?.canGoBack() == true) wv?.goBack() else kapat() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).altaSigdir()) {
        Row(Modifier.fillMaxWidth().background(Lacivert).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(kapat) { Icon(Icons.Rounded.Close, "Kapat", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(baslik, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(Uri.parse(adres).host.orEmpty(), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton({ tarayicidaAc(ctx, Uri.parse(adres)) }) { Icon(Icons.Rounded.OpenInNew, "Tarayıcıda aç", tint = Color.White) }
        }
        if (yukleniyor) LinearProgressIndicator(Modifier.fillMaxWidth())
        Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    setDownloadListener { u, tarayici, konum, tur, _ -> belgeIndir(ctx, adres, u, tarayici, konum, tur) }
                    webViewClient = object : WebViewClient() {
                        /** Başka siteye giden bağlantı uygulamada açılmaz. */
                        override fun shouldOverrideUrlLoading(v: WebView?, r: WebResourceRequest): Boolean {
                            val web = r.url.scheme == "https" || r.url.scheme == "http"
                            if (!r.isForMainFrame || web && ayniKurum(r.url.host, Uri.parse(url).host)) return false
                            tarayicidaAc(ctx, r.url)
                            return true
                        }
                        override fun doUpdateVisitedHistory(v: WebView?, u: String?, yeniden: Boolean) { u?.let { adres = it } }
                        override fun onPageStarted(v: WebView?, u: String?, f: Bitmap?) { yukleniyor = true; u?.let { adres = it } }
                        override fun onPageFinished(v: WebView?, u: String?) { yukleniyor = false }
                        override fun onReceivedError(v: WebView?, r: android.webkit.WebResourceRequest?, e: android.webkit.WebResourceError?) {
                            if (r?.isForMainFrame == true) { hata = true; yukleniyor = false }
                        }
                    }
                    webChromeClient = object : android.webkit.WebChromeClient() {
                        override fun onProgressChanged(v: WebView?, p: Int) { ilerleme = p }
                    }
                    loadUrl(url)
                    wv = this
                }
            },
            onRelease = { it.destroy() },
        )
        if (!hazir || hata) Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            if (hata) {
                Text("⚠️", fontSize = 36.sp)
                Spacer(Modifier.height(12.dp))
                Text("Sayfa açılamadı", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(6.dp))
                Text("İnternet bağlantınızı kontrol edin ya da site geçici olarak yanıt vermiyor olabilir.", fontSize = 14.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button({ hata = false; hazir = false; yukleniyor = true; wv?.loadUrl(url) }) { Text("Yeniden dene") }
            } else {
                CircularProgressIndicator(color = Altin)
                Spacer(Modifier.height(16.dp))
                Text("$baslik sitesine gidiliyor", fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text("Resmî arama sayfası uygulama içinde açılıyor. Lütfen bekleyin.", fontSize = 14.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Text("%$ilerleme", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        }
    }
}
