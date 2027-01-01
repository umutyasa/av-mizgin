package com.umutyasa.avmizgin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Dilekçeye kanun maddesi ve kayıtlı karar ekleme.

/** "TBK m.49": dilekçede anılışı. */
fun maddeKunyesi(m: Madde): String = "${kanunBul(m.kanunKodu)?.kisa ?: m.kanunAdi} m.${m.maddeNo}"
fun maddeAlintisi(m: Madde): String = maddeKunyesi(m) + (if (m.baslik.isBlank()) "" else " (${m.baslik.trim()})") + ":\n“" + isaretsiz(m.metin).trim() + "”\n"

/** "Yargıtay 12. Hukuk Dairesi'nin 05.02.2025 tarihli, 2024/1 E., 2025/2 K. sayılı kararı" */
fun kararKunyesi(k: KararKayit): String {
    val d = k.daire.trim()
    val ek = when { d.endsWith("Dairesi") -> "'nin"; d.endsWith("Kurulu") -> "'nun"; else -> "" }
    val sayi = listOf(if (k.esas.isBlank()) "" else "${k.esas} E.", if (k.karar.isBlank()) "" else "${k.karar} K.").filter { it.isNotEmpty() }.joinToString(", ")
    return "Yargıtay $d$ek " + (if (k.tarih.isBlank()) "" else "${k.tarih} tarihli, ") + (if (sayi.isEmpty()) "kararı" else "$sayi sayılı kararı")
}

/** Metne hiç dokunulmadan eklenen kaynağın yeri: açıklamaların ilk satırının başı; öyle bir satır yoksa metnin sonu. */
fun ilkEkYeri(metin: String): Int = Regex("AÇIKLAMALAR\\s*:\\s*\\n1\\. ").find(metin)?.let { it.range.last + 1 } ?: metin.length

/** [ek]i [yer]e koyar, bitişik yazı kalmasın diye gereken boşlukları ekler. @return yeni metin ve imlecin yeri */
fun araya(metin: String, yer: Int, ek: String): Pair<String, Int> {
    val once = metin.substring(0, yer)
    val sonra = metin.substring(yer)
    val bas = if (once.isEmpty() || once.last().isWhitespace() || once.last() in "(“\"") "" else " "
    // Tek nokta cümle sonudur, art arda noktalar doldurulacak boşluktur.
    val son = if (ek.endsWith("\n") || sonra.isEmpty() || sonra[0].isWhitespace() || sonra[0] in ",;:)”\"" || sonra[0] == '.' && !sonra.startsWith("..")) "" else " "
    return once + bas + ek + son + sonra to (once + bas + ek + son).length
}

@Composable
fun KaynakEklePenceresi(vm: VM, kapat: () -> Unit, ekle: (String) -> Unit) {
    var karar by rememberSaveable { mutableStateOf(false) }
    var kod by rememberSaveable { mutableStateOf("HMK") }
    var no by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var madde by remember { mutableStateOf<Madde?>(null) }
    LaunchedEffect(kod, no) { madde = if (no.isBlank()) null else vm.maddeBul(kod, no.trim()) }
    val kararlar = vm.kayitlar.collectAsState().value
    val soluk = MaterialTheme.colorScheme.onSurfaceVariant
    AlertDialog(
        onDismissRequest = kapat,
        title = { Text("Dilekçeye ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!karar, { karar = false }, { Text("Kanun maddesi") })
                    FilterChip(karar, { karar = true }, { Text("Kayıtlı karar") })
                }
                if (!karar) {
                    Box {
                        OutlinedButton({ menu = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(kanunBul(kod)?.ad ?: kod, Modifier.weight(1f)); Icon(Icons.Rounded.ExpandMore, null) }
                        DropdownMenu(menu, { menu = false }) { GRUPLAR.flatMap { it.kanunlar }.forEach { k -> DropdownMenuItem({ Text(k.ad) }, { kod = k.kod; menu = false }) } }
                    }
                    OutlinedTextField(no, { no = it }, Modifier.fillMaxWidth(), label = { Text("Madde no") }, singleLine = true)
                    val m = madde
                    if (m == null) { if (no.isNotBlank()) Text("Bu kanunda böyle bir madde yok.", fontSize = 13.sp, color = soluk) }
                    else {
                        Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                            Text("Madde ${m.maddeNo}" + if (m.baslik.isBlank()) "" else " · ${m.baslik}", fontWeight = FontWeight.SemiBold)
                            Text(isaretsiz(m.metin), fontSize = 13.sp, lineHeight = 18.sp, color = soluk)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ ekle(maddeKunyesi(m)) }) { Text("Yalnız numarası") }
                            OutlinedButton({ ekle(maddeAlintisi(m)) }) { Text("Metniyle") }
                        }
                    }
                } else if (kararlar.isEmpty()) Text("Kayıtlı karar yok. İçtihat sekmesinde açtığınız kararı kaydedince burada görünür.", color = soluk)
                else LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(kararlar, key = { it.id }) { k ->
                        Kutu(Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 2.dp), kose = 14.dp, tikla = { ekle(kararKunyesi(k)) }) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text("${k.esas} E. · ${k.karar} K.", fontWeight = FontWeight.SemiBold)
                                Text(listOf(k.daire, k.tarih).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 12.sp, color = soluk)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(kapat) { Text("Kapat") } },
    )
}
