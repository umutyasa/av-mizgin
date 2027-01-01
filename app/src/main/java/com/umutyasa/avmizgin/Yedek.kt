package com.umutyasa.avmizgin

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Parolalı tam yedek ([hazirla], [kaydet]), geri yükleme ([ac], [uygula]) ve Google yedeğine giren küçük kopya ([otoYaz], [otoIceriAl]).
 * Şifreleme Sifre.kt'de, birleştirme kuralları YedekPlani.kt'dedir.
 */
object Yedek {
    const val UZANTI = "avmyedek"
    private const val KAYITLAR = "kayitlar.json"
    private const val BELGE = "belge/"
    /** Kayıt düzeni her değiştiğinde artar; eski uygulama yeni yedeği eksik okumak yerine güncelleme ister. */
    private const val SURUM = 5

    // ---------- Kayıtları toplama ve metne çevirme ----------

    /** Telefondaki kişisel kayıtların tek andaki görüntüsü. Dosyası silinmiş artık kayıtlar alınmaz. */
    suspend fun topla(ctx: Context): Kayitlar {
        val db = AppDb.get(ctx)
        val d = db.dosyaDao()
        val k = db.withTransaction {
            Kayitlar(
                d.dosyaListe(), d.durusmaListe(), d.tahsilatListe(), d.masrafListe(), d.belgeListe(),
                db.dao().kararListe(), d.notListe(), db.dao().favoriListe(), Hatirlatma.sureler(ctx), dilekceTaslaklari(d.taslakListe()), System.currentTimeMillis(), d.gorevListe(), Profil.metni(ctx),
            )
        }
        val no = k.dosya.mapTo(HashSet()) { it.id }
        return k.copy(
            durusma = k.durusma.filter { it.dosyaId in no }, tahsilat = k.tahsilat.filter { it.dosyaId in no },
            masraf = k.masraf.filter { it.dosyaId in no }, belge = k.belge.filter { it.dosyaId in no }, gorev = k.gorev.filter { it.dosyaId in no },
        )
    }

    private fun <T> yazDizi(l: List<T>, f: JSONObject.(T) -> Unit) = JSONArray().also { a -> l.forEach { a.put(JSONObject().apply { f(it) }) } }

    fun json(k: Kayitlar): JSONObject = JSONObject().put("uygulama", "Av.Mizgin").put("surum", SURUM).put("zaman", k.zaman).put("profil", k.profil)
        .put("dosya", yazDizi(k.dosya) {
            put("id", it.id).put("kimlik", it.kimlik).put("muvekkil", it.muvekkil).put("karsiTaraf", it.karsiTaraf).put("mahkeme", it.mahkeme)
                .put("esas", it.esas).put("konu", it.konu).put("ucret", it.ucret).put("kapali", it.kapali).put("notlar", it.notlar).put("eklenme", it.eklenme)
                .put("telefon", it.telefon).put("eposta", it.eposta)
        })
        .put("durusma", yazDizi(k.durusma) { put("id", it.id).put("kimlik", it.kimlik).put("dosyaId", it.dosyaId).put("zaman", it.zaman).put("aciklama", it.aciklama).put("hatirlat", it.hatirlat) })
        .put("gorev", yazDizi(k.gorev) {
            put("id", it.id).put("kimlik", it.kimlik).put("dosyaId", it.dosyaId).put("baslik", it.baslik).put("gun", it.gun).put("sure", it.sure)
                .put("hatirlat", it.hatirlat).put("bitti", it.bitti).put("aciklama", it.aciklama).put("eklenme", it.eklenme)
        })
        .put("tahsilat", yazDizi(k.tahsilat) { put("id", it.id).put("kimlik", it.kimlik).put("dosyaId", it.dosyaId).put("tutar", it.tutar).put("zaman", it.zaman).put("aciklama", it.aciklama) })
        .put("masraf", yazDizi(k.masraf) { put("id", it.id).put("kimlik", it.kimlik).put("dosyaId", it.dosyaId).put("tutar", it.tutar).put("zaman", it.zaman).put("aciklama", it.aciklama) })
        .put("belge", yazDizi(k.belge) { put("id", it.id).put("kimlik", it.kimlik).put("dosyaId", it.dosyaId).put("ad", it.ad).put("dosyaAdi", it.dosyaAdi).put("zaman", it.zaman) })
        .put("karar", yazDizi(k.karar) {
            put("id", it.id).put("daire", it.daire).put("esas", it.esas).put("karar", it.karar).put("tarih", it.tarih).put("mahkeme", it.mahkeme)
                .put("sonuc", it.sonuc).put("tur", it.tur).put("metin", it.metin).put("eklenme", it.eklenme)
        })
        .put("notlar", yazDizi(k.not) { put("kod", it.kod).put("no", it.no).put("metin", it.metin).put("renk", it.renk).put("guncelleme", it.guncelleme) })
        .put("favori", yazDizi(k.favori) { put("kod", it.kod).put("no", it.no).put("baslik", it.baslik).put("eklenme", it.eklenme) })
        .put("hatirlatma", yazDizi(k.hatirlatma) { put("ms", it.ms).put("kod", it.kod).put("metin", it.metin).put("tarih", it.tarih).put("anahtar", it.anahtar).put("gun", it.gun) })
        .put("taslak", yazDizi(k.taslak) { put("anahtar", it.anahtar).put("metin", it.metin).put("guncelleme", it.guncelleme) })

