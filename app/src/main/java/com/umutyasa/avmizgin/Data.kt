package com.umutyasa.avmizgin

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

// Telefonda iki ayrı veritabanı vardır: AppDb kişisel kayıtları tutar; KanunDb uygulamayla gelen kanun metinleridir, hiç değişmez.

/**
 * @param metin fıkra ve bentler ayrı satırdadır; dipnot işaretleri üst simgedir (¹²³), [isaretsiz] çıkarır
 * @param ust üst başlıkların yolu: "Sözleşmenin kurulması › Öneri ve kabul"
 * @param dipnot her satırı bir not: "12) 2/7/2012 tarihli ..."
 */
data class Madde(
    val id: Int,
    val kanunKodu: String,
    val kanunAdi: String,
    val maddeNo: String,
    val baslik: String,
    val metin: String,
    val ust: String = "",
    val dipnot: String = "",
)

@Entity(tableName = "favori", primaryKeys = ["kod", "no"])
data class Favori(val kod: String, val no: String, val baslik: String, val eklenme: Long)

@Entity(tableName = "karar_kayit")
data class KararKayit(
    @PrimaryKey val id: String, val daire: String, val esas: String, val karar: String, val tarih: String,
    val mahkeme: String, val sonuc: String, val tur: String, val metin: String, val eklenme: Long,
)

/**
 * Kaydın kalıcı kimliği: telefon değişse de aynı kalır, yedek geri yüklenirken kayıt bununla tanınır.
 * Numara ([Dosya.id]) yalnız o telefonda geçerlidir.
 */
fun yeniKimlik(): String = UUID.randomUUID().toString()

/** Bütün tutarlar kuruştur; Tutar.kt okur ve yazar. */
@Entity(tableName = "dosya")
data class Dosya(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val muvekkil: String, val karsiTaraf: String = "",
    val mahkeme: String = "", val esas: String = "", val konu: String = "", val ucret: Long = 0,
    val kapali: Boolean = false, val notlar: String = "", val eklenme: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "") val kimlik: String = yeniKimlik(),
    @ColumnInfo(defaultValue = "") val telefon: String = "", @ColumnInfo(defaultValue = "") val eposta: String = "",
)

/** @param hatirlat kaç gün önce haber verileceği, [onceOku] okur */
@Entity(tableName = "durusma")
data class Durusma(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val zaman: Long, val aciklama: String = "",
    @ColumnInfo(defaultValue = "") val kimlik: String = yeniKimlik(),
    @ColumnInfo(defaultValue = "1") val hatirlat: String = "1",
)

/**
 * Dosyanın yapılacak işi.
 * @param gun son gün (epoch gün); 0 ise tarihsiz
 * @param sure Süre ekranında hesaplanıp dosyaya kaydedilmiş süre; değilse kullanıcının yazdığı iş
 * @param aciklama sürede hesabın dayanağı: başlangıç günü, süre, madde
 */
@Entity(tableName = "gorev")
data class Gorev(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val baslik: String, val gun: Long = 0, val sure: Boolean = false,
    val hatirlat: String = "1", val bitti: Boolean = false, val aciklama: String = "", val eklenme: Long = System.currentTimeMillis(),
    val kimlik: String = yeniKimlik(),
)

@Entity(tableName = "tahsilat")
data class Tahsilat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val tutar: Long,
    val zaman: Long, val aciklama: String = "",
    @ColumnInfo(defaultValue = "") val kimlik: String = yeniKimlik(),
)

@Entity(tableName = "masraf")
data class Masraf(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val tutar: Long,
    val zaman: Long, val aciklama: String = "",
    @ColumnInfo(defaultValue = "") val kimlik: String = yeniKimlik(),
)

@Entity(tableName = "belge")
data class Belge(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val ad: String, val dosyaAdi: String, val zaman: Long,
    @ColumnInfo(defaultValue = "") val kimlik: String = yeniKimlik(),
)

