package com.umutyasa.avmizgin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import java.io.File

// Uygulamanın ortak görünümü: renk geçişleri, kart, düğme, başlık, pencere, üç boyutlu emoji, açılış hareketi.
// Yeni ekran bunları kullanır; ayrı gölge, geçiş ya da kart biçimi yazılmaz.

// ---------- Renk ----------

private val AltinAcik = Color(0xFFF0D48A)
private val Golge = Color(0xFF14213D)
/** Başlık zemini. Üstü telefonun durum çubuğuyla aynı renk, arada çizgi görünmez. */
val LACIVERT_ZEMIN = Brush.verticalGradient(listOf(Lacivert, Color(0xFF263C70)))

@Composable @ReadOnlyComposable
fun koyuTema() = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Altın yazı: açık zeminde koyu, koyu zeminde açık tonu okunur. */
val AltinYazi: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.secondary

/** Etiket, tutar ve kanun renginin o anki temada okunan tonu. */
@Composable @ReadOnlyComposable
fun Color.okunur() = okunurTon(this, koyuTema())

/** Telefonda yazılar çok büyütülmüş: yan yana duran kartlar alt alta geçer. */
@Composable @ReadOnlyComposable
fun buyukYazi() = LocalDensity.current.fontScale > 1.3f

/** Yan yana kartlar; büyük yazıda ve dar sütunda alt alta. */
@Composable
fun YanYana(mod: Modifier = Modifier, vararg kartlar: @Composable (Modifier) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    if (buyukYazi() || maxWidth < 115.dp * kartlar.size) Column(mod.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { kartlar.forEach { it(Modifier.fillMaxWidth()) } }
    else Row(mod.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) { kartlar.forEach { it(Modifier.weight(1f).fillMaxHeight()) } }
}

// ---------- Emoji ----------

private val EMOJI = Regex(
    "[\\x{1F1E6}-\\x{1F1FF}]{2}|[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{2139}\\x{23E9}-\\x{23F3}\\x{2B50}]\\x{FE0F}?(?:\\x{200D}[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]\\x{FE0F}?)*"
)
private val resimler = HashMap<Int, InlineTextContent>()

private fun emojiResmi(e: String): Int? =
    EMOJI_RESIM[e.codePoints().toArray().filter { it != 0xFE0F }.joinToString("-") { Integer.toHexString(it).padStart(4, '0') }]

private fun satirIci(r: Int) = resimler.getOrPut(r) {
    InlineTextContent(Placeholder(1.3.em, 1.3.em, PlaceholderVerticalAlign.TextCenter)) { Image(painterResource(r), null, Modifier.fillMaxSize()) }
}

private fun emojili(s: String): Pair<AnnotatedString, Map<String, InlineTextContent>>? {
    if (s.none { it.isSurrogate() || it.code in 0x2139..0x2BFF }) return null
    val icerik = HashMap<String, InlineTextContent>()
    val a = buildAnnotatedString {
        var i = 0
        EMOJI.findAll(s).forEach { m ->
            val r = emojiResmi(m.value) ?: return@forEach
            append(s.substring(i, m.range.first))
            appendInlineContent(m.value, m.value)
            icerik[m.value] = satirIci(r)
            i = m.range.last + 1
        }
        append(s.substring(i))
    }
    return if (icerik.isEmpty()) null else a to icerik
}

/**
 * Uygulamadaki bütün yazılar bundan geçer: aynı paketteki ad, material3'ün Text'inden önce gelir.
 * Emojiler her telefonda başka çizildiği için üç boyutlu resimleriyle gösterilir; ekran okuyucu ve testler emojinin kendisini görür.
 */
@Composable
fun Text(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null, fontWeight: FontWeight? = null, fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE, minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {}, style: TextStyle = LocalTextStyle.current,
) {
    val e = remember(text) { emojili(text) }
    androidx.compose.material3.Text(
        e?.first ?: AnnotatedString(text), modifier, color, fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily,
        letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow,
        softWrap = softWrap, maxLines = maxLines, minLines = minLines, inlineContent = e?.second ?: emptyMap(), onTextLayout = onTextLayout, style = style,
    )
}

/** Tek başına duran emoji. */
@Composable
fun EmojiResmi(emoji: String, boy: Dp) {
    val r = remember(emoji) { emojiResmi(emoji) }
    if (r != null) Image(painterResource(r), null, Modifier.size(boy)) else Text(emoji, fontSize = (boy.value * 0.8f).sp)
}

@Composable
fun EmojiKutu(emoji: String, renk: Color) {
    val sekil = RoundedCornerShape(14.dp)
    val r = renk.okunur()
    Box(
        Modifier.size(48.dp).clip(sekil).background(Brush.verticalGradient(listOf(r.copy(alpha = 0.10f), r.copy(alpha = 0.24f)))).border(1.dp, r.copy(alpha = 0.20f), sekil),
        contentAlignment = Alignment.Center,
    ) { EmojiResmi(emoji, 29.dp) }
}

// ---------- Kart ve düğme ----------

/** Kart: ince kenar, yumuşak gölge. [tikla] verilirse bütün kart dokunulur. */
@Composable
fun Kutu(
    mod: Modifier = Modifier, kose: Dp = 16.dp, renk: Color = MaterialTheme.colorScheme.surface, kenar: Color = MaterialTheme.colorScheme.outlineVariant,
    kenarKalinligi: Dp = 1.dp, tikla: (() -> Unit)? = null, icerik: @Composable ColumnScope.() -> Unit,
) {
    val sekil = RoundedCornerShape(kose)
    Column(
        mod.shadow(3.dp, sekil, ambientColor = Golge, spotColor = Golge).background(renk, sekil).border(kenarKalinligi, kenar, sekil)
            .then(if (tikla != null) Modifier.clickable(onClick = tikla) else Modifier),
        content = icerik,
    )
}

/** Sonuç kartı: lacivert zemin, altın kenar, arkada terazi. İçindeki yazılar beyaz ve [Altin]. */
@Composable
fun LacivertKart(mod: Modifier = Modifier, icerik: @Composable ColumnScope.() -> Unit) {
    val sekil = RoundedCornerShape(20.dp)
    Box(
        mod.shadow(8.dp, sekil, ambientColor = Golge, spotColor = Golge)
            .background(Brush.linearGradient(listOf(Color(0xFF2C437B), Lacivert, Color(0xFF0D162B))), sekil)
            .border(1.dp, Brush.verticalGradient(listOf(AltinAcik.copy(alpha = 0.75f), AltinAcik.copy(alpha = 0.12f))), sekil)
    ) {
        Image(
            painterResource(R.drawable.terazi), null, Modifier.matchParentSize().padding(6.dp).alpha(0.20f),
            alignment = Alignment.CenterEnd, contentScale = ContentScale.Fit,
        )
        CompositionLocalProvider(LocalContentColor provides Color.White) { Column(Modifier.padding(18.dp), content = icerik) }
    }
}

/** Ekranın asıl işi: altın düğme. */
@Composable
fun AltinDugme(tikla: () -> Unit, mod: Modifier = Modifier, icerik: @Composable RowScope.() -> Unit) {
    Button(
        tikla,
        mod.heightIn(min = 48.dp).shadow(5.dp, CircleShape, ambientColor = Color(0xFF8A6610), spotColor = Color(0xFF8A6610))
            .background(Brush.verticalGradient(listOf(AltinAcik, Color(0xFFCFA03A))), CircleShape),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Lacivert), content = icerik,
    )
}

