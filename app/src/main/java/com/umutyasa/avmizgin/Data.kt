package com.umutyasa.avmizgin

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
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

data class KanunSayi(val kod: String, val sayi: Int)

@Dao
interface MaddeDao {
    @Query("SELECT rowid, kanunKodu, kanunAdi, maddeNo, baslik, metin FROM madde ORDER BY rowid")
    suspend fun hepsi(): List<Madde>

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

@Database(entities = [Madde::class, Favori::class], version = 2, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): MaddeDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "mevzuat2.db")
                .fallbackToDestructiveMigration().build().also { inst = it }
        }
    }
}

suspend fun ilkYukleme(c: Context, dao: MaddeDao) {
    val pref = c.getSharedPreferences("veri", Context.MODE_PRIVATE)
    if (dao.sayi() > 0 && pref.getInt("surum", 0) == BuildConfig.VERSION_CODE) return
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
