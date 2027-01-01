package com.umutyasa.avmizgin

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

// Dosya ekranının pencereleri: dosya formu, duruşma, iş, ödeme ve masraf. Aynı pencere hem eklemede hem düzeltmede kullanılır.

private val FORM = listOf("Müvekkil *", "Karşı taraf", "Mahkeme", "Esas no (örn. 2026/123)", "Konu", "Vekâlet ücreti (₺)", "Not", "Müvekkilin telefonu", "Müvekkilin e-postası")
private const val UCRET = 5
private const val NOT = 6
private const val TELEFON = 7
private const val EPOSTA = 8
/** Ekrandaki sıra. Taslakta alanlar [FORM] sırasıyla durur; yeni alan sona eklenir ki eski taslak yanlış kutuya dolmasın. */
private val FORM_SIRASI = listOf(0, TELEFON, EPOSTA, 1, 2, 3, 4, UCRET, NOT)

private fun alanlar(d: Dosya) = listOf(d.muvekkil, d.karsiTaraf, d.mahkeme, d.esas, d.konu, if (d.ucret > 0) tutarDuzenle(d.ucret) else "", d.notlar, d.telefon, d.eposta)

/** Yazılan her harf taslağa gider; telefon kapansa bile form kaldığı yerden açılır. */
@Composable
fun DosyaForm(vm: VM, d: Dosya, kapat: () -> Unit, kaydet: (Dosya) -> Unit) {
    val taslaklar = vm.taslaklar ?: return
    val anahtar = "dosya|${d.kimlik}"
    val ilk = remember(d) { alanlar(d) }
    val a = taslaklar[anahtar]?.let { t -> JSONArray(t.metin).let { j -> List(FORM.size) { i -> if (i < j.length()) j.getString(i) else ilk[i] } } } ?: ilk
    val geriGeldi = rememberSaveable { a != ilk }
    var soru by rememberSaveable { mutableStateOf(false) }
    val gecerli = a[0].isNotBlank() && (a[UCRET].isBlank() || tutarAl(a[UCRET]) != null)
    fun yaz(l: List<String>) = vm.taslakYaz(anahtar, if (l == ilk) null else JSONArray(l).toString())
    fun bitir() {
        val t = a.map { it.trim() }
        // Yeni dosyanın kimliği ve tarihi kaydedildiği anda verilir.
        val temel = if (d.id == 0L) Dosya(muvekkil = "") else d
        kaydet(
            temel.copy(
                muvekkil = t[0], karsiTaraf = t[1], mahkeme = t[2], esas = t[3], konu = t[4], ucret = tutarAl(t[UCRET]) ?: 0L, notlar = t[NOT],
                telefon = t[TELEFON], eposta = t[EPOSTA],
            )
        )
        vm.taslakYaz(anahtar, null)
    }
    YaziPenceresi(if (d.id == 0L) "Yeni dosya" else "Dosyayı düzenle", { if (a == ilk) kapat() else soru = true }, "Kaydet", { bitir() }, gecerli) {
        if (geriGeldi && a != ilk) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Yarım kalan yazınız geri getirildi.", Modifier.weight(1f), fontSize = 13.sp)
            TextButton({ yaz(ilk) }) { Text("Sil") }
        }
        FORM_SIRASI.forEach { i ->
            val degis = { x: String -> yaz(a.toMutableList().also { it[i] = x }) }
            if (i == UCRET) TutarAlani(FORM[i], a[i], degis)
            else Alan(FORM[i], a[i], single = i != NOT, tur = when (i) { TELEFON -> KeyboardType.Phone; EPOSTA -> KeyboardType.Email; else -> KeyboardType.Text }, degis = degis)
        }
    }
    if (soru) KaydedilsinMi({ soru = false }, { vm.taslakYaz(anahtar, null); kapat() }, if (gecerli) ({ bitir() }) else null)
}

@Composable
private fun Alan(etiket: String, deger: String, single: Boolean = true, tur: KeyboardType = KeyboardType.Text, degis: (String) -> Unit) {
    OutlinedTextField(deger, degis, Modifier.fillMaxWidth(), label = { Text(etiket) }, singleLine = single, keyboardOptions = KeyboardOptions(keyboardType = tur))
}

