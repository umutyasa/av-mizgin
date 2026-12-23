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
import java.io.File
import java.net.URL

private const val REPO = "umutyasa/av-mizgin"

data class Surum(val kod: Int, val url: String)

/** Yeni sürüm varsa döner, yoksa null. Deneme uygulaması ön sürümlere, asıl uygulama yalnız yayınlanmış sürüme bakar. */
suspend fun yeniSurumVarMi(): Surum? = withContext(Dispatchers.IO) {
    val s = if (BuildConfig.DENEME) denemeSurumu() else asilSurum()
    s?.takeIf { it.kod > BuildConfig.VERSION_CODE }
}

private fun oku(yol: String): String {
    val c = URL("https://api.github.com/repos/$REPO/$yol").openConnection()
    c.connectTimeout = 15000
    c.readTimeout = 30000
    return c.getInputStream().bufferedReader().use { it.readText() }
}

private fun asilSurum(): Surum? {
    val j = JSONObject(oku("releases/latest"))
    val kod = j.getString("tag_name").removePrefix("v").toIntOrNull() ?: return null
    return Surum(kod, j.getJSONArray("assets").getJSONObject(0).getString("browser_download_url"))
}

private fun denemeSurumu(): Surum? {
    val a = JSONArray(oku("releases?per_page=30"))
    return (0 until a.length()).map { a.getJSONObject(it) }.filter { it.getBoolean("prerelease") }.mapNotNull { j ->
        val kod = j.getString("tag_name").removePrefix("deneme-").toIntOrNull() ?: return@mapNotNull null
        val dosyalar = j.getJSONArray("assets")
        if (dosyalar.length() == 0) null else Surum(kod, dosyalar.getJSONObject(0).getString("browser_download_url"))
    }.maxByOrNull { it.kod }
}

suspend fun indirVeKur(c: Context, s: Surum, ilerleme: (Int) -> Unit) {
    if (!c.packageManager.canRequestPackageInstalls()) {
        c.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        throw IllegalStateException("izin")
    }
    val f = withContext(Dispatchers.IO) {
        val dir = File(c.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "update.apk")
        val con = URL(s.url).openConnection()
        val toplam = con.contentLength
        con.getInputStream().use { i ->
            out.outputStream().use { o ->
                val buf = ByteArray(32 * 1024); var n: Int; var t = 0
                while (i.read(buf).also { n = it } > 0) {
                    o.write(buf, 0, n); t += n
                    if (toplam > 0) ilerleme(t * 100 / toplam)
                }
            }
        }
        out
    }
    val uri = FileProvider.getUriForFile(c, "${c.packageName}.files", f)
    c.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}