// ---------- Başlıklar ----------

@Composable
private fun AltinCizgi() {
    Box(Modifier.fillMaxWidth().height(2.dp).background(Brush.horizontalGradient(listOf(Altin.copy(alpha = 0f), AltinAcik, Altin.copy(alpha = 0f)))))
}

@Composable
fun UstBar(baslik: String, alt: String? = null, geri: (() -> Unit)? = null, aksiyonlar: @Composable RowScope.() -> Unit = {}) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(Modifier.fillMaxWidth().background(LACIVERT_ZEMIN)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 9.dp).heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
                if (geri != null) IconButton(onClick = geri) { Icon(Icons.Rounded.ArrowBack, "Geri") }
                else Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    val satir = if (buyukYazi()) 2 else 1
                    Text(baslik, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 19.sp, fontFamily = FontFamily.Serif, maxLines = satir, overflow = TextOverflow.Ellipsis)
                    if (alt != null) Text(alt, fontSize = 12.sp, modifier = Modifier.alpha(0.8f), maxLines = satir, overflow = TextOverflow.Ellipsis)
                }
                aksiyonlar()
            }
            AltinCizgi()
        }
    }
}

/** Sekmenin büyük başlığı: solda ad, sağda üç boyutlu terazi. [sagUst] sağ üst köşedeki düğme. */
@Composable
fun SayfaBasligi(baslik: String, alt: String, buyuk: Boolean = false, altBosluk: Dp = 0.dp, sagUst: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().background(LACIVERT_ZEMIN)) {
        Box(
            Modifier.fillMaxWidth().drawBehind {
                // Hale üst kenara varmadan söner: durum çubuğuyla arada çizgi kalmaz.
                drawRect(Brush.radialGradient(listOf(AltinAcik.copy(alpha = 0.24f), Color.Transparent), Offset(size.width * 0.74f, size.height * 0.56f), size.height * 0.56f))
            }
        ) {
            val boy = if (buyuk) 124.dp else 92.dp
            Image(painterResource(R.drawable.terazi), null, Modifier.align(Alignment.BottomEnd).padding(end = if (buyuk) 40.dp else 14.dp, bottom = altBosluk).size(boy))
            Column(Modifier.padding(start = 20.dp, end = if (buyuk) 168.dp else 112.dp, top = if (buyuk) 30.dp else 22.dp, bottom = altBosluk + if (buyuk) 34.dp else 22.dp)) {
                Text(baslik, Modifier.semantics { heading() }, color = Color.White, fontSize = if (buyuk) 30.sp else 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, lineHeight = 1.15.em)
                Spacer(Modifier.height(5.dp))
                Text(alt, color = Color.White.copy(alpha = 0.82f), fontSize = if (buyuk) 14.sp else 13.sp)
            }
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { sagUst() }
        }
        AltinCizgi()
    }
}

