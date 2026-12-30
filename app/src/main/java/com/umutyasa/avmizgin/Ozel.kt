package com.umutyasa.avmizgin

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

/**
 * Tek seferlik özel ileti. Metni açıkta görünmesin diye pakette şifreli durur (assets/ozel).
 * Kanun verisinden, aramadan, favorilerden ve yedekten ayrıdır. Geçicidir: ileride bu dosya, assets/ozel ve "Ozel." geçen satırlar birlikte kaldırılacak.
 */
object Ozel {
    const val ANAHTAR = "ozel"
    const val ETIKET = "ozel"
    private const val KANAL = "ozel"
    private const val NO = 7002

    /** @param satirlar "# " başlık, "> " künye, "* " liste, "~ " imza, işaretsiz paragraf @param dip en alttaki açıklama */
    class Icerik(o: JSONObject) {
        val bildirimBaslik: String = o.getString("bildirimBaslik")
        val bildirimMetin: String = o.getString("bildirimMetin")
        val kanun: String = o.getString("kanun")
        val kisa: String = o.getString("kisa")
        val ust: String = o.getString("ust")
        val no: String = o.getString("no")
        val baslik: String = o.getString("baslik")
        val tarih: String = o.optString("tarih")
        val satirlar: List<String> = o.getString("metin").split('\n')
        val dip: String = o.getString("dip")
    }

    /** Vakti gelmiş ileti; ana ekranda kartı görünür. */
    var bekleyen by mutableStateOf<Icerik?>(null)
        private set
    /** Madde daha hiç açılmadıysa her girişte ekranın ortasında çıkan pencere; gözden kaçmasın. */
    var pencere by mutableStateOf(false)
    /** Şu an ekranda okunan ileti. */
    var acik by mutableStateOf<Icerik?>(null)

    private fun pref(ctx: Context) = ctx.getSharedPreferences("ozel", Context.MODE_PRIVATE)

    /** Pakette ileti varsa ilk açılışta bir kez kurar, metni değiştiyse yeniler. Test derlemesinde çalışmaz: ekran görüntülerine girmesin. */
    suspend fun basla(ctx: Context) {
        if (BuildConfig.DEBUG) return
        val i = withContext(Dispatchers.IO) {
            try { ctx.assets.open("ozel/1").use { SifreliOku(it, "69GP-VGGG-RXKH").readBytes().toString(Charsets.UTF_8) } } catch (_: IOException) { null }
        }
        if (i != null) yenile(ctx, i, System.currentTimeMillis() + 60_000)
    }

    /** İleti yoksa kurar. Önceki sürümden kalan metni değiştirir; vakti, bildirildiği ve okunduğu bilgisi aynı kalır. */
    fun yenile(ctx: Context, icerik: String, vakit: Long) {
        when (pref(ctx).getString("icerik", null)) {
            icerik -> return
            null -> kur(ctx, icerik, vakit)
            else -> {
                pref(ctx).edit().putString("icerik", icerik).apply()
                if (bekleyen != null) bekleyen = Icerik(JSONObject(icerik))
            }
        }
    }

    /** Android 13 ve üstünde bildirim izni kendiliğinden gelmez: ileti okunmadıysa ilk açılışta bir kez sorulur. */
    fun izinSor(ctx: Context): Boolean {
        if (BuildConfig.DEBUG || Build.VERSION.SDK_INT < 33 || pref(ctx).getLong("ilk", 0) > 0) return false
        if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return false
        val p = ctx.getSharedPreferences("veri", Context.MODE_PRIVATE)
        return !p.getBoolean("izinSoruldu", false).also { p.edit().putBoolean("izinSoruldu", true).apply() }
    }

