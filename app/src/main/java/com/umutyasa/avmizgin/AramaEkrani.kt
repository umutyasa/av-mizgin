package com.umutyasa.avmizgin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AramaKutusu(deger: String, ipucu: String, onay: () -> Unit = {}, degisti: (String) -> Unit) {
    val klavye = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { klavye?.hide(); onay() }),
        value = deger, onValueChange = degisti, singleLine = true,
        placeholder = { Text(ipucu) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = if (deger.isNotEmpty()) ({
            IconButton(onClick = { degisti("") }) { Icon(Icons.Rounded.Close, "Temizle") }
        }) else null,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

// ---------- Arama ve favoriler ----------

@Composable
fun KanunEtiketi(kod: String) {
    val renk = grupRengi(kod).okunur()
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(renk.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(kanunBul(kod)?.kisa ?: kod, color = renk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AramaEkrani(vm: VM) {
    Column(Modifier.fillMaxSize()) {
        UstBar("Ara", "Tüm kanunlarda madde ve kelime")
        AramaKutusu(vm.aramaMetni, "Madde, konu veya kanun arayın", { vm.aramaSakla() }) { vm.ara(it) }
        if (!vm.indeksHazir && vm.hata == null) Text("Arama hazırlanıyor…", Modifier.padding(horizontal = 20.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        vm.oneri?.let { o ->
            Row(Modifier.fillMaxWidth().clickable { vm.ara(o) }.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text("Bunu mu demek istediniz: ", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(o, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (vm.ilgili.isNotEmpty()) Text(
            "İlgili terimler: " + vm.ilgili.joinToString(", "), Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when {
            vm.aramaMetni.isBlank() -> AramaOnerileri(vm)
            vm.sonuc.isEmpty() && vm.bulunanKanunlar.isEmpty() -> if (vm.indeksHazir) BosDurum(R.drawable.b_buyutec, "Sonuç bulunamadı", "Farklı bir kelime deneyin.")
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(vm.bulunanKanunlar) { k ->
                    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { vm.aramaSakla(); vm.kanunAc(k.kod) }) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            EmojiResmi(k.emoji, 30.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(k.ad, fontWeight = FontWeight.SemiBold)
                                Text("Kanun No. ${k.no} · Kanunu aç", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                items(vm.sonuc) { m ->
                    Kutu(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), tikla = { vm.aramaSakla(); vm.maddeAc(m.kanunKodu, m.maddeNo, true) }) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                KanunEtiketi(m.kanunKodu)
                                Spacer(Modifier.width(8.dp))
                                Text(maddeEtiket(m.maddeNo), fontWeight = FontWeight.SemiBold)
                            }
                            if (m.baslik.isNotBlank()) Text(vurgula(m.baslik, vm.vurgu), Modifier.padding(top = 4.dp), fontWeight = FontWeight.Medium)
                            Text(
                                vurgula(parca(remember(m) { isaretsiz(m.metin) }, vm.vurgu), vm.vurgu), Modifier.padding(top = 4.dp), fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AramaOnerileri(vm: VM) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        if (vm.sonAramalar.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { BolumBasligi("🕘 Son aramalar", Altin) }
                TextButton(onClick = { vm.aramalariTemizle() }, modifier = Modifier.padding(end = 8.dp, top = 12.dp)) { Text("Temizle", fontSize = 13.sp) }
            }
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                vm.sonAramalar.forEach { a -> EmojiCipi("🕘", a) { vm.ara(a) } }
            }
        }
        BolumBasligi("📚 Sık arananlar", Altin)
        FlowRow(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "⚖️" to "kasten öldürme", "🔢" to "tck 81", "💼" to "kıdem tazminatı", "📄" to "boşanma",
                "🏠" to "kira artışı", "⏳" to "zamanaşımı", "🔒" to "haciz", "👷" to "işe iade",
            ).forEach { (e, q) -> EmojiCipi(e, q.replace("tck", "TCK").bas()) { vm.ara(q) } }
        }
        BolumBasligi("ℹ️ Kullanım ipuçları", Altin)
        listOf(
            "🔢 Kanun adı veya kısaltmasıyla madde numarası yazarak doğrudan maddeye gidebilirsiniz (örn. TCK 81, borçlar kanunu 49).",
            "📚 Kanun adıyla birlikte konu yazarsanız yalnız o kanunda aranır (örn. TBK ayıp).",
            "📌 Tırnak içinde yazılan ifade birebir aranır (örn. \"evlilik birliği\").",
            "🗣️ Günlük dille yazılan ifadeler ilgili maddelerle eşleştirilir (örn. cinayet, kefil).",
            "✍️ Yazım hatası olsa dahi arama en yakın sonuçları ve önerileri getirir.",
            "🟨 Bulunan ifadeler metin içinde sarı renkle işaretlenir.",
        ).forEach {
            Text(it, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