@Entity(tableName = "madde_not", primaryKeys = ["kod", "no"])
data class MaddeNot(val kod: String, val no: String, val metin: String, val renk: Int, val guncelleme: Long)

/** Kaydedilmemiş yazı. Anahtarı ekran belirler: "dilekce|dosya|şablon|sıfat", "dosya|dosya kimliği", "not|kanun|madde". */
@Entity(tableName = "taslak")
data class Taslak(@PrimaryKey val anahtar: String, val metin: String, val guncelleme: Long)

@Dao
interface DosyaDao {
    @Query("SELECT * FROM taslak") suspend fun taslakListe(): List<Taslak>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun taslakKaydet(t: Taslak)
    @Query("DELETE FROM taslak WHERE anahtar = :anahtar") suspend fun taslakSil(anahtar: String)
    @Query("SELECT * FROM masraf ORDER BY zaman DESC") fun masraflar(): Flow<List<Masraf>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun masrafEkle(m: Masraf): Long
    @Query("DELETE FROM masraf WHERE id = :id") suspend fun masrafSil(id: Long)
    @Query("DELETE FROM masraf WHERE dosyaId = :id") suspend fun dosyaMasrafSil(id: Long)
    @Query("SELECT * FROM belge ORDER BY zaman DESC") fun belgeler(): Flow<List<Belge>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun belgeEkle(b: Belge): Long
    @Query("DELETE FROM belge WHERE id = :id") suspend fun belgeSil(id: Long)
    @Query("SELECT * FROM belge WHERE dosyaId = :id") suspend fun dosyaBelgeleri(id: Long): List<Belge>
    @Query("DELETE FROM belge WHERE dosyaId = :id") suspend fun dosyaBelgeSil(id: Long)
    @Query("SELECT * FROM madde_not") fun notlar(): Flow<List<MaddeNot>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun notKaydet(n: MaddeNot)
    @Query("DELETE FROM madde_not WHERE kod = :kod AND no = :no") suspend fun notSil(kod: String, no: String)
    @Query("SELECT * FROM dosya ORDER BY kapali, eklenme DESC") fun dosyalar(): Flow<List<Dosya>>
    @Query("SELECT * FROM durusma ORDER BY zaman") fun durusmalar(): Flow<List<Durusma>>
    @Query("SELECT * FROM tahsilat ORDER BY zaman DESC") fun tahsilatlar(): Flow<List<Tahsilat>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun dosyaKaydet(d: Dosya): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun durusmaEkle(d: Durusma): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun tahsilatEkle(t: Tahsilat): Long
    @Query("DELETE FROM durusma WHERE id = :id") suspend fun durusmaSil(id: Long)
    @Query("DELETE FROM tahsilat WHERE id = :id") suspend fun tahsilatSil(id: Long)
    @Query("DELETE FROM dosya WHERE id = :id") suspend fun dosyaSil(id: Long)
    @Query("SELECT * FROM gorev ORDER BY bitti, gun = 0, gun, eklenme") fun gorevler(): Flow<List<Gorev>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun gorevKaydet(g: Gorev): Long
    @Query("DELETE FROM gorev WHERE id = :id") suspend fun gorevSil(id: Long)
    @Query("DELETE FROM gorev WHERE dosyaId = :id") suspend fun dosyaGorevSil(id: Long)
    @Query("SELECT * FROM gorev") suspend fun gorevListe(): List<Gorev>
    @Query("DELETE FROM durusma WHERE dosyaId = :id") suspend fun dosyaDurusmaSil(id: Long)
    @Query("DELETE FROM tahsilat WHERE dosyaId = :id") suspend fun dosyaTahsilatSil(id: Long)
    // Yedek için: akış değil, o anki liste.
    @Query("SELECT * FROM dosya") suspend fun dosyaListe(): List<Dosya>
    @Query("SELECT * FROM durusma") suspend fun durusmaListe(): List<Durusma>
    @Query("SELECT * FROM tahsilat") suspend fun tahsilatListe(): List<Tahsilat>
    @Query("SELECT * FROM masraf") suspend fun masrafListe(): List<Masraf>
    @Query("SELECT * FROM belge") suspend fun belgeListe(): List<Belge>
    @Query("SELECT * FROM madde_not") suspend fun notListe(): List<MaddeNot>
}

