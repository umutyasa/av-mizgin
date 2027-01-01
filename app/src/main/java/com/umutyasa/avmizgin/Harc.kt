package com.umutyasa.avmizgin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

// Hesap sekmesinin Harç ve Vekâlet bölümleri. Hesabın kendisi HarcHesap.kt'dedir.

@Composable
private fun Bolum(icerik: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = icerik)

@Composable
private fun Baslik(ad: String) = Text(ad, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)

@Composable
private fun Aciklama(metin: String) = Text(metin, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Secenekler(adlar: List<String>, secili: Int, sec: (Int) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { adlar.forEachIndexed { i, ad -> FilterChip(secili == i, { sec(i) }, { Text(ad) }) } }

@Composable
private fun SonucKarti(ust: String, tutar: Long, satirlar: List<HarcSatir>, alt: String? = null) {
    LacivertKart(Modifier.fillMaxWidth()) {
        Text(ust, color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(tutarYaz(tutar), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
        if (alt != null) Text(alt, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        satirlar.forEach {
            Text("• ${it.ad}: ${tutarYaz(it.tutar)}" + if (it.aciklama.isEmpty()) "" else " (${it.aciklama})", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

/** Yılı geçen tarife yanlış sonuç vermesin: yeni yılda uyarılır. */
@Composable
private fun EskiTarife(yil: Int, bugun: LocalDate) {
    if (bugun.year <= yil) return
    Kutu(Modifier.fillMaxWidth(), renk = MaterialTheme.colorScheme.errorContainer) {
        Text("⚠️ Uygulamadaki tutarlar $yil yılınındır. ${bugun.year} tarifesini Resmî Gazete'den doğrulayın.", Modifier.padding(14.dp), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
    }
}

@Composable
fun HarcEkrani(vm: VM, bugun: LocalDate = LocalDate.now()) {
    val t = Oranlar.v.harc
    var is_ by rememberSaveable { mutableIntStateOf(0) }
    Bolum {
        Baslik("Yargı harçları, ${t.yil}")
        EskiTarife(t.yil, bugun)
        Secenekler(listOf("Dava açılışı", "İstinaf, temyiz", "İcra takibi"), is_) { is_ = it }
        when (is_) { 0 -> DavaHarci(vm, t); 1 -> KanunYoluHarci(vm, t); else -> IcraHarci(vm, t) }
        Aciklama("Gider avansı, tebligat ve baro pulu harç olmadığı için dâhil değildir. Kaynak: ${t.kaynak} Ödemeden önce UYAP'taki tutarla karşılaştırın.")
    }
}

@Composable
private fun DavaHarci(vm: VM, t: HarcTarifesi) {
    var sulh by rememberSaveable { mutableIntStateOf(0) }
    var konu by rememberSaveable { mutableIntStateOf(0) }
    var deger by rememberSaveable { mutableStateOf("") }
    val k = DavaKonusu.entries[konu]
    val d = tutarAl(deger) ?: 0L
    Secenekler(listOf("Asliye, iş, aile, ticaret, idare", "Sulh hukuk, icra mahkemesi"), sulh) { sulh = it }
    Secenekler(DavaKonusu.entries.map { it.ad }, konu) { konu = it }
    if (k != DavaKonusu.MAKTU) TutarGirisi("Dava değeri (₺)", deger) { deger = it }
    if (k != DavaKonusu.MAKTU && d <= 0) return
    val satirlar = davaHarci(t, sulh == 1, k, d)
    val tam = nispiHarc(t, d)
    val kalan = if (k == DavaKonusu.MAKTU) null else "Karar harcının tamamı ${tutarYaz(tam)}; kalan ${tutarYaz(maxOf(0L, tam - satirlar[1].tutar))} karardan sonra ödenir."
    SonucKarti("AÇILIŞTA ÖDENECEK", satirlar.sumOf { it.tutar }, satirlar, kalan)
    SonucIslemleri(vm, "Dava harcı") {
        harcDokumu("DAVA AÇILIŞ HARCI", listOfNotNull(if (k == DavaKonusu.MAKTU) "Konusu para olmayan dava" else "Dava değeri: ${tutarYaz(d)}", kalan), satirlar, "AÇILIŞTA ÖDENECEK", t.kaynak)
    }
}

@Composable
private fun KanunYoluHarci(vm: VM, t: HarcTarifesi) {
    var temyiz by rememberSaveable { mutableIntStateOf(0) }
    var kim by rememberSaveable { mutableIntStateOf(0) }
    var deger by rememberSaveable { mutableStateOf("") }
    Secenekler(listOf("İstinaf", "Temyiz"), temyiz) { temyiz = it }
    Secenekler(listOf("Maktu harçlı", "Aleyhine para hükmedilen davalı"), kim) { kim = it }
    Aciklama("Davacı başvuruyorsa, dava reddedildiyse ya da konusu para değilse maktu harç alınır. Aleyhine para hükmedilen davalı, hükmedilen tutarın nispi harcının dörtte birini yatırır.")
    if (kim == 1) TutarGirisi("Hükmedilen tutar (₺)", deger) { deger = it }
    val d = tutarAl(deger) ?: 0L
    if (kim == 1 && d <= 0) return
    val satirlar = kanunYoluHarci(t, temyiz == 1, if (kim == 1) d else null)
    SonucKarti("BAŞVURUDA ÖDENECEK", satirlar.sumOf { it.tutar }, satirlar)
    SonucIslemleri(vm, if (temyiz == 1) "Temyiz harcı" else "İstinaf harcı") {
        harcDokumu(if (temyiz == 1) "TEMYİZ HARCI" else "İSTİNAF HARCI", if (kim == 1) listOf("Hükmedilen tutar: ${tutarYaz(d)}") else emptyList(), satirlar, "BAŞVURUDA ÖDENECEK", t.kaynak)
    }
}

@Composable
private fun IcraHarci(vm: VM, t: HarcTarifesi) {
    var ilamli by rememberSaveable { mutableIntStateOf(0) }
    var deger by rememberSaveable { mutableStateOf("") }
    Secenekler(listOf("İlamsız takip", "İlamlı takip"), ilamli) { ilamli = it }
    TutarGirisi("Takip tutarı (₺)", deger) { deger = it }
    val d = tutarAl(deger) ?: 0L
    if (d <= 0) return
    val acilis = icraAcilisHarci(t, d, ilamli == 1)
    SonucKarti("TAKİP AÇILIŞINDA", acilis.sumOf { it.tutar }, acilis)
    AltBaslik("💰 Tahsilde alınan harçlar")
    val tahsil = TahsilAsamasi.entries.map { HarcSatir(it.ad, tahsilHarci(t, d, it), oranYaz(t.oran(it.oran))) }
    Kutu(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tahsil.forEach { Row { Text("${it.ad} (${it.aciklama})", Modifier.weight(1f), fontSize = 14.sp); Spacer(Modifier.width(8.dp)); Text(tutarYaz(it.tutar), fontWeight = FontWeight.SemiBold, fontSize = 14.sp) } }
        }
    }
    Aciklama("Tahsil harcını borçlu öder ve peşin harç bundan düşülür. Tahsil edilen paradan ayrıca ${oranYaz(t.oran("cezaevi"))} cezaevi harcı (${tutarYaz(cezaeviHarci(t, d))}) kesilir; bunu alacaklı öder.")
    SonucIslemleri(vm, "İcra harcı") {
        harcDokumu("İCRA HARCI", listOf("Takip tutarı: ${tutarYaz(d)}", if (ilamli == 1) "İlamlı takip" else "İlamsız takip") + tahsil.map { "Tahsil harcı, ${it.ad.lowercase(java.util.Locale("tr", "TR"))} ${it.aciklama}: ${tutarYaz(it.tutar)}" }, acilis, "TAKİP AÇILIŞINDA", t.kaynak)
    }
}

@Composable
fun VekaletEkrani(vm: VM) {
    val t = Oranlar.v.ucret
    val yerler = remember(t) { listOf("İcra takibi" to t.icraMaktu) + t.merciler }
    var yer by rememberSaveable { mutableIntStateOf(1) }
    var menu by remember { mutableStateOf(false) }
    var deger by rememberSaveable { mutableStateOf("") }
    val d = tutarAl(deger) ?: 0L
    val (ad, maktu) = yerler[minOf(yer, yerler.lastIndex)]
    val s = vekaletUcreti(t, d, maktu)
    Bolum {
        Baslik("Asgari vekâlet ücreti")
        Aciklama(t.ad)
        Box {
            OutlinedButton({ menu = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(ad, Modifier.weight(1f)); Icon(Icons.Rounded.ExpandMore, null) }
            DropdownMenu(menu, { menu = false }) { yerler.forEachIndexed { i, (a, m) -> DropdownMenuItem({ Column { Text(a); Text("Maktu ${tutarYaz(m)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, { yer = i; menu = false }) } }
        }
        TutarGirisi("Dava ya da takip değeri (₺)", deger) { deger = it }
        Aciklama("Konusu para olmayan işte boş bırakın.")
        val satirlar = s.dilimler.map { HarcSatir("${tutarYaz(it.tutar)} × ${oranYaz(it.oran)}", it.ucret) }
        SonucKarti("ASGARİ ÜCRET", s.ucret, satirlar, s.neden)
        if (yer == 0 && d > 0) Aciklama("Borçlu ödeme süresi içinde öderse ücretin dörtte üçü alınır: ${tutarYaz(s.ucret * 3 / 4)} (AAÜT m.11).")
        SonucIslemleri(vm, "Vekâlet ücreti") {
            buildString {
                append("ASGARİ VEKÂLET ÜCRETİ\n\n$ad\n")
                if (d > 0) append("Değer: ${tutarYaz(d)}\n")
                if (satirlar.isNotEmpty()) append("\n")
                satirlar.forEach { append("- ${it.ad} = ${tutarYaz(it.tutar)}\n") }
                append("\n${s.neden}\n\nASGARİ ÜCRET: ${tutarYaz(s.ucret)}\n\nKaynak: ${t.ad}, ${t.kaynak}")
            }
        }
        Aciklama("KDV dâhil değildir. Manevi tazminat, kısmen ret, seri dava, arabuluculuk ve davanın erken bitmesi için tarifenin ayrı kuralları vardır. Kaynak: ${t.kaynak}")
    }
}
