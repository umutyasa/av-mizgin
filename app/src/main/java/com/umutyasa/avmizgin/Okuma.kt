package com.umutyasa.avmizgin

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

// Kanunun madde listesi ve madde okuma ekranı. Numara ve metin kuralları Madde.kt'de, bağlantılar Atif.kt'de, parasal sınırlar Sinirlar.kt'dedir.

private fun Context.resmiMetniAc(k: Kanun) = try {
    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(resmiAdres(k))))
} catch (_: ActivityNotFoundException) {
    Toast.makeText(this, "Tarayıcı bulunamadı", Toast.LENGTH_SHORT).show()
}

/** Uygulamadaki metnin hangi tarihli resmî metinden alındığı; dokununca resmî sayfa açılır. */
@Composable
fun MetinBilgisi(k: Kanun, mod: Modifier = Modifier) {
    val b = METIN_BILGI[k.kod] ?: return
    val ctx = LocalContext.current
    Row(
        mod.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AltinYazi.copy(alpha = 0.10f)).clickable { ctx.resmiMetniAc(k) }.padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Resmî metin: ${b.tarih}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(if (b.son.isEmpty()) "Metinde işlenmiş değişiklik yok" else "Son değişiklik: ${b.son} tarihli ${b.kanun} sayılı Kanun", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (k.not.isNotEmpty()) Text(k.not, Modifier.padding(top = 3.dp), fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.OpenInNew, "Resmî metni aç", Modifier.size(18.dp), tint = AltinYazi)
    }
}