/** Uzun bir karar tek seferde okunursa Android'in satır sınırını (2 MB) aşıp uygulamayı kapatır; metin bu kadar harflik parçalarla okunur. */
private const val PARCA = 100_000

@Dao
interface MaddeDao {
    // Listede metin boştur; metni kararMetni okur.
    @Query("SELECT id, daire, esas, karar, tarih, mahkeme, sonuc, tur, '' AS metin, eklenme FROM karar_kayit ORDER BY eklenme DESC")
    fun kararlar(): Flow<List<KararKayit>>

    @Query("SELECT id, daire, esas, karar, tarih, mahkeme, sonuc, tur, '' AS metin, eklenme FROM karar_kayit") suspend fun kararBasliklari(): List<KararKayit>
    @Query("SELECT substr(metin, :bas, :uzunluk) FROM karar_kayit WHERE id = :id") suspend fun kararParcasi(id: String, bas: Int, uzunluk: Int): String?

    suspend fun kararMetni(id: String): String {
        val b = StringBuilder()
        var bas = 1
        while (true) {
            val p = kararParcasi(id, bas, PARCA)
            if (p.isNullOrEmpty()) return b.toString()
            b.append(p)
            bas += PARCA
        }
    }

    suspend fun kararListe(): List<KararKayit> = kararBasliklari().map { it.copy(metin = kararMetni(it.id)) }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun kararKaydet(k: KararKayit)

    @Query("DELETE FROM karar_kayit WHERE id = :id")
    suspend fun kararSil(id: String)

    @Query("SELECT * FROM favori ORDER BY eklenme DESC")
    fun favoriler(): Flow<List<Favori>>

    @Query("SELECT * FROM favori") suspend fun favoriListe(): List<Favori>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun favoriEkle(f: Favori)

    @Query("DELETE FROM favori WHERE kod = :kod AND no = :no")
    suspend fun favoriSil(kod: String, no: String)
}

val M2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `karar_kayit` (`id` TEXT NOT NULL, `daire` TEXT NOT NULL, `esas` TEXT NOT NULL, " +
                "`karar` TEXT NOT NULL, `tarih` TEXT NOT NULL, `mahkeme` TEXT NOT NULL, `sonuc` TEXT NOT NULL, " +
                "`tur` TEXT NOT NULL, `metin` TEXT NOT NULL, `eklenme` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

val M3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `dosya` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `muvekkil` TEXT NOT NULL, `karsiTaraf` TEXT NOT NULL, `mahkeme` TEXT NOT NULL, `esas` TEXT NOT NULL, `konu` TEXT NOT NULL, `ucret` REAL NOT NULL, `kapali` INTEGER NOT NULL, `notlar` TEXT NOT NULL, `eklenme` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `durusma` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dosyaId` INTEGER NOT NULL, `zaman` INTEGER NOT NULL, `aciklama` TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `tahsilat` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dosyaId` INTEGER NOT NULL, `tutar` REAL NOT NULL, `zaman` INTEGER NOT NULL, `aciklama` TEXT NOT NULL)")
    }
}

val M4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `madde_not` (`kod` TEXT NOT NULL, `no` TEXT NOT NULL, `metin` TEXT NOT NULL, `renk` INTEGER NOT NULL, `guncelleme` INTEGER NOT NULL, PRIMARY KEY(`kod`, `no`))")
    }
}

val M5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `masraf` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dosyaId` INTEGER NOT NULL, `tutar` REAL NOT NULL, `zaman` INTEGER NOT NULL, `aciklama` TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `belge` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dosyaId` INTEGER NOT NULL, `ad` TEXT NOT NULL, `dosyaAdi` TEXT NOT NULL, `zaman` INTEGER NOT NULL)")
    }
}

