package com.umutyasa.avmizgin

import android.content.Intent
import android.text.Html
import android.widget.Toast
import androidx.compose.foundation.background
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

suspend fun yargitayAra(q: String, sayfa: Int): Pair<List<Karar>, Int> = withContext(Dispatchers.IO) {
    val j = JSONObject(get("$TABAN/api/kararlar?page=$sayfa&size=20&searchText=" + URLEncoder.encode(q, "UTF-8")))
    val a = j.getJSONArray("content")
    val liste = (0 until a.length()).map {
        val o = a.getJSONObject(it)
        Karar(
            o.getString("id"), o.optString("daireAdi"),
            "${o.optInt("dosyaYil")}/${o.optInt("dosyaSira")}", "${o.optInt("kararYil")}/${o.optInt("kararSira")}",
            tarih(o.optString("kararTarihi")), o.optString("mahkemeAdi"), o.optString("ustKararTuruTitle"),
            o.optString("davaTuruTitle"), o.optString("snippet"),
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

@Composable
fun IctihatEkrani(vm: VM) {
    Column(Modifier.fillMaxSize()) {
        UstBar("İçtihat", "Yargıtay kararları · canlı arama")
        OutlinedTextField(
            value = vm.kSorgu, onValueChange = { vm.kSorgu = it }, singleLine = true,
            placeholder = { Text("Örn. kasten öldürme, kıdem tazminatı") },
            leadingIcon = { Icon(Icons.Filled.Gavel, null) },
            trailingIcon = { IconButton(onClick = { vm.kararAra(vm.kSorgu) }) { Icon(Icons.Filled.Search, "Ara") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.kararAra(vm.kSorgu) }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        )
        when {
            vm.kAranan.isBlank() && !vm.kYukleniyor -> BosDurum(
                Icons.Filled.Gavel, "Yargıtay kararlarında ara",
                "Kelimeyi yazıp aramaya bas. Sonuçlar Yargıtay'ın kendi sisteminden canlı gelir, internet gerekir.",
            )
            vm.kSonuc.isEmpty() && vm.kYukleniyor -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            vm.kSonuc.isEmpty() && vm.kHata != null -> BosDurum(Icons.Filled.CloudOff, vm.kHata ?: "", "Bağlantını kontrol edip tekrar dene.")
            vm.kSonuc.isEmpty() -> BosDurum(Icons.Filled.SearchOff, "Sonuç bulunamadı", "Farklı kelimeler dene.")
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
                            Text(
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
            if (liste.isNotEmpty()) item { BolumBasligi("Maddeler", Altin) }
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
            if (kayit.isNotEmpty()) item { BolumBasligi("Kararlar", Altin) }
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
