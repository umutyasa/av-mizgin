package com.umutyasa.avmizgin

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalTime

/** Uygulama kapalıyken günde bir kez yeni sürüme bakar; varsa her sürüm için bir kez bildirim gönderir. */
object GuncelBildirim {
    /** Bildirimden açılan uygulamaya [Hatirlatma.ANAHTAR] ile giden değer. */
    const val ANAHTAR = "guncelleme"
    /** Bildirimin etiketi; hatırlatma bildirimlerinin numaralarıyla karışmaz. */
    const val ETIKET = "guncelleme"
    const val IS = 7001
    private const val KANAL = "guncelleme"
    private const val GUN = 24 * 60 * 60 * 1000L

    /** Uygulama ekrandayken bildirim gönderilmez, kart zaten ana ekranda. */
    @Volatile var ekranda = false

    private fun pref(ctx: Context) = ctx.getSharedPreferences("guncelleme", Context.MODE_PRIVATE)

    fun acik(ctx: Context) = pref(ctx).getBoolean("acik", true)
    fun ayarla(ctx: Context, acik: Boolean) { pref(ctx).edit().putBoolean("acik", acik).apply(); kur(ctx) }

    /** Günlük bakışı kurar ya da kaldırır. Kuruluysa dokunmaz; telefon yeniden başlayınca kendisi sürer. */
    fun kur(ctx: Context) = try { isKur(ctx) } catch (e: RuntimeException) { Hata.yaz(ctx, "Günlük bakış kurulurken", e) } // uygulama bunsuz da açılmalı

    private fun isKur(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java)
        if (!acik(ctx)) { js.cancel(IS); return }
        if (js.getPendingJob(IS) != null) return
        js.schedule(
            JobInfo.Builder(IS, ComponentName(ctx, GuncelIsi::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(GUN).setPersisted(true)
                .setBackoffCriteria(30 * 60 * 1000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL).build()
        )
    }

    fun izinVar(ctx: Context): Boolean {
        val nm = NotificationManagerCompat.from(ctx)
        return nm.areNotificationsEnabled() && nm.getNotificationChannel(KANAL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Android 13 ve üstünde bildirim izni hiç verilmediyse ana ekranda bir kez sorulur. */
    fun sorulsunMu(ctx: Context) = Build.VERSION.SDK_INT >= 33 && acik(ctx) && !pref(ctx).getBoolean("soruldu", false) &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    fun soruldu(ctx: Context) = pref(ctx).edit().putBoolean("soruldu", true).apply()

    /** İnternetten bakar, yeni sürüm varsa bildirir. @param kurulu telefondaki sürüm */
    suspend fun bak(ctx: Context, kurulu: Int = BuildConfig.VERSION_CODE) { yeniSurumVarMi(kurulu)?.let { goster(ctx, it) } }

    /** Bildirimi gösterir. Aynı sürüm ikinci kez bildirilmez; izin kapalıysa ya da uygulama ekrandaysa ertesi güne kalır. */
    fun goster(ctx: Context, s: Surum) {
        if (!acik(ctx) || !izinVar(ctx) || ekranda || pref(ctx).getInt("bildirilen", 0) >= s.kod) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(KANAL, "Yeni sürüm", NotificationManager.IMPORTANCE_HIGH))
        val ac = PendingIntent.getActivity(
            ctx, IS, Intent(ctx, MainActivity::class.java).putExtra(Hatirlatma.ANAHTAR, ANAHTAR).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val yeni = s.notlar.lineSequence().map { it.trim().removePrefix("- ") }.firstOrNull { it.isNotEmpty() }
        val n = NotificationCompat.Builder(ctx, KANAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Yeni sürüm hazır")
            .setContentText("Güncellemek için dokunun")
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull("Güncellemek için dokunun.", yeni).joinToString("\n")))
            .setContentIntent(ac).setAutoCancel(true)
            .setSilent(LocalTime.now().hour !in 9..21) // gece ses çıkarmaz, sabah bildirimlerde durur
            .setPriority(NotificationCompat.PRIORITY_HIGH).build()
        try { nm.notify(ETIKET, IS, n) } catch (_: SecurityException) { return }
        pref(ctx).edit().putInt("bildirilen", s.kod).apply()
    }

    /** Uygulama açıldı ya da güncellendi: bildirimin işi bitti. */
    fun kaldir(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).cancel(ETIKET, IS)
}

/** Telefonun günde bir kez çalıştırdığı iş. İnternet yoksa sonra yeniden dener. */
class GuncelIsi : JobService() {
    private var isi: Job? = null

    override fun onStartJob(p: JobParameters): Boolean {
        Log.i("AvMizgin", "GUNCEL bakılıyor")
        isi = CoroutineScope(Dispatchers.IO).launch {
            var sonuc = "tamam"
            val tekrar = try { GuncelBildirim.bak(applicationContext); Veri.yukle(applicationContext); Veri.bak(applicationContext); false }
            catch (e: CancellationException) { throw e }
            catch (e: IOException) { sonuc = "ulaşılamadı: $e"; true }
            catch (e: Exception) { Hata.yaz(applicationContext, "Yeni sürüme bakılırken", e); false }
            Log.i("AvMizgin", "GUNCEL bitti $sonuc")
            jobFinished(p, tekrar)
        }
        return true
    }

    override fun onStopJob(p: JobParameters): Boolean { isi?.cancel(); return true }
}
