package com.umutyasa.avmizgin

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Sablon(val ad: String, val emoji: String, val dayanak: String, val sifatSec: Boolean, val govde: String)

private const val IMZA_DAVA = "Vekili Av. …………………"

val SABLONLAR = listOf(
    Sablon("Cevap dilekçesi", "🛡️", "HMK m.127, 129", false, """
{MAHKEME} SAYIN HÂKİMLİĞİ'NE

DOSYA NO : {ESAS}

DAVALI : {MUVEKKIL}
(T.C. Kimlik No: …………………, Adres: …………………)
VEKİLİ : Av. …………………
DAVACI : {KARSI}
KONU : {KONU} konulu davaya karşı cevaplarımızın sunulmasından ibarettir.

AÇIKLAMALAR :
1. …………………
2. …………………
3. …………………

HUKUKİ SEBEPLER : 6100 sayılı HMK ve ilgili mevzuat.
DELİLLER : …………………

SONUÇ VE İSTEM : Yukarıda açıklanan nedenlerle haksız ve dayanaksız davanın REDDİNE, yargılama giderleri ile vekâlet ücretinin davacı üzerinde bırakılmasına karar verilmesini saygılarımla arz ve talep ederim. {TARIH}

Davalı $IMZA_DAVA
"""),
    Sablon("İstinaf dilekçesi (hukuk)", "📑", "HMK m.341-345", true, """
{MAHKEME} SAYIN HÂKİMLİĞİ'NE
(Bölge Adliye Mahkemesi ilgili Hukuk Dairesi'ne gönderilmek üzere)

DOSYA NO : {ESAS}

İSTİNAF EDEN ({MS}) : {MUVEKKIL}
VEKİLİ : Av. …………………
KARŞI TARAF ({KS}) : {KARSI}
KONU : ………… tarih ve {ESAS} sayılı karara karşı istinaf başvurusunun sunulmasından ibarettir.

KARARIN TARİHİ VE TEBLİĞ TARİHİ : ………… / …………

İSTİNAF SEBEPLERİ :
1. …………………
2. …………………
3. …………………

HUKUKİ SEBEPLER : 6100 sayılı HMK m.341 vd. ve ilgili mevzuat.
DELİLLER : …………………

SONUÇ VE İSTEM : Açıklanan nedenlerle ilk derece mahkemesi kararının KALDIRILMASINA, yeniden esas hakkında karar verilmesine, yargılama giderleri ile vekâlet ücretinin karşı tarafa yükletilmesine karar verilmesini saygılarımla arz ve talep ederim. {TARIH}

$IMZA_DAVA
"""),
    Sablon("Temyiz dilekçesi (hukuk)", "🏛️", "HMK m.361-364", true, """
{MAHKEME} SAYIN HÂKİMLİĞİ'NE
(Yargıtay ilgili Hukuk Dairesi'ne gönderilmek üzere)

DOSYA NO : {ESAS}

TEMYİZ EDEN ({MS}) : {MUVEKKIL}
(T.C. Kimlik No: …………………, Adres: …………………)
VEKİLİ : Av. …………………
KARŞI TARAF ({KS}) : {KARSI}
(T.C. Kimlik No: …………………, Adres: …………………)
KONU : Bölge Adliye Mahkemesi ………. Hukuk Dairesi'nin …… tarih ve ………… E., ………… K. sayılı kararının temyizinden ibarettir.

TEMYİZ SEBEPLERİ :
1. …………………
2. …………………

HUKUKİ SEBEPLER : 6100 sayılı HMK m.361 vd. ve ilgili mevzuat.

SONUÇ VE İSTEM : Açıklanan nedenlerle kararın BOZULMASINA karar verilmesini saygılarımla arz ve talep ederim. {TARIH}

$IMZA_DAVA
"""),
    Sablon("Ödeme emrine itiraz (icra)", "⏱️", "İİK m.62", false, """
{ICRA} İCRA MÜDÜRLÜĞÜ'NE

DOSYA NO : {ESAS}

BORÇLU : {MUVEKKIL}
(T.C. Kimlik No: …………………)
VEKİLİ : Av. …………………
ALACAKLI : {KARSI}
KONU : Ödeme emrine itirazımızın sunulmasından ibarettir.

AÇIKLAMALAR :
1. Müvekkile ………… tarihinde ödeme emri tebliğ edilmiştir. İtiraz, yasal yedi günlük süre içinde yapılmaktadır.
2. Müvekkilin alacaklıya herhangi bir borcu bulunmamaktadır.
3. Borca, faize ve tüm fer'ilerine itiraz ediyoruz.
4. İİK m.62 uyarınca dava ve takip işlemlerine esas yurt içi adresimiz: …………………

SONUÇ VE İSTEM : Borcun tamamına, faize ve ferilerine itiraz ediyoruz. Takibin durdurulmasına karar verilmesini saygılarımla arz ve talep ederim. {TARIH}

Borçlu Vekili Av. …………………
"""),
    Sablon("İtirazın iptali davası", "⚖️", "İİK m.67, HMK m.119", false, """
{MAHKEME} SAYIN HÂKİMLİĞİ'NE

DAVACI : {MUVEKKIL}
(T.C. Kimlik No: …………………, Adres: …………………)
VEKİLİ : Av. …………………
DAVALI : {KARSI}
(Adres: …………………)
KONU : ………… İcra Müdürlüğü'nün {ESAS} sayılı dosyasına yapılan itirazın iptali ile takibin devamı ve icra inkâr tazminatı talebimizden ibarettir.
DAVA DEĞERİ : …………………

AÇIKLAMALAR :
1. Davalı aleyhine ………… İcra Müdürlüğü'nün {ESAS} sayılı dosyasıyla takip başlatılmıştır.
2. Davalı, ………… tarihinde haksız olarak takibe itiraz etmiş ve takip durmuştur. İtiraz bize ………… tarihinde tebliğ edilmiştir; bir yıllık dava açma süresi içindeyiz.
3. {KONU}
4. …………………

HUKUKİ SEBEPLER : 2004 sayılı İİK m.67, 6100 sayılı HMK ve ilgili mevzuat.
DELİLLER : …………………

SONUÇ VE İSTEM : Davalının haksız itirazının İPTALİNE, takibin kaldığı yerden devamına, davalının icra inkâr tazminatına mahkûm edilmesine, yargılama giderleri ile vekâlet ücretinin davalıya yükletilmesine karar verilmesini saygılarımla arz ve talep ederim. {TARIH}

Davacı $IMZA_DAVA
"""),
    Sablon("Suç duyurusu / şikâyet", "🚨", "CMK m.158", false, """
…………………… CUMHURİYET BAŞSAVCILIĞI'NA

DOSYA NO (varsa) : {ESAS}

ŞÜPHELİ : {KARSI}
(Adres: …………………)
MÜŞTEKİ : {MUVEKKIL}
(T.C. Kimlik No: …………………, Adres: …………………)
VEKİLİ : Av. …………………
SUÇ : …………………
SUÇ TARİHİ : …………………
KONU : {KONU} nedeniyle şüpheli hakkında soruşturma yapılması ve kamu davası açılması talebimizden ibarettir.

AÇIKLAMALAR :
1. …………………
2. …………………

HUKUKİ SEBEPLER : 5237 sayılı TCK, 5271 sayılı CMK ve ilgili mevzuat.
DELİLLER : …………………

SONUÇ VE İSTEM : Açıklanan nedenlerle şüphelinin cezalandırılması için gerekli soruşturmanın yapılarak kamu davası açılmasını, şikâyetçi olduğumu saygılarımla arz ve talep ederim. {TARIH}

Müşteki Vekili Av. …………………
"""),
    Sablon("İstinaf dilekçesi (ceza)", "🔨", "CMK m.272-273", false, """
{MAHKEME} SAYIN HÂKİMLİĞİ'NE
(Bölge Adliye Mahkemesi ilgili Ceza Dairesi'ne gönderilmek üzere)

DOSYA NO : {ESAS}

İSTİNAF EDEN : {MUVEKKIL}
VEKİLİ : Av. …………………
KONU : ………… tarih ve {ESAS} sayılı hükme karşı istinaf başvurusundan ibarettir.

HÜKMÜN GEREKÇELİ KARARIYLA TEBLİĞ TARİHİ : …………………

İSTİNAF SEBEPLERİ :
1. …………………
2. …………………

HUKUKİ SEBEPLER : 5271 sayılı CMK m.272 vd. ve ilgili mevzuat.

SONUÇ VE İSTEM : Açıklanan nedenlerle hükmün KALDIRILMASINA ve ………………… karar verilmesini saygılarımla arz ve talep ederim. {TARIH}

$IMZA_DAVA
"""),
)