    /** Sürüm 1, uygulamanın 51 ve öncesindeki parolasız yedeğidir; belge, karar, hatırlatma ve kimlik içermez. 2'de madde numaraları eskidir; 3'te ve öncesinde tutarlar liradır; 4'te ve öncesinde iş, telefon ve hatırlatma günü yoktur. */
    fun coz(o: JSONObject): Kayitlar {
        fun <T> dizi(ad: String, f: JSONObject.() -> T): List<T> {
            val a = o.optJSONArray(ad) ?: return emptyList()
            return (0 until a.length()).map { a.getJSONObject(it).f() }
        }
        val surum = o.getInt("surum")
        if (surum > SURUM) throw YedekDegil("Bu yedek uygulamanın daha yeni bir sürümüyle alınmış. Önce uygulamayı güncelleyin")
        fun JSONObject.kurus(ad: String): Long = if (surum < 4) lirayiKurusa(getDouble(ad)) else getLong(ad)
        val k = Kayitlar(
            dosya = dizi("dosya") {
                Dosya(getLong("id"), getString("muvekkil"), optString("karsiTaraf"), optString("mahkeme"), optString("esas"), optString("konu"),
                    if (has("ucret")) kurus("ucret") else 0L, optBoolean("kapali"), optString("notlar"), optLong("eklenme"), optString("kimlik"), optString("telefon"), optString("eposta"))
            },
            durusma = dizi("durusma") { Durusma(getLong("id"), getLong("dosyaId"), getLong("zaman"), optString("aciklama"), optString("kimlik"), optString("hatirlat", "1")) },
            tahsilat = dizi("tahsilat") { Tahsilat(getLong("id"), getLong("dosyaId"), kurus("tutar"), getLong("zaman"), optString("aciklama"), optString("kimlik")) },
            masraf = dizi("masraf") { Masraf(getLong("id"), getLong("dosyaId"), kurus("tutar"), getLong("zaman"), optString("aciklama"), optString("kimlik")) },
            belge = dizi("belge") { Belge(getLong("id"), getLong("dosyaId"), getString("ad"), getString("dosyaAdi"), getLong("zaman"), getString("kimlik")) },
            karar = dizi("karar") {
                KararKayit(getString("id"), optString("daire"), optString("esas"), optString("karar"), optString("tarih"), optString("mahkeme"),
                    optString("sonuc"), optString("tur"), getString("metin"), optLong("eklenme"))
            },
            not = dizi("notlar") { MaddeNot(getString("kod"), getString("no"), optString("metin"), optInt("renk"), optLong("guncelleme")) },
            favori = dizi("favori") { Favori(getString("kod"), getString("no"), optString("baslik"), optLong("eklenme")) },
            hatirlatma = dizi("hatirlatma") { Hatirlatma.Kayit(getLong("ms"), getInt("kod"), getString("metin"), optString("tarih"), optString("anahtar"), optLong("gun")) },
            taslak = dizi("taslak") { Taslak(getString("anahtar"), getString("metin"), optLong("guncelleme")) },
            zaman = o.optLong("zaman"),
            gorev = dizi("gorev") {
                Gorev(getLong("id"), getLong("dosyaId"), getString("baslik"), optLong("gun"), optBoolean("sure"), optString("hatirlat"), optBoolean("bitti"),
                    optString("aciklama"), optLong("eklenme"), getString("kimlik"))
            },
            profil = o.optString("profil"),
        )
        val n = if (surum < 3) k.yeniNumarayla() else k
        return if (surum == 1) n.eskiKimlikle() else n
    }

