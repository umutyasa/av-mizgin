package com.umutyasa.avmizgin

// tools/mevzuat_uret.py yazar, elle değiştirilmez.

/** @param tarih mevzuat.gov.tr'deki PDF'in tarihi  @param son metne işlenen son değişikliğin kabul tarihi  @param kanun o değişikliğin kanun numarası */
data class MetinBilgi(val tarih: String, val son: String, val kanun: String)

val METIN_BILGI: Map<String, MetinBilgi> = mapOf(
    "TBK" to MetinBilgi("31.07.2026", "16.07.2026", "7589"),
    "TCK" to MetinBilgi("18.08.2026", "08.08.2026", "7593"),
    "ANAYASA" to MetinBilgi("06.02.2025", "21.01.2017", "6771"),
    "TMK" to MetinBilgi("06.11.2026", "16.07.2026", "7589"),
    "HMK" to MetinBilgi("02.11.2026", "16.07.2026", "7589"),
    "CMK" to MetinBilgi("05.10.2026", "08.08.2026", "7593"),
    "ISK" to MetinBilgi("02.05.2026", "22.04.2026", "7578"),
    "IIK" to MetinBilgi("31.07.2026", "16.07.2026", "7589"),
    "TTK" to MetinBilgi("23.09.2026", "04.07.2024", "7519"),
    "TUKETICI" to MetinBilgi("01.07.2026", "24.06.2026", "7587"),
    "KVKK" to MetinBilgi("03.06.2024", "02.03.2024", "7499"),
    "IYUK" to MetinBilgi("31.07.2026", "16.07.2026", "7589"),
    "KMK" to MetinBilgi("22.05.2026", "07.05.2026", "7579"),
    "AVUKATLIK" to MetinBilgi("21.07.2026", "24.12.2025", "7571"),
    "VUK" to MetinBilgi("24.11.2026", "24.06.2026", "7587"),
    "SGK" to MetinBilgi("13.11.2026", "09.08.2026", "7594"),
    "IMK" to MetinBilgi("17.10.2025", "07.11.2024", "7531"),
    "ARABULUCULUK" to MetinBilgi("14.11.2024", "07.11.2024", "7531"),
    "INFAZ" to MetinBilgi("18.08.2026", "08.08.2026", "7593"),
    "TEBLIGAT" to MetinBilgi("03.07.2024", "12.06.2024", "7517"),
)