    /** İletiyi saklar ve [vakit] gelince bildirilmek üzere kurar. Önceki ileti ve okunma bilgisi silinir. */
    fun kur(ctx: Context, icerik: String, vakit: Long) {
        sil(ctx)
        pref(ctx).edit().putString("icerik", icerik).putLong("vakit", vakit).apply()
        ctx.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, vakit, bekleyenNiyet(ctx))
    }

    /** Uygulama açılırken: vakti gelen iletinin kartını gösterir, okunduktan sonra da kart durur. Telefon yeniden başladıysa bildirimi yine kurar. */
    fun bak(ctx: Context) {
        val p = pref(ctx)
        val s = p.getString("icerik", null) ?: return
        val vakit = p.getLong("vakit", 0)
        when {
            System.currentTimeMillis() >= vakit -> {
                if (bekleyen == null) bekleyen = Icerik(JSONObject(s))
                pencere = p.getLong("ilk", 0) == 0L
            }
            else -> ctx.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, vakit, bekleyenNiyet(ctx))
        }
    }

    /** Vakti geldi: kart çıkar, bildirim bir kez gönderilir. */
    fun bildir(ctx: Context) {
        bak(ctx)
        val i = bekleyen ?: return
        if (pref(ctx).getBoolean("bildirildi", false) || pref(ctx).getLong("ilk", 0) > 0) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(KANAL, "Mevzuat", NotificationManager.IMPORTANCE_HIGH))
        val ac = PendingIntent.getActivity(
            ctx, NO, Intent(ctx, MainActivity::class.java).putExtra(Hatirlatma.ANAHTAR, ANAHTAR).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, KANAL).setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(i.bildirimBaslik).setContentText(i.bildirimMetin).setStyle(NotificationCompat.BigTextStyle().bigText(i.bildirimMetin))
            .setContentIntent(ac).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).build()
        try { nm.notify(ETIKET, NO, n) } catch (_: SecurityException) { return }
        pref(ctx).edit().putBoolean("bildirildi", true).apply()
    }

    fun ac(ctx: Context) {
        bak(ctx)
        acik = bekleyen ?: return
        pencere = false
        ctx.getSystemService(NotificationManager::class.java).cancel(ETIKET, NO)
        if (pref(ctx).getLong("ilk", 0) == 0L) pref(ctx).edit().putLong("ilk", System.currentTimeMillis()).apply()
    }

    fun sil(ctx: Context) {
        pref(ctx).edit().clear().apply()
        ctx.getSystemService(AlarmManager::class.java).cancel(bekleyenNiyet(ctx))
        ctx.getSystemService(NotificationManager::class.java).cancel(ETIKET, NO)
        bekleyen = null; acik = null; pencere = false
    }

    private fun bekleyenNiyet(ctx: Context) =
        PendingIntent.getBroadcast(ctx, NO, Intent(ctx, OzelAlici::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

class OzelAlici : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) = Ozel.bildir(ctx)
}

/** Madde açılana kadar her girişte çıkar. "Sonra" yalnız bu giriş için kapatır. */
@Composable
fun OzelPencere(i: Ozel.Icerik, ac: () -> Unit) {
    val r = MaterialTheme.colorScheme
    Dialog({ Ozel.pencere = false }, DialogProperties(dismissOnClickOutside = false)) {
        Surface(shape = RoundedCornerShape(24.dp), color = r.surface, shadowElevation = 12.dp) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                EmojiResmi("⚖️", 56.dp)
                Spacer(Modifier.height(14.dp))
                Text(
                    i.bildirimBaslik, Modifier.semantics { heading() }, fontSize = 21.sp, lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center, color = r.primary,
                )
                Spacer(Modifier.height(8.dp))
                Text(i.bildirimMetin, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, color = r.onSurfaceVariant)
                Spacer(Modifier.height(22.dp))
                AltinDugme(ac, Modifier.fillMaxWidth()) { Text("Maddeyi aç") }
                TextButton({ Ozel.pencere = false }, Modifier.padding(top = 4.dp)) { Text("Sonra") }
            }
        }
    }
}

