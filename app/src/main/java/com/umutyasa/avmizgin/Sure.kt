package com.umutyasa.avmizgin

import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// ---------- Mantık ----------

const val GUN = 0
const val HAFTA = 1
const val AY = 2
const val YIL = 3
val BIRIM_AD = listOf("gün", "hafta", "ay", "yıl")

data class Onayar(val ad: String, val birim: Int, val n: Int, val kod: String, val no: String, val adli: Boolean)

val SURE_GRUPLARI: List<Triple<String, String, List<Onayar>>> = listOf(
    Triple("📜", "Hukuk (HMK)", listOf(
        Onayar("İstinaf başvurusu", HAFTA, 2, "HMK", "345", true),
        Onayar("Temyiz başvurusu", HAFTA, 2, "HMK", "361", true),
        Onayar("Cevap dilekçesi", HAFTA, 2, "HMK", "127", true),
        Onayar("İstinafa cevap", HAFTA, 2, "HMK", "348", true),
    )),
    Triple("⚖️", "Ceza (CMK)", listOf(
        Onayar("İstinaf başvurusu", HAFTA, 2, "CMK", "273", false),
        Onayar("Temyiz başvurusu", HAFTA, 2, "CMK", "291", false),
        Onayar("Karara itiraz", HAFTA, 2, "CMK", "268", false),
    )),
    Triple("🏛️", "İdare (İYUK)", listOf(
        Onayar("Dava açma (idare mahkemesi)", GUN, 60, "IYUK", "7", true),
        Onayar("Dava açma (vergi mahkemesi)", GUN, 30, "IYUK", "7", true),
    )),
    Triple("💰", "İcra (İİK)", listOf(
        Onayar("Ödeme emrine itiraz", GUN, 7, "IIK", "62", false),
        Onayar("İcra mahkemesine şikayet", GUN, 7, "IIK", "16", false),
        Onayar("Cetvele itiraz", GUN, 7, "IIK", "142", false),
        Onayar("İtirazın iptali davası", YIL, 1, "IIK", "67", false),
        Onayar("İtirazın kaldırılması", AY, 6, "IIK", "68", false),
    )),
)
val ONAYARLAR: List<Onayar> = SURE_GRUPLARI.flatMap { it.third }

private val SABIT_TATIL = mapOf(
    (1 to 1) to "Yılbaşı", (4 to 23) to "23 Nisan", (5 to 1) to "1 Mayıs",
    (5 to 19) to "19 Mayıs", (7 to 15) to "15 Temmuz", (8 to 30) to "30 Ağustos",
    (10 to 29) to "29 Ekim",
)

private fun gunler(ad: String, ilk: LocalDate, adet: Int) =
    (0 until adet).associate { ilk.plusDays(it.toLong()) to ad }

// Diyanet takvimine göre (2025-2027); 2028 tarihleri tahminidir.
private val DINI_TATIL: Map<LocalDate, String> =
    gunler("Ramazan Bayramı", LocalDate.of(2025, 3, 30), 3) +
    gunler("Kurban Bayramı", LocalDate.of(2025, 6, 6), 4) +
    gunler("Ramazan Bayramı", LocalDate.of(2026, 3, 20), 3) +
    gunler("Kurban Bayramı", LocalDate.of(2026, 5, 27), 4) +
    gunler("Ramazan Bayramı", LocalDate.of(2027, 3, 9), 3) +
    gunler("Kurban Bayramı", LocalDate.of(2027, 5, 16), 4) +
    gunler("Ramazan Bayramı", LocalDate.of(2028, 2, 27), 3) +
    gunler("Kurban Bayramı", LocalDate.of(2028, 5, 5), 4)

const val SON_BILINEN_YIL = 2027

private val TR = Locale("tr", "TR")
private val TARIH_FMT = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", TR)

fun tarihYaz(d: LocalDate): String = d.format(TARIH_FMT)

fun tatilAdi(d: LocalDate): String? =
    SABIT_TATIL[d.monthValue to d.dayOfMonth] ?: DINI_TATIL[d]
    ?: when (d.dayOfWeek) {
        DayOfWeek.SATURDAY -> "Cumartesi"
        DayOfWeek.SUNDAY -> "Pazar"
        else -> null
    }

fun adliTatilde(d: LocalDate): Boolean {
    val bas = LocalDate.of(d.year, 7, 20)
    val bit = LocalDate.of(d.year, 8, 31)
    return !d.isBefore(bas) && !d.isAfter(bit)
}

data class SureSonuc(val son: LocalDate, val adimlar: List<String>, val uyari: String?)

