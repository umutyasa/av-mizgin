package com.umutyasa.avmizgin

import android.app.Application
import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class AvMizgin : Application() {
    override fun onCreate() {
        super.onCreate()
        Hata.kur(this)
    }
}

/**
 * Telefonda tutulan hata kayıtları. Hatanın yalnız türü ve koddaki yeri yazılır; iletisi yazılmaz, çünkü içinde müvekkil adı
 * ya da tutar geçebilir. Kullanıcı Ayarlar'dan kendisi paylaşmadıkça hiçbir yere gitmez.
 */
object Hata {
    private const val EN_COK = 20
    private fun klasor(c: Context) = File(c.filesDir, "hata")
    private fun kayitlar(c: Context): List<File> = klasor(c).listFiles()?.sortedByDescending { it.name } ?: emptyList()

    /** Uygulamayı kapatan hatayı, uygulama kapanmadan önce kaydeder. */
    fun kur(c: Context) {
        val onceki = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e -> yaz(c, "Uygulama kapandı", e); onceki?.uncaughtException(t, e) }
    }

    fun yaz(c: Context, nerede: String, e: Throwable) {
        Log.e("AvMizgin", nerede, e)
        try {
            val kl = klasor(c).apply { mkdirs() }
            File(kl, "${System.currentTimeMillis()}.txt").writeText(
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH.mm")) + " · $nerede\n" +
                    "sürüm ${BuildConfig.VERSION_CODE}, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}\n" + iz(e),
            )
            kayitlar(c).drop(EN_COK).forEach { it.delete() }
        } catch (_: Throwable) { /* hata kaydı yazılamadı diye uygulama kapanmasın */ }
    }

    /** Hata türü ve koddaki yeri, sebebiyle birlikte; ileti yok. */
    fun iz(e: Throwable): String = generateSequence(e) { it.cause }.take(5).joinToString("\nsebebi: ") { x ->
        x.javaClass.name + x.stackTrace.take(25).joinToString("") { "\n  $it" }
    }

    fun sayi(c: Context): Int = kayitlar(c).size
    fun metin(c: Context): String = kayitlar(c).joinToString("\n\n") { it.readText() }
    fun sil(c: Context) { klasor(c).deleteRecursively() }
}
