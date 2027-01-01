package com.umutyasa.avmizgin

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/**
 * Süre ve duruşma hatırlatmaları. Kayıtlar telefonda tutulur.
 * Dosyadaki duruşma, süre ve işlerin hatırlatmaları kayıtlardan üretilir ([esitle]); dosyaya bağlanmayan süreninkini kullanıcı kurar ([sureKur]).
 */
object Hatirlatma {
    const val KANAL = "sure"
    const val DURUSMA = "durusma:"
    const val GOREV = "gorev:"
    const val SURE = "sure:"
    /** Bildirimden açılan uygulamaya giden kayıt anahtarı. */
    const val ANAHTAR = "hatirlatma"
    private const val DENEME = "deneme"
    private const val PREF = "hatirlatma"
    private const val AYRAC = "\u0001"

    /** @param gun olayın günü (epoch gün). Sürüm 44 ve öncesinin kayıtlarında [anahtar] boş, [gun] 0'dır. */
    data class Kayit(val ms: Long, val kod: Int, val metin: String, val tarih: String, val anahtar: String, val gun: Long) {
        val ad: String get() = metin.substringAfter(": ")
        val durusma: Boolean get() = anahtar.startsWith(DURUSMA) || (anahtar.isEmpty() && " duruşma: " in metin)
        val gorev: Boolean get() = anahtar.startsWith(GOREV)
        /** Dosyadaki kayda bağlı: kayıtla birlikte değişir ve silinir, yedeğe ayrıca girmez. */
        val kayittan: Boolean get() = durusma || gorev
        val eskiHesap: Boolean get() = anahtar.isEmpty() && !durusma
    }

