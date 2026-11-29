package com.umutyasa.avmizgin

import android.content.Intent
import android.text.Html
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale

// ---------- Model ve ağ ----------

data class Karar(
    val id: String, val daire: String, val esas: String, val karar: String, val tarih: String,
    val mahkeme: String, val sonuc: String, val tur: String, val snippet: String,
)

data class KararDetay(
    val id: String, val daire: String, val esas: String, val karar: String, val tarih: String,
    val mahkeme: String, val sonuc: String, val tur: String, val metin: String,
) {
    val baslik get() = "$daire, $esas E., $karar K."
}

private const val TABAN = "https://karararama-services.yargitay.gov.tr"

private fun get(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15000
    c.readTimeout = 30000
    c.setRequestProperty("Accept", "application/json")
    c.setRequestProperty("User-Agent", "AvMizgin/1.0 (Android)")
    if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
    return c.inputStream.bufferedReader().use { it.readText() }
}

private fun tarih(s: String): String {
    val p = s.split("-")
    return if (p.size == 3) "${p[2]}.${p[1]}.${p[0]}" else s
}

data class Secenek(val id: String, val title: String)

data class Filtre(
    val daireIds: Set<String> = emptySet(), val yilMin: Int? = null, val yilMax: Int? = null,
    val sonucId: String? = null, val sira: String = "relevance",
) {
    val aktif get() = daireIds.isNotEmpty() || yilMin != null || yilMax != null || sonucId != null
}

class Kunye(val esas: Pair<Int, Int>?, val karar: Pair<Int, Int>?, val kalan: String)

/** "3. HD 2020/1234 E. 2021/567 K." gibi künyeyi esas/karar numarasına ayırır; kalan metni arama kelimesi olarak bırakır. */
fun kunyeAyir(q: String): Kunye {
    var m = q
    fun al(re: Regex): Pair<Int, Int>? {
        val r = re.find(m) ?: return null
        m = m.removeRange(r.range)
        return r.groupValues[1].toInt() to r.groupValues[2].toInt()
    }
    val karar = al(Regex("""(\d{4})\s*/\s*(\d+)\s*(?:K\b\.?|karar)""", RegexOption.IGNORE_CASE))
    var esas = al(Regex("""(\d{4})\s*/\s*(\d+)\s*(?:E\b\.?|esas)""", RegexOption.IGNORE_CASE))
    if (esas == null && karar == null) esas = al(Regex("""^\s*(\d{4})\s*/\s*(\d+)\s*$"""))
    if (esas == null && karar == null) return Kunye(null, null, q)
    m = m.replace(Regex("""\d+\.?\s*(?:HD|CD|Hukuk Dairesi|Ceza Dairesi)\b\.?""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""\b(?:Yargıtay|sayılı|esas|karar)\b""", RegexOption.IGNORE_CASE), " ")
        .replace(",", " ").replace(Regex("\\s+"), " ").trim()
    return Kunye(esas, karar, m)
}

suspend fun yargitayListe(yol: String): List<Secenek> = withContext(Dispatchers.IO) {
    val a = org.json.JSONArray(get(TABAN + yol))
    (0 until a.length()).map { val o = a.getJSONObject(it); Secenek(o.getString("id"), o.optString("title").trim()) }
}

suspend fun yargitayAra(qHam: String, sayfa: Int, f: Filtre): Pair<List<Karar>, Int> = withContext(Dispatchers.IO) {
    val sb = StringBuilder("$TABAN/api/kararlar?page=$sayfa&size=20")
    val kn = kunyeAyir(qHam.replace('“', '"').replace('”', '"').replace('„', '"').replace("''", "\""))
    val q = kn.kalan
    if (q.isNotBlank()) sb.append("&searchText=").append(URLEncoder.encode(q, "UTF-8"))
    kn.esas?.let { (y, n) -> sb.append("&esasYilMin=$y&esasYilMax=$y&esasSiraMin=$n&esasSiraMax=$n") }
    kn.karar?.let { (y, n) -> sb.append("&kararYilMin=$y&kararYilMax=$y&kararSiraMin=$n&kararSiraMax=$n") }
    f.daireIds.forEach { sb.append("&daireIds=").append(it) }
    if (kn.karar == null) {
        f.yilMin?.let { sb.append("&kararYilMin=").append(it) }
        f.yilMax?.let { sb.append("&kararYilMax=").append(it) }
    }
    f.sonucId?.let { sb.append("&ustKararTuruIds=").append(it) }
    if (f.sira != "relevance") sb.append("&sortOrder=").append(f.sira)
    val j = JSONObject(get(sb.toString()))
    val a = j.getJSONArray("content")
    val liste = (0 until a.length()).map {
        val o = a.getJSONObject(it)
        Karar(
            o.getString("id"), o.optString("daireAdi"),
            "${o.optInt("dosyaYil")}/${o.optInt("dosyaSira")}", "${o.optInt("kararYil")}/${o.optInt("kararSira")}",
            tarih(o.optString("kararTarihi")), o.optString("mahkemeAdi"), o.optString("ustKararTuruTitle"),
            o.optString("davaTuruTitle"), temizSnippet(o.optString("snippet")),
        )
    }
    liste to j.optInt("totalElements")
}