/** Kalıcı kimlik. Eski kayıtların kimliği içeriğinden üretilir; [eskiKimlikle] parolasız eski yedekler için aynısını hesaplar. */
val M6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (t in listOf("dosya", "durusma", "tahsilat", "masraf", "belge")) db.execSQL("ALTER TABLE `$t` ADD COLUMN `kimlik` TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE dosya SET kimlik = 'e' || eklenme || '-' || id")
        // Dosyası silinmiş ama kendisi kalmış eski kayıt da olabilir; onlarda 0 yazılır.
        for (t in listOf("durusma", "tahsilat", "masraf", "belge"))
            db.execSQL("UPDATE `$t` SET kimlik = 'e' || IFNULL((SELECT d.eklenme FROM dosya d WHERE d.id = `$t`.dosyaId), 0) || '-' || zaman || '-' || id")
    }
}

/** Kanun metinleri yeniden üretildi, yanlış madde numaraları düzeldi: not ve favoriler doğru numaraya geçer. */
val M7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for ((eski, yeni) in TASINAN_MADDE) for (t in listOf("favori", "madde_not"))
            db.execSQL("UPDATE OR REPLACE `$t` SET no = ? WHERE kod = ? AND no = ?", arrayOf(yeni, eski.first, eski.second))
    }
}

/** Kanunlar ayrı dosyaya taşındı ([KanunDb]), tutarlar kuruşa çevrildi, taslak tablosu geldi. */
val M8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS `madde`")
        db.execSQL("CREATE TABLE IF NOT EXISTS `taslak` (`anahtar` TEXT NOT NULL, `metin` TEXT NOT NULL, `guncelleme` INTEGER NOT NULL, PRIMARY KEY(`anahtar`))")
        val alt = listOf("id", "dosyaId", "tutar", "zaman", "aciklama", "kimlik")
        val altTur = "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dosyaId` INTEGER NOT NULL, `tutar` INTEGER NOT NULL, `zaman` INTEGER NOT NULL, `aciklama` TEXT NOT NULL, `kimlik` TEXT NOT NULL DEFAULT ''"
        kurusaCevir(db, "tahsilat", "tutar", alt, altTur)
        kurusaCevir(db, "masraf", "tutar", alt, altTur)
        kurusaCevir(
            db, "dosya", "ucret", listOf("id", "muvekkil", "karsiTaraf", "mahkeme", "esas", "konu", "ucret", "kapali", "notlar", "eklenme", "kimlik"),
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `muvekkil` TEXT NOT NULL, `karsiTaraf` TEXT NOT NULL, `mahkeme` TEXT NOT NULL, `esas` TEXT NOT NULL, `konu` TEXT NOT NULL, `ucret` INTEGER NOT NULL, `kapali` INTEGER NOT NULL, `notlar` TEXT NOT NULL, `eklenme` INTEGER NOT NULL, `kimlik` TEXT NOT NULL DEFAULT ''",
        )
    }

    /** SQLite sütun türünü değiştiremez: tablo yeni türle baştan kurulur. Silinmiş kayıtların numarası yeniden verilmesin diye sayaç da taşınır. */
    private fun kurusaCevir(db: SupportSQLiteDatabase, tablo: String, tutar: String, sutunlar: List<String>, turler: String) {
        val ad = sutunlar.joinToString { "`$it`" }
        val deger = sutunlar.joinToString { if (it == tutar) "CAST(ROUND(`$it` * 100) AS INTEGER)" else "`$it`" }
        db.execSQL("CREATE TABLE `${tablo}_yeni` ($turler)")
        db.execSQL("INSERT INTO `${tablo}_yeni` ($ad) SELECT $deger FROM `$tablo`")
        db.execSQL("DELETE FROM sqlite_sequence WHERE name = '${tablo}_yeni'")
        db.execSQL("INSERT INTO sqlite_sequence (name, seq) SELECT '${tablo}_yeni', seq FROM sqlite_sequence WHERE name = '$tablo'")
        db.execSQL("DROP TABLE `$tablo`")
        db.execSQL("ALTER TABLE `${tablo}_yeni` RENAME TO `$tablo`")
    }
}

