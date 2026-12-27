package com.umutyasa.avmizgin

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.util.UUID

/**
 * @param metin fıkra ve bentler ayrı satırdadır; dipnot işaretleri üst simgedir (¹²³), [isaretsiz] çıkarır
 * @param ust üst başlıkların yolu: "Sözleşmenin kurulması › Öneri ve kabul"
 * @param dipnot her satırı bir not: "12) 2/7/2012 tarihli ..."
 */
@Entity(tableName = "madde", indices = [Index("kanunKodu")])
data class Madde(
    @PrimaryKey val id: Int,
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

@Entity(tableName = "dosya")
data class Dosya(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val muvekkil: String, val karsiTaraf: String = "",
    val mahkeme: String = "", val esas: String = "", val konu: String = "", val ucret: Double = 0.0,
    val kapali: Boolean = false, val notlar: String = "", val eklenme: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "") val kimlik: String = yeniKimlik(),
)

@Entity(tableName = "durusma")
data class Durusma(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val zaman: Long, val aciklama: String = "",
    @ColumnInfo(defaultValue = "") val kimlik: String = yeniKimlik(),
)

@Entity(tableName = "tahsilat")
data class Tahsilat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val tutar: Double,
    val zaman: Long, val aciklama: String = "",
    @ColumnInfo(defaultValue = "") val kimlik: String = yeniKimlik(),
)

@Entity(tableName = "masraf")
data class Masraf(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val tutar: Double,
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

@Dao
interface DosyaDao {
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

data class MaddeNumarasi(val kanunKodu: String, val maddeNo: String)

@Dao
interface MaddeDao {
    @Query("SELECT * FROM madde ORDER BY id")
    suspend fun hepsi(): List<Madde>

    @Query("SELECT * FROM karar_kayit ORDER BY eklenme DESC")
    fun kararlar(): Flow<List<KararKayit>>

    @Query("SELECT * FROM karar_kayit") suspend fun kararListe(): List<KararKayit>
    @Query("SELECT * FROM favori") suspend fun favoriListe(): List<Favori>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun kararKaydet(k: KararKayit)

    @Query("DELETE FROM karar_kayit WHERE id = :id")
    suspend fun kararSil(id: String)

    @Query("SELECT kanunKodu, maddeNo FROM madde ORDER BY id")
    suspend fun numaralar(): List<MaddeNumarasi>

    @Query("SELECT * FROM favori ORDER BY eklenme DESC")
    fun favoriler(): Flow<List<Favori>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun favoriEkle(f: Favori)

    @Query("DELETE FROM favori WHERE kod = :kod AND no = :no")
    suspend fun favoriSil(kod: String, no: String)

    @Query("SELECT * FROM madde WHERE kanunKodu = :kod ORDER BY id")
    suspend fun kanunMaddeleri(kod: String): List<Madde>

    @Query("SELECT COUNT(*) FROM madde")
    suspend fun sayi(): Int

    @Query("DELETE FROM madde")
    suspend fun sil()

    @Insert
    suspend fun ekle(m: List<Madde>)

    /** Favoride saklanan başlık, metin yenilenince bugünkü başlıkla değişir. */
    @Query("UPDATE favori SET baslik = (SELECT m.baslik FROM madde m WHERE m.kanunKodu = favori.kod AND m.maddeNo = favori.no) WHERE EXISTS (SELECT 1 FROM madde m WHERE m.kanunKodu = favori.kod AND m.maddeNo = favori.no)")
    suspend fun favoriBasliklari()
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

/** Kanun metinleri yeniden üretildi: madde tablosuna üst başlık ve dipnot geldi (içini [ilkYukleme] doldurur), yanlış madde numaraları düzeldi. */
val M7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS `madde`")
        db.execSQL("CREATE TABLE IF NOT EXISTS `madde` (`id` INTEGER NOT NULL, `kanunKodu` TEXT NOT NULL, `kanunAdi` TEXT NOT NULL, `maddeNo` TEXT NOT NULL, `baslik` TEXT NOT NULL, `metin` TEXT NOT NULL, `ust` TEXT NOT NULL, `dipnot` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_madde_kanunKodu` ON `madde` (`kanunKodu`)")
        for ((eski, yeni) in TASINAN_MADDE) for (t in listOf("favori", "madde_not"))
            db.execSQL("UPDATE OR REPLACE `$t` SET no = ? WHERE kod = ? AND no = ?", arrayOf(yeni, eski.first, eski.second))
    }
}

private const val DB_ADI = "mevzuat2.db"
private const val DB_SURUM = 8

@Database(entities = [Madde::class, Favori::class, KararKayit::class, Dosya::class, Durusma::class, Tahsilat::class, MaddeNot::class, Masraf::class, Belge::class], version = DB_SURUM, exportSchema = false)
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
                    .addMigrations(M2_3, M3_4, M4_5, M5_6, M6_7, M7_8).build().also { inst = it }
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
        Log.e("AvMizgin", "Değişiklikten önceki kopya alınamadı", e)
    }
    pref.edit().putInt("dbSurum", DB_SURUM).apply()
}

/** Kanun metinlerini ilk açılışta ve her sürüm değişiminde yükler. 6 MB veri okunduğu için arka planda çalışır. */
suspend fun ilkYukleme(c: Context, dao: MaddeDao) = withContext(Dispatchers.IO) {
    val pref = c.getSharedPreferences("veri", Context.MODE_PRIVATE)
    if (dao.sayi() > 0 && pref.getInt("surum", 0) == BuildConfig.VERSION_CODE) return@withContext
    dao.sil()
    val arr = JSONArray(c.assets.open("mevzuat.json").bufferedReader().readText())
    val list = ArrayList<Madde>(7000)
    for (i in 0 until arr.length()) {
        val k = arr.getJSONObject(i)
        val ms = k.getJSONArray("maddeler")
        for (j in 0 until ms.length()) {
            val m = ms.getJSONObject(j)
            list += Madde(list.size + 1, k.getString("kod"), k.getString("ad"), m.getString("no"), m.getString("baslik"), m.getString("metin"), m.optString("ust"), m.optString("dipnot"))
        }
    }
    list.chunked(200).forEach { dao.ekle(it) }
    dao.favoriBasliklari()
    pref.edit().putInt("surum", BuildConfig.VERSION_CODE).apply()
}
