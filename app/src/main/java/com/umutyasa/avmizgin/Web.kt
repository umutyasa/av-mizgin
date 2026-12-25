package com.umutyasa.avmizgin

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebEkrani(baslik: String, url: String, kapat: () -> Unit) {
    var wv by remember { mutableStateOf<WebView?>(null) }
    var yukleniyor by remember { mutableStateOf(true) }
    var hazir by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf(false) }
    var ilerleme by remember { mutableStateOf(0) }
    LaunchedEffect(yukleniyor) {
        if (!yukleniyor) { kotlinx.coroutines.delay(1200); hazir = true }
    }
    BackHandler { if (wv?.canGoBack() == true) wv?.goBack() else kapat() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(Lacivert).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(kapat) { Icon(Icons.Rounded.Close, "Kapat", tint = Color.White) }
            Text(baslik, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        if (yukleniyor) LinearProgressIndicator(Modifier.fillMaxWidth())
        Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(v: WebView?, u: String?, f: Bitmap?) { yukleniyor = true }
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
