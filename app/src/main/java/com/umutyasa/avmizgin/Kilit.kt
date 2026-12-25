package com.umutyasa.avmizgin

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private fun kilitServisi(ctx: Context) = ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

/** Telefonda PIN, desen, parola ya da parmak iziyle açılan bir ekran kilidi var mı? */
fun ekranKilidiVar(ctx: Context): Boolean = kilitServisi(ctx).isDeviceSecure

/**
 * Uygulama kilidi. Ayrı pencere olarak açılır, böylece o sırada açık kalan form ve pencereleri de örter;
 * yarım yazılan metin kilidin altında durur. Parmak izi ve PIN telefonun kendi ekranında sorulur.
 */
@Composable
fun KilitEkrani(vm: VM) {
    val ctx = LocalContext.current
    val sonuc = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (it.resultCode == Activity.RESULT_OK) vm.kilidiAc() }
    fun sor() {
        @Suppress("DEPRECATION")
        val i = kilitServisi(ctx).createConfirmDeviceCredentialIntent("Av.Mizgin", "Uygulamayı açmak için telefonunuzun kilidini açın")
        if (i != null) { sonuc.launch(i); return }
        // Telefonun ekran kilidi sonradan kaldırılmış: soracak bir şey kalmadı.
        vm.kilitAyarla(false)
        vm.kilidiAc()
        Toast.makeText(ctx, "Telefonunuzda ekran kilidi kalmadığı için uygulama kilidi kapandı", Toast.LENGTH_LONG).show()
    }
    // Soru ekrandayken telefon döndürülürse ikinci kez sorulmaz.
    var soruldu by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!soruldu) { soruldu = true; sor() } }
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
        val etkinlik = ctx as? Activity
        BackHandler { etkinlik?.moveTaskToBack(true) }
        Surface(Modifier.fillMaxSize(), color = Lacivert, contentColor = Color.White) {
            Column(Modifier.fillMaxSize().background(LACIVERT_ZEMIN).padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.b_kilit), null, Modifier.size(104.dp))
                Spacer(Modifier.height(16.dp))
                Text("Av.Mizgin kilitli", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(24.dp))
                AltinDugme({ sor() }) { Text("Kilidi aç", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
