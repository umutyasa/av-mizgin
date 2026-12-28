package com.umutyasa.avmizgin

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

// Parolalı yedek dosyasının şifrelemesi. Ekran ve Android kodu içermez; app/src/ortakTest altında sınanır.
//
// Biçim: imza (8) + biçim no (1) + PBKDF2 tekrarı (4) + tuz (16) + nonce öneki (7), ardından 64 KB'lık parçalar.
// Her parça AES-256-GCM ile ayrı şifrelenir: büyük belge belleğe sığar, parola daha ilk parçada denenir.
// Nonce parça numarasını ve "son parça" işaretini taşır; kesilen, yeri değişen ya da eklenen parça fark edilir.

private val IMZA = "AVMIZGIN".toByteArray(Charsets.US_ASCII)
private const val BICIM: Byte = 2
private const val TEKRAR = 600_000
private const val TUZ = 16
private const val ONEK = 7
private const val BASLIK = 8 + 1 + 4 + TUZ + ONEK
private const val PARCA = 64 * 1024
private const val ETIKET = 16

class YedekDegil(m: String) : IOException(m)
class ParolaYanlis : IOException("Parola yanlış ya da dosya bozuk")
class YedekBozuk : IOException("Yedek dosyası bozuk ya da yarım")

/** Dosyanın ilk baytları parolalı bir Av.Mizgin yedeğine mi ait? */
fun parolaliYedekMi(ilk: ByteArray): Boolean = ilk.size >= IMZA.size && IMZA.indices.all { ilk[it] == IMZA[it] }

private fun anahtarUret(parola: String, tuz: ByteArray, tekrar: Int): SecretKeySpec {
    // Aynı harf iki ayrı biçimde yazılabiliyor (hazır "ü" ya da "u" + iki nokta); parola hep aynı biçime çevrilir.
    val p = Normalizer.normalize(parola, Normalizer.Form.NFC).toCharArray()
    if (p.isEmpty()) throw ParolaYanlis() // Android boş parolada kendi hatasını fırlatıyor
    val k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(p, tuz, tekrar, 256))
    return SecretKeySpec(k.encoded, "AES")
}

private class Parcalayici(private val anahtar: SecretKeySpec, private val baslik: ByteArray, private val kip: Int) {
    private val c = Cipher.getInstance("AES/GCM/NoPadding")
    private var no = 0

    fun isle(b: ByteArray, n: Int, son: Boolean): ByteArray {
        val nonce = ByteBuffer.allocate(12).put(baslik, BASLIK - ONEK, ONEK).putInt(no++).put(if (son) 1 else 0).array()
        c.init(kip, anahtar, GCMParameterSpec(ETIKET * 8, nonce))
        c.updateAAD(baslik)
        return c.doFinal(b, 0, n)
    }
}

/** Yazılanı şifreleyip [cikis]'a aktarır. Dosya ancak [close] ile tamamlanır; yarıda hata olursa çağıran dosyayı silmelidir. */
class SifreliYaz(private val cikis: OutputStream, parola: String, tekrar: Int = TEKRAR) : OutputStream() {
    private val parcalayici: Parcalayici
    private val tampon = ByteArray(PARCA)
    private var dolu = 0
    private var kapali = false

    init {
        val tuz = ByteArray(TUZ)
        val onek = ByteArray(ONEK)
        SecureRandom().run { nextBytes(tuz); nextBytes(onek) }
        val baslik = ByteBuffer.allocate(BASLIK).put(IMZA).put(BICIM).putInt(tekrar).put(tuz).put(onek).array()
        parcalayici = Parcalayici(anahtarUret(parola, tuz, tekrar), baslik, Cipher.ENCRYPT_MODE)
        cikis.write(baslik)
    }

    override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

    override fun write(b: ByteArray, off: Int, len: Int) {
        var yer = off
        var kalan = len
        while (kalan > 0) {
            // Dolan parça hemen yazılmaz: ardından veri gelmezse son parça odur.
            if (dolu == PARCA) parcaYaz(false)
            val n = minOf(kalan, PARCA - dolu)
            b.copyInto(tampon, dolu, yer, yer + n)
            dolu += n; yer += n; kalan -= n
        }
    }

    private fun parcaYaz(son: Boolean) {
        cikis.write(parcalayici.isle(tampon, dolu, son))
        dolu = 0
    }

    override fun flush() = cikis.flush()

    override fun close() {
        if (kapali) return
        kapali = true
        cikis.use { parcaYaz(true) }
    }
}

/**
 * Şifreli yedeği açarak okur. Yanlış parolada [ParolaYanlis], bozuk ya da yarım dosyada [YedekBozuk] atar.
 * Dosyanın sağlam olduğu ancak sonuna kadar okununca kesinleşir.
 */
class SifreliOku(giris: InputStream, parola: String) : InputStream() {
    private val g = PushbackInputStream(giris.buffered(PARCA), 1)
    private val parcalayici: Parcalayici
    private val ham = ByteArray(PARCA + ETIKET)
    private var acik = ByteArray(0)
    private var yer = 0
    private var ilk = true
    private var bitti = false

    init {
        val b = ByteArray(BASLIK)
        val n = doldur(b)
        if (!parolaliYedekMi(b)) throw YedekDegil("Bu dosya bir Av.Mizgin yedeği değil")
        if (b[IMZA.size] > BICIM) throw YedekDegil("Bu yedek uygulamanın daha yeni bir sürümüyle alınmış. Önce uygulamayı güncelleyin")
        val t = ByteBuffer.wrap(b, IMZA.size + 1, 4).int
        if (n < BASLIK || t !in 1..5_000_000) throw YedekBozuk()
        parcalayici = Parcalayici(anahtarUret(parola, b.copyOfRange(IMZA.size + 5, IMZA.size + 5 + TUZ), t), b, Cipher.DECRYPT_MODE)
    }

    private fun doldur(b: ByteArray): Int {
        var n = 0
        while (n < b.size) {
            val o = g.read(b, n, b.size - n)
            if (o < 0) break
            n += o
        }
        return n
    }

    private fun sonrakiParca(): Boolean {
        if (bitti) return false
        val n = doldur(ham)
        val s = g.read()
        bitti = s < 0
        if (!bitti) g.unread(s)
        acik = try {
            if (n < ETIKET) throw YedekBozuk()
            parcalayici.isle(ham, n, bitti)
        } catch (_: GeneralSecurityException) {
            throw if (ilk) ParolaYanlis() else YedekBozuk()
        }
        yer = 0
        ilk = false
        return true
    }

    override fun read(): Int {
        val b = ByteArray(1)
        return if (read(b, 0, 1) < 0) -1 else b[0].toInt() and 0xff
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        while (yer == acik.size) if (!sonrakiParca()) return -1
        val n = minOf(len, acik.size - yer)
        acik.copyInto(b, off, yer, yer + n)
        yer += n
        return n
    }

    override fun close() = g.close()
}
