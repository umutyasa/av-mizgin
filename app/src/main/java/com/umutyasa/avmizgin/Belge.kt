package com.umutyasa.avmizgin

import android.content.Intent
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Dosyaya eklenen belgeler: uygulamanın kendi klasörüne kopyalama, açma, artık dosya temizliği.

fun belgeKlasor(ctx: android.content.Context): java.io.File =
    java.io.File(ctx.filesDir, "belgeler").also { it.mkdirs() }

/** Seçilen dosyayı arka planda uygulamanın kendi klasörüne kopyalar. (görünen ad, saklanan ad) döner; olmazsa null. */
suspend fun belgeKopyala(ctx: android.content.Context, uri: android.net.Uri): Pair<String, String>? = withContext(Dispatchers.IO) {
    var hedef: java.io.File? = null
    try {
        var ad = "Belge"
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) ad = c.getString(i) ?: ad
        }
        val dn = "${System.currentTimeMillis()}_" + ad.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val f = java.io.File(belgeKlasor(ctx), dn).also { hedef = it }
        ctx.contentResolver.openInputStream(uri)!!.use { gir -> f.outputStream().use { gir.copyTo(it) } }
        ad to dn
    } catch (e: Exception) {
        Hata.yaz(ctx, "Belge eklenirken", e)
        hedef?.delete()
        null
    }
}

/**
 * Yarım kalmış fotoğrafı, kaldırılan açılış penceresinin resmini, geri alma süresi dolunca silinememiş belgeyi, paylaşılan metin dosyasını ve eski kurulum dosyasını siler.
 * Kayıtlarda adı geçen ve son bir günde yazılan dosyaya dokunmaz. Hiç belge kaydı yoksa yalnız boş dosyaları siler: kayıtlar
 * bir nedenle okunamadıysa belgeler gitmesin.
 */
suspend fun artikSil(ctx: android.content.Context, dao: DosyaDao) = withContext(Dispatchers.IO) {
    java.io.File(ctx.filesDir, "mizgin.jpg").delete()
    val dun = System.currentTimeMillis() - 86_400_000L
    val kayitli = dao.belgeListe().mapTo(HashSet()) { it.dosyaAdi }
    belgeKlasor(ctx).listFiles { f -> f.name !in kayitli && f.lastModified() < dun && (kayitli.isNotEmpty() || f.length() == 0L) }?.forEach { it.delete() }
    for (k in listOf("updates", "paylasilan")) java.io.File(ctx.cacheDir, k).listFiles { f -> f.lastModified() < dun }?.forEach { it.delete() }
}

fun belgeAc(ctx: android.content.Context, b: Belge) {
    try {
        val f = java.io.File(belgeKlasor(ctx), b.dosyaAdi)
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val tur = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, tur).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } catch (e: Exception) {
        Toast.makeText(ctx, "Bu belgeyi açacak uygulama bulunamadı", Toast.LENGTH_SHORT).show()
    }
}
