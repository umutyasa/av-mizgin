package com.umutyasa.avmizgin

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

class VM(app: Application) : AndroidViewModel(app) {
    private val dao = AppDb.get(app).dao()
    var sonuc by mutableStateOf<List<Madde>>(emptyList())
    var hata by mutableStateOf<String?>(null)

    init {
        viewModelScope.launch {
            runCatching { ilkYukleme(app, dao) }.onFailure { hata = "Veri yüklenemedi" }
        }
    }

    fun ara(s: String) = viewModelScope.launch {
        val q = s.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            .joinToString(" ") { it.replace("\"", "") + "*" }
        sonuc = if (q.isEmpty()) emptyList()
        else runCatching { dao.ara(q) }.getOrElse { hata = "Arama hatası"; emptyList() }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Ekran() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Ekran(vm: VM = viewModel()) {
    var q by remember { mutableStateOf("") }
    var secili by remember { mutableStateOf<Madde?>(null) }
    Scaffold(topBar = { TopAppBar(title = { Text("Av.Mizgin") }) }) { p ->
        Column(Modifier.padding(p).padding(12.dp)) {
            val s = secili
            if (s != null) {
                TextButton(onClick = { secili = null }) { Text("← Geri") }
                Text("${s.kanunAdi} m.${s.maddeNo}", style = MaterialTheme.typography.titleMedium)
                if (s.baslik.isNotBlank()) Text(s.baslik, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Text(s.metin)
            } else {
                OutlinedTextField(
                    value = q, onValueChange = { q = it; vm.ara(it) },
                    label = { Text("Madde, kelime ara") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                vm.hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                LazyColumn {
                    items(vm.sonuc) { m ->
                        ListItem(
                            headlineContent = { Text("${m.kanunAdi} m.${m.maddeNo}") },
                            supportingContent = { Text(m.metin, maxLines = 2) },
                            modifier = Modifier.clickable { secili = m },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