fun sureHesapla(teblig: LocalDate, birim: Int, n: Int, adli: Boolean, kaynak: String): SureSonuc {
    val adimlar = mutableListOf("Tebliğ/öğrenme: ${tarihYaz(teblig)} (tebliğ günü hesaba katılmaz)")
    var d = when (birim) {
        GUN -> teblig.plusDays(n.toLong())
        HAFTA -> teblig.plusWeeks(n.toLong())
        AY -> teblig.plusMonths(n.toLong())
        else -> teblig.plusYears(n.toLong())
    }
    adimlar += "$n ${BIRIM_AD[birim]} sonra: ${tarihYaz(d)}${if (kaynak.isNotEmpty()) " ($kaynak)" else ""}"
    var tur = 0
    while (tur++ < 20) {
        if (adli && adliTatilde(d)) {
            val yeni = LocalDate.of(d.year, 8, 31).plusDays(7)
            adimlar += "Adli tatile denk geliyor → adli tatil bitiminden itibaren 1 hafta uzar: ${tarihYaz(yeni)} (HMK 104)"
            d = yeni
            continue
        }
        val t = tatilAdi(d)
        if (t != null) {
            val yeni = d.plusDays(1)
            adimlar += "$t (tatil) → ertesi güne kayar: ${tarihYaz(yeni)} (HMK 93 / CMK 39 / İYUK 8)"
            d = yeni
            continue
        }
        break
    }
    val uyari = if (d.year > SON_BILINEN_YIL || (d.year == SON_BILINEN_YIL + 1))
        "Dini bayram tarihleri ${SON_BILINEN_YIL + 1} için tahminidir, sonrası için tanımlı değildir. Tatil kontrolünü ayrıca yapın."
    else null
    return SureSonuc(d, adimlar, uyari)
}

// ---------- Hatırlatma ----------

object Hatirlatma {
    const val KANAL = "sure"
    private const val PREF = "hatirlatma"

    private fun kur(ctx: Context, ms: Long, metin: String, tarih: String, kod: Int) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(ctx, HatirlatAlici::class.java).putExtra("metin", metin).putExtra("tarih", tarih)
        val pi = PendingIntent.getBroadcast(ctx, kod, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
    }

    fun planla(ctx: Context, son: LocalDate, baslik: String, tur: String = "son gün"): String {
        val z = ZoneId.systemDefault()
        val simdi = LocalDateTime.now()
        var an = son.minusDays(1).atTime(9, 0)
        var metin = "Yarın $tur: $baslik"
        if (!an.isAfter(simdi)) {
            an = son.atTime(9, 0)
            metin = "Bugün $tur: $baslik"
        }
        if (!an.isAfter(simdi)) return "Süre çok yakın ya da geçmiş, hatırlatma kurulamadı"
        val ms = an.atZone(z).toInstant().toEpochMilli()
        val kod = son.toEpochDay().toInt() * 31 + baslik.hashCode()
        kur(ctx, ms, metin, tarihYaz(son), kod)
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val kayit = (p.getStringSet("liste", emptySet()) ?: emptySet()).filter { (it.split("\u0001")[0].toLongOrNull() ?: 0) > System.currentTimeMillis() }.toMutableSet()
        kayit += listOf(ms, kod, metin, tarihYaz(son)).joinToString("\u0001")
        p.edit().putStringSet("liste", kayit).apply()
        return "Hatırlatma kuruldu: ${an.dayOfMonth}.${an.monthValue}.${an.year} 09:00"
    }

    // Telefon yeniden başladığında kayıtlı hatırlatmaları tekrar kurar.
    fun yenidenKur(ctx: Context) {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val simdi = System.currentTimeMillis()
        val kalan = mutableSetOf<String>()
        for (k in p.getStringSet("liste", emptySet()) ?: emptySet()) {
            val a = k.split("\u0001")
            if (a.size < 4) continue
            val ms = a[0].toLongOrNull() ?: continue
            if (ms <= simdi) continue
            kur(ctx, ms, a[2], a[3], a[1].toIntOrNull() ?: continue)
            kalan += k
        }
        p.edit().putStringSet("liste", kalan).apply()
    }
}

class BootAlici : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        Hatirlatma.yenidenKur(ctx)
        // Güncellemeden sonra uygulama açılmasa da ileti kurulur.
        val sonuc = goAsync()
        CoroutineScope(Dispatchers.Main).launch { try { Ozel.basla(ctx); Ozel.bildir(ctx) } finally { sonuc.finish() } }
    }
}

class HatirlatAlici : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(Hatirlatma.KANAL, "Süre hatırlatmaları", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val ac = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, Hatirlatma.KANAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(intent.getStringExtra("metin") ?: "Süre hatırlatma")
            .setContentText("Tarih: ${intent.getStringExtra("tarih") ?: ""}")
            .setContentIntent(ac).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH).build()
        try { nm.notify(System.currentTimeMillis().toInt(), n) } catch (_: SecurityException) {}
    }
}