    private fun pref(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun oku(ctx: Context): List<Kayit> = (pref(ctx).getStringSet("liste", null) ?: emptySet()).mapNotNull { s ->
        val a = s.split(AYRAC)
        val ms = a[0].toLongOrNull()
        val kod = a.getOrNull(1)?.toIntOrNull()
        if (a.size < 4 || ms == null || kod == null) null
        else Kayit(ms, kod, a[2], a[3], a.getOrElse(4) { "" }, a.getOrNull(5)?.toLongOrNull() ?: 0)
    }

    /** Liste her değiştiğinde artar; Google yedeğine giren kopya bununla yenilenir. */
    val degisim = MutableStateFlow(0)

    private fun yaz(ctx: Context, l: List<Kayit>) {
        val s = l.map { listOf(it.ms, it.kod, it.metin, it.tarih, it.anahtar, it.gun).joinToString(AYRAC) }.toSet()
        pref(ctx).edit().putStringSet("liste", s).apply()
        degisim.update { it + 1 }
    }

    /** Kurulu hatırlatmalar, en yakını önce. */
    fun liste(ctx: Context): List<Kayit> = oku(ctx).filter { it.anahtar != DENEME }.sortedBy { it.ms }

    /** Dosyaya bağlı olmayan süre hatırlatmaları; ötekiler kayıtlardan üretildiği için yedeğe girmez. */
    fun sureler(ctx: Context): List<Kayit> = liste(ctx).filter { !it.kayittan }

    /** Yedekten gelen süre hatırlatmalarını kurar. */
    fun sureEkle(ctx: Context, l: List<Kayit>) = l.forEach { ekle(ctx, it) }

    /** Bildirim gerçekten görünecek mi: hem uygulama izni hem kanal açık olmalı. */
    fun izinVar(ctx: Context): Boolean {
        val nm = NotificationManagerCompat.from(ctx)
        return nm.areNotificationsEnabled() && nm.getNotificationChannel(KANAL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun ms(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    /** Aynı olayın her hatırlatması ayrı numara taşır. */
    private fun kod(anahtar: String, once: Int) = "$anahtar#$once".hashCode()
    /** "3 Ocak, 9 Ocak ve 10 Ocak, 09.00" */
    private fun gunler(l: List<Pair<Int, LocalDateTime>>): String {
        val g = l.map { tarihKisa(it.second.toLocalDate()) }
        return (if (g.size > 1) g.dropLast(1).joinToString() + " ve " + g.last() else g.first()) + ", 09.00"
    }

    private fun bekleyen(ctx: Context, k: Kayit): PendingIntent {
        val i = Intent(ctx, HatirlatAlici::class.java)
            .putExtra("kod", k.kod).putExtra("metin", k.metin).putExtra("tarih", k.tarih).putExtra("anahtar", k.anahtar).putExtra("gun", k.gun)
        return PendingIntent.getBroadcast(ctx, k.kod, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun alarm(ctx: Context) = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private fun kur(ctx: Context, k: Kayit) = alarm(ctx).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, k.ms, bekleyen(ctx, k))

    // Liste okunup değiştirilip yazılır. Yedek geri yüklenirken süreler arka planda, duruşmalar ekranda eklenir; kilit olmazsa biri ötekini siler.
    @Synchronized private fun ekle(ctx: Context, k: Kayit) {
        yaz(ctx, oku(ctx).filter { it.kod != k.kod } + k)
        kur(ctx, k)
    }

    @Synchronized fun iptal(ctx: Context, k: Kayit) {
        alarm(ctx).cancel(bekleyen(ctx, k))
        yaz(ctx, oku(ctx).filter { it.kod != k.kod })
    }

    /** Dosyaya bağlı olmayan süreye hatırlatma kurar; ne zaman geleceğini ya da neden kurulamadığını döner. */
    fun sureKur(ctx: Context, son: LocalDate, baslik: String, onceler: List<Int> = listOf(1)): Pair<Boolean, String> {
        val l = hatirlatmaAnlari(son, onceler, LocalDateTime.now())
        if (l.isEmpty()) return false to "Süre çok yakın ya da geçmiş, hatırlatma kurulamadı"
        val anahtar = "$SURE${son.toEpochDay()}:$baslik"
        // Bir gün öncekinin numarası eski sürümlerinkiyle aynıdır: aynı süre yeniden kurulunca iki kez gelmesin.
        for ((n, t) in l) ekle(ctx, Kayit(ms(t), if (n == 1) anahtar.hashCode() else kod(anahtar, n), "${gunSozu(n)} son gün: $baslik", tarihYaz(son), anahtar, son.toEpochDay()))
        return true to "Hatırlatma kuruldu: ${gunler(l)}"
    }

    /** Kayda bağlı hatırlatmaların geleceği günler; hiçbiri kurulamıyorsa null. */
    fun gelecekler(gun: LocalDate, onceler: List<Int>): String? = hatirlatmaAnlari(gun, onceler, LocalDateTime.now()).takeIf { it.isNotEmpty() }?.let(::gunler)

    /** Hatırlatılacak kayıt. @param soz bildirimde gün sözünden sonra gelen metin */
    private class Olay(val anahtar: String, val gun: LocalDate, val onceler: List<Int>, val soz: String, val tarih: String)

    /**
     * Hatırlatmaları dosya kayıtlarıyla eşitler. Duruşma, iş ya da dosya eklenince, değişince, silinince, kapatılınca
     * ve yedek geri yüklenince çağrılır; böylece silinen kaydın bildirimi gelmez, geri yüklenenin eksik kalmaz.
     */
    @Synchronized fun esitle(ctx: Context, durusmalar: List<Durusma>, dosyalar: List<Dosya>, gorevler: List<Gorev> = emptyList()) {
        val gonderilen = gonderilenler(ctx)
        val acik = dosyalar.filter { !it.kapali }.associateBy { it.id }
        val olaylar = durusmalar.mapNotNull { u ->
            val d = acik[u.dosyaId] ?: return@mapNotNull null
            val z = Instant.ofEpochMilli(u.zaman).atZone(ZoneId.systemDefault())
            Olay("$DURUSMA${u.id}", z.toLocalDate(), onceOku(u.hatirlat), "duruşma: ${d.muvekkil}", "${tarihYaz(z.toLocalDate())}, ${saatYaz(z.toLocalTime())}")
        } + gorevler.filter { !it.bitti && it.gun > 0 }.mapNotNull { g ->
            val d = acik[g.dosyaId] ?: return@mapNotNull null
            val gun = LocalDate.ofEpochDay(g.gun)
            Olay("$GOREV${g.id}", gun, onceOku(g.hatirlat), "${if (g.sure) "son gün" else "yapılacak"}: ${g.baslik}$AD_AYRACI${d.muvekkil}", tarihYaz(gun))
        }
        val simdi = LocalDateTime.now()
        val istenen = olaylar.flatMap { o ->
            val gun = o.gun.toEpochDay()
            // İkinci karşılaştırma: sürüm 116 ve öncesi tek hatırlatmayı numarasız işaretliyordu.
            val gosterildi = (o.onceler + 0).any { isaret(kod(o.anahtar, it).toString(), gun) in gonderilen } || isaret(o.anahtar, gun) in gonderilen
            hatirlatmaAnlari(o.gun, o.onceler, simdi, gosterildi).filter { (n, _) -> isaret(kod(o.anahtar, n).toString(), gun) !in gonderilen }
                .map { (n, t) -> Kayit(ms(t), kod(o.anahtar, n), "${gunSozu(n)} ${o.soz}", o.tarih, o.anahtar, gun) }
        }
        val (eski, diger) = oku(ctx).partition { it.kayittan }
        if (eski.toSet() == istenen.toSet()) return
        eski.filter { it !in istenen }.forEach { alarm(ctx).cancel(bekleyen(ctx, it)) }
        yaz(ctx, diger + istenen)
        istenen.filter { it !in eski }.forEach { kur(ctx, it) }
    }

    /**
     * Telefon yeniden başlayınca, uygulama güncellenince ve uygulama her açıldığında çağrılır.
     * Alarmları yeniden kurar; telefon kapalıyken kaçan ve günü geçmemiş hatırlatmayı hemen gösterir.
     */
    @Synchronized fun yenidenKur(ctx: Context) {
        val simdi = System.currentTimeMillis()
        val bugun = LocalDate.now().toEpochDay()
        for (k in oku(ctx)) when {
            k.ms > simdi -> kur(ctx, k)
            k.gun >= bugun -> if (izinVar(ctx)) goster(ctx, k)
            else -> yaz(ctx, oku(ctx).filter { it.kod != k.kod })
        }
    }

    /** Bildirimlerin gelip gelmediğini denemek için bir dakika sonrasına alarm kurar. */
    fun denemeKur(ctx: Context) {
        val t = LocalDateTime.now().plusMinutes(1)
        ekle(ctx, Kayit(ms(t), DENEME.hashCode(), "Deneme: hatırlatmalar çalışıyor", "Bu bildirimi gördüyseniz telefonunuz sizi uyarabilir.", DENEME, LocalDate.now().toEpochDay()))
    }

    private fun isaret(anahtar: String, gun: Long) = "$anahtar@$gun"
    private const val AD_AYRACI = " · "

    // Gösterilen hatırlatma, uygulama yeniden açılınca ikinci kez kurulmasın.
    private fun gonderilenler(ctx: Context): Set<String> {
        val bugun = LocalDate.now().toEpochDay()
        return (pref(ctx).getStringSet("gonderilen", null) ?: emptySet()).filter { (it.substringAfterLast('@').toLongOrNull() ?: 0) >= bugun }.toSet()
    }

    /** Bildirimi gösterir ve kaydı listeden düşer. İzin kapalıysa kayıt kalır, izin açılınca gösterilir. */
    @Synchronized fun goster(ctx: Context, k: Kayit) {
        if (!izinVar(ctx)) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(KANAL, "Süre hatırlatmaları", NotificationManager.IMPORTANCE_HIGH))
        val ac = PendingIntent.getActivity(
            ctx, k.kod, Intent(ctx, MainActivity::class.java).putExtra(ANAHTAR, k.anahtar).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val kalan = k.gun - LocalDate.now().toEpochDay()
        val tam = if (k.gun > 0 && kalan >= 0) sozuYenile(k.metin, kalan.toInt()) else k.metin
        // Bildirim kilit ekranında da görünür: ayar açıkken müvekkil adı yazılmaz.
        val metin = if (!adGizle(ctx)) tam else if (k.durusma) tam.substringBefore(" duruşma: ") + " duruşmanız var" else if (k.gorev) tam.substringBeforeLast(AD_AYRACI) else tam
        // Aynı işin önceki hatırlatması ekranda duruyorsa kalkar, eski gün sayısı görünmesin.
        if (k.kayittan) ONCE_SECENEK.forEach { (n, _) -> nm.cancel(kod(k.anahtar, n)) }
        val n = NotificationCompat.Builder(ctx, KANAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(metin)
            .setContentText(k.tarih)
            .setContentIntent(ac).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH).build()
        try { nm.notify(k.kod, n) } catch (_: SecurityException) { return }
        if (k.kayittan) pref(ctx).edit().putStringSet("gonderilen", gonderilenler(ctx) + isaret(k.kod.toString(), k.gun)).apply()
        yaz(ctx, oku(ctx).filter { it.kod != k.kod })
    }

    fun adGizle(ctx: Context) = pref(ctx).getBoolean("adGizle", true)
    fun adGizleAyarla(ctx: Context, gizle: Boolean) = pref(ctx).edit().putBoolean("adGizle", gizle).apply()

    fun bildirimAyarlari(ctx: Context) {
        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
    }

    /** Xiaomi, uygulama kapalıyken alarmı ancak "otomatik başlatma" açıksa çalıştırır. */
    val xiaomi: Boolean get() = Build.MANUFACTURER.lowercase(Locale.ROOT) in setOf("xiaomi", "redmi", "poco")

    fun otomatikBaslatma(ctx: Context) {
        val miui = Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
        try { ctx.startActivity(miui) } catch (_: Exception) {
            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
        }
    }
}

class BootAlici : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        Hatirlatma.yenidenKur(ctx)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) GuncelBildirim.kaldir(ctx)
        GuncelBildirim.kur(ctx)
        OtoYedek.kur(ctx)
        // Güncellemeden sonra uygulama açılmasa da ileti kurulur.
        val sonuc = goAsync()
        CoroutineScope(Dispatchers.Main).launch { try { Ozel.basla(ctx); Ozel.bildir(ctx) } finally { sonuc.finish() } }
    }
}

class HatirlatAlici : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val metin = intent.getStringExtra("metin") ?: return
        val tarih = intent.getStringExtra("tarih") ?: ""
        Hatirlatma.goster(
            ctx,
            Hatirlatma.Kayit(0, intent.getIntExtra("kod", metin.hashCode()), metin, tarih, intent.getStringExtra("anahtar") ?: "", intent.getLongExtra("gun", 0)),
        )
    }
}

/**
 * Android 13 ve üstünde bildirim iznini ister, sonra bildirimlerin gerçekten açık olup olmadığını [sonuc] ile bildirir.
 * Dönen işlev düğmeden çağrılır.
 */
@Composable
fun bildirimIzni(sonuc: (acik: Boolean) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val son = rememberUpdatedState(sonuc)
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { son.value(Hatirlatma.izinVar(ctx)) }
    return {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) izin.launch(Manifest.permission.POST_NOTIFICATIONS)
        else son.value(Hatirlatma.izinVar(ctx))
    }
}

@Composable
fun BildirimKapaliDialog(kapat: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text("Bildirimler kapalı") },
        text = { Text("Hatırlatma kaydedildi ama bildirimler kapalı olduğu için telefonunuz sizi uyaramaz. Ayarlardan bildirimleri açın.") },
        confirmButton = { TextButton({ Hatirlatma.bildirimAyarlari(ctx); kapat() }) { Text("Ayarları aç") } },
        dismissButton = { TextButton(kapat) { Text("Sonra") } },
    )
}
