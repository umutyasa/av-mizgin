package com.umutyasa.avmizgin

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

val MOTIVASYON = listOf(
    "Büyük davalar, küçük ve düzenli hazırlıkların üzerine kurulur.",
    "Bugün okuduğunuz bir madde, yarın kazanacağınız bir davanın temeli olabilir.",
    "Haklı olmak yetmez; haklılığı doğru anlatabilmek de gerekir.",
    "Sabır, hukukçunun en az konuşulan ama en çok işe yarayan aracıdır.",
    "Her dosya, bir insanın hayatındaki önemli bir bölümdür. Özenle çalışılır.",
    "Dikkatli okunan bir belge, yarım bırakılmış bin savunmadan değerlidir.",
    "Zor gün de geçer; hazırlıklı olan ise o günü avantaja çevirir.",
    "Adalet, her gün yeniden verilen küçük kararların toplamıdır.",
    "Mesleğin gücü bilgiden, saygınlığı dürüstlükten gelir.",
    "Bir dosyayı bitirmenin en iyi yolu, onu bugün başlatmaktır.",
    "Sakin kalan, doğru cümleyi bulur.",
    "Bilgi eskir, öğrenme alışkanlığı eskimez.",
    "Karşı tarafı iyi anlamak, kendi savunmanızı güçlendirir.",
    "Bugün yapacağınız küçük bir iyileştirme, yarının büyük farkıdır.",
    "Titizlik, hukukta bir erdem değil, bir gerekliliktir.",
    "Müvekkilin güveni, kazandığınız davadan daha uzun yaşar.",
    "Süreleri takip eden, hakları da korur.",
    "İyi bir hukukçu cevapları bilir, çok iyi bir hukukçu doğru soruyu sorar.",
    "Yorulduğunuzda dinlenin, ama bırakmayın.",
    "Her duruşma yeni bir şeyler öğretir.",
    "Emek verilen iş, er ya da geç karşılığını bulur.",
    "Hak arama yolu uzun olabilir; önemli olan yürümeye devam etmektir.",
    "Hazırlık, şansı yenen tek şeydir.",
    "Dürüst çalışma, uykuyu da rahat ettirir.",
    "Bir cümleyi sadeleştirmek, bir davayı sadeleştirmektir.",
    "Bugün kendinize bir hedef koyun ve akşam onu işaretleyin.",
    "Başarı, dosya sayısında değil, her dosyaya verilen özende saklıdır.",
    "Hukuk, sabırla öğrenilir ve sabırla uygulanır.",
    "Hata yapmaktan korkmayın; aynı hatayı iki kez yapmaktan korkun.",
    "Yeni bir gün, yeni bir savunma, yeni bir fırsat.",
)

