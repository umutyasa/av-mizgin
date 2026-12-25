package com.umutyasa.avmizgin

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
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

fun doldur(s: Sablon, d: Dosya, sifat: Int): String {
    fun v(x: String) = x.ifBlank { "…………………" }
    val ms = if (sifat == 0) "DAVACI" else "DAVALI"
    val ks = if (sifat == 0) "DAVALI" else "DAVACI"
    return s.govde.trim()
        .replace("{MUVEKKIL}", v(d.muvekkil)).replace("{KARSI}", v(d.karsiTaraf))
        .replace("{MAHKEME}", v(d.mahkeme).uppercase(Locale("tr", "TR")))
        .replace("{ICRA}", v(icraYeri(d.mahkeme)).uppercase(Locale("tr", "TR")))
        .replace("{ESAS}", v(d.esas)).replace("{KONU}", v(d.konu))
        .replace("{TARIH}", LocalDate.now().format(TARIH_TR))
        .replace("{MS}", ms).replace("{KS}", ks)
}

@Composable
fun SablonSecici(kapat: () -> Unit, sec: (Sablon) -> Unit) {
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text("Dilekçe türü") },
        text = {
            Column {
                SABLONLAR.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { sec(s) }.padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EmojiResmi(s.emoji, 28.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(s.ad, fontWeight = FontWeight.Medium)
                            Text(s.dayanak, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
}

@Composable
fun DilekceEkrani(d: Dosya, s: Sablon, kapat: () -> Unit) {
    val ctx = LocalContext.current
    val pano = LocalClipboardManager.current
    var sifat by remember { mutableIntStateOf(1) }
    var metin by remember(sifat) { mutableStateOf(doldur(s, d, sifat)) }
    BackHandler { kapat() }
    Surface(Modifier.fillMaxSize().belir(Unit, sagdan = true), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            UstBar(s.ad, s.dayanak, geri = kapat) {
                IconButton({ pano.setText(AnnotatedString(metin)); Toast.makeText(ctx, "Kopyalandı", Toast.LENGTH_SHORT).show() }) { Icon(Icons.Rounded.ContentCopy, "Kopyala") }
                IconButton({
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, metin), null))
                }) { Icon(Icons.Rounded.Share, "Paylaş") }
            }
            if (s.sifatSec) Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Müvekkil:", fontSize = 13.sp)
                FilterChip(sifat == 0, { sifat = 0 }, { Text("Davacı") })
                FilterChip(sifat == 1, { sifat = 1 }, { Text("Davalı") })
            }
            Text(
                "Taslaktır. Dosya bilgileri otomatik doldu, boş kalan yerleri (…) tamamlayıp metni dosyanıza göre uyarlayın.",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                metin, { metin = it },
                Modifier.fillMaxWidth().weight(1f).padding(16.dp),
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Serif, fontSize = 15.sp, lineHeight = 22.sp),
            )
        }
    }
}