@Composable
fun BolumBasligi(ad: String, renk: Color) {
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 4.dp, height = 18.dp).clip(RoundedCornerShape(2.dp)).background(Brush.verticalGradient(listOf(lerp(renk, Color.White, 0.35f), renk))))
        Spacer(Modifier.width(9.dp))
        // Ekran okuyucu bölümler arasında başlıktan başlığa atlar ve emojiyi okumaz.
        Text(ad, Modifier.semantics { heading(); contentDescription = ad.replace(EMOJI, "").trim() }, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground)
    }
}

/** Kart grubunun küçük altın başlığı. */
@Composable
fun AltBaslik(ad: String, mod: Modifier = Modifier) = Text(ad, mod, fontWeight = FontWeight.Bold, color = AltinYazi)

/** İçerik yokken ya da yüklenemeyince: resim, başlık, ne yapılacağı. */
@Composable
fun BosDurum(resim: Int, baslik: String, alt: String, ek: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        val hale = AltinYazi.copy(alpha = 0.22f)
        Box(Modifier.size(150.dp).background(Brush.radialGradient(listOf(hale, Color.Transparent))), contentAlignment = Alignment.Center) {
            Image(painterResource(resim), null, Modifier.size(96.dp).belir(resim))
        }
        Spacer(Modifier.height(6.dp))
        Text(baslik, fontWeight = FontWeight.Bold, fontSize = 18.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(alt, fontSize = 14.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ek()
    }
}

// ---------- Pencereler ----------

/** Tam ekran katmanların içeriği: telefonun alt çubuğuna girmez, klavye açılınca onun üstünde kalan yere sığar. */
fun Modifier.altaSigdir(): Modifier = navigationBarsPadding().imePadding()

/** Açılır pencere klavyenin üstünde kalan yere sığar; alttaki düğmeler klavyenin altında kalmaz. */
@Composable
private fun KlavyeyeUy() {
    val pencere = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    DisposableEffect(pencere) {
        val eski = pencere.attributes.softInputMode
        pencere.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        onDispose { pencere.setSoftInputMode(eski) }
    }
}

/**
 * Yazı alanı olan pencere. [dolu] iken dışına dokunmak kapatmaz, yazılan boşa gitmez.
 * [tamam] için yerel işlev başvurusu (::ad) verilmez, { ad() } yazılır: Compose iki başvuruyu eşit sayıp ilk yazılanları kullanır.
 */
@Composable
fun YaziPenceresi(
    baslik: String, kapat: () -> Unit, dugme: String, tamam: () -> Unit, etkin: Boolean = true, dolu: Boolean = false,
    icerik: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = kapat,
        properties = DialogProperties(dismissOnClickOutside = !dolu),
        title = { Text(baslik) },
        text = {
            KlavyeyeUy()
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = icerik)
        },
        confirmButton = { TextButton(tamam, enabled = etkin) { Text(dugme) } },
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
}

