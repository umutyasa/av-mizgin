package com.umutyasa.avmizgin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** @param tarih mevzuat.gov.tr'deki PDF'in tarihi  @param son metne işlenen son değişikliğin kabul tarihi  @param kanun o değişikliğin kanun numarası */
data class MetinBilgi(val tarih: String, val son: String, val kanun: String)

/** Kanun koduna göre; kanun dosyası açılınca dolar ([KanunDb]). */
var METIN_BILGI: Map<String, MetinBilgi> by mutableStateOf(emptyMap())
