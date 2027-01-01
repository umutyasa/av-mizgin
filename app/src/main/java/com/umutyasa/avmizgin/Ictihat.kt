package com.umutyasa.avmizgin

import java.io.File
import android.content.Context
import android.text.Html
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

/** Bir sayfada gelen karar sayısı. */
const val KARAR_SAYFASI = 20

data class Secenek(val id: String, val title: String)

data class Filtre(
    val daireIds: Set<String> = emptySet(), val yilMin: Int? = null, val yilMax: Int? = null,
    val sonucId: String? = null, val sira: String = "relevance",
) {
    val aktif get() = daireIds.isNotEmpty() || yilMin != null || yilMax != null || sonucId != null

    /** Uygulama arka planda kapanınca saklanan biçim. */
    fun yaz(): String = listOf(daireIds.joinToString(","), yilMin ?: "", yilMax ?: "", sonucId ?: "", sira).joinToString("|")

    companion object {
        fun oku(s: String?): Filtre {
            val p = s?.split('|')?.takeIf { it.size == 5 } ?: return Filtre()
            return Filtre(p[0].split(',').filter { it.isNotEmpty() }.toSet(), p[1].toIntOrNull(), p[2].toIntOrNull(), p[3].ifEmpty { null }, p[4])
        }
    }
}

suspend fun yargitayListe(yol: String): List<Secenek> = withContext(Dispatchers.IO) {
    val a = org.json.JSONArray(get(TABAN + yol))
    (0 until a.length()).map { val o = a.getJSONObject(it); Secenek(o.getString("id"), o.optString("title").trim()) }
}

private var daireListesi: List<Secenek> = emptyList()

/**
 * Künyede daire yazıyorsa ("12. HD 2020/1234") yalnız o dairede arar: her dairenin kendi 2020/1234'ü vardır.
 * Orada bulunmazsa daire yanlış yazılmış olabilir, bütün dairelere bakılır. Seçilen daire süzgeci künyeden önce gelir.
 */
suspend fun yargitayAra(q: String, sayfa: Int, f: Filtre): Pair<List<Karar>, Int> {
    val daire = kunyeAyir(q).daire
    if (daire != null && f.daireIds.isEmpty()) {
        if (daireListesi.isEmpty()) daireListesi = yargitayListe("/api/daireler/all")
        val ids = daireListesi.filter { daireUyar(it.title, daire) }.map { it.id }.toSet()
        if (ids.isNotEmpty()) sayfaGetir(q, sayfa, f.copy(daireIds = ids)).let { if (it.second > 0) return it }
    }
    return sayfaGetir(q, sayfa, f)
}

private suspend fun sayfaGetir(qHam: String, sayfa: Int, f: Filtre): Pair<List<Karar>, Int> = withContext(Dispatchers.IO) {
    val sb = StringBuilder("$TABAN/api/kararlar?page=$sayfa&size=$KARAR_SAYFASI")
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

/**
 * Açılan karar telefonda bir süre saklanır: yeniden açmak internet istemez, servis kapalıyken de okunur.
 * Karar metni değişmediği için saklanan kopya önce gelir. En çok [EN_COK] karar durur; en eski açılan silinir.
 */
object KararOnbellek {
    private const val EN_COK = 150
    private fun klasor(ctx: Context) = File(ctx.cacheDir, "karar").apply { mkdirs() }
    private fun dosya(ctx: Context, id: String) = File(klasor(ctx), id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".txt")

    suspend fun oku(ctx: Context, k: Karar): KararDetay? = withContext(Dispatchers.IO) {
        val f = dosya(ctx, k.id)
        val m = try { if (f.exists()) f.readText() else "" } catch (_: IOException) { "" }
        if (m.isBlank()) null else { f.setLastModified(System.currentTimeMillis()); KararDetay(k.id, k.daire, k.esas, k.karar, k.tarih, k.mahkeme, k.sonuc, k.tur, m) }
    }

    suspend fun yaz(ctx: Context, d: KararDetay) = withContext(Dispatchers.IO) {
        if (d.metin.isBlank()) return@withContext
        try {
            val yarim = File(klasor(ctx), "yarim")
            yarim.writeText(d.metin); yarim.renameTo(dosya(ctx, d.id))
            klasor(ctx).listFiles()?.sortedByDescending { it.lastModified() }?.drop(EN_COK)?.forEach { it.delete() }
        } catch (_: IOException) { } // yer yoksa karar yine ekranda
    }
}

@Composable
private fun ResmiSite(vm: VM) = TextButton({ vm.web = "Yargıtay Karar Arama" to "https://karararama.yargitay.gov.tr/" }) { Text("Resmî sitede aç") }

fun KararKayit.detay() = KararDetay(id, daire, esas, karar, tarih, mahkeme, sonuc, tur, metin)

/** Özet metnindeki sarı işaretleri ([temizSnippet]) görünür vurguya çevirir. */
fun emVurgu(metin: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < metin.length) {
        val ac = metin.indexOf(VURGU_AC, i).takeIf { it >= 0 } ?: metin.length
        append(metin.substring(i, ac).replace(VURGU_KAPA.toString(), ""))
        if (ac == metin.length) break
        val kapa = metin.indexOf(VURGU_KAPA, ac).takeIf { it >= 0 } ?: metin.length
        withStyle(SpanStyle(background = Color(0xFFFFE066), color = Color.Black)) { append(metin.substring(ac + 1, kapa).replace(VURGU_AC.toString(), "")) }
        i = kapa + 1
    }
}