/** Müvekkilin telefonu ve e-postası, duruşmanın hatırlatma günleri ve dosyanın yapılacak işleri. */
val M9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `dosya` ADD COLUMN `telefon` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `dosya` ADD COLUMN `eposta` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `durusma` ADD COLUMN `hatirlat` TEXT NOT NULL DEFAULT '1'")
        db.execSQL("CREATE TABLE IF NOT EXISTS `gorev` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dosyaId` INTEGER NOT NULL, `baslik` TEXT NOT NULL, `gun` INTEGER NOT NULL, `sure` INTEGER NOT NULL, `hatirlat` TEXT NOT NULL, `bitti` INTEGER NOT NULL, `aciklama` TEXT NOT NULL, `eklenme` INTEGER NOT NULL, `kimlik` TEXT NOT NULL)")
    }
}

private const val DB_ADI = "mevzuat2.db"
private const val DB_SURUM = 10

@Database(entities = [Favori::class, KararKayit::class, Dosya::class, Durusma::class, Tahsilat::class, MaddeNot::class, Masraf::class, Belge::class, Taslak::class, Gorev::class], version = DB_SURUM, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): MaddeDao
    abstract fun dosyaDao(): DosyaDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: run {
                degisimdenOnceKopyala(c.applicationContext)
                // Geçiş adımı eksikse kayıtları silme, hata ver: sürüm artırılınca yeni Migration mutlaka eklenmeli.
                Room.databaseBuilder(c.applicationContext, AppDb::class.java, DB_ADI)
                    .addMigrations(M2_3, M3_4, M4_5, M5_6, M6_7, M7_8, M8_9, M9_10).build().also { inst = it }
            }
        }
    }
}

/** Kayıt düzeni değişmeden hemen önce veritabanının kopyasını telefonda saklar; son iki kopya durur. */
private fun degisimdenOnceKopyala(c: Context) {
    val pref = c.getSharedPreferences("veri", Context.MODE_PRIVATE)
    if (pref.getInt("dbSurum", 0) == DB_SURUM) return
    val f = c.getDatabasePath(DB_ADI)
    if (f.exists()) try {
        // Açıp kapatmak, yan dosyada bekleyen son yazılanları da ana dosyaya işler.
        // Son değer: Android varsayılan olarak bozuk bulduğu veritabanını siler, burada silinmesin.
        val surum = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READWRITE, {}).use { db ->
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            db.version
        }
        if (surum in 1 until DB_SURUM) {
            val kl = File(c.filesDir, "db_kopya").apply { mkdirs() }
            val yarim = File(kl, "yarim")
            f.copyTo(yarim, overwrite = true)
            yarim.renameTo(File(kl, "v$surum-${System.currentTimeMillis()}.db"))
            kl.listFiles { x -> x.name.endsWith(".db") }?.sortedByDescending { it.lastModified() }?.drop(2)?.forEach { it.delete() }
        }
    } catch (e: Exception) {
        Hata.yaz(c, "Değişiklikten önceki kopya", e)
    }
    pref.edit().putInt("dbSurum", DB_SURUM).apply()
}

/**
 * Kanun metinleri: tools/mevzuat_db.py'nin ürettiği, uygulamayla hazır gelen ve yalnız okunan dosya; yenisi internetten de inebilir ([Veri]).
 * Sıkıştırılmış paketten her sürümde bir kez telefona açılır; kişisel kayıtlara dokunmaz.
 */
class KanunDb private constructor(private val db: SQLiteDatabase) {
    /** Metnin ne zamanki resmî PDF'ten alındığı, kanun koduna göre. */
    fun bilgiler(): Map<String, MetinBilgi> =
        db.rawQuery("SELECT kod, tarih, son, kanun FROM bilgi", null).use { c -> buildMap { while (c.moveToNext()) put(c.getString(0), MetinBilgi(c.getString(1), c.getString(2), c.getString(3))) } }