suspend fun yargitayGetir(k: Karar): KararDetay = withContext(Dispatchers.IO) {
    val j = JSONObject(get("$TABAN/api/kararlar/karar/${k.id}"))
    val metin = Html.fromHtml(j.optString("kvtcontent"), Html.FROM_HTML_MODE_LEGACY).toString()
        .replace(Regex("\n{3,}"), "\n\n").trim()
    KararDetay(k.id, k.daire, k.esas, k.karar, k.tarih, k.mahkeme, k.sonuc, k.tur, metin)
}

fun KararKayit.detay() = KararDetay(id, daire, esas, karar, tarih, mahkeme, sonuc, tur, metin)

private fun temiz(s: String) = s.replace(Regex("<[^>]+>"), "")
    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
    .replace("&#39;", "'").replace("&nbsp;", " ")

/** <em>..</em> işaretli parçayı sarı vurgulu metne çevirir. */
fun emVurgu(html: String): AnnotatedString = buildAnnotatedString {
    var son = 0
    for (m in Regex("<em>(.*?)</em>").findAll(html)) {
        append(temiz(html.substring(son, m.range.first)))
        withStyle(SpanStyle(background = Color(0xFFFFE066), color = Color.Black)) { append(temiz(m.groupValues[1])) }
        son = m.range.last + 1
    }
    append(temiz(html.substring(son)))
}

// ---------- İçtihat ekranı ----------