/** Ana ekrandaki kart: bildirimi kaçıran da buradan açar. */
@Composable
fun OzelKarti(i: Ozel.Icerik, ac: () -> Unit) {
    Kutu(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text("⚖️ ${i.bildirimBaslik}", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(i.bildirimMetin, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(ac, contentPadding = PaddingValues(0.dp)) { Text("Maddeyi aç") }
        }
    }
}

/** Madde okuma ekranıyla aynı düzen. */
@Composable
fun OzelEkran(vm: VM, i: Ozel.Icerik) {
    val r = MaterialTheme.colorScheme
    val kapsam = rememberCoroutineScope()
    val kararlar = remember { BringIntoViewRequester() }
    BackHandler { Ozel.acik = null }
    Surface(Modifier.fillMaxSize().belir(Unit, sagdan = true), color = r.background) {
        Column(Modifier.fillMaxSize().altaSigdir()) {
            UstBar("${i.kisa} · Madde ${i.no}", i.kanun, geri = { Ozel.acik = null })
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text(i.kanun.uppercase(Locale("tr", "TR")), fontSize = 11.sp, letterSpacing = 1.sp, color = AltinYazi, fontWeight = FontWeight.Bold)
                Text(i.ust, Modifier.padding(top = 4.dp), fontSize = 13.sp, color = r.onSurfaceVariant)
                Text(
                    "Madde ${i.no}", Modifier.padding(top = 6.dp).semantics { heading() }, fontSize = 30.sp, lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, color = r.primary,
                )
                Text(i.baslik, Modifier.padding(top = 4.dp), fontSize = 17.sp, color = r.onSurfaceVariant)
                if (i.tarih.isNotEmpty()) Text(i.tarih, Modifier.padding(top = 6.dp), fontSize = 13.sp, color = r.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Box(Modifier.size(width = 48.dp, height = 3.dp).clip(RoundedCornerShape(2.dp)).background(Altin))
                Spacer(Modifier.height(12.dp))
                AssistChip(
                    onClick = { kapsam.launch { kararlar.bringIntoView() } },
                    label = { Text("İlgili kararlar") }, leadingIcon = { Icon(Icons.Rounded.Gavel, null, Modifier.size(18.dp), tint = AltinYazi) },
                )
                Spacer(Modifier.height(10.dp))
                Satirlar(vm, i, Modifier.bringIntoViewRequester(kararlar))
                Text(i.dip, Modifier.padding(top = 24.dp), fontSize = 11.sp, lineHeight = 15.sp, color = r.onSurfaceVariant.copy(alpha = 0.8f))
            }
            Surface(color = r.surface, shadowElevation = 6.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (vm.punto > 13) { vm.punto -= 1; vm.kaydetPunto() } }) { Icon(Icons.Rounded.Remove, "Küçült") }
                    Text("Aa", fontWeight = FontWeight.Bold)
                    IconButton(onClick = { if (vm.punto < 28) { vm.punto += 1; vm.kaydetPunto() } }) { Icon(Icons.Rounded.Add, "Büyüt") }
                }
            }
        }
    }
}

/** @param ilkKunye ilk karar künyesinin yeri; "İlgili kararlar" oraya kaydırır */
@Composable
private fun Satirlar(vm: VM, i: Ozel.Icerik, ilkKunye: Modifier) {
    val r = MaterialTheme.colorScheme
    val boy = vm.punto
    @Composable
    fun yazi(s: String, mod: Modifier = Modifier, egik: Boolean = false) = Text(
        s, mod, fontSize = boy.sp, lineHeight = (boy * 1.6f).sp, fontFamily = FontFamily.Serif,
        fontStyle = if (egik) FontStyle.Italic else null, color = if (egik) r.onSurfaceVariant else r.onBackground,
    )
    val l = i.satirlar
    val ilk = l.indexOfFirst { it.startsWith("> ") }
    var n = 0
    while (n < l.size) {
        val s = l[n]
        when {
            s.startsWith("> ") -> {
                val son = (n until l.size).firstOrNull { !l[it].startsWith("> ") } ?: l.size
                val k = l.subList(n, son).map { it.drop(2) }
                Kutu((if (n == ilk) ilkKunye else Modifier).fillMaxWidth().padding(bottom = 10.dp)) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(k[0], fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif, fontSize = 15.sp, color = r.primary)
                        k.drop(1).forEach { Text(it, fontSize = 13.sp, color = r.onSurfaceVariant) }
                    }
                }
                n = son; continue
            }
            s.startsWith("# ") -> Row(Modifier.padding(top = 10.dp, bottom = 12.dp).height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(Altin))
                Spacer(Modifier.width(10.dp))
                Text(s.drop(2), Modifier.semantics { heading() }, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, color = r.primary)
            }
            s.startsWith("* ") -> Row(Modifier.padding(bottom = if (l.getOrNull(n + 1)?.startsWith("* ") == true) 6.dp else 14.dp)) {
                yazi("•", Modifier.width(18.dp)); yazi(s.drop(2))
            }
            s.startsWith("~ ") -> {
                HorizontalDivider(Modifier.padding(top = 6.dp, bottom = 14.dp), color = r.outlineVariant)
                yazi(s.drop(2), egik = true)
            }
            else -> yazi(s, Modifier.padding(bottom = 14.dp))
        }
        n++
    }
}