    // ---------- Yedek alma ----------

    /** Hazırlanan yedek, kullanıcı yer seçene kadar burada bekler; dosya seçici açıkken uygulama kapansa da kaybolmaz. */
    private fun hazirDosya(ctx: Context, ad: String) = File(File(ctx.cacheDir, "yedek").apply { mkdirs() }, "$ad.$UZANTI")

    /** Bütün kayıtları ve belgeleri parolalı tek dosyaya yazar, sonra yazdığını baştan sona açıp sınar. İçeriğin özetini döner. */
    /** @param ad hazırlanan dosyanın adı; haftalık yedek, yer seçilmesini bekleyen elle alınmış yedeğin üzerine yazmaz */
    suspend fun hazirla(ctx: Context, parola: String, ad: String = "hazir"): String = withContext(Dispatchers.IO) {
        val k = topla(ctx)
        val yarim = File(hazirDosya(ctx, ad).path + ".yarim")
        try {
            var yazilan = 0
            ZipOutputStream(SifreliYaz(yarim.outputStream().buffered(), parola)).use { z ->
                z.putNextEntry(ZipEntry(KAYITLAR))
                z.write(json(k).toString().toByteArray())
                z.closeEntry()
                for (b in k.belge) {
                    val f = File(belgeKlasor(ctx), b.dosyaAdi)
                    if (!f.exists()) continue
                    z.putNextEntry(ZipEntry(BELGE + b.kimlik))
                    f.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                    yazilan++
                }
            }
            var okunan = 0
            arsivOku(yarim.inputStream(), parola) { girdi, _ -> if (girdi.startsWith(BELGE)) okunan++ }
            if (okunan != yazilan || !yarim.renameTo(hazirDosya(ctx, ad))) throw IOException("yedek yazılamadı")
            k.ozet() + if (yazilan < k.belge.size) ". ${k.belge.size - yazilan} belgenin dosyası telefonda bulunamadı" else ""
        } catch (e: Throwable) {
            yarim.delete()
            throw e
        }
    }

    /** Hazır yedeği seçilen yere kopyalar ve geri okuyup karşılaştırır. */
    suspend fun kaydet(ctx: Context, uri: Uri, ad: String = "hazir") = withContext(Dispatchers.IO) {
        val f = hazirDosya(ctx, ad)
        val r = ctx.contentResolver
        if (!f.exists()) throw IOException("hazırlanan yedek bulunamadı, yeniden deneyin")
        // "wt": seçilen dosya varsa eski sonu kalmasın. Her depolama uygulaması bunu tanımıyor.
        val o = try { r.openOutputStream(uri, "wt") } catch (_: Exception) { r.openOutputStream(uri) } ?: throw IOException("seçilen yere yazılamadı")
        o.use { c -> f.inputStream().use { it.copyTo(c) } }
        val yazilan = try { r.openInputStream(uri)?.use(::ozet) } catch (_: Exception) { null }
        if (yazilan != null && !yazilan.contentEquals(f.inputStream().use(::ozet))) throw IOException("seçilen yere tam yazılamadı, başka bir yer seçin")
        f.delete()
    }

    fun hazirSil(ctx: Context, ad: String = "hazir") { hazirDosya(ctx, ad).delete() }

    private fun ozet(i: InputStream): ByteArray {
        val h = MessageDigest.getInstance("SHA-256")
        val b = ByteArray(64 * 1024)
        while (true) { val n = i.read(b); if (n < 0) return h.digest(); h.update(b, 0, n) }
    }