@Composable
private fun TutarAlani(etiket: String, deger: String, degis: (String) -> Unit) {
    OutlinedTextField(
        deger, { degis(tutarFiltre(it)) }, Modifier.fillMaxWidth(), label = { Text(etiket) }, singleLine = true,
        isError = deger.isNotBlank() && tutarAl(deger) == null,
        supportingText = { TutarIpucu(deger) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

// ---------- Hatırlatma günleri ----------

/** "Ne zaman haber verilsin": birden çok gün seçilebilir. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HatirlatmaSec(secili: String, degis: (String) -> Unit) {
    val l = onceOku(secili)
    Text("🔔 Hatırlatma, saat 09.00", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ONCE_SECENEK.forEach { (n, ad) -> FilterChip(n in l, { degis(onceYaz(if (n in l) l - n else l + n)) }, { Text(ad) }) }
    }
    if (l.isEmpty()) Text("Bildirim gelmez.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ---------- Duruşma ----------

/** @param d düzeltilen duruşma; yeniyse null */
@Composable
fun DurusmaPenceresi(dosya: Dosya, d: Durusma?, kapat: () -> Unit, tamam: (Durusma) -> Unit) {
    val ctx = LocalContext.current
    val ilk = d?.let { Instant.ofEpochMilli(it.zaman).atZone(ZoneId.systemDefault()).toLocalDateTime() } ?: LocalDate.now().plusDays(7).atTime(10, 0)
    var gun by rememberSaveable { mutableLongStateOf(ilk.toLocalDate().toEpochDay()) }
    var dakika by rememberSaveable { mutableIntStateOf(ilk.hour * 60 + ilk.minute) }
    var acik by rememberSaveable { mutableStateOf(d?.aciklama ?: "") }
    var hatirlat by rememberSaveable { mutableStateOf(d?.hatirlat ?: "1") }
    val saat = LocalTime.of(dakika / 60, dakika % 60)
    val an = LocalDate.ofEpochDay(gun).atTime(saat)
    YaziPenceresi(
        if (d == null) "Duruşma ekle" else "Duruşmayı düzenle", kapat, if (d == null) "Ekle" else "Kaydet",
        { tamam((d ?: Durusma(dosyaId = dosya.id, zaman = 0)).copy(zaman = an.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), aciklama = acik.trim(), hatirlat = hatirlat)) },
        dolu = acik != (d?.aciklama ?: ""),
    ) {
        TarihSec("Gün", LocalDate.ofEpochDay(gun)) { gun = it.toEpochDay() }
        SaatSec("Saat", saat) { dakika = it.hour * 60 + it.minute }
        Alan("Açıklama (örn. tanık dinleme)", acik) { acik = it }
        HatirlatmaSec(hatirlat) { hatirlat = it }
        if (d != null) TextButton({ takvimeEkle(ctx, "Duruşma: ${dosya.muvekkil}", an, dosya.mahkeme, listOf(dosya.esas, acik).filter { it.isNotBlank() }.joinToString("\n")) }) { Text("📅 Telefonun takvimine ekle") }
    }
}

// ---------- Süre ve iş ----------

/** @param g düzeltilen iş; yeniyse null */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GorevPenceresi(dosya: Dosya, g: Gorev?, kapat: () -> Unit, tamam: (Gorev) -> Unit) {
    val ctx = LocalContext.current
    var baslik by rememberSaveable { mutableStateOf(g?.baslik ?: "") }
    var gun by rememberSaveable { mutableLongStateOf(g?.gun ?: LocalDate.now().plusDays(7).toEpochDay()) }
    var hatirlat by rememberSaveable { mutableStateOf(g?.hatirlat ?: "1") }
    val sure = g?.sure == true
    YaziPenceresi(
        if (g == null) "İş ekle" else if (sure) "Süreyi düzenle" else "İşi düzenle", kapat, if (g == null) "Ekle" else "Kaydet",
        { tamam((g ?: Gorev(dosyaId = dosya.id, baslik = "")).copy(baslik = baslik.trim(), gun = gun, hatirlat = if (gun == 0L) "" else hatirlat)) },
        baslik.isNotBlank(), baslik != (g?.baslik ?: ""),
    ) {
        Alan(if (sure) "Süre" else "Yapılacak iş (örn. bilirkişi ücretini yatır)", baslik) { baslik = it }
        if (sure && g.aciklama.isNotBlank()) Text(g.aciklama, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!sure) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(gun != 0L, { if (gun == 0L) { gun = LocalDate.now().plusDays(7).toEpochDay(); if (hatirlat.isEmpty()) hatirlat = "1" } }, { Text("Günü var") })
            FilterChip(gun == 0L, { gun = 0 }, { Text("Günsüz") })
        }
        if (gun != 0L) {
            TarihSec("Son gün", LocalDate.ofEpochDay(gun)) { gun = it.toEpochDay() }
            HatirlatmaSec(hatirlat) { hatirlat = it }
            if (g != null) TextButton({ takvimeEkle(ctx, "${if (sure) "Son gün: " else ""}$baslik (${dosya.muvekkil})", LocalDate.ofEpochDay(gun), dosya.mahkeme, listOf(dosya.esas, g.aciklama).filter { it.isNotBlank() }.joinToString("\n")) }) { Text("📅 Telefonun takvimine ekle") }
        }
    }
}

// ---------- Ödeme ve masraf ----------

/** @param tutar düzeltilen kaydın tutarı; yeniyse null */
@Composable
fun OdemePenceresi(baslik: String, tutar: Long?, aciklama: String, zaman: Long, kapat: () -> Unit, tamam: (tutar: Long, aciklama: String, zaman: Long) -> Unit) {
    val ilkTutar = tutar?.let(::tutarDuzenle) ?: ""
    var t by rememberSaveable { mutableStateOf(ilkTutar) }
    var acik by rememberSaveable { mutableStateOf(aciklama) }
    var gun by rememberSaveable { mutableLongStateOf(gunu(zaman).toEpochDay()) }
    YaziPenceresi(
        baslik, kapat, if (tutar == null) "Ekle" else "Kaydet",
        { tutarAl(t)?.let { tamam(it, acik.trim(), gununAni(LocalDate.ofEpochDay(gun), zaman)) } }, (tutarAl(t) ?: 0L) > 0, t != ilkTutar || acik != aciklama,
    ) {
        TutarAlani("Tutar (₺)", t) { t = it }
        Alan("Açıklama (örn. 2. taksit)", acik) { acik = it }
        TarihSec("Gün", LocalDate.ofEpochDay(gun)) { gun = it.toEpochDay() }
    }
}

/** Günü değişmeyen kaydın saati de değişmez; başka güne alınan kayıt o günün öğlenine yazılır. */
private fun gununAni(gun: LocalDate, eski: Long): Long = if (gunu(eski) == gun) eski else gun.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

// ---------- Dosya seçimi ----------

/** Açık dosyalardan birini seçtirir. */
@Composable
fun DosyaSecPenceresi(dosyalar: List<Dosya>, kapat: () -> Unit, sec: (Dosya) -> Unit) {
    var ara by rememberSaveable { mutableStateOf("") }
    val liste = remember(dosyalar, ara) { dosyaSirala(dosyalar, ara, DosyaSuzgec.ACIK, DosyaSira.YENI, emptyMap(), emptyMap()) }
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text("Hangi dosya?") },
        text = {
            Column {
                if (dosyalar.size > 5) AramaKutusu(ara, "Müvekkil, esas no") { ara = it }
                if (liste.isEmpty()) Text("Açık dosya yok.", Modifier.padding(vertical = 12.dp))
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(liste, key = { it.id }) { d ->
                        Kutu(Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 2.dp), kose = 14.dp, tikla = { sec(d) }) {
                            Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
                                Text(d.muvekkil, fontWeight = FontWeight.SemiBold)
                                val alt = listOf(d.mahkeme, d.esas).filter { it.isNotBlank() }.joinToString(" · ")
                                if (alt.isNotEmpty()) Text(alt, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(kapat) { Text("Vazgeç") } },
    )
}

// ---------- Telefonun öteki uygulamaları ----------

fun uygulamaAc(ctx: Context, i: Intent, yoksa: String) {
    try { ctx.startActivity(i) } catch (_: ActivityNotFoundException) { Toast.makeText(ctx, yoksa, Toast.LENGTH_LONG).show() }
}

private fun takvimNiyeti(ctx: Context, baslik: String, bas: Long, bit: Long, butunGun: Boolean, yer: String, aciklama: String) = uygulamaAc(
    ctx,
    Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, bas).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, bit).putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, butunGun)
        .putExtra(CalendarContract.Events.TITLE, baslik).putExtra(CalendarContract.Events.EVENT_LOCATION, yer).putExtra(CalendarContract.Events.DESCRIPTION, aciklama),
    "Telefonda takvim uygulaması bulunamadı",
)

/** Takvim uygulamasını dolu bir etkinlikle açar; kaydetmek kullanıcıya kalır, takvim izni gerekmez. */
fun takvimeEkle(ctx: Context, baslik: String, an: LocalDateTime, yer: String, aciklama: String) {
    val b = an.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    takvimNiyeti(ctx, baslik, b, b + 3_600_000, false, yer, aciklama)
}

/** Bütün günü kaplayan etkinliğin saatleri takvimde UTC sayılır. */
fun takvimeEkle(ctx: Context, baslik: String, gun: LocalDate, yer: String, aciklama: String) {
    val b = gun.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    takvimNiyeti(ctx, baslik, b, b + 86_400_000, true, yer, aciklama)
}

fun telefonAra(ctx: Context, no: String) = uygulamaAc(ctx, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", no, null)), "Arama uygulaması bulunamadı")
fun whatsappYaz(ctx: Context, no: String) = uygulamaAc(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$no")), "WhatsApp açılamadı")
fun epostaYaz(ctx: Context, adres: String) = uygulamaAc(ctx, Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", adres, null)), "E-posta uygulaması bulunamadı")
