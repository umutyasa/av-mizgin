package com.umutyasa.avmizgin

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Haftalık otomatik yedek: kullanıcının bir kez seçtiği dosyanın üzerine parolalı yedek yazar. Dosya telefonda ya da Drive gibi bir uygulamada olabilir.
 * Parola, bu telefonun anahtar kasasındaki anahtarla şifrelenip saklanır; yedeği başka telefonda açmak için parolanın kendisi gerekir.
 */
object OtoYedek {
    const val IS = 7003
    private const val GUN = 86_400_000L
    private const val HAFTA = 7 * GUN
    private const val ANAHTAR = "otoyedek"
    private const val DOSYA = "oto"
    private val kilit = Mutex()

    private fun pref(ctx: Context) = ctx.getSharedPreferences("otoyedek", Context.MODE_PRIVATE)

    /** @param son son başarılı yedek; hiç alınmadıysa 0  @param hata son denemenin hatası */
    data class Durum(val acik: Boolean, val yer: String, val son: Long, val hata: String?) {
        /** İki haftadır alınamayan yedek ana ekranda da söylenir. */
        fun sorunlu(simdi: Long) = acik && hata != null && simdi - son > 2 * HAFTA
    }

    fun durum(ctx: Context): Durum = pref(ctx).run { Durum(contains("uri"), getString("yer", "")!!, getLong("son", 0), getString("hata", null)) }

    // ---------- Parola ----------

    private fun anahtar(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ANAHTAR, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ANAHTAR, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    private fun sakla(s: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, anahtar()) }
        return Base64.encodeToString(c.iv + c.doFinal(s.toByteArray()), Base64.NO_WRAP)
    }

    private fun coz(s: String): String {
        val b = Base64.decode(s, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, anahtar(), GCMParameterSpec(128, b, 0, 12)) }
        return String(c.doFinal(b, 12, b.size - 12))
    }

    // ---------- Açma, kapama, yazma ----------

    /** Seçilen dosyaya ilk yedeği hemen yazar; yazılamazsa ayar açılmaz. */
    suspend fun ac(ctx: Context, uri: Uri, parola: String) {
        if (uri.scheme == "content") try {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (_: SecurityException) { throw IOException("seçilen yer otomatik yedeğe izin vermiyor, başka bir yer seçin") }
        kilit.withLock { yaz(ctx, uri, parola) }
        kapat(ctx, izinKalsin = uri)
        pref(ctx).edit().putString("uri", uri.toString()).putString("parola", sakla(parola)).putString("yer", ad(ctx, uri)).putLong("son", System.currentTimeMillis()).apply()
        kur(ctx)
    }

    private fun ad(ctx: Context, uri: Uri): String = try {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (_: Exception) { null } ?: uri.lastPathSegment.orEmpty()

    fun kapat(ctx: Context, izinKalsin: Uri? = null) {
        pref(ctx).getString("uri", null)?.let(Uri::parse)?.takeIf { it != izinKalsin && it.scheme == "content" }?.let {
            try { ctx.contentResolver.releasePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } catch (_: SecurityException) { }
        }
        pref(ctx).edit().clear().apply()
        ctx.getSystemService(JobScheduler::class.java).cancel(IS)
    }

    private suspend fun yaz(ctx: Context, uri: Uri, parola: String) { Yedek.hazirla(ctx, parola, DOSYA); Yedek.kaydet(ctx, uri, DOSYA) }

    /** Haftası dolduysa yedek alır. Başarısızsa nedenini saklar ve ertesi gün yeniden dener. @return yedek alındıysa true */
    suspend fun calistir(ctx: Context, zorla: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        kilit.withLock {
            val p = pref(ctx)
            val uri = p.getString("uri", null)?.let(Uri::parse) ?: return@withLock false
            // Günlük iş birkaç saat oynar; hafta bu yüzden sekizinci güne sarkmasın.
            if (!zorla && System.currentTimeMillis() - p.getLong("son", 0) < HAFTA - GUN / 2) return@withLock false
            try {
                yaz(ctx, uri, coz(p.getString("parola", "")!!))
                p.edit().putLong("son", System.currentTimeMillis()).remove("hata").apply()
                true
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                Yedek.hazirSil(ctx, DOSYA)
                Hata.yaz(ctx, "Otomatik yedek", e)
                p.edit().putString("hata", when (e) {
                    is GeneralSecurityException -> "Parola bu telefonda açılamadı. Otomatik yedeği kapatıp yeniden açın."
                    is SecurityException, is java.io.FileNotFoundException -> "Yedek dosyasına ulaşılamıyor; silinmiş ya da taşınmış olabilir. Yeniden yer seçin."
                    else -> "Yazılamadı: ${e.message ?: "bilinmeyen hata"}"
                }).apply()
                false
            }
        }
    }

    /** Günlük işi kurar. Telefon yeniden başlayınca kendisi sürer. */
    fun kur(ctx: Context) {
        val js = ctx.getSystemService(JobScheduler::class.java)
        if (!durum(ctx).acik || js.getPendingJob(IS) != null) return
        try {
            js.schedule(JobInfo.Builder(IS, ComponentName(ctx, YedekIsi::class.java)).setPeriodic(GUN).setPersisted(true).setRequiresBatteryNotLow(true).build())
        } catch (e: RuntimeException) { Hata.yaz(ctx, "Otomatik yedek kurulurken", e) }
    }
}

class YedekIsi : JobService() {
    private var isi: Job? = null
    override fun onStartJob(p: JobParameters): Boolean {
        isi = CoroutineScope(Dispatchers.IO).launch {
            val alindi = OtoYedek.calistir(applicationContext)
            Log.i("AvMizgin", "OTOYEDEK bitti $alindi")
            jobFinished(p, false)
        }
        return true
    }
    override fun onStopJob(p: JobParameters): Boolean { isi?.cancel(); return true }
}