/** Geri alınamayacak işten önce sorulan soru. */
@Composable
fun OnayPenceresi(baslik: String, metin: String, evet: String, kapat: () -> Unit, tamam: () -> Unit) {
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text(baslik) },
        text = { Text(metin) },
        confirmButton = { TextButton({ kapat(); tamam() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(evet) } },
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
}

/** Kaydedilmemiş yazı varken çıkılırken sorulur. [kaydet] null ise zorunlu alan eksiktir, kaydedilemez. */
@Composable
fun KaydedilsinMi(don: () -> Unit, kaydetme: () -> Unit, kaydet: (() -> Unit)?) {
    AlertDialog(
        onDismissRequest = don,
        title = { Text("Yazdıklarınız kaydedilsin mi?") },
        text = { Text(if (kaydet != null) "Kaydetmeden çıkarsanız yazdıklarınız silinir." else "Zorunlu alan boş ya da tutar anlaşılamadığı için kaydedilemiyor. Çıkarsanız yazdıklarınız silinir.") },
        confirmButton = { if (kaydet != null) TextButton(kaydet) { Text("Kaydet") } else TextButton(don) { Text("Yazmaya dön") } },
        dismissButton = {
            TextButton(kaydetme, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Kaydetme") }
            if (kaydet != null) TextButton(don) { Text("Yazmaya dön") }
        },
    )
}

// ---------- Paylaşma ----------

/** Uygulamalar arasında bir seferde en çok 1 MB taşınır ve her harf iki bayttır; bundan uzun metin dosya olarak gider. */
private const val UZUN_METIN = 100_000

/** Metni paylaşır; çok uzunsa [ad] adlı metin dosyası olarak. */
fun metinPaylas(ctx: Context, metin: String, ad: String = "Av.Mizgin") {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain")
    if (metin.length <= UZUN_METIN) i.putExtra(Intent.EXTRA_TEXT, metin)
    else {
        val f = File(File(ctx.cacheDir, "paylasilan").apply { mkdirs() }, ad.replace(Regex("[^\\p{L}\\d.-]+"), "_").trim('_', '.') + ".txt")
        f.writeText(metin)
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        i.putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = ClipData.newRawUri(ad, uri)
    }
    ctx.startActivity(Intent.createChooser(i, null))
}

fun metinKopyala(ctx: Context, metin: String) {
    val sigar = metin.length <= UZUN_METIN
    if (sigar) (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Av.Mizgin", metin))
    Toast.makeText(ctx, if (sigar) "Kopyalandı" else "Bu metin panoya sığmayacak kadar uzun. Paylaş düğmesi dosya olarak gönderir.", if (sigar) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
}

// ---------- Hareket ----------

/** Yeni ekran kısa bir kaymayla belirir: üstüne açılan ekran sağdan, sekme alttan. [anahtar] değişmedikçe tekrarlanmaz. */
@Composable
fun Modifier.belir(anahtar: Any?, sagdan: Boolean = false): Modifier {
    val a = remember(anahtar) { Animatable(0f) }
    LaunchedEffect(anahtar) { a.animateTo(1f, tween(230, easing = LinearOutSlowInEasing)) }
    return graphicsLayer {
        alpha = a.value
        if (sagdan) translationX = (1f - a.value) * 40.dp.toPx() else translationY = (1f - a.value) * 14.dp.toPx()
    }
}
