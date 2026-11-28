package com.umutyasa.avmizgin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL

private const val REPO = "umutyasa/av-mizgin"

data class Surum(val kod: Int, val url: String)

/** Yeni sürüm varsa döner, yoksa null. */
suspend fun yeniSurumVarMi(): Surum? = withContext(Dispatchers.IO) {
    val j = JSONObject(URL("https://api.github.com/repos/$REPO/releases/latest").readText())
    val kod = j.getString("tag_name").removePrefix("v").toInt()
    val apk = j.getJSONArray("assets").getJSONObject(0).getString("browser_download_url")
    if (kod > BuildConfig.VERSION_CODE) Surum(kod, apk) else null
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