    /** Arşivi sonuna kadar okur. Dosyanın sağlam olduğu ancak bu işlev hatasız dönünce kesindir. */
    private inline fun arsivOku(giris: InputStream, parola: String, girdi: (ad: String, icerik: InputStream) -> Unit) {
        SifreliOku(giris, parola).use { s ->
            val z = ZipInputStream(s)
            while (true) girdi((z.nextEntry ?: break).name, z)
            val b = ByteArray(8192)
            while (s.read(b) >= 0) { /* son parça da doğrulansın */ }
        }
    }

    // ---------- Geri yükleme ----------

    /** Açılmış, telefondaki kayıtlarla karşılaştırılmış yedek. [belgeler] belge kimliğinden geçici dosyaya gider. */
    class Acilan(val plan: YedekPlani, val belgeler: Map<String, File>)

    private fun geciciKlasor(ctx: Context) = File(ctx.cacheDir, "geri_yukleme")
    fun geciciSil(ctx: Context) { geciciKlasor(ctx).deleteRecursively() }

    suspend fun parolaliMi(ctx: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        (ctx.contentResolver.openInputStream(uri) ?: throw IOException("dosya açılamadı")).use { g ->
            val b = ByteArray(8)
            var n = 0
            while (n < b.size) { val o = g.read(b, n, b.size - n); if (o < 0) break; n += o }
            parolaliYedekMi(b.copyOf(n))
        }
    }

    /** Yedeği geçici klasöre açar ve neyin ekleneceğini hesaplar. Hiçbir kayda dokunmaz. Eski parolasız yedekte [parola] null'dır. */
    suspend fun ac(ctx: Context, uri: Uri, parola: String?): Acilan = withContext(Dispatchers.IO) {
        geciciSil(ctx)
        val kl = geciciKlasor(ctx).apply { mkdirs() }
        try {
            val giris = ctx.contentResolver.openInputStream(uri) ?: throw IOException("dosya açılamadı")
            val belgeler = HashMap<String, File>()
            var o: JSONObject? = null
            if (parola == null) o = giris.use { eskiYedek(it) }
            else arsivOku(giris, parola) { ad, icerik ->
                if (ad == KAYITLAR) o = JSONObject(icerik.readBytes().toString(Charsets.UTF_8))
                else if (ad.startsWith(BELGE)) belgeler[ad.removePrefix(BELGE)] =
                    File(kl, "${belgeler.size}").also { f -> f.outputStream().use { icerik.copyTo(it) } }
            }
            val yedek = coz(o ?: throw YedekBozuk())
            Acilan(yedekPlanla(yedek, topla(ctx), System.currentTimeMillis()) { it.kimlik in belgeler }, belgeler)
        } catch (e: Throwable) {
            geciciSil(ctx)
            throw if (e is JSONException) YedekBozuk() else e
        }
    }

    private fun eskiYedek(g: InputStream): JSONObject {
        val o = try { JSONObject(g.readBytes().toString(Charsets.UTF_8)) } catch (_: JSONException) { null }
        if (o == null || !o.has("surum") || o.optJSONArray("dosya") == null) throw YedekDegil("Bu dosya bir Av.Mizgin yedeği değil")
        return o
    }