// ---------- İçtihat ekranı ----------

@Composable
fun SonucEtiketi(sonuc: String) {
    val u = sonuc.uppercase(Locale("tr", "TR"))
    val renk = when {
        u.contains("ONAMA") || u.contains("ONANMASI") -> Color(0xFF2E7D5B)
        u.contains("BOZMA") -> Color(0xFFB3261E)
        else -> Color(0xFF6B6B6B)
    }.okunur()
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
        Modifier.minimumInteractiveComponentSize().clip(sekil).background(MaterialTheme.colorScheme.surface)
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) { liste.forEach { (e, l) -> EmojiCipi(e, l) { vm.kSorgu = l; vm.kararAra(l) } } }
        }
        if (vm.daireler.isNotEmpty()) {
            val ac = vm.daireler.filter { !it.title.startsWith("(Kapatılan)") }
            listOf("📘 Hukuk daireleri" to "📘", "📕 Ceza daireleri" to "📕").forEach { (baslik, e) ->
                val anahtar = if (e == "📘") "Hukuk Dairesi" else "Ceza Dairesi"
                BolumBasligi(baslik, Altin)
                FlowRow(
                    Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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

/** Tırnaklı arama az sonuç verdiyse aynı kelimelerle geniş arama önerilir. */
@Composable
private fun GenisAra(vm: VM, aciklama: String?) {
    val genis = genisSorgu(vm.kAranan) ?: return
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (aciklama != null) Text(aciklama, Modifier.padding(top = 12.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilledTonalButton(onClick = { vm.kSorgu = genis; vm.kararAra(genis) }) { Text("Daha geniş ara") }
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
            trailingIcon = { IconButton(onClick = { vm.kararAra(vm.kSorgu) }) { Icon(Icons.Rounded.Search, "Ara") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.kararAra(vm.kSorgu) }),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface),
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
                R.drawable.b_bulut, vm.kHata ?: "",
                if (vm.kHata?.startsWith("En az") == true) "" else "İnternet bağlantınızı kontrol edip tekrar deneyin. Bağlantınız varsa Yargıtay'ın arama servisi kapalı olabilir.",
            ) {
                if (vm.kHata?.startsWith("En az") != true) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton({ vm.kararAra(vm.kAranan) }) { Text("Tekrar dene") }
                    ResmiSite(vm)
                }
            }
            vm.kSonuc.isEmpty() -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                GenisAra(vm, "Bu ifadelerin birebir geçtiği karar yok.")
                BosDurum(R.drawable.b_buyutec, "Sonuç bulunamadı", "Farklı bir kelime veya filtre deneyin.")
            }
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                item {
                    Text(
                        String.format(Locale("tr", "TR"), "%,d sonuç", vm.kToplam) + if (vm.kToplam > 1000) " (ilk 1.000 sonuç gösterilir)" else "",
                        Modifier.padding(horizontal = 20.dp, vertical = 4.dp), fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (vm.kToplam < 10) item { GenisAra(vm, null) }
                items(vm.kSonuc, key = { it.id }) { k ->
                    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { vm.kararAc(k) }) {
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
                            vm.kHata != null -> TextButton(onClick = { vm.kararAra(vm.kAranan, true) }) { Text("Hata oluştu, tekrar deneyin") }
                            !vm.kBitti -> FilledTonalButton(onClick = { vm.kararAra(vm.kAranan, true) }) { Text("Daha fazla göster") }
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
                    item { AltBaslik(baslik, Modifier.padding(top = 10.dp, bottom = 2.dp)) }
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

/** Bundan uzun kararda yalnız ekranda görünen paragraflar çizilir; orada yazı seçimi paragrafın içinde kalır. */
private const val UZUN_KARAR = 40_000

@Composable
fun KararEkrani(vm: VM) {
    val d = vm.acik
    val ctx = LocalContext.current
    val kayitli = d != null && vm.kayitlar.collectAsState().value.any { it.id == d.id }
    fun tam(d: KararDetay) = "${d.baslik}\n${d.mahkeme} · ${d.tarih}\n\n${d.metin}"

    Surface(Modifier.fillMaxSize().belir(Unit, sagdan = true), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().altaSigdir()) {
            UstBar("Karar", d?.baslik, geri = { vm.geri() }) {
                if (d != null) {
                    IconButton(onClick = { vm.kararKaydetDegistir(d, kayitli) }) {
                        Icon(if (kayitli) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (kayitli) "Kaydedilenlerden çıkar" else "Kararı kaydet", tint = if (kayitli) Altin else Color.White)
                    }
                    IconButton(onClick = { metinKopyala(ctx, tam(d)) }) { Icon(Icons.Rounded.ContentCopy, "Kopyala") }
                    IconButton(onClick = { metinPaylas(ctx, tam(d), d.baslik) }) { Icon(Icons.Rounded.Share, "Paylaş") }
                }
            }
            when {
                vm.acikYukleniyor -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                d == null -> BosDurum(R.drawable.b_bulut, vm.acikHata ?: "Karar açılamadı", "İnternet bağlantınızı kontrol edip tekrar deneyin ya da kararı resmî sitede arayın.") { ResmiSite(vm) }
                else -> KararMetni(d, vm.punto, vm.acikVurgu)
            }
        }
    }
}

@Composable
private fun KararMetni(d: KararDetay, punto: Int, isaret: List<String>) {
    val parcalar by produceState<List<Parca>?>(null, d) { value = withContext(Dispatchers.Default) { parcala(d.metin, if (d.metin.length <= UZUN_KARAR) Int.MAX_VALUE else 3_000) } }
    val l = parcalar ?: return
    if (d.metin.length <= UZUN_KARAR) SelectionContainer {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            KararBasligi(d)
            l.forEach { KararParcasi(it, punto, isaret) }
            KararKaynagi()
        }
    } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        item { SelectionContainer { Column { KararBasligi(d) } } }
        items(l) { SelectionContainer { Column { KararParcasi(it, punto, isaret) } } }
        item { KararKaynagi() }
    }
}

@Composable
private fun KararBasligi(d: KararDetay) {
    Text(d.daire.uppercase(Locale("tr", "TR")), fontSize = 11.sp, letterSpacing = 1.sp, color = AltinYazi, fontWeight = FontWeight.Bold)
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
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun KararParcasi(p: Parca, punto: Int, isaret: List<String>) {
    Text(
        remember(p, isaret) { vurgula(p.metin, isaret) }, Modifier.padding(top = if (p.ilk) 10.dp else 0.dp), fontSize = punto.sp, lineHeight = (punto * 1.6f).sp,
        fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.onBackground,
    )
}

@Composable
private fun KararKaynagi() = Text(
    "Kaynak: Yargıtay Karar Arama (karararama.yargitay.gov.tr)", fontSize = 12.sp,
    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 22.dp),
)

// ---------- Favoriler (maddeler + kaydedilen kararlar) ----------

@Composable
fun FavoriEkrani(vm: VM) {
    val liste = vm.favoriler.collectAsState().value
    val kayit = vm.kayitlar.collectAsState().value
    Column(Modifier.fillMaxSize()) {
        UstBar("Favoriler", "${liste.size} madde · ${kayit.size} karar", geri = { vm.geri() })
        if (liste.isEmpty() && kayit.isEmpty()) {
            BosDurum(R.drawable.b_yildiz, "Henüz favori yok", "Madde veya karar ekranındaki yıldıza basarak buraya ekleyin. Kaydedilen kararlar internetsiz de okunur.")
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
            if (liste.isNotEmpty()) item { BolumBasligi("📌 Maddeler", Altin) }
            items(liste) { f ->
                Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { vm.maddeAc(f.kod, f.no) }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                KanunEtiketi(f.kod)
                                Spacer(Modifier.width(8.dp))
                                Text(maddeEtiket(f.no), fontWeight = FontWeight.SemiBold)
                            }
                            if (f.baslik.isNotBlank()) Text(f.baslik, Modifier.padding(top = 4.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.Star, null, tint = Altin)
                    }
                }
            }
            if (kayit.isNotEmpty()) item { BolumBasligi("📚 Kararlar", Altin) }
            items(kayit, key = { it.id }) { k ->
                Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { vm.kayitAc(k) }) {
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
