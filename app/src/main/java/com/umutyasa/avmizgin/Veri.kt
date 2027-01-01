package com.umutyasa.avmizgin

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * Kanun metinleri ve yıllık oranlar uygulama güncellenmeden de yenilenir. Yeni veri, depodaki "veri" yayınında iki dosyadır:
 * oranlar-<sürüm>.json ve kanun-<sürüm>.db.gz. Özeti tutmayan, eksik ya da bozuk dosya atılır; telefondaki veri yerinde kalır.
 */
object Veri {
    private const val ARALIK = 12 * 60 * 60 * 1000L
    /** Kanun dosyasının tablo düzeni. Düzen değişirse eski uygulama yeni dosyayı almaz. */
    const val DUZEN = 1
    private val ORAN = Regex("oranlar-(\\d{8,9})\\.json")
    private val KANUN = Regex("kanun-(\\d{8,9})\\.db\\.gz")

    private fun pref(ctx: Context) = ctx.getSharedPreferences("veri", Context.MODE_PRIVATE)
    private fun oranDosya(ctx: Context) = File(ctx.noBackupFilesDir, "oranlar.json")
    fun kanunDosya(ctx: Context) = File(ctx.noBackupFilesDir, "veri-kanun.db")

    /** Açılışta bir kez: daha önce inmiş oranlar. Paketteki yeniyse inen dosya silinir. */
    suspend fun yukle(ctx: Context) = withContext(Dispatchers.IO) {
        val f = oranDosya(ctx)
        if (!f.exists()) return@withContext
        val v = try { oranOku(f.readText()) } catch (e: Exception) { Hata.yaz(ctx, "İnen oranlar okunurken", e); null }
        if (v == null || v.surum <= Oranlar.paketteki.surum) f.delete() else Oranlar.indi(v)
    }

    /** Hesap ekranlarının kullandığı her alan gerçekten var mı; eksik dosya ekranı kapatmasın. */
    private fun oranOku(metin: String): OranVerisi {
        val v = Oranlar.oku(metin)
        val p = Oranlar.paketteki
        check(v.faizler.size >= p.faizler.size && v.faizler.all { it.donemler.isNotEmpty() && it.gecerlilikSonu != null })
        check(v.sinirlar.isNotEmpty() && v.sinirlar.all { it.tutar.isNotEmpty() } && v.ucret.dilimler.last().first == 0L && v.ucret.merciler.isNotEmpty())
        davaHarci(v.harc, true, DavaKonusu.OLUM, 100); davaHarci(v.harc, false, DavaKonusu.PARA, 100); kanunYoluHarci(v.harc, true, 100); kanunYoluHarci(v.harc, false, null)
        icraAcilisHarci(v.harc, 100, false); cezaeviHarci(v.harc, 100); TahsilAsamasi.entries.forEach { tahsilHarci(v.harc, 100, it) }
        return v
    }

    /** İnen dosyayı denetler ve yerine koyar. Kabul edilmezse false döner, eski veri durur. */
    suspend fun uygula(ctx: Context, ad: String, icerik: ByteArray, ozet: String?): Boolean = withContext(Dispatchers.IO) {
        val gelen = MessageDigest.getInstance("SHA-256").digest(icerik).joinToString("") { "%02x".format(it) }
        if (ozet == null || !ozet.equals(gelen, ignoreCase = true)) return@withContext false
        val yarim = File(ctx.noBackupFilesDir, "veri.yarim")
        try {
            ORAN.matchEntire(ad)?.let { m ->
                val metin = icerik.toString(Charsets.UTF_8)
                val v = oranOku(metin)
                if (v.surum != m.groupValues[1].toInt() || v.surum <= Oranlar.v.surum) return@withContext false
                yarim.writeText(metin)
                if (!yarim.renameTo(oranDosya(ctx))) return@withContext false
                Oranlar.indi(v)
                return@withContext true
            }
            KANUN.matchEntire(ad)?.let { m ->
                GZIPInputStream(ByteArrayInputStream(icerik)).use { g -> yarim.outputStream().use { g.copyTo(it) } }
                val surum = kanunSurumu(yarim)
                if (surum != m.groupValues[1].toInt() || surum <= (pref(ctx).getInt("kanunSurum", 0))) return@withContext false
                return@withContext yarim.renameTo(kanunDosya(ctx))
            }
            false
        } catch (e: JSONException) { false } catch (e: IllegalStateException) { false } catch (e: NoSuchElementException) { false } catch (e: java.time.DateTimeException) { false } catch (e: IOException) { false }
        finally { yarim.delete() }
    }

