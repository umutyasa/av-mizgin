package com.umutyasa.avmizgin

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "madde")
data class Madde(
    @PrimaryKey @ColumnInfo(name = "rowid") val id: Int = 0,
    val kanunKodu: String,
    val kanunAdi: String,
    val maddeNo: String,
    val baslik: String,
    val metin: String,
)

@Entity(tableName = "favori", primaryKeys = ["kod", "no"])
data class Favori(val kod: String, val no: String, val baslik: String, val eklenme: Long)

@Entity(tableName = "karar_kayit")
data class KararKayit(
    @PrimaryKey val id: String, val daire: String, val esas: String, val karar: String, val tarih: String,
    val mahkeme: String, val sonuc: String, val tur: String, val metin: String, val eklenme: Long,
)

@Entity(tableName = "dosya")
data class Dosya(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val muvekkil: String, val karsiTaraf: String = "",
    val mahkeme: String = "", val esas: String = "", val konu: String = "", val ucret: Double = 0.0,
    val kapali: Boolean = false, val notlar: String = "", val eklenme: Long = System.currentTimeMillis(),
)

@Entity(tableName = "durusma")
data class Durusma(@PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val zaman: Long, val aciklama: String = "")

@Entity(tableName = "tahsilat")
data class Tahsilat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val tutar: Double,
    val zaman: Long, val aciklama: String = "",
)

@Entity(tableName = "masraf")
data class Masraf(@PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val tutar: Double, val zaman: Long, val aciklama: String = "")

@Entity(tableName = "belge")
data class Belge(@PrimaryKey(autoGenerate = true) val id: Long = 0, val dosyaId: Long, val ad: String, val dosyaAdi: String, val zaman: Long)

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
    @Query("SELECT * FROM madde_not WHERE kod = :kod AND no = :no") suspend fun not(kod: String, no: String): MaddeNot?
    @Query(
        "SELECT (SELECT COUNT(*) FROM dosya) + (SELECT COUNT(*) FROM durusma) + (SELECT COUNT(*) FROM tahsilat) + " +
            "(SELECT COUNT(*) FROM masraf) + (SELECT COUNT(*) FROM belge)"
    ) suspend fun dosyaKaydiSayisi(): Int
}

data class KanunSayi(val kod: String, val sayi: Int)

@Dao
interface MaddeDao {
    @Query("SELECT rowid, kanunKodu, kanunAdi, maddeNo, baslik, metin FROM madde ORDER BY rowid")
    suspend fun hepsi(): List<Madde>

    @Query("SELECT * FROM karar_kayit ORDER BY eklenme DESC")
    fun kararlar(): Flow<List<KararKayit>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun kararKaydet(k: KararKayit)

    @Query("DELETE FROM karar_kayit WHERE id = :id")
    suspend fun kararSil(id: String)

    @Query("SELECT kanunKodu AS kod, COUNT(*) AS sayi FROM madde GROUP BY kanunKodu")
    suspend fun sayilar(): List<KanunSayi>

    @Query("SELECT * FROM favori ORDER BY eklenme DESC")
    fun favoriler(): Flow<List<Favori>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun favoriEkle(f: Favori)

    @Query("DELETE FROM favori WHERE kod = :kod AND no = :no")
    suspend fun favoriSil(kod: String, no: String)

    @Query("SELECT rowid, kanunKodu, kanunAdi, maddeNo, baslik, metin FROM madde WHERE madde MATCH :q LIMIT 100")
    suspend fun ara(q: String): List<Madde>

    @Query("SELECT rowid, kanunKodu, kanunAdi, maddeNo, baslik, metin FROM madde WHERE kanunKodu = :kod ORDER BY rowid")
    suspend fun kanunMaddeleri(kod: String): List<Madde>

    @Query("SELECT COUNT(*) FROM madde")
    suspend fun sayi(): Int

    @Query("DELETE FROM madde")
    suspend fun sil()

    @Insert
    suspend fun ekle(m: List<Madde>)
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

@Database(entities = [Madde::class, Favori::class, KararKayit::class, Dosya::class, Durusma::class, Tahsilat::class, MaddeNot::class, Masraf::class, Belge::class], version = 6, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): MaddeDao
    abstract fun dosyaDao(): DosyaDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            // Geçiş adımı eksikse kayıtları silme, hata ver: sürüm artırılınca yeni Migration mutlaka eklenmeli.
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "mevzuat2.db")
                .addMigrations(M2_3, M3_4, M4_5, M5_6).build().also { inst = it }
        }
    }
}

/** Kanun metinlerini ilk açılışta ve her sürüm değişiminde yükler. 5 MB veri okunduğu için arka planda çalışır. */
suspend fun ilkYukleme(c: Context, dao: MaddeDao) = withContext(Dispatchers.IO) {
    val pref = c.getSharedPreferences("veri", Context.MODE_PRIVATE)
    if (dao.sayi() > 0 && pref.getInt("surum", 0) == BuildConfig.VERSION_CODE) return@withContext
    dao.sil()
    val json = c.assets.open("mevzuat.json").bufferedReader().readText()
    val arr = JSONArray(json)
    val list = mutableListOf<Madde>()
    for (i in 0 until arr.length()) {
        val k = arr.getJSONObject(i)
        val ms = k.getJSONArray("maddeler")
        for (j in 0 until ms.length()) {
            val m = ms.getJSONObject(j)
            list += Madde(
                kanunKodu = k.getString("kod"), kanunAdi = k.getString("ad"),
                maddeNo = m.getString("no"), baslik = m.optString("baslik"),
                metin = m.getString("metin"),
            )
        }
    }
    list.chunked(200).forEach { dao.ekle(it) }
    pref.edit().putInt("surum", BuildConfig.VERSION_CODE).apply()
}