    private fun oku(kosul: String, vararg deger: String): List<Madde> =
        db.rawQuery("SELECT id, kanunKodu, kanunAdi, maddeNo, baslik, metin, ust, dipnot FROM madde $kosul ORDER BY id", deger).use { c ->
            val l = ArrayList<Madde>()
            while (c.moveToNext()) l += Madde(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5), c.getString(6), c.getString(7))
            l
        }

    /** Sonradan inen metinde bu uygulama sürümünün tanımadığı kanun olabilir; onlar hiç gösterilmez. */
    private val bilinen = "kanunKodu IN (" + GRUPLAR.flatMap { it.kanunlar }.joinToString { "'${it.kod}'" } + ")"

    suspend fun hepsi(): List<Madde> = withContext(Dispatchers.IO) { oku("WHERE $bilinen") }
    suspend fun kanun(kod: String): List<Madde> = withContext(Dispatchers.IO) { oku("WHERE kanunKodu = ?", kod) }

    /** Kanun kodu -> madde numaraları, sırasıyla. */
    suspend fun numaralar(): Map<String, List<String>> = withContext(Dispatchers.IO) {
        val m = LinkedHashMap<String, ArrayList<String>>()
        db.rawQuery("SELECT kanunKodu, maddeNo FROM madde WHERE $bilinen ORDER BY id", null).use { c -> while (c.moveToNext()) m.getOrPut(c.getString(0)) { ArrayList() } += c.getString(1) }
        m
    }

    fun baslik(kod: String, no: String): String? =
        db.rawQuery("SELECT baslik FROM madde WHERE kanunKodu = ? AND maddeNo = ?", arrayOf(kod, no)).use { if (it.moveToFirst()) it.getString(0) else null }

    companion object {
        suspend fun ac(c: Context): KanunDb = withContext(Dispatchers.IO) {
            val kl = c.noBackupFilesDir
            val f = File(kl, "kanun-${BuildConfig.VERSION_CODE}.db")
            if (!f.exists()) {
                // Yarım kalan dosya kullanılmaz: adını ancak tamamı yazılınca alır.
                val yarim = File(kl, "kanun.yarim")
                c.assets.open("kanun.db").use { g -> yarim.outputStream().use { g.copyTo(it) } }
                if (!yarim.renameTo(f)) throw IOException("kanun dosyası yazılamadı")
                kl.listFiles { x -> x.name.startsWith("kanun-") && x.name != f.name }?.forEach { it.delete() }
            }
            // İnternetten inen dosya ancak paketteki dosyadan yeniyse kullanılır.
            val inen = Veri.kanunDosya(c)
            val paket = Veri.surumu(f)
            val yeni = Veri.surumu(inen)
            if (inen.exists() && yeni <= paket) inen.delete()
            Veri.kanunKullaniliyor(c, maxOf(yeni, paket))
            try {
                KanunDb(SQLiteDatabase.openDatabase((if (yeni > paket) inen else f).path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)).also { METIN_BILGI = it.bilgiler() }
            } catch (e: SQLiteException) {
                f.delete() // sonraki denemede baştan açılır
                throw e
            }
        }
    }
}

/** Uygulama ya da kanun metni değişince bir kez: favoride saklanan başlık bugünkü başlıkla yenilenir. */
suspend fun favoriBasliklariniYenile(c: Context, kanun: KanunDb, dao: MaddeDao) = withContext(Dispatchers.IO) {
    val pref = c.getSharedPreferences("veri", Context.MODE_PRIVATE)
    val surum = "${BuildConfig.VERSION_CODE}-${pref.getInt("kanunSurum", 0)}"
    if (pref.getString("baslikSurumu", "") == surum) return@withContext
    for (f in dao.favoriListe()) kanun.baslik(f.kod, f.no)?.let { if (it != f.baslik) dao.favoriEkle(f.copy(baslik = it)) }
    pref.edit().putString("baslikSurumu", surum).apply()
}