private val TARIH_TR = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("tr", "TR"))

/** Dosyada "Ankara 5. İcra Müdürlüğü" yazıyorsa yalnız "Ankara 5." kısmını alır; şablon "İCRA MÜDÜRLÜĞÜ"nü kendisi ekliyor. */
fun icraYeri(mahkeme: String): String {
    val t = mahkeme.trim()
    val ek = Regex("\\s*\\bicra( ve iflas)?( mudurlugu| dairesi| mud\\.?| md\\.?)?(['’]?ne)?$").find(norm(t)) ?: return t
    return t.substring(0, ek.range.first).trim()
}

fun doldur(s: Sablon, d: Dosya, sifat: Int, p: Profil = Profil()): String {
    fun v(x: String) = x.ifBlank { "…………………" }
    val ms = if (sifat == 0) "DAVACI" else "DAVALI"
    val ks = if (sifat == 0) "DAVALI" else "DAVACI"
    return profilKoy(s.govde.trim(), p)
        .replace("{MUVEKKIL}", v(d.muvekkil)).replace("{KARSI}", v(d.karsiTaraf))
        .replace("{MAHKEME}", v(d.mahkeme).uppercase(Locale("tr", "TR")))
        .replace("{ICRA}", v(icraYeri(d.mahkeme)).uppercase(Locale("tr", "TR")))
        .replace("{ESAS}", v(d.esas)).replace("{KONU}", v(d.konu))
        .replace("{TARIH}", LocalDate.now().format(TARIH_TR))
        .replace("{MS}", ms).replace("{KS}", ks)
}