    /** Plandaki yeni kayıtları ekler. Yarıda hata olursa hiçbiri eklenmez. */
    suspend fun uygula(ctx: Context, a: Acilan) = withContext(Dispatchers.IO) {
        val y = a.plan.yeni
        val db = AppDb.get(ctx)
        val d = db.dosyaDao()
        val kopyalanan = ArrayList<File>()
        try {
            val belge = y.belge.map { b ->
                val ad = File(b.dosyaAdi).name.ifBlank { b.kimlik }
                var f = File(belgeKlasor(ctx), ad)
                if (f.exists()) f = File(belgeKlasor(ctx), "${System.nanoTime()}_$ad")
                kopyalanan += f
                a.belgeler.getValue(b.kimlik).copyTo(f)
                b.copy(dosyaAdi = f.name)
            }
            db.withTransaction {
                val no = HashMap(a.plan.dosyaNo)
                y.dosya.forEach { no[it.id] = d.dosyaKaydet(it.copy(id = 0)) }
                y.durusma.forEach { d.durusmaEkle(it.copy(id = 0, dosyaId = no.getValue(it.dosyaId))) }
                y.tahsilat.forEach { d.tahsilatEkle(it.copy(id = 0, dosyaId = no.getValue(it.dosyaId))) }
                y.masraf.forEach { d.masrafEkle(it.copy(id = 0, dosyaId = no.getValue(it.dosyaId))) }
                y.gorev.forEach { d.gorevKaydet(it.copy(id = 0, dosyaId = no.getValue(it.dosyaId))) }
                belge.forEach { d.belgeEkle(it.copy(id = 0, dosyaId = no.getValue(it.dosyaId))) }
                y.karar.forEach { db.dao().kararKaydet(it) }
                y.not.forEach { d.notKaydet(it) }
                y.favori.forEach { db.dao().favoriEkle(it) }
                y.taslak.forEach { d.taslakKaydet(it) }
            }
        } catch (e: Throwable) {
            kopyalanan.forEach { it.delete() }
            throw e
        }
        Hatirlatma.sureEkle(ctx, y.hatirlatma)
        if (y.profil.isNotEmpty()) Profil.kaydet(ctx, y.profil)
        geciciSil(ctx)
    }

    // ---------- Google yedeğine giren kopya ----------

    // res/xml/google_yedek.xml ve veri_tasima.xml yalnız bu klasörü, o da telefon yedeği kendisi şifreleyebiliyorsa Google'a verir.
    private fun otoDosya(ctx: Context) = File(File(ctx.filesDir, "oto_yedek").apply { mkdirs() }, KAYITLAR)
    private fun pref(ctx: Context) = ctx.getSharedPreferences("veri", Context.MODE_PRIVATE)

    fun otoAcik(ctx: Context) = pref(ctx).getBoolean("googleYedek", true)
    suspend fun otoAyarla(ctx: Context, acik: Boolean) { pref(ctx).edit().putBoolean("googleYedek", acik).apply(); otoYaz(ctx) }

    /**
     * Kayıtlar her değiştiğinde çağrılır. Belgeler girmez. Ayardan kapatılınca boş kopya yazılır: sonraki yedekte Google'daki
     * eski kayıtların yerini alır. Ayar açıkken kayıt yoksa dosya hiç yazılmaz; geri gelmemiş bir yedeğin üzerine boşu gitmesin.
     */
    suspend fun otoYaz(ctx: Context) = withContext(Dispatchers.IO) {
        val f = otoDosya(ctx)
        val acik = otoAcik(ctx)
        val k = if (acik) topla(ctx).copy(belge = emptyList(), zaman = 0) else Kayitlar()
        if (acik && k.sayi == 0) { f.delete(); return@withContext }
        val m = json(k).toString()
        if (f.exists() && f.readText() == m) return@withContext
        val yarim = File(ctx.cacheDir, "oto_yedek.yarim")
        yarim.writeText(m)
        yarim.renameTo(f)
    }

    /** Yeni telefona Google'ın geri getirdiği kayıtları bir kez içeri alır; eklenenlerin özetini döner. */
    suspend fun otoIceriAl(ctx: Context): String? = withContext(Dispatchers.IO) {
        if (pref(ctx).getBoolean("otoBakildi", false)) return@withContext null
        val f = otoDosya(ctx)
        val s = if (!f.exists()) null else try {
            val plan = yedekPlanla(coz(JSONObject(f.readText())), topla(ctx), System.currentTimeMillis()) { false }
            uygula(ctx, Acilan(plan, emptyMap()))
            plan.yeni.takeIf { it.sayi > 0 }?.ozet()
        } catch (e: Exception) {
            Hata.yaz(ctx, "Google kopyası okunurken", e)
            // Okunamayan kopyanın üzerine yazılmasın.
            f.renameTo(File(ctx.filesDir, "oto_yedek_okunamadi.json"))
            null
        }
        pref(ctx).edit().putBoolean("otoBakildi", true).apply()
        s
    }
}
