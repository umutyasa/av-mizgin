package com.umutyasa.avmizgin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.io.IOException
import java.io.FileNotFoundException
import java.io.File
import java.net.URL
import java.security.MessageDigest

private const val REPO = "umutyasa/av-mizgin"

/** @param ozet GitHub'ın hesapladığı SHA-256; inen dosya bununla karşılaştırılır. @param notlar "Neler değişti" metni */
data class Surum(val kod: Int, val url: String, val ozet: String?, val notlar: String)

internal fun surum(kod: Int, yayin: JSONObject): Surum? {
    val d = yayin.getJSONArray("assets").optJSONObject(0) ?: return null
    return Surum(
        kod, d.getString("browser_download_url"),
        d.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
        if (yayin.isNull("body")) "" else yayin.optString("body").trim(),
    )
}

/** Yeni sürüm varsa döner, yoksa null. Deneme uygulaması ön sürümlere, asıl uygulama yalnız yayınlanmış sürüme bakar. */
suspend fun yeniSurumVarMi(kurulu: Int = BuildConfig.VERSION_CODE): Surum? = withContext(Dispatchers.IO) {
    val s = if (BuildConfig.DENEME) denemeSurumu() else asilSurum()
    s?.takeIf { it.kod > kurulu }
}

internal fun depoOku(yol: String): String {
    val c = URL("https://api.github.com/repos/$REPO/$yol").openConnection()
    c.connectTimeout = 15000
    c.readTimeout = 30000
    // Hız sınırı (403) "yayın yok" (404) sanılmasın
    val kod = (c as HttpURLConnection).responseCode
    if (kod == 404) throw FileNotFoundException(yol)
    if (kod != 200) throw IOException("GitHub yanıtı $kod")
    return c.inputStream.bufferedReader().use { it.readText() }
}

private fun asilSurum(): Surum? {
    val j = JSONObject(depoOku("releases/latest"))
    val kod = j.getString("tag_name").removePrefix("v").toIntOrNull() ?: return null
    return surum(kod, j)
}

private fun denemeSurumu(): Surum? {
    val a = JSONArray(depoOku("releases?per_page=30"))
    return (0 until a.length()).map { a.getJSONObject(it) }.filter { it.getBoolean("prerelease") }.mapNotNull { j ->
        j.getString("tag_name").removePrefix("deneme-").toIntOrNull()?.let { surum(it, j) }
    }.maxByOrNull { it.kod }
}

/** Yeni sürümü indirir. GitHub'ın verdiği özetle uyuşmazsa dosyayı siler ve hata verir. */
internal suspend fun indir(c: Context, s: Surum, ilerleme: (Int) -> Unit): File = withContext(Dispatchers.IO) {
    val out = File(File(c.cacheDir, "updates").apply { mkdirs() }, "update.apk")
    val con = URL(s.url).openConnection()
    val toplam = con.contentLength
    val h = MessageDigest.getInstance("SHA-256")
    con.getInputStream().use { i ->
        out.outputStream().use { o ->
            val buf = ByteArray(32 * 1024); var n: Int; var t = 0
            while (i.read(buf).also { n = it } > 0) {
                o.write(buf, 0, n); h.update(buf, 0, n); t += n
                if (toplam > 0) ilerleme(t * 100 / toplam)
            }
        }
    }
    val gelen = h.digest().joinToString("") { "%02x".format(it) }
    if (s.ozet != null && !s.ozet.equals(gelen, ignoreCase = true)) { out.delete(); throw IllegalStateException("bozuk") }
    out
}

suspend fun indirVeKur(c: Context, s: Surum, ilerleme: (Int) -> Unit) {
    if (!c.packageManager.canRequestPackageInstalls()) {
        c.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        throw IllegalStateException("izin")
    }
    val uri = FileProvider.getUriForFile(c, "${c.packageName}.files", indir(c, s, ilerleme))
    c.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}