// ---------- Taslaklar ----------

private const val DILEKCE = "dilekce"

/** Dilekçe taslağının anahtarı. Açık dilekçe ekranı da bununla anılır: "dilekce|dosyanın kimliği|şablon adı|0 davacı, 1 davalı". */
fun dilekceAnahtari(d: Dosya, sablon: String, sifat: Int = 1) = "$DILEKCE|${d.kimlik}|$sablon|$sifat"

private fun sablonAdi(anahtar: String) = anahtar.split('|')[2]
private fun sifati(anahtar: String) = anahtar.substringAfterLast('|').toIntOrNull() ?: 1

/** Adı değişmiş ya da kaldırılmış şablonun taslağı da açılabilsin. */
private fun sablonu(anahtar: String): Sablon = sablonAdi(anahtar).let { ad -> SABLONLAR.firstOrNull { it.ad == ad } ?: Sablon(ad, "📄", "", false, "") }

/** Yedeğe giren taslaklar; yarım not ve form yedeklenmez. */
fun dilekceTaslaklari(l: List<Taslak>) = l.filter { it.anahtar.startsWith("$DILEKCE|") }

private val TASLAK_ANI = DateTimeFormatter.ofPattern("d MMM HH.mm", Locale("tr", "TR"))

/** @param sec açılacak dilekçenin anahtarı ([dilekceAnahtari]) */
@Composable
fun SablonSecici(vm: VM, d: Dosya, kapat: () -> Unit, sec: (String) -> Unit) {
    val taslaklar = vm.taslaklar?.values.orEmpty().filter { it.anahtar.startsWith("$DILEKCE|${d.kimlik}|") }.sortedByDescending { it.guncelleme }
    var silinecek by remember { mutableStateOf<Taslak?>(null) }
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text("Dilekçe türü") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (taslaklar.isNotEmpty()) AltBaslik("Devam et", Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                taslaklar.forEach { t ->
                    val s = sablonu(t.anahtar)
                    val an = Instant.ofEpochMilli(t.guncelleme).atZone(ZoneId.systemDefault()).format(TASLAK_ANI)
                    SablonSatiri(s, (if (!s.sifatSec) "" else if (sifati(t.anahtar) == 0) "Davacı · " else "Davalı · ") + "Taslak, $an", { silinecek = t }) { sec(t.anahtar) }
                }
                if (taslaklar.isNotEmpty()) AltBaslik("Yeni", Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp))
                SABLONLAR.forEach { s -> SablonSatiri(s, s.dayanak) { sec(dilekceAnahtari(d, s.ad)) } }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
    silinecek?.let { t -> OnayPenceresi("Taslak silinsin mi?", "${sablonAdi(t.anahtar)} taslağı kalıcı olarak silinir.", "Sil", { silinecek = null }) { vm.taslakYaz(t.anahtar, null) } }
}