@Composable
fun SonucEtiketi(sonuc: String) {
    val u = sonuc.uppercase(Locale("tr", "TR"))
    val renk = when {
        u.contains("ONAMA") || u.contains("ONANMASI") -> Color(0xFF2E7D5B)
        u.contains("BOZMA") -> Color(0xFFB3261E)
        else -> Color(0xFF6B6B6B)
    }
    if (sonuc.isBlank()) return
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(renk.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(sonuc, color = renk, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val KONULAR = listOf(
    "⚖️ Ceza" to listOf(
        "🔪" to "Kasten öldürme", "🦹" to "Hırsızlık", "🎭" to "Dolandırıcılık",
        "💊" to "Uyuşturucu", "🗣️" to "Hakaret", "🚗" to "Taksirle öldürme",
    ),
    "🏠 Hukuk" to listOf(
        "💔" to "Boşanma", "🏘️" to "Kira tahliye", "💼" to "İşe iade", "💰" to "Kıdem tazminatı",
        "🏷️" to "Tapu iptali", "👪" to "Nafaka", "📉" to "İtirazın iptali", "🧾" to "Manevi tazminat",
    ),
)

@Composable
fun EmojiCipi(emoji: String, etiket: String, tikla: () -> Unit) {
    val sekil = RoundedCornerShape(20.dp)
    Row(
        Modifier.clip(sekil).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, sekil)
            .clickable(onClick = tikla).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 15.sp)
        Spacer(Modifier.width(6.dp))
        Text(etiket, fontSize = 14.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Katalog(vm: VM) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        KONULAR.forEach { (baslik, liste) ->
            BolumBasligi(baslik, Altin)
            FlowRow(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { liste.forEach { (e, l) -> EmojiCipi(e, l) { vm.kSorgu = l; vm.kararAra(l) } } }
        }
        if (vm.daireler.isNotEmpty()) {
            val ac = vm.daireler.filter { !it.title.startsWith("(Kapatılan)") }
            listOf("📘 Hukuk daireleri" to "📘", "📕 Ceza daireleri" to "📕").forEach { (baslik, e) ->
                val anahtar = if (e == "📘") "Hukuk Dairesi" else "Ceza Dairesi"
                BolumBasligi(baslik, Altin)
                FlowRow(
                    Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ac.filter { it.title.contains(anahtar) }.forEach { d ->
                        EmojiCipi(e, d.title.removeSuffix(" Dairesi")) { vm.daireSec(d.id) }
                    }
                }
            }
            Text(
                "Daireye dokununca o dairenin en yeni kararları listelenir.", Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IctihatEkrani(vm: VM) {
    var daireAcik by remember { mutableStateOf(false) }
    var yilAcik by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        UstBar("İçtihat", "Yargıtay kararları · canlı arama")
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssistChip(onClick = { vm.web = "Danıştay Karar Arama" to "https://karararama.danistay.gov.tr/" }, label = { Text("🏛️ Danıştay kararları") })
            AssistChip(onClick = { vm.web = "Anayasa Mahkemesi" to "https://kararlarbilgibankasi.anayasa.gov.tr/" }, label = { Text("⚖️ AYM kararları") })
        }
        OutlinedTextField(
            value = vm.kSorgu, onValueChange = { vm.kSorgu = it }, singleLine = true,
            placeholder = { Text("Kelime veya künye: 2020/1234 E. 2021/567 K.") },
            leadingIcon = { Text("⚖️", fontSize = 18.sp) },
            trailingIcon = { IconButton(onClick = { vm.kararAra(vm.kSorgu) }) { Icon(Icons.Filled.Search, "Ara") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.kararAra(vm.kSorgu) }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val f = vm.f
            val dl = when (f.daireIds.size) {
                0 -> "Daire"
                1 -> vm.daireler.firstOrNull { it.id == f.daireIds.first() }?.title?.removeSuffix(" Dairesi") ?: "1 daire"
                else -> "${f.daireIds.size} daire"
            }
            val yl = when {
                f.yilMin != null && f.yilMax != null -> "${f.yilMin}–${f.yilMax}"
                f.yilMin != null -> "${f.yilMin} ve sonrası"
                f.yilMax != null -> "${f.yilMax} öncesi"
                else -> "Yıl"
            }
            FilterChip(selected = f.daireIds.isNotEmpty(), onClick = { vm.lookupYukle(); daireAcik = true }, label = { Text("🏛️ $dl") })
            FilterChip(selected = f.yilMin != null || f.yilMax != null, onClick = { yilAcik = true }, label = { Text("📅 $yl") })
            vm.sonuclar.firstOrNull { it.title.equals("ONAMA", true) }?.let { o ->
                FilterChip(
                    selected = f.sonucId == o.id, label = { Text("✅ Onama") },
                    onClick = { vm.filtreUygula(f.copy(sonucId = if (f.sonucId == o.id) null else o.id)) },
                )
            }
            vm.sonuclar.firstOrNull { it.title.equals("BOZMA", true) }?.let { o ->
                FilterChip(
                    selected = f.sonucId == o.id, label = { Text("❌ Bozma") },
                    onClick = { vm.filtreUygula(f.copy(sonucId = if (f.sonucId == o.id) null else o.id)) },
                )
            }
            FilterChip(
                selected = f.sira == "tarih_desc", label = { Text("🕒 En yeni") },
                onClick = { vm.filtreUygula(f.copy(sira = if (f.sira == "tarih_desc") "relevance" else "tarih_desc")) },
            )
            if (f.aktif) AssistChip(onClick = { vm.filtreUygula(Filtre()) }, label = { Text("✖ Filtreleri temizle") })
        }
        Spacer(Modifier.height(6.dp))
        when {
            !vm.kYapildi && !vm.kYukleniyor -> Katalog(vm)
            vm.kSonuc.isEmpty() && vm.kYukleniyor -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            vm.kSonuc.isEmpty() && vm.kHata != null -> BosDurum(
                Icons.Filled.CloudOff, vm.kHata ?: "",
                if (vm.kHata?.startsWith("En az") == true) "" else "Bağlantını kontrol edip tekrar dene.",
            )
            vm.kSonuc.isEmpty() -> BosDurum(Icons.Filled.SearchOff, "Sonuç bulunamadı", "Farklı kelime veya filtre dene.")
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                item {
                    Text(
                        String.format(Locale("tr", "TR"), "%,d sonuç", vm.kToplam) + if (vm.kToplam > 1000) " (ilk 1.000 sonuç gösterilir)" else "",
                        Modifier.padding(horizontal = 20.dp, vertical = 4.dp), fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(vm.kSonuc, key = { it.id }) { k ->
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { vm.kararAc(k) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(k.daire, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                SonucEtiketi(k.sonuc)
                            }
                            Text(
                                "${k.esas} E., ${k.karar} K. · ${k.tarih}", Modifier.padding(top = 2.dp), fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium,
                            )
                            if (k.tur.isNotBlank()) Text(k.tur, Modifier.padding(top = 2.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (k.snippet.isNotBlank()) Text(
                                emVurgu(k.snippet), Modifier.padding(top = 6.dp), fontSize = 13.sp, maxLines = 4,
                                overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                item {
                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        when {
                            vm.kYukleniyor -> CircularProgressIndicator()
                            vm.kHata != null -> TextButton(onClick = { vm.kararAra(vm.kAranan, true) }) { Text("Hata oluştu, tekrar dene") }
                            vm.kSonuc.size < minOf(vm.kToplam, 1000) -> FilledTonalButton(onClick = { vm.kararAra(vm.kAranan, true) }) { Text("Daha fazla göster") }
                        }
                    }
                }
            }
        }
    }
    if (daireAcik) DaireSecici(vm) { daireAcik = false }
    if (yilAcik) YilSecici(vm) { yilAcik = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaireSecici(vm: VM, kapat: () -> Unit) {
    var secili by remember { mutableStateOf(vm.f.daireIds) }
    val gruplar = remember(vm.daireler) {
        val kap = vm.daireler.filter { it.title.startsWith("(Kapatılan)") }
        val ac = vm.daireler.filter { !it.title.startsWith("(Kapatılan)") }
        listOf(
            "📘 Hukuk daireleri" to ac.filter { it.title.contains("Hukuk Dairesi") },
            "📕 Ceza daireleri" to ac.filter { it.title.contains("Ceza Dairesi") },
            "🏛️ Kurullar" to ac.filter { !it.title.contains("Dairesi") },
            "🗄️ Kapatılan daireler" to kap,
        ).filter { it.second.isNotEmpty() }
    }
    ModalBottomSheet(onDismissRequest = kapat) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daire seç", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { secili = emptySet() }) { Text("Temizle") }
            }
            if (vm.daireler.isEmpty()) Text("Liste yükleniyor…", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                gruplar.forEach { (baslik, liste) ->
                    item { Text(baslik, Modifier.padding(top = 10.dp, bottom = 2.dp), fontWeight = FontWeight.SemiBold, color = Altin) }
                    items(liste, key = { it.id }) { d ->
                        Row(
                            Modifier.fillMaxWidth().clickable { secili = if (d.id in secili) secili - d.id else secili + d.id },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = d.id in secili, onCheckedChange = null)
                            Spacer(Modifier.width(12.dp))
                            Text(d.title, Modifier.padding(vertical = 10.dp))
                        }
                    }
                }
            }
            Button(
                onClick = { vm.filtreUygula(vm.f.copy(daireIds = secili)); kapat() },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            ) { Text(if (secili.isEmpty()) "Uygula" else "Uygula (${secili.size} daire)") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YilSecici(vm: VM, kapat: () -> Unit) {
    var min by remember { mutableStateOf(vm.f.yilMin?.toString() ?: "") }
    var max by remember { mutableStateOf(vm.f.yilMax?.toString() ?: "") }
    val bu = Calendar.getInstance().get(Calendar.YEAR)
    ModalBottomSheet(onDismissRequest = kapat) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Karar yılı", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Son 1 yıl" to 1, "Son 3 yıl" to 3, "Son 5 yıl" to 5, "Son 10 yıl" to 10).forEach { (l, n) ->
                    EmojiCipi("📅", l) { min = (bu - n + 1).toString(); max = bu.toString() }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    min, { min = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f), singleLine = true,
                    label = { Text("Başlangıç yılı") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    max, { max = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f), singleLine = true,
                    label = { Text("Bitiş yılı") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { min = ""; max = "" }, modifier = Modifier.weight(1f)) { Text("Temizle") }
                Button(
                    onClick = { vm.filtreUygula(vm.f.copy(yilMin = min.toIntOrNull(), yilMax = max.toIntOrNull())); kapat() },
                    modifier = Modifier.weight(1f),
                ) { Text("Uygula") }
            }
        }
    }
}

// ---------- Karar okuma ekranı ----------

@Composable
fun KararEkrani(vm: VM) {
    val d = vm.acik
    val ctx = LocalContext.current
    val pano = LocalClipboardManager.current
    val kayitli = d != null && vm.kayitlar.collectAsState().value.any { it.id == d.id }
    val stems = remember(vm.kAranan) {
        norm(vm.kAranan).split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.map { kok(it) }
    }
    val tam = d?.let { "${it.baslik}\n${it.mahkeme} · ${it.tarih}\n\n${it.metin}" } ?: ""

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            UstBar("Karar", d?.baslik, geri = { vm.kararKapat() }) {
                if (d != null) {
                    IconButton(onClick = { vm.kararKaydetDegistir(d, kayitli) }) {
                        Icon(if (kayitli) Icons.Filled.Star else Icons.Filled.StarBorder, "Kaydet", tint = if (kayitli) Altin else Color.White)
                    }
                    IconButton(onClick = {
                        pano.setText(AnnotatedString(tam))
                        Toast.makeText(ctx, "Kopyalandı", Toast.LENGTH_SHORT).show()
                    }) { Icon(Icons.Filled.ContentCopy, "Kopyala") }
                    IconButton(onClick = {
                        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tam), null))
                    }) { Icon(Icons.Filled.Share, "Paylaş") }
                }
            }
            when {
                vm.acikYukleniyor -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                d == null -> BosDurum(Icons.Filled.CloudOff, vm.acikHata ?: "Karar açılamadı", "Bağlantını kontrol edip tekrar dene.")
                else -> SelectionContainer {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                        Text(d.daire.uppercase(Locale("tr", "TR")), fontSize = 11.sp, letterSpacing = 1.sp, color = Altin, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${d.esas} E. · ${d.karar} K.", fontSize = 26.sp, fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp),
                        )
                        Text("${d.tarih} · ${d.mahkeme}", Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SonucEtiketi(d.sonuc)
                            if (d.tur.isNotBlank()) Text("  ${d.tur}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(14.dp))
                        Box(Modifier.size(width = 48.dp, height = 3.dp).clip(RoundedCornerShape(2.dp)).background(Altin))
                        Spacer(Modifier.height(16.dp))
                        d.metin.split("\n").filter { it.isNotBlank() }.forEach { p ->
                            Text(
                                vurgula(p.trim(), stems), fontSize = 16.sp, lineHeight = 26.sp,
                                fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Text(
                            "Kaynak: Yargıtay Karar Arama (karararama.yargitay.gov.tr)", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------- Favoriler (maddeler + kaydedilen kararlar) ----------

@Composable
fun FavoriEkrani(vm: VM) {
    val liste = vm.favoriler.collectAsState().value
    val kayit = vm.kayitlar.collectAsState().value
    Column(Modifier.fillMaxSize()) {
        UstBar("Favoriler", "${liste.size} madde · ${kayit.size} karar")
        if (liste.isEmpty() && kayit.isEmpty()) {
            BosDurum(Icons.Filled.StarBorder, "Henüz favori yok", "Madde veya karar ekranındaki yıldıza basarak buraya ekle. Kaydedilen kararlar internetsiz de okunur.")
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
            if (liste.isNotEmpty()) item { BolumBasligi("📌 Maddeler", Altin) }
            items(liste) { f ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { vm.maddeAc(f.kod, f.no) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                KanunEtiketi(f.kod)
                                Spacer(Modifier.width(8.dp))
                                Text(maddeEtiket(f.no), fontWeight = FontWeight.SemiBold)
                            }
                            if (f.baslik.isNotBlank()) Text(f.baslik, Modifier.padding(top = 4.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.Star, null, tint = Altin)
                    }
                }
            }
            if (kayit.isNotEmpty()) item { BolumBasligi("📚 Kararlar", Altin) }
            items(kayit, key = { it.id }) { k ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { vm.kayitAc(k) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(k.daire, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            SonucEtiketi(k.sonuc)
                        }
                        Text("${k.esas} E., ${k.karar} K. · ${k.tarih}", Modifier.padding(top = 2.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                        if (k.tur.isNotBlank()) Text(k.tur, Modifier.padding(top = 2.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Özet metnindeki yarım kalmış HTML parçalarını ve etiketleri temizler. */
fun temizSnippet(ham: String): String {
    var t = ham
    val gt = t.indexOf('>'); val lt = t.indexOf('<')
    if (gt >= 0 && (lt < 0 || gt < lt)) t = t.substring(gt + 1)
    t = t.replace(Regex("<[^>]*>"), " ")
    val son = t.lastIndexOf('<')
    if (son >= 0 && t.indexOf('>', son) < 0) t = t.substring(0, son)
    t = Html.fromHtml(t, Html.FROM_HTML_MODE_LEGACY).toString()
    return t.replace(Regex("\\s+"), " ").trim()
}
