package com.umutyasa.avmizgin

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// Test amaçlı geçici bölüm. Kaldırmak için: bu dosyayı sil, MainActivity'deki "ask/acilis" satırlarını çıkar.
val SOZLER = listOf(
    "Seninle geçen her gün, takvimin en güzel yaprağı.",
    "Gülüşün, en karmaşık günümü bile sadeleştiriyor.",
    "Adın dilimde en tatlı dua.",
    "Yanında zaman değil, huzur akıyor.",
    "Kalbimin en sessiz köşesi bile seni anlatıyor.",
    "Sen varsan, eksik hiçbir şey yok.",
    "Bütün yollar sana çıkıyor, ben de hiç şikâyetçi değilim.",
    "Seni sevmek, hayatın bana verdiği en güzel görev.",
    "Gözlerinin içinde kendimi evimde hissediyorum.",
    "Sen benim en güzel tesadüfüm, en bilinçli kararımsın.",
    "Bir gülüşün yetiyor dünyamı aydınlatmaya.",
    "Sevmek; senin adını her sabah içimden bir kez daha söylemek.",
    "Sen yanımdayken en zor dava bile kolay görünüyor.",
    "Kalbim bir kanun olsa, ilk maddesi sen olurdun.",
    "Seninle en sıradan gün bile bayram.",
    "Sana her baktığımda yeniden âşık oluyorum.",
    "İyi ki varsın, iyi ki benimlesin.",
    "En güzel hukuk, kalplerin birbirine verdiği sözdür.",
    "Sen benim en sevdiğim cümle, en güzel sonum, en güzel başlangıcımsın.",
    "Sesin, günün en sevdiğim bildirimi.",
    "Elini tuttuğumda dünya yavaşlıyor, ben hızlanıyorum.",
    "Seni düşünmek, mutlu olmak için bahane aramamak demek.",
    "Her şey geçer derler; seni sevmek hariç.",
    "Sen gülünce içimde bahar başlıyor.",
    "Sana söyleyemediğim ne varsa, bakışlarımda saklı.",
    "Ömrüme ömür kattın, bana kendimi sevdirdin.",
    "Seninle olmak, hayatımın en doğru kararı.",
    "Yüreğimin tek sahibi, hayatımın en güzel anlamı.",
    "Mizgin, adın bile kalbime iyi geliyor.",
    "Seni seviyorum; dün, bugün ve hep.",
)

private val Pembe = Color(0xFFE91E63)
private val PembeAcik = Color(0xFFFFE4EC)
private val Bordo = Color(0xFF5C1030)

@Composable
private fun AtanKalp(boyut: Int) {
    val t = rememberInfiniteTransition(label = "kalp")
    val s by t.animateFloat(1f, 1.18f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s")
    Text("❤️", fontSize = boyut.sp, modifier = Modifier.scale(s))
}

@Composable
fun AcilisEkrani(kapat: () -> Unit) {
    val soz = remember { SOZLER.random() }
    androidx.compose.ui.window.Dialog(onDismissRequest = kapat) {
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
            Column(
                Modifier.background(Brush.verticalGradient(listOf(Bordo, Pembe))).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AtanKalp(56)
                Spacer(Modifier.height(12.dp))
                Text("Mizgin", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                Spacer(Modifier.height(12.dp))
                Text(soz, color = Color.White.copy(alpha = 0.95f), fontSize = 16.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, lineHeight = 24.sp)
                Spacer(Modifier.height(18.dp))
                Button(kapat, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Bordo)) { Text("💕 Teşekkürler") }
            }
        }
    }
}

@Composable
fun AskEkrani(vm: VM) {
    val ctx = LocalContext.current
    var i by remember { mutableIntStateOf(SOZLER.indices.random()) }
    var otomatik by remember { mutableStateOf(0) }
    LaunchedEffect(otomatik) {
        while (true) { delay(6000); i = (i + 1) % SOZLER.size }
    }
    BackHandler { vm.ask = false }
    Surface(Modifier.fillMaxSize(), color = PembeAcik) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(Bordo).padding(horizontal = 4.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ vm.ask = false }) { Text("←", color = Color.White, fontSize = 22.sp) }
                Text("Mizgin 💗", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
            }
            Column(
                Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AtanKalp(56)
                Spacer(Modifier.height(16.dp))
                Crossfade(i, animationSpec = tween(900), label = "soz") { k ->
                    Text(
                        SOZLER[k], color = Bordo, fontSize = 20.sp, fontStyle = FontStyle.Italic, fontFamily = FontFamily.Serif,
                        textAlign = TextAlign.Center, lineHeight = 30.sp, modifier = Modifier.heightIn(min = 100.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        { i = (i + 1) % SOZLER.size; otomatik++ },
                        colors = ButtonDefaults.buttonColors(containerColor = Pembe),
                    ) { Text("💕 Yeni söz") }
                    OutlinedButton({
                        ctx.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${SOZLER[i]} ❤️"), null,
                        ))
                    }) { Text("Paylaş", color = Bordo) }
                }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(SOZLER) { n, s ->
                    Card(
                        Modifier.fillMaxWidth().clickable { i = n; otomatik++ }, shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                    ) { Text("💗  $s", Modifier.padding(14.dp), color = Bordo, fontSize = 15.sp) }
                }
            }
        }
    }
}
