package com.umutyasa.avmizgin

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebEkrani(baslik: String, url: String, kapat: () -> Unit) {
    var wv by remember { mutableStateOf<WebView?>(null) }
    var yukleniyor by remember { mutableStateOf(true) }
    BackHandler { if (wv?.canGoBack() == true) wv?.goBack() else kapat() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(Lacivert).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(kapat) { Icon(Icons.Filled.Close, "Kapat", tint = Color.White) }
            Text(baslik, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        if (yukleniyor) LinearProgressIndicator(Modifier.fillMaxWidth())
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(v: WebView?, u: String?, f: Bitmap?) { yukleniyor = true }
                        override fun onPageFinished(v: WebView?, u: String?) { yukleniyor = false }
                    }
                    loadUrl(url)
                    wv = this
                }
            },
            onRelease = { it.destroy() },
        )
    }
}
