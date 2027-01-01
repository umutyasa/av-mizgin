package com.umutyasa.avmizgin

// Yedeğin telefondaki kayıtlarla birleştirilmesi. Ekran ve dosya işi içermez; app/src/ortakTest altında sınanır.
// Kural: telefonda olan kayda dokunulmaz, yalnız olmayan eklenir.

/** Bir telefonun ya da yedeğin kişisel kayıtları. Alt kayıtlar dosyaya, aynı kümenin içindeki [Dosya.id] ile bağlıdır. */
data class Kayitlar(
    val dosya: List<Dosya> = emptyList(), val durusma: List<Durusma> = emptyList(), val tahsilat: List<Tahsilat> = emptyList(),
    val masraf: List<Masraf> = emptyList(), val belge: List<Belge> = emptyList(), val karar: List<KararKayit> = emptyList(),
    val not: List<MaddeNot> = emptyList(), val favori: List<Favori> = emptyList(), val hatirlatma: List<Hatirlatma.Kayit> = emptyList(),
    val taslak: List<Taslak> = emptyList(), val zaman: Long = 0, val gorev: List<Gorev> = emptyList(),
    /** [Profil.yaz] çıktısı; sayılmaz. */
    val profil: String = "",
) {
    val sayi: Int get() = listOf(dosya, durusma, tahsilat, masraf, belge, karar, not, favori, hatirlatma, taslak, gorev).sumOf { it.size }

    fun ozet(): String = listOf(
        dosya to "dosya", durusma to "duruşma", gorev to "iş", tahsilat to "ödeme", masraf to "masraf", belge to "belge",
        karar to "karar", not to "not", favori to "favori", hatirlatma to "hatırlatma", taslak to "dilekçe taslağı",
    ).filter { it.first.isNotEmpty() }.joinToString { "${it.first.size} ${it.second}" }.ifEmpty { "kayıt yok" }

    /** Sürüm 64 ve öncesinin yedeğindeki not ve favorileri bugünkü madde numaralarına taşır ([M7_8] ile aynı). */
    fun yeniNumarayla(): Kayitlar = copy(
        not = not.map { n -> TASINAN_MADDE[n.kod to n.no]?.let { n.copy(no = it) } ?: n },
        favori = favori.map { f -> TASINAN_MADDE[f.kod to f.no]?.let { f.copy(no = it) } ?: f },
    )

    /** Kimliği olmayan eski yedekte, veritabanı geçişinin ([M6_7]) verdiği kimliğin aynısını hesaplar. */
    fun eskiKimlikle(): Kayitlar {
        val eklenme = dosya.associate { it.id to it.eklenme }
        fun alt(dosyaId: Long, zaman: Long, id: Long) = "e${eklenme[dosyaId] ?: 0}-$zaman-$id"
        return copy(
            dosya = dosya.map { it.copy(kimlik = "e${it.eklenme}-${it.id}") },
            durusma = durusma.map { it.copy(kimlik = alt(it.dosyaId, it.zaman, it.id)) },
            tahsilat = tahsilat.map { it.copy(kimlik = alt(it.dosyaId, it.zaman, it.id)) },
            masraf = masraf.map { it.copy(kimlik = alt(it.dosyaId, it.zaman, it.id)) },
            belge = belge.map { it.copy(kimlik = alt(it.dosyaId, it.zaman, it.id)) },
        )
    }
}

/**
 * @param yeni telefona eklenecek kayıtlar (numaralar yedekteki numaralardır)
 * @param dosyaNo yedekteki dosya numarası -> telefonda zaten bulunan aynı dosyanın numarası
 * @param varOlan telefonda zaten bulunduğu için dokunulmayan kayıt sayısı
 * @param farkliNot telefondaki hâli yedektekinden farklı olan, telefondaki kalacak madde notu sayısı
 * @param eksikBelge dosyası yedekte olmadığı için eklenemeyen belge sayısı
 */
class YedekPlani(val yeni: Kayitlar, val dosyaNo: Map<Long, Long>, val varOlan: Int, val farkliNot: Int, val eksikBelge: Int)

fun yedekPlanla(yedek: Kayitlar, telefon: Kayitlar, simdi: Long, belgeVar: (Belge) -> Boolean): YedekPlani {
    val telefonDosya = telefon.dosya.associate { it.kimlik to it.id }
    val dosyaNo = yedek.dosya.mapNotNull { d -> telefonDosya[d.kimlik]?.let { d.id to it } }.toMap()
    val yeniDosya = yedek.dosya.filter { it.id !in dosyaNo }.distinctBy { it.kimlik }
    val bilinen = dosyaNo.keys + yeniDosya.map { it.id }

    // Dosyası yedekte bulunmayan alt kayıt hiçbir müvekkile bağlanamaz, alınmaz.
    fun <T> alt(l: List<T>, var_: List<T>, kimlik: (T) -> String, dosyaId: (T) -> Long): List<T> {
        val k = var_.mapTo(HashSet(), kimlik)
        return l.filter { dosyaId(it) in bilinen && k.add(kimlik(it)) }
    }
    val belge = alt(yedek.belge, telefon.belge, { it.kimlik }, { it.dosyaId })
    val yeniBelge = belge.filter(belgeVar)

    val kararlar = telefon.karar.mapTo(HashSet()) { it.id }
    val favoriler = telefon.favori.mapTo(HashSet()) { it.kod to it.no }
    val notlar = telefon.not.associateBy { it.kod to it.no }
    val taslaklar = telefon.taslak.mapTo(HashSet()) { it.anahtar }
    val hatirlatmalar = telefon.hatirlatma.mapTo(HashSet()) { it.kod }

    val yeni = Kayitlar(
        dosya = yeniDosya,
        durusma = alt(yedek.durusma, telefon.durusma, { it.kimlik }, { it.dosyaId }),
        tahsilat = alt(yedek.tahsilat, telefon.tahsilat, { it.kimlik }, { it.dosyaId }),
        masraf = alt(yedek.masraf, telefon.masraf, { it.kimlik }, { it.dosyaId }),
        gorev = alt(yedek.gorev, telefon.gorev, { it.kimlik }, { it.dosyaId }),
        belge = yeniBelge,
        karar = yedek.karar.filter { kararlar.add(it.id) },
        not = yedek.not.filter { (it.kod to it.no) !in notlar }.distinctBy { it.kod to it.no },
        favori = yedek.favori.filter { favoriler.add(it.kod to it.no) },
        hatirlatma = yedek.hatirlatma.filter { it.ms > simdi && hatirlatmalar.add(it.kod) },
        taslak = yedek.taslak.filter { taslaklar.add(it.anahtar) },
        zaman = yedek.zaman,
        profil = if (telefon.profil.isEmpty()) yedek.profil else "",
    )
    val eksik = belge.size - yeniBelge.size
    val alinmayan = eksik + yedek.hatirlatma.count { it.ms <= simdi } +
        (yedek.durusma.map { it.dosyaId } + yedek.tahsilat.map { it.dosyaId } + yedek.masraf.map { it.dosyaId } + yedek.gorev.map { it.dosyaId } + yedek.belge.map { it.dosyaId }).count { it !in bilinen }
    return YedekPlani(
        yeni, dosyaNo,
        varOlan = yedek.sayi - yeni.sayi - alinmayan,
        farkliNot = yedek.not.count { n -> notlar[n.kod to n.no]?.let { it.metin != n.metin || it.renk != n.renk } ?: false },
        eksikBelge = eksik,
    )
}
