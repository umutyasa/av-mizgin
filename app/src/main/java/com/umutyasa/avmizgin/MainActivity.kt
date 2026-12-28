package com.umutyasa.avmizgin

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.*
import androidx.compose.runtime.*

class MainActivity : ComponentActivity() {
    private val vm: VM by viewModels()
    // Kamera, dosya seçici, paylaşma gibi bir ekranı uygulama kendisi açtıysa kilit hemen sorulmaz.
    private var disaCikti = false
    private val bildirimIzni = registerForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) vm.bildirimSoruldu(true) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disaCikti = savedInstanceState?.getBoolean("disaCikti") ?: false
        if (savedInstanceState == null) bildirimden(intent)
        setContent { AvTema(vm.tema) { Uygulama(vm) } }
        if (savedInstanceState == null && !vm.kilitli && Ozel.izinSor(this)) bildirimIzni.launch(Manifest.permission.POST_NOTIFICATIONS)
        // Android 8 odağı kalkan kutunun yerine ilk kutuya odak verir: maddeden aramaya dönünce klavye kendiliğinden açılırdı.
        if (Build.VERSION.SDK_INT < 28) findViewById<android.view.ViewGroup>(android.R.id.content).apply {
            isFocusableInTouchMode = true
            defaultFocusHighlightEnabled = false // yoksa bütün ekran hafif gri görünür
            descendantFocusability = android.view.ViewGroup.FOCUS_BEFORE_DESCENDANTS
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        bildirimden(intent)
    }

    private fun bildirimden(i: Intent?) { i?.getStringExtra(Hatirlatma.ANAHTAR)?.let(vm::bildirimdenAc) }

    override fun onStart() {
        super.onStart()
        GuncelBildirim.ekranda = true
        Ozel.bildir(this)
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
        GuncelBildirim.ekranda = false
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
