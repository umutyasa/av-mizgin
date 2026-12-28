package com.umutyasa.avmizgin

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale

// Tarih ve saat seçimi. Tarih ya da saat soran her ekran bunları kullanır.

@Composable
private fun SecimDugmesi(ikon: ImageVector, yazi: String, mod: Modifier, tikla: () -> Unit) {
    OutlinedButton(tikla, mod.heightIn(min = 48.dp)) { Icon(ikon, null); Spacer(Modifier.width(8.dp)); Text(yazi) }
}

@Composable
fun TarihSec(etiket: String, gun: LocalDate, mod: Modifier = Modifier.fillMaxWidth(), degis: (LocalDate) -> Unit) {
    var ac by rememberSaveable { mutableStateOf(false) }
    SecimDugmesi(Icons.Rounded.Event, "$etiket: ${tarihYaz(gun).substringBefore(",")}", mod) { ac = true }
    if (ac) TarihDialog(gun, { ac = false }) { degis(it); ac = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TarihDialog(gun: LocalDate, kapat: () -> Unit, sec: (LocalDate) -> Unit) {
    val st = rememberDatePickerState(initialSelectedDateMillis = gun.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = kapat,
        confirmButton = {
            TextButton({ st.selectedDateMillis?.let { sec(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: kapat() }) { Text("Tamam") }
        },
        dismissButton = { TextButton(kapat) { Text("Vazgeç") } },
    ) { DatePicker(st) }
}

fun saatYaz(s: LocalTime): String = String.format(Locale.ROOT, "%02d.%02d", s.hour, s.minute)

@Composable
fun SaatSec(etiket: String, saat: LocalTime, mod: Modifier = Modifier.fillMaxWidth(), degis: (LocalTime) -> Unit) {
    var ac by rememberSaveable { mutableStateOf(false) }
    SecimDugmesi(Icons.Rounded.Schedule, "$etiket: ${saatYaz(saat)}", mod) { ac = true }
    if (ac) SaatDialog(saat, { ac = false }) { degis(it); ac = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaatDialog(saat: LocalTime, kapat: () -> Unit, sec: (LocalTime) -> Unit) {
    val st = rememberTimePickerState(saat.hour, saat.minute, is24Hour = true)
    // Kadran küçük ya da yatay ekrana sığmaz; orada saat ve dakika kutuyla girilir.
    val ekran = LocalConfiguration.current
    val kadran = ekran.screenHeightDp >= 560 && ekran.screenWidthDp >= 340
    YaziPenceresi("Saat", kapat, "Tamam", { sec(LocalTime.of(st.hour, st.minute)) }) { if (kadran) TimePicker(st) else TimeInput(st) }
}
