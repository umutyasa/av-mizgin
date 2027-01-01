package com.umutyasa.avmizgin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- Ana ekran ----------

@Composable
fun AnaEkran(vm: VM) {
    val yer = rememberLazyListState()
    LaunchedEffect(vm.basaDon) { if (vm.basaDon) { yer.scrollToItem(0); vm.basaDon = false } }
    LazyColumn(Modifier.fillMaxSize(), yer, contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Box {
                Box(Modifier.padding(bottom = 27.dp)) {
                    SayfaBasligi("Av.Mizgin", "Mevzuat ve içtihat, cebinizde", buyuk = true, altBosluk = if (buyukYazi()) 40.dp else 24.dp) {
                        IconButton(onClick = { vm.ayarGoster = true }) { Icon(Icons.Rounded.Settings, "Ayarlar", tint = Color.White) }
                    }
                }
                Kutu(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp), kose = 18.dp, tikla = { vm.sekmeSec(Sekme.ARA) }) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = AltinYazi)
                        Spacer(Modifier.width(10.dp))
                        Text("Madde veya kelime ara (örn. tck 81)", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (vm.guncel != null) item { GuncellemeKarti(vm) }
        if (vm.bildirimSor) item { BildirimSorKarti(vm) }
        if (vm.otoYedek.sorunlu(System.currentTimeMillis())) item {
            UyariKarti("Otomatik yedek alınamıyor", vm.otoYedek.hata ?: "", Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), "Ayarları aç") { vm.ayarGoster = true }
        }
        Ozel.bekleyen?.let { i -> item { val ctx = LocalContext.current; OzelKarti(i) { Ozel.ac(ctx) } } }
        vm.hata?.let { item { UyariKarti("Kanunlar açılamadı", it, Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), "Tekrar dene") { vm.veriYukle() } } }
        vm.otoGelen?.let { ozet ->
            item {
                UyariKarti(
                    "Kayıtlarınız geri geldi", "Google yedeğinden eklendi: $ozet. Bu yedekte belgeler yoktur; parolalı yedeğiniz varsa Ayarlar'dan geri yükleyin.",
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), "Tamam", uyari = false,
                ) { vm.otoGelen = null }
            }
        }
        item { EskiHatirlatmaUyarisi(vm) }
        item {
            val favori = vm.favoriler.collectAsState().value.size + vm.kayitlar.collectAsState().value.size
            YanYana(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                { Kisayol("⭐", "Favorilerim", "$favori kayıt", it) { vm.sekmeSec(Sekme.FAVORI) } },
                { Kisayol("📝", "Dilekçe yaz", "Hazır şablonlar", it) { vm.dilekceYaz() } },
            )
        }
        if (vm.gunlukAcik) item { GunlukKart { vm.gunlukKapat() } }
        if (vm.son.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { BolumBasligi("🕘 Son bakılanlar", Altin) }
                    TextButton(onClick = { vm.sonTemizle() }, modifier = Modifier.padding(end = 8.dp, top = 12.dp)) { Text("Temizle", fontSize = 13.sp) }
                }
            }
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    vm.son.forEach { a ->
                        val (kod, no) = a.split("|", limit = 2)
                        val etiket = (kanunBul(kod)?.kisa ?: kod) + " " + maddeAnilis(no)
                        EmojiCipi(kanunBul(kod)?.emoji ?: "📄", etiket) { vm.maddeAc(kod, no) }
                    }
                }
            }
        }
        if (!vm.hazir && vm.hata == null) item {
            Column(Modifier.padding(16.dp)) {
                Text("Mevzuat hazırlanıyor…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        GRUPLAR.forEach { g ->
            item { BolumBasligi("${g.emoji} ${g.baslik}", g.renk) }
            items(g.kanunlar) { k -> KanunKart(k, g.renk, vm.dizin[k.kod]?.nolar?.size) { vm.kanunAc(k.kod) } }
        }
        item { BolumBasligi("📚 İçtihat", Altin) }
        item {
            Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { vm.sekmeSec(Sekme.ICTIHAT) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    EmojiKutu("⚖️", Altin)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Yargıtay kararları", fontWeight = FontWeight.SemiBold)
                        Text("Daire ve yıla göre canlı arama", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Kisayol(emoji: String, ad: String, alt: String, mod: Modifier, tikla: () -> Unit) {
    Kutu(mod, tikla = tikla) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            EmojiResmi(emoji, 26.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(ad, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(alt, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun KanunKart(k: Kanun, renk: Color, sayi: Int?, tikla: () -> Unit) {
    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = tikla) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            EmojiKutu(k.emoji, renk)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(k.ad, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "Kanun No. ${k.no}" + (sayi?.let { " · $it madde" } ?: ""),
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun GuncellemeKarti(vm: VM) {
    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), renk = MaterialTheme.colorScheme.primaryContainer, kenar = AltinYazi.copy(alpha = 0.5f)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SystemUpdate, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(12.dp))
                Text(vm.durum ?: "Yeni sürüm var", Modifier.weight(1f), color = MaterialTheme.colorScheme.onPrimaryContainer)
                Button(onClick = { vm.guncelle() }, enabled = vm.durum?.startsWith("İndiriliyor") != true) { Text("Güncelle") }
            }
            val notlar = vm.guncel?.notlar.orEmpty()
            if (notlar.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Neler değişti", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(notlar, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 12, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

/** Android 13 ve üstünde bildirim izni kendiliğinden gelmez; nedeni söylenip bir kez sorulur. */
@Composable
private fun BildirimSorKarti(vm: VM) {
    val izinIste = bildirimIzni { vm.bildirimSoruldu(true) }
    val r = MaterialTheme.colorScheme
    Kutu(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text("🔔 Yeni sürüm çıkınca haber verelim mi?", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("Günde bir kez bakılır, yalnız yeni sürüm varsa bildirim gelir.", fontSize = 13.sp, color = r.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TextButton({ izinIste() }, contentPadding = PaddingValues(0.dp)) { Text("Haber ver") }
                TextButton({ vm.bildirimSoruldu(false) }, contentPadding = PaddingValues(0.dp)) { Text("İstemiyorum") }
            }
        }
    }
}

/** Eski süre kurallarıyla kurulmuş hatırlatma durdukça ana ekranda görünür: tarihi yanlış olabilir. */
@Composable
private fun EskiHatirlatmaUyarisi(vm: VM) {
    val ctx = LocalContext.current
    val n = remember { Hatirlatma.liste(ctx).count { it.eskiHesap } }
    if (n > 0) UyariKarti(
        "$n hatırlatma eski kurallarla kurulmuş",
        "Süre hesabı düzeltildi, bu hatırlatmaların tarihi yanlış olabilir. Hesap ekranının en altındaki listeden silip süreyi yeniden hesaplayın.",
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), "Hesap ekranını aç",
    ) { vm.sekmeSec(Sekme.HESAP) }
}

@Composable
private fun UyariKarti(baslik: String, aciklama: String, mod: Modifier, dugme: String?, uyari: Boolean = true, tikla: () -> Unit) {
    val r = MaterialTheme.colorScheme
    val yazi = if (uyari) r.onErrorContainer else r.onPrimaryContainer
    Kutu(mod.fillMaxWidth(), renk = if (uyari) r.errorContainer else r.primaryContainer, kenar = yazi.copy(alpha = 0.18f)) {
        Column(Modifier.padding(14.dp)) {
            Text("${if (uyari) "⚠️" else "✅"} $baslik", fontWeight = FontWeight.SemiBold, color = yazi)
            Spacer(Modifier.height(4.dp))
            Text(aciklama, fontSize = 13.sp, color = yazi)
            if (dugme != null) TextButton(tikla, contentPadding = PaddingValues(0.dp)) { Text(dugme) }
        }
    }
}