@Composable
private fun SablonSatiri(s: Sablon, alt: String, sil: (() -> Unit)? = null, tikla: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = tikla).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiResmi(s.emoji, 28.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(s.ad, fontWeight = FontWeight.Medium)
            Text(alt, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (sil != null) IconButton(sil) { Icon(Icons.Rounded.Close, "Taslağı sil", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/**
 * Yazılan her harf taslağa gider: geri tuşu, ekran dönmesi ve uygulamanın kapanması metni silmez. Davacı ve davalı metinleri ayrı durur.
 * @param git başka anahtara (sıfat değişince) geçer; null ekranı kapatır
 */
@Composable
fun DilekceEkrani(vm: VM, d: Dosya, anahtar: String, git: (String?) -> Unit) {
    val taslaklar = vm.taslaklar ?: return
    val ctx = LocalContext.current
    val s = sablonu(anahtar)
    val sifat = sifati(anahtar)
    val bos = remember(anahtar, d, vm.profil) { doldur(s, d, sifat, vm.profil) }
    val taslak = taslaklar[anahtar]
    val metin = taslak?.metin ?: bos
    // İmlecin yeri ve klavyenin yarım sözcüğü burada durur; metnin kendisi taslaktadır.
    var alan by remember(anahtar) { mutableStateOf(TextFieldValue(metin, TextRange(ilkEkYeri(metin)))) }
    val gosterilen = if (alan.text == metin) alan else TextFieldValue(metin, TextRange(minOf(alan.selection.end, metin.length)))
    fun yaz(x: TextFieldValue) { alan = x; if (x.text != metin) vm.taslakYaz(anahtar, if (x.text == bos) null else x.text) }
    var bastan by remember { mutableStateOf(false) }
    var ekle by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val ciktiAdi = listOf(s.ad, d.muvekkil).filter { it.isNotBlank() }.joinToString(" - ")
    fun kapat() {
        if (taslak != null) Toast.makeText(ctx, "Taslak saklandı", Toast.LENGTH_SHORT).show()
        git(null)
    }
    BackHandler { kapat() }
    Surface(Modifier.fillMaxSize().belir(Unit, sagdan = true), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().altaSigdir()) {
            UstBar(s.ad, s.dayanak, geri = { kapat() }) {
                IconButton({ metinKopyala(ctx, metin) }) { Icon(Icons.Rounded.ContentCopy, "Kopyala") }
                Box {
                    IconButton({ menu = true }) { Icon(Icons.Rounded.Share, "Paylaş") }
                    CiktiMenusu(menu, { menu = false }, ciktiAdi, { metin }, dilekce = true, dosyaya = if (d.id == 0L) null else ({ vm.belgeYaz(d, s.ad, metin, dilekce = true) }))
                }
            }
            if (s.sifatSec) Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Müvekkil:", fontSize = 13.sp)
                FilterChip(sifat == 0, { git(dilekceAnahtari(d, s.ad, 0)) }, { Text("Davacı") })
                FilterChip(sifat == 1, { git(dilekceAnahtari(d, s.ad, 1)) }, { Text("Davalı") })
            }
            if (taslak == null) Text(
                "Taslaktır. Dosya bilgileri otomatik doldu, boş kalan yerleri (…) tamamlayıp metni dosyanıza göre uyarlayın.",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Yazdıklarınız kendiliğinden saklanıyor.", Modifier.weight(1f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton({ bastan = true }) { Text("Baştan başla", fontSize = 13.sp) }
            }
            OutlinedButton({ ekle = true }, Modifier.padding(horizontal = 16.dp)) { Text("📌 Madde ya da karar ekle") }
            OutlinedTextField(
                gosterilen, { yaz(it) },
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp, vertical = 8.dp),
                textStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 22.sp),
            )
        }
    }
    if (ekle) KaynakEklePenceresi(vm, { ekle = false }) { x ->
        ekle = false
        val (yeni, imlec) = araya(metin, gosterilen.selection.max, x)
        yaz(TextFieldValue(yeni, TextRange(imlec)))
    }
    if (bastan) OnayPenceresi("Baştan başlansın mı?", "Yazdıklarınız silinir, şablon dosyanın bugünkü bilgileriyle yeniden doldurulur.", "Baştan başla", { bastan = false }) { vm.taslakYaz(anahtar, null) }
}