val HUKUK_BILGI = listOf(
    "Türk Medeni Kanunu'nun temeli, 1926'da kabul edilen ve İsviçre Medeni Kanunu'ndan alınan metne dayanır.",
    "Yürürlükteki Türk Medeni Kanunu (4721) 2001'de kabul edildi, 1 Ocak 2002'de yürürlüğe girdi.",
    "Türk Ceza Kanunu (5237) 2004'te kabul edildi ve 1 Haziran 2005'te yürürlüğe girdi.",
    "Türk Borçlar Kanunu (6098) ve Türk Ticaret Kanunu (6102) 1 Temmuz 2012'de yürürlüğe girdi.",
    "Hukuk Muhakemeleri Kanunu (6100) 1 Ekim 2011'de yürürlüğe girdi.",
    "İcra ve İflas Kanunu'nun ilk metni 1932 tarihlidir ve İsviçre hukukundan alınmıştır.",
    "Anayasa Mahkemesine bireysel başvuru yolu 23 Eylül 2012'den itibaren kullanılabiliyor.",
    "Anayasa Mahkemesi 1961 Anayasası ile kuruldu.",
    "Danıştay'ın kökeni, 1868'de kurulan Şûrâ-yı Devlet'e kadar uzanır.",
    "Adli tatil her yıl 20 Temmuz'da başlar ve 31 Ağustos'ta sona erer.",
    "Avukatlık Kanunu'na göre avukatlık, kamu hizmeti niteliğinde serbest bir meslektir.",
    "Medeni Kanun'a göre herkes haklarını kullanırken dürüstlük kurallarına uymak zorundadır (TMK m.2).",
    "Medeni Kanun'da iyiniyet karine olarak kabul edilir; aksini iddia eden ispat etmelidir (TMK m.3).",
    "Kanunda hüküm yoksa hâkim, örf ve âdete, o da yoksa kendisi kanun koyucu olsaydı koyacağı kurala göre karar verir (TMK m.1).",
    "Çocuk, sağ doğmak şartıyla, ana rahmine düştüğü andan itibaren haklardan yararlanabilir (TMK m.28).",
    "Evlenen kişi, ergin sayılır (TMK m.11).",
    "Borçlar Kanunu'nda genel zamanaşımı süresi on yıldır (TBK m.146).",
    "Kira alacakları, beş yıllık zamanaşımına tabidir (TBK m.147).",
    "Kefil olmak için kefilin el yazısıyla azami miktarı ve kefalet tarihini yazması gerekir (TBK m.583).",
    "Kefalet sözleşmesi yapılırken, kural olarak eşin yazılı rızası da aranır (TBK m.584).",
    "Konut kirasında kiraya veren, on yıllık uzama süresi sonunda bildirimle sözleşmeyi sona erdirebilir (TBK m.347).",
    "Altsoyun saklı payı, yasal miras payının yarısıdır (TMK m.506).",
    "Hâkimler görevlerinde bağımsızdır; Anayasa bunu açıkça güvence altına alır (Anayasa m.138).",
    "Anayasa'ya göre herkes, meşru vasıta ve yollardan faydalanarak yargı mercileri önünde davacı veya davalı olarak hak arama hakkına sahiptir (m.36).",
    "Vergi Usul Kanunu (213) 1961 tarihlidir.",
    "Tebligat Kanunu (7201) 1959 tarihlidir ve bugün de tebligatın temel kaynağıdır.",
    "Kadınlara milletvekili seçme ve seçilme hakkı 1934'te tanındı.",
    "Avukatlık Kanunu (1136) 1969'da kabul edilmiştir.",
    "Suçta ve cezada kanunilik ilkesi uyarınca kanunda açıkça yazılmayan fiil için ceza verilemez (TCK m.2).",
)

private fun gunIndeks(n: Int, kaydir: Int = 0) = ((LocalDate.now().toEpochDay() + kaydir) % n).toInt()

/** Günün sözü ve bilgisi, tek küçük kart. Kapatılınca Ayarlar'dan yeniden açılır. */
@Composable
fun GunlukKart(kapat: () -> Unit) {
    val soz = remember { MOTIVASYON[gunIndeks(MOTIVASYON.size)] }
    val bilgi = remember { HUKUK_BILGI[gunIndeks(HUKUK_BILGI.size, 7)] }
    Kutu(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 12.dp)) {
            Column(Modifier.weight(1f)) {
                GunlukSatir("✨", "Günün sözü", soz, FontStyle.Italic)
                Spacer(Modifier.height(8.dp))
                GunlukSatir("⚖️", "Biliyor muydunuz?", bilgi)
            }
            IconButton(kapat, Modifier.offset(y = (-8).dp)) { Icon(Icons.Rounded.Close, "Günlük kartı kapat", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun GunlukSatir(emoji: String, baslik: String, metin: String, bicim: FontStyle? = null) {
    Row {
        EmojiResmi(emoji, 20.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(baslik, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AltinYazi)
            Text(metin, fontStyle = bicim, fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp)
        }
    }
}