    /** Dosyanın sürümü; okunamıyorsa ya da düzeni bu uygulamaya uymuyorsa 0. Her açılışta çağrılır, metne bakmaz. */
    fun surumu(f: File): Int = try {
        if (!f.exists()) 0 else SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS, {}).use { db ->
            db.rawQuery("SELECT deger FROM ozellik WHERE ad = 'surum' AND (SELECT deger FROM ozellik WHERE ad = 'duzen') = $DUZEN", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        }
    } catch (_: SQLiteException) { 0 }

    /** Dosya sağlamsa ve uygulamadaki her kanunu içeriyorsa sürümü, değilse null. */
    fun kanunSurumu(f: File): Int? = try {
        SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS, {}).use { db ->
            fun sayi(s: String): Long = db.rawQuery(s, null).use { if (it.moveToFirst()) it.getLong(0) else 0 }
            val saglam = db.rawQuery("PRAGMA quick_check", null).use { it.moveToFirst() && it.getString(0) == "ok" }
            val duzen = sayi("SELECT deger FROM ozellik WHERE ad = 'duzen'")
            val var_ = HashSet<String>()
            db.rawQuery("SELECT kanunKodu FROM madde GROUP BY kanunKodu", null).use { c -> while (c.moveToNext()) var_ += c.getString(0) }
            if (saglam && duzen == DUZEN.toLong() && GRUPLAR.all { g -> g.kanunlar.all { it.kod in var_ } }) sayi("SELECT deger FROM ozellik WHERE ad = 'surum'").toInt() else null
        }
    } catch (_: SQLiteException) { null }

    /** @property oran yeni oranlar hemen kullanılır  @property kanun yeni metinler uygulama yeniden açılınca görünür */
    data class Sonuc(val oran: Boolean, val kanun: Boolean)

    /** Yeni veri varsa indirir. @param zorla son bakışın üstünden 12 saat geçmese de bakar */
    suspend fun bak(ctx: Context, zorla: Boolean = false): Sonuc = withContext(Dispatchers.IO) {
        val simdi = System.currentTimeMillis()
        if (!zorla && simdi - pref(ctx).getLong("veriBakis", 0) in 0 until ARALIK) return@withContext Sonuc(false, false)
        val dosyalar = try { JSONObject(depoOku("releases/tags/veri")).getJSONArray("assets") } catch (_: FileNotFoundException) { null } // henüz veri yayınlanmamış
        var oran = false
        var kanun = false
        if (dosyalar != null) for (i in 0 until dosyalar.length()) {
            val d = dosyalar.getJSONObject(i)
            val ad = d.getString("name")
            val yeni = ORAN.matchEntire(ad)?.let { it.groupValues[1].toInt() > Oranlar.v.surum } ?: KANUN.matchEntire(ad)?.let { it.groupValues[1].toInt() > maxOf(pref(ctx).getInt("kanunSurum", 0), surumu(kanunDosya(ctx))) } ?: false
            if (!yeni || d.optLong("size") > 30_000_000) continue
            val icerik = java.net.URL(d.getString("browser_download_url")).openConnection().apply { connectTimeout = 15_000; readTimeout = 60_000 }.getInputStream().use { it.readBytes() }
            if (!uygula(ctx, ad, icerik, d.optString("digest").removePrefix("sha256:"))) throw IOException("inen veri doğrulanamadı: $ad")
            if (ad.startsWith("oranlar")) oran = true else kanun = true
        }
        pref(ctx).edit().putLong("veriBakis", simdi).apply()
        Sonuc(oran, kanun)
    }

    /** Kullanılan kanun dosyasının sürümü; daha yenisi aranırken bakılır. */
    fun kanunKullaniliyor(ctx: Context, surum: Int) = pref(ctx).edit().putInt("kanunSurum", surum).apply()
}