@Composable
fun KanunEkrani(vm: VM) {
    val kod = vm.kanunKod ?: ""
    val k = kanunBul(kod)
    val renk = grupRengi(kod).okunur()
    var q by rememberSaveable { mutableStateOf("") }
    // Aranacak metin ilk aramada bir kez hazırlanır. Süzme arka planda yapılır; sonuç gelene kadar önceki liste durur.
    val aranan = remember(vm.kanunMaddeleri) { lazy { vm.kanunMaddeleri.map { norm(it.ust + "\n" + it.baslik + "\n" + isaretsiz(it.metin)) } } }
    val hepsi = remember(vm.kanunMaddeleri) { vm.kanunMaddeleri.withIndex().toList() }
    val suzulen by produceState<List<IndexedValue<Madde>>?>(null, hepsi, vm.dizin, q) {
        val dizin = vm.dizin[kod]
        value = withContext(Dispatchers.Default) {
            val t = norm(q).trim()
            val numaraya = if (t.isEmpty()) null else dizin?.suz(q)
            when {
                t.isEmpty() -> hepsi
                numaraya != null -> hepsi.filter { it.index in numaraya }
                else -> hepsi.filter { t in aranan.value[it.index] }
            }
        }
    }
    val liste = if (q.isBlank()) hepsi else suzulen
    Column(Modifier.fillMaxSize()) {
        UstBar(k?.ad ?: "", "Kanun No. ${k?.no ?: ""} · ${vm.kanunMaddeleri.size} madde", geri = { vm.geri() })
        AramaKutusu(q, "Madde no veya kelime") { q = it }
        if (liste != null) LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (k != null && q.isBlank()) item { MetinBilgisi(k, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)) }
            if (liste.isEmpty() && vm.kanunMaddeleri.isNotEmpty()) item {
                Text("Bu kanunda “${q.trim()}” bulunamadı.", Modifier.padding(horizontal = 20.dp, vertical = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            itemsIndexed(liste, key = { _, x -> x.index }) { sira, (i, m) ->
                if (m.ust.isNotEmpty() && m.ust != liste.getOrNull(sira - 1)?.value?.ust)
                    Text(m.ust, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = renk)
                val secili = vm.genis && vm.aktif == i && vm.maddeler === vm.kanunMaddeleri
                Row(
                    Modifier.fillMaxWidth().background(if (secili) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f) else Color.Transparent).clickable { vm.listedenAc(i) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.widthIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(Brush.verticalGradient(listOf(renk.copy(alpha = 0.09f), renk.copy(alpha = 0.20f)))).padding(horizontal = 8.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(maddeKisa(m.maddeNo), color = renk, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.baslik.ifBlank { maddeEtiket(m.maddeNo) }, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            remember(m) { isaretsiz(m.metin.take(220)).replace('\n', ' ') }, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

private val NOT_RENK_ADI = listOf("Renksiz", "Sarı", "Yeşil", "Mavi", "Kırmızı")
private val NOT_RENKLERI = listOf(Color.Gray, Color(0xFFE9B800), Color(0xFF2E7D5B), Color(0xFF1F5FA8), Color(0xFFC0392B))

@Composable
fun OkumaEkrani(vm: VM, m: Madde) {
    val k = kanunBul(m.kanunKodu)
    val kisa = k?.kisa ?: m.kanunKodu
    val ctx = LocalContext.current
    val favori = vm.favoriler.collectAsState().value.any { it.kod == m.kanunKodu && it.no == m.maddeNo }
    val kayitliNot = vm.notlar.collectAsState().value.firstOrNull { it.kod == m.kanunKodu && it.no == m.maddeNo }
    var atlaDlg by remember { mutableStateOf(false) }
    var dipnot by remember(m) { mutableStateOf<String?>(null) }

    Surface(Modifier.fillMaxSize().belir(Unit, sagdan = true), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().altaSigdir()) {
            UstBar("$kisa · ${ustBaslik(m.maddeNo)}", k?.ad, geri = { vm.geri() }) {
                IconButton(onClick = { vm.favoriDegistir(m, favori) }) {
                    Icon(if (favori) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (favori) "Favorilerden çıkar" else "Favorilere ekle", tint = if (favori) Altin else Color.White)
                }
                IconButton(onClick = { metinKopyala(ctx, paylasMetni(m, kisa)) }) { Icon(Icons.Rounded.ContentCopy, "Kopyala") }
                IconButton(onClick = { metinPaylas(ctx, paylasMetni(m, kisa), "$kisa ${maddeAnilis(m.maddeNo)}") }) { Icon(Icons.Rounded.Share, "Paylaş") }
            }
            SelectionContainer(Modifier.weight(1f)) {
                // Her madde kendi başından açılır; atıftan geri dönülen madde bırakılan yerden.
                val kaydirma = rememberSaveable(m.id, saver = ScrollState.Saver) { ScrollState(vm.acilisYeri) }
                Column(Modifier.fillMaxSize().verticalScroll(kaydirma).belir(m.id).padding(20.dp)) {
                    Text((k?.ad ?: "").uppercase(Locale("tr", "TR")), fontSize = 11.sp, letterSpacing = 1.sp, color = AltinYazi, fontWeight = FontWeight.Bold)
                    if (m.ust.isNotEmpty()) Text(m.ust, Modifier.padding(top = 4.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        maddeEtiket(m.maddeNo), Modifier.padding(top = 6.dp), fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.primary,
                    )
                    if (m.baslik.isNotBlank()) Text(m.baslik, Modifier.padding(top = 4.dp), fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.size(width = 48.dp, height = 3.dp).clip(RoundedCornerShape(2.dp)).background(if ((kayitliNot?.renk ?: 0) > 0) NOT_RENKLERI[kayitliNot!!.renk] else Altin))
                    Spacer(Modifier.height(12.dp))
                    AssistChip(
                        onClick = { vm.ictihatAra(ictihatSorgusu(k?.ad ?: "", m.maddeNo), kaydirma.value) },
                        label = { Text("İlgili kararlar") }, leadingIcon = { Icon(Icons.Rounded.Gavel, null, Modifier.size(18.dp), tint = AltinYazi) },
                    )
                    Spacer(Modifier.height(10.dp))
                    SinirKutusu(m)
                    MaddeMetni(vm, m, { kod, no -> vm.atifAc(kod, no, kaydirma.value) }) { dipnot = it }
                    if (m.dipnot.isNotEmpty()) Dipnotlar(m)
                    NotKutusu(vm, m, kayitliNot, kaydirma.viewportSize)
                    if (k != null) MetinBilgisi(k)
                }
            }
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.maddeSec(vm.aktif - 1) }, enabled = vm.aktif > 0) { Icon(Icons.Rounded.ChevronLeft, "Önceki madde") }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { atlaDlg = true }) { Icon(Icons.Rounded.FormatListNumbered, "Maddeye git") }
                    IconButton(onClick = { if (vm.punto > 13) { vm.punto -= 1; vm.kaydetPunto() } }) { Icon(Icons.Rounded.Remove, "Küçült") }
                    Text("Aa", fontWeight = FontWeight.Bold)
                    IconButton(onClick = { if (vm.punto < 28) { vm.punto += 1; vm.kaydetPunto() } }) { Icon(Icons.Rounded.Add, "Büyüt") }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { vm.maddeSec(vm.aktif + 1) }, enabled = vm.aktif < vm.maddeler.size - 1) { Icon(Icons.Rounded.ChevronRight, "Sonraki madde") }
                }
            }
        }
    }
    vm.notSorusu?.let { git ->
        val n = vm.taslaklar?.get(notAnahtari(m))?.let(::notTaslagi)
        fun cik() { vm.notSorusu = null; git() }
        KaydedilsinMi({ vm.notSorusu = null }, { vm.taslakYaz(notAnahtari(m), null); cik() }) { n?.let { (renk, metin) -> vm.notKaydet(m, metin, renk) }; cik() }
    }
    if (atlaDlg) AtlaPenceresi(vm, m.kanunKodu) { atlaDlg = false }
    dipnot?.let { d ->
        AlertDialog(
            onDismissRequest = { dipnot = null },
            title = { Text("Dipnot") },
            text = { Text(d.substringAfter(") "), Modifier.verticalScroll(remember(d) { ScrollState(0) })) },
            confirmButton = { TextButton({ dipnot = null }) { Text("Kapat") } },
        )
    }
}

/** Maddenin metnindeki eski tutarın yerine geçerli olanı gösterir; yılı listede yoksa bunu söyler. */
@Composable
fun SinirKutusu(m: Madde, yil: Int = LocalDate.now().year) {
    val s = sinirBul(m.kanunKodu, m.maddeNo) ?: return
    val son = ILK_SINIR_YILI + s.tutar.size - 1
    Kutu(Modifier.fillMaxWidth().padding(bottom = 16.dp), kenar = AltinYazi.copy(alpha = 0.5f)) {
        Column(Modifier.padding(14.dp)) {
            AltBaslik("${s.konu} (TL)")
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                s.tutar.forEachIndexed { i, t ->
                    val bu = ILK_SINIR_YILI + i == yil
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (bu) AltinYazi.copy(alpha = 0.16f) else Color.Transparent).padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("${ILK_SINIR_YILI + i}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("%,d".format(Locale("tr", "TR"), t), fontSize = 14.sp, fontWeight = if (bu) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
            }
            Text("Metindeki tutar her yıl artırılır. ${s.kural}", fontSize = 13.sp, lineHeight = 18.sp)
            if (yil > son) Text("⚠️ $yil tutarı bu sürümde yok; güncel tutara ayrıca bakın.", Modifier.padding(top = 4.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
            Text(SINIR_KAYNAGI, Modifier.padding(top = 4.dp), fontSize = 11.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Fıkra ve bentler ayrı satırda; altı çizili atıf ilgili maddeyi, küçük numara dipnotu açar. */
@Composable
private fun MaddeMetni(vm: VM, m: Madde, atifAc: (String, String) -> Unit, dipnotAc: (String) -> Unit) {
    val satirlar = remember(m) { var bas = 0; m.metin.split('\n').map { p -> (p to bas).also { bas += p.length + 1 } } }
    val notlar = remember(m) { m.dipnot.split('\n').associateBy { it.substringBefore(")") } }
    var atif by remember(m, vm.dizin) { mutableStateOf(emptyList<Atif>()) }
    LaunchedEffect(m, vm.dizin) { atif = withContext(Dispatchers.Default) { atiflar(m, vm.dizin) } }
    val renk = AltinYazi
    val girinti = remember(m) { girintiler(satirlar.map { it.first }) }
    satirlar.forEachIndexed { i, (p, bas) ->
        val tx = remember(p, bas, atif, vm.okuVurgu, renk) { atifli(p, bas, atif, vm.okuVurgu, renk) }
        ClickableText(
            // Ekran okuyucuyla gezen, satırdaki atıf ve dipnotları eylem menüsünden açar.
            tx, Modifier.padding(start = 16.dp * minOf(girinti[i], 3)).semantics {
                customActions = tx.getStringAnnotations("atif", 0, tx.length).map { a ->
                    val (kod, no) = a.item.split("|"); CustomAccessibilityAction("${kanunBul(kod)?.kisa ?: kod} ${maddeAnilis(no)} aç") { atifAc(kod, no); true }
                } + tx.getStringAnnotations("dipnot", 0, tx.length).mapNotNull { d ->
                    notlar[d.item]?.let { n -> CustomAccessibilityAction("Dipnot ${d.item}") { dipnotAc(n); true } }
                }
            },
            style = TextStyle(fontSize = vm.punto.sp, lineHeight = (vm.punto * 1.6f).sp, fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.onBackground),
            onClick = { yer ->
                val a = tx.getStringAnnotations("atif", yer, yer).firstOrNull()
                // Dipnot numarası küçüktür; bir harf yanına dokunmak da yeter.
                val d = tx.getStringAnnotations("dipnot", maxOf(0, yer - 1), minOf(tx.length, yer + 1)).firstOrNull()
                if (a != null) a.item.split("|").let { (kod, no) -> atifAc(kod, no) }
                else if (d != null) notlar[d.item]?.let(dipnotAc)
            },
        )
        Spacer(Modifier.height(if ((girinti.getOrNull(i + 1) ?: 0) > 0) 8.dp else 14.dp))
    }
}

@Composable
private fun Dipnotlar(m: Madde) {
    val notlar = remember(m) { m.dipnot.split('\n') }
    var acik by rememberSaveable(m.id) { mutableStateOf(false) }
    Kutu(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().clickable { acik = !acik }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            AltBaslik("Dipnotlar (${notlar.size})", Modifier.weight(1f))
            Icon(if (acik) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (acik) "Dipnotları kapat" else "Dipnotları aç", tint = AltinYazi)
        }
        if (acik) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            notlar.forEach { Text(it, fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** Kaydedilmemiş madde notunun taslak anahtarı ve biçimi ("renk|metin"). */
fun notAnahtari(m: Madde) = "not|${m.kanunKodu}|${m.maddeNo}"
fun notTaslagi(t: Taslak): Pair<Int, String> = (t.metin.substringBefore('|').toIntOrNull() ?: 0) to t.metin.substringAfter('|')

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun NotKutusu(vm: VM, m: Madde, kayitli: MaddeNot?, ekranBoyu: Int) {
    val ctx = LocalContext.current
    val eski = (kayitli?.renk ?: 0) to (kayitli?.metin ?: "")
    val (renk, metin) = vm.taslaklar?.get(notAnahtari(m))?.let(::notTaslagi) ?: eski
    fun yaz(r: Int, t: String) = vm.taslakYaz(notAnahtari(m), if (r to t == eski) null else "$r|$t")
    // Yazarken kutunun tamamı, Kaydet düğmesiyle birlikte klavyenin üstünde kalır.
    val gorunsun = remember { BringIntoViewRequester() }
    var yaziliyor by remember { mutableStateOf(false) }
    LaunchedEffect(yaziliyor, metin.count { it == '\n' }, ekranBoyu) { if (yaziliyor) { delay(250); gorunsun.bringIntoView() } }
    Kutu(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp).bringIntoViewRequester(gorunsun)) {
        Column(Modifier.padding(14.dp)) {
            AltBaslik("📝 Notum")
            OutlinedTextField(
                metin, { yaz(renk, it) }, Modifier.fillMaxWidth().padding(top = 6.dp).onFocusChanged { yaziliyor = it.isFocused },
                placeholder = { Text("Bu madde için not ekleyin") },
            )
            FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp).selectableGroup(), verticalArrangement = Arrangement.Center) {
                NOT_RENKLERI.forEachIndexed { i, c ->
                    // Daire küçük, dokunma alanı 48 dp; ekran okuyucu rengin adını söyler.
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).selectable(renk == i, role = Role.RadioButton) { yaz(i, metin) }.semantics { contentDescription = "Not rengi: ${NOT_RENK_ADI[i]}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(32.dp).border(if (renk == i) 2.dp else 0.dp, if (renk == i) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                .padding(4.dp).clip(CircleShape).background(if (i == 0) c.copy(alpha = 0.35f) else c),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { vm.notKaydet(m, metin, renk); Toast.makeText(ctx, "Not kaydedildi", Toast.LENGTH_SHORT).show() },
                    enabled = renk to metin != eski,
                ) { Text("Kaydet") }
            }
        }
    }
}

@Composable
private fun AtlaPenceresi(vm: VM, kod: String, kapat: () -> Unit) {
    var no by rememberSaveable { mutableStateOf("") }
    var yok by remember { mutableStateOf(false) }
    fun git() {
        val i = vm.dizin[kod]?.ara(no) ?: -1
        if (i >= 0) { vm.maddeSec(i); kapat() } else yok = true
    }
    YaziPenceresi("Maddeye git", kapat, "Git", { git() }, no.isNotBlank()) {
        OutlinedTextField(
            no, { no = it.take(24); yok = false }, singleLine = true, label = { Text("Madde numarası") }, isError = yok,
            supportingText = { Text(if (yok) "Bu kanunda böyle bir madde yok." else "Örn. 12, ek 1, geçici 3, mükerrer 298") },
        )
    }
}