// ---------- Ekran ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SureEkrani(vm: VM) {
    val ctx = LocalContext.current
    var gun by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var sec by rememberSaveable { mutableIntStateOf(0) }
    var ozN by rememberSaveable { mutableStateOf("15") }
    var ozB by rememberSaveable { mutableIntStateOf(GUN) }
    var adli by rememberSaveable(sec) { mutableStateOf(ONAYARLAR.getOrNull(sec)?.adli ?: false) }
    var takvim by remember { mutableStateOf(false) }
    var bekleyen by remember { mutableStateOf<Pair<LocalDate, String>?>(null) }

    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        bekleyen?.let { (d, b) -> Toast.makeText(ctx, Hatirlatma.planla(ctx, d, b), Toast.LENGTH_LONG).show() }
        bekleyen = null
    }

    val teblig = LocalDate.ofEpochDay(gun)
    val ozel = sec >= ONAYARLAR.size
    val o = ONAYARLAR.getOrNull(sec)
    val n = if (ozel) ozN.toIntOrNull()?.takeIf { it in 1..999 } else o?.n
    val birim = if (ozel) ozB else (o?.birim ?: GUN)
    val kaynak = o?.let { "${it.kod.replace("IIK", "İİK").replace("IYUK", "İYUK")} m.${it.no}" } ?: ""
    val sonuc = n?.let { sureHesapla(teblig, birim, it, adli, if (ozel) "" else kaynak) }
    val baslik = if (ozel) "Özel süre" else (o?.ad ?: "")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Lacivert, Color(0xFF22345F))))
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Column {
                Text("Süre Hesaplama", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                Spacer(Modifier.height(4.dp))
                Text("Tatil ve adli tatil dikkate alınır", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            }
        }

        Text("📅 Tebliğ / öğrenme tarihi", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
            fontWeight = FontWeight.SemiBold, color = Altin)
        OutlinedCard(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable { takvim = true },
            shape = RoundedCornerShape(14.dp),
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Event, null, tint = Altin)
                Spacer(Modifier.width(10.dp))
                Text(tarihYaz(teblig), fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }

        SURE_GRUPLARI.forEach { (emoji, ad, liste) ->
            Text("$emoji $ad", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
                fontWeight = FontWeight.SemiBold, color = Altin)
            liste.forEach { x ->
                val i = ONAYARLAR.indexOf(x)
                SureSatir(x.ad, "${x.n} ${BIRIM_AD[x.birim]}", sec == i) { sec = i }
            }
        }
        Text("✏️ Diğer", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
            fontWeight = FontWeight.SemiBold, color = Altin)
        SureSatir("Özel süre", "kendin gir", sec == ONAYARLAR.size) { sec = ONAYARLAR.size }
        if (ozel) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    ozN, { ozN = it.filter(Char::isDigit).take(3) },
                    Modifier.width(90.dp), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                BIRIM_AD.forEachIndexed { i, b ->
                    FilterChip(ozB == i, { ozB = i }, { Text(b) })
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Adli tatil uzatması uygula", fontWeight = FontWeight.Medium)
                Text("20 Temmuz–31 Ağustos (HMK 104, İYUK 8)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(adli, { adli = it })
        }

        if (sonuc != null) {
            val kalan = ChronoUnit.DAYS.between(LocalDate.now(), sonuc.son)
            Card(
                Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Lacivert),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("SON GÜN", color = Altin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(tarihYaz(sonuc.son), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            kalan > 0 -> "$kalan gün kaldı"
                            kalan == 0L -> "Bugün son gün!"
                            else -> "Süre ${-kalan} gün önce doldu"
                        },
                        color = if (kalan in 0..3) Color(0xFFFFB4A9) else Color.White.copy(alpha = 0.85f),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text("Mesai saati bitimine kadar", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    Spacer(Modifier.height(12.dp))
                    sonuc.adimlar.forEach {
                        Text("• $it", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                    sonuc.uyari?.let {
                        Spacer(Modifier.height(8.dp))
                        Text("⚠️ $it", color = Color(0xFFFFD27A), fontSize = 12.sp)
                    }
                }
            }
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            bekleyen = sonuc.son to baslik
                            izin.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            Toast.makeText(ctx, Hatirlatma.planla(ctx, sonuc.son, baslik), Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Altin, contentColor = Lacivert),
                ) {
                    Icon(Icons.Filled.Notifications, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hatırlat")
                }
                if (o != null) OutlinedButton(onClick = { vm.maddeAc(o.kod, o.no) }) { Text("Maddeyi aç") }
            }
        } else {
            Text("Geçerli bir süre girin.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
        }

        Text(
            "Bu hesaplama yardımcı araçtır; resmî tatil, tebliğ şekli ve özel kanun hükümleri sonucu değiştirebilir. Önemli süreleri mutlaka ayrıca doğrulayın.",
            Modifier.padding(16.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
    }

    if (takvim) {
        val st = rememberDatePickerState(
            initialSelectedDateMillis = teblig.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { takvim = false },
            confirmButton = {
                TextButton({
                    st.selectedDateMillis?.let {
                        gun = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    takvim = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton({ takvim = false }) { Text("Vazgeç") } },
        ) { DatePicker(st) }
    }
}

@Composable
private fun SureSatir(ad: String, sure: String, secili: Boolean, tikla: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = tikla),
        shape = RoundedCornerShape(12.dp),
        color = if (secili) Altin.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (secili) 1.5.dp else 0.dp, if (secili) Altin else Color.Transparent),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(secili, onClick = tikla)
            Text(ad, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(sure, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
    }
}
