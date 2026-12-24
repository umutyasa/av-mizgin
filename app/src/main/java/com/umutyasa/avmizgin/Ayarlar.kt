package com.umutyasa.avmizgin

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AyarEkrani(vm: VM) {
    BackHandler { vm.ayarGoster = false }
    val yaz = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> u?.let { vm.yedekYaz(it) } }
    val oku = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { vm.yedekOku(it) } }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            UstBar("Ayarlar", geri = { vm.ayarGoster = false })
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Kart("🎨 Görünüm") {
                    listOf("Sistem temasını kullan", "Açık tema", "Koyu tema").forEachIndexed { i, ad ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(vm.tema == i, { vm.temaSec(i) }); Text(ad)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Okuma yazı boyutu: ${vm.punto}", fontSize = 13.sp)
                    Slider(vm.punto.toFloat(), { vm.punto = it.toInt() }, valueRange = 13f..28f, onValueChangeFinished = { vm.kaydetPunto() })
                }
                Kart("💾 Yedekleme") {
                    Text("Dosyalar, duruşmalar, ödemeler, masraflar, madde notları ve favoriler tek bir dosyaya aktarılır. Belgeler, fotoğraflar, kaydedilen Yargıtay kararları ve süre hatırlatmaları yedeğe girmez. Yedek, dosya kaydı olmayan bir telefona yüklenir.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ yaz.launch("av-mizgin-yedek.json") }, colors = ButtonDefaults.buttonColors(containerColor = Altin, contentColor = Lacivert)) { Text("Dışa aktar") }
                        OutlinedButton({ oku.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("İçe aktar") }
                    }
                    vm.bildirim?.let { Spacer(Modifier.height(8.dp)); Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                }
                Kart("ℹ️ Hakkında") {
                    Text("${if (BuildConfig.DENEME) "Av.Mizgin Deneme" else "Av.Mizgin"} · sürüm ${BuildConfig.VERSION_CODE}", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("Kanun metinleri mevzuat.gov.tr adresinden 28.11.2026 tarihinde alınmış güncel (konsolide) sürümlerdir. Yargıtay kararları resmî karar arama servisinden canlı çekilir.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text("Bu uygulama hukuki danışmanlık değildir. Süre hesaplamaları yardımcı araçtır; önemli işlemlerde resmî kaynaklardan doğrulayın.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Kart(baslik: String, icerik: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) {
            Text(baslik, fontWeight = FontWeight.SemiBold, color = Altin)
            Spacer(Modifier.height(8.dp))
            icerik()
        }
    }
}
