package com.umutyasa.avmizgin

// Cumle.kt'nin sözlüğü. Bütün sözler norm() biçimindedir (küçük harf, Türkçe harfsiz). DURUMLAR dışında; o normal yazılır.

/** Aramaya bir şey katmayan sözler. */
internal const val BOS = """
ne nasil neden niye nicin hangi kim kime kimin kimden kac mi mu miyim muyum miyiz muyuz misin musun midir mudur nedir nelerdir neler neyi neye nereye nerede nereden
ve veya ya da de ile icin diye gibi kadar sonra once ama fakat ancak ise eger hem cok az daha en her bir bu su o ben beni bana benim benden bende sen seni sana biz bizi bize bizim onu ona onun onlar bunu buna bunun
var varmi yok mumkun gerekir gerek gerekli lazim zorunda zorunlu sart mecbur olur olmaz olan olarak oldu oldum olunca olursa oluyor olmasi olmak olsun ki hakkinda uzerine gore karsi tarafindan
yapmali yapmaliyim yapabilirim yapabilir yapilir yapmam yapilabilir yapacagim yapayim yaparim yapilmali yapiliyor yapar yapiyor edebilir edebilirim ederim eder ediyor ediyorlar ederiz etmek etti ettiler etmem
istiyorum istiyoruz isterim isteyebilir isteyebilirim istenebilir istiyor diyor diyorlar dedi hallerde halde halinde durumda durumunda sebep nedeniyle nedenle yuzunden dolayi sebebiyle
hakkim haklarim haklari hakki hak halen hemen artik simdi yine tekrar sadece yalniz baska diger ayni kendi kendim kendisi seyi sey tarihi arasindaki fark farki nedenleri sartlari sartlar kosullari kosullar tum butun hepsi hepsini biri birine birini birinin birisi hic son zaman zamanla hangisi mutlaka kesin acaba tam turlu iyi kotu buyuk kucuk biraz sonrasi sonradan oncesi care yer yere yerde yapilmasi talep hakkimda hakkimizda haksiz hakli yapilan resmen bile hatta cunku yani nasil kadardir tek taraf aile
"""

/** Kelime kökleri. Biçim: "kavram: kök kök fiilkökü-". Kavram "-" ise kelime atılır. */
internal const val SOZLUK = """
-: ol- et- ed- yap- ugra- isle- birak- bagla- goster- gir- cek- kalk- saglan- kisi ac- acil- kal- bak- koy- koyul- dur- soyle- bekle- bulun- dusun- al- alin- ver- veril- gel- git- iste- hastane arkadas adam kisi insan oglen bakim konu durum yer
kiraci: kiraci mustecir
kira: kira kontrat kiralama kiralik kiralanan kirala-
kiralayan: kiralayan
ev: ev konut mesken
daire: daire
otur: otur- ikamet
tahliye: tahliye bosalt- bosal- tahliyesi
cik: cik- cikar- cikart-
depozito: depozito teminat guvence
aidat: aidat
apartman: apartman site bina kat
yonetici: yonetici
komsu: komsu
gurultu: gurultu ses
artis: artis zam artir- art- arttir- yukselt- yuksel- fazlalas-
isveren: isveren patron
isci: isci calisan personel eleman garson usta
is: is
isyeri: isyeri fabrika
magaza: magaza dukkan market satici
calis: calis- calistir-
mesai: mesai
ucret: ucret maas yevmiye aylik
kidem: kidem
ihbar: ihbar
tazminat: tazminat
fesih: fesih fesh feshet- feshed- feshi
istifa: istifa ayril-
at: at- kov-
izin: izin izn iznim iznini
yillik: yillik senelik
tatil: tatil bayram
hafta: hafta haftalik
fazla: fazla asiri
gece: gece vardiya
mola: mola dinlenme
rapor: rapor raporlu hasta hastalik
hamile: hamile hamilelik gebe gebelik analik
dogum: dogum dogur- dogumdan
emzir: emzir- sut
cocuk: cocuk bebek kiz evlat yavru
ogul: ogul ogl oglu
kadin: kadin bayan
erkek: erkek
taseron: taseron
sigorta: sigorta ssk sgk prim
emekli: emekli emeklilik
devamsizlik: devamsizlik devamsiz
performans: performans verim verimsiz
sube: sube
degis: degis- degistir- degisiklik guncelle-
gorev: gorev pozisyon unvan
taciz: taciz
mobbing: mobbing zorbalik
tutukla: tutukla- tutuklu tutuklan- tutukluluk
gozalti: gozalti
ifade: ifade sorgu
cagir: cagir- cagr-
yakala: yakala-
esit: esit esitlik ayrimcilik
mirasci: mirasci
miras: miras terike tereke veraset
reddet: reddet- ret red reddi reddini
vasiyet: vasiyet vasiyetname
olu: olu
sun: sun- ibraz
devir: devir devr devri
kayit: kayit kayd
kampanya: kampanya
kombi: kombi musluk tesisat
terk: terk
yasak: yasak yasag
vekalet: vekalet vekaletname
anahtar: anahtar
olum: olum vefat merhum olen olenin olunce olurse oldugunde
baba: baba
anne: anne ana
kardes: kardes abi abla kardesler
torun: torun yegen
es: es kari koca hanim
evlen: evlen- evli evlilik nikah
bosan: bosan- bosanma
aldat: aldat- sadakatsiz sadakatsizlik zina
nafaka: nafaka
velayet: velayet
nisan: nisan nisanli
soybagi: soybagi babalik
soyad: soyad soyadi soyisim soyismi
isim: isim ad ismi
habersiz: habersiz
sorusturma: sorusturma kovusturma savci
taki: taki altin ziynet bilezik mucevher
dugun: dugun
paylas: paylas- paylasim bolus- bolusul- taksim ayir-
anlas anlas!: anlasmazlik
anlas: anlas- uzlas-
mal: mal malvarligi mulk
kisisel: kisisel
borc: borc borclu
alacak: alacak alacakli
ode: ode- oden- yatir- yat-
kefil: kefil kefalet
senet: senet bono
cek: cek
para: para
faiz: faiz
haciz: haciz haczet- haczed- hacze haczi hacizli haciz-
icra: icra
emir: emir emri
itiraz: itiraz
taahhut: taahhut taahhutname soz
hapis: hapis
satis: satis sat- satici satil- satin
iade: iade
ayip: ayip ayipli bozuk bozul- ariza arizali defolu calismiyor
kusur: kusur kusurlu
hata: hata hatali yanlis yanlislik
gizli: gizli sakli
urun: urun esya
telefon: telefon bilgisayar
internet: internet online mesafeli eticaret
vazgec: vazgec- cay- cayma feragat
tuketici: tuketici musteri
garanti: garanti
tamir: tamir onarim onar-
servis: servis
banka: banka
kart: kart
hesap: hesap
kredi: kredi
abone: abone abonelik
tapu: tapu
iptal: iptal
hisse: hisse hisseli pay ortak ortaklik ortaklasa hissedar paydas
noter: noter
muteahhit: muteahhit yuklenici insaat
gec: gec gecik- gecikme gecikmeli
teslim: teslim
kapora: kapora kaparo pey
dolandir: dolandir- dolandirici dolandiricilik
hirsiz: hirsiz hirsizlik cal- calin-
kufur: kufur kufret- hakaret sov- kufred-
tehdit: tehdit
santaj: santaj
yarala: yarala- yaralan- yarali yaralama darp dov- vur-
oldur: oldur- cinayet
savun: savun- savunma mudafaa
uyusturucu: uyusturucu esrar
kullan: kullan- kullanim
ticaret: ticaret ticari
trafik: trafik
kaza: kaza carp-
kac: kacti kacan kacip kacmis
kacir: kacir-
cukur: cukur kaldirim
alkol: alkol alkollu sarhos
arac: arac araba otomobil motosiklet surucu
sikayet: sikayet sikayetci
dava: dava
avukat: avukat vekil
azil: azil azlet- azled-
arabulucu: arabulucu arabuluculuk
mahkeme: mahkeme
durusma: durusma
masraf: masraf gider harc
fiyat: fiyat bedel deger
dusuk: dusuk az ucuz
indirim: indirim azal- dusur- indir-
taksit: taksit
limit: limit
kargo: kargo nakliye tasima
reklam: reklam
havale: havale eft transfer
harca: harca-
yabanci: yabanci
baskasi: baskasi baskalari
tedbir: tedbir
takip: takip
disiplin: disiplin
sinav: sinav
sorumlu: sorumlu sorumluluk
birlikte: birlikte beraber
yazili: yazili yazi
sizdir: sizdir- sizinti
riza: riza onay
beyan: beyan beyanname
istinaf: istinaf
temyiz: temyiz
delil: delil kanit ispat ispatla-
tanik: tanik sahit
yakin: yakin akraba
ceza: ceza cezalandir-
beraat: beraat
suc: suc
sure: sure sureleri
zamanasimi: zamanasimi
gun: gun
ay: ay
yil: yil sene
yas: yas yasinda
vergi: vergi
fatura: fatura
uzlasma: uzlasma uzlastirma
veri: veri bilgi
sil: sil- silin-
fotograf: fotograf resim goruntu video
izinsiz: izinsiz
yayinla: yayinla- yay-
sosyalmedya: instagram facebook twitter whatsapp
idare: idare idari belediye devlet valilik kaymakamlik bakanlik
islem: islem karar
duvar: duvar cit
yik: yik- yikil- kir-
zarar: zarar ziyan hasar
hayvan: hayvan kopek kedi inek
agac: agac dal
yol: yol
basvur: basvur- basvuru
bildir: bildir- haber
sozlesme: sozlesme anlasma protokol
anlasmali: anlasmali
sirket: sirket firma
mudur: mudur
tebligat: tebligat teblig
kabul: kabul
kes: kes- kesinti
gonder: gonder- nakil naklet-
bolme: bolerek bol- parca
basla: basla- baslat-
don: don-
ara: ara-
kur: kur- kurulus
sec: sec- secim
nakit: dolar euro doviz
kupon: kupon
maden: maden
askerlik: askerlik asker
grev: grev lokavt
bahsis: bahsis
bordro: bordro pusula
hakem: hakem
heyet: heyet
kimlik: kimlik
sahte: sahte sahtecilik
belge: belge evrak dilekce
imza: imza imzala-
yangin: yangin yak-
su: su
kaybol: kaybol- kayip kaybet- kaybett-
bul: bul-
engelli: engelli ozurlu
malul: malul malulluk malulen sakat sakatlik sakatlan-
yasli: yasli
vasi: vasi vesayet kisitli
akil: akil akli
saglik: saglik
doktor: doktor hekim
uzaklastir: uzaklastir-
ehliyet: ehliyet
ehliyetsiz: ehliyetsiz
park: park
siddet: siddet siddetli
ihlal: ihlal ihlali uyma-
tani: tanin- tanima tenfiz
sulh: sulh anlas-
cop: cop izmarit
bicak: bicak caki satir
radar: radar
taksitli: taksitlendir-
dilenci: dilenci dilen-
afis: afis
plaka: plaka
rusvet: rusvet
iftira: iftira
silah: silah
memur: memur polis zabita jandarma
sigortaci: kasko
mahkum: mahkum hukumlu cezaevi hapishane
emlakci: emlakci emlak komisyoncu simsar
komisyon: komisyon
doktorhata: ameliyat tedavi
arsa: arsa arazi tarla
bagis: bagis bagisla- hediye
evlat: evlatlik
otopark: otopark garaj
kira_ihtar: ihtar ihtarname
konus: konus- gorusme
mesaj: mesaj sms eposta mesajlasma mesajlas- yazisma
oku: oku-
dinle: dinle-
rehin: rehin rehinli ipotek ipotekli
tekrarla: tekrarla-
yenile: yenile- yenilen-
uzat: uzat- uza-
eski: eski
yeni: yeni
"""

/** Birlikte anlam kazanan sözler; kelimelerden önce bakılır. Sol yan düzenli ifadedir. */
internal const val KALIPLAR = """
geri cek[a-z]* => vazgec
kat(?:ina|i) (?:cikar|cik|art)[a-z]* => artis
(?:uzerin|ustun|ustum|uzerim)e (?:yap|gecir|al|kaydet|kaydett)[a-z]*|devret[a-z]*|devredi[a-z]* => devir
buna(?:di|mis|ma|yan)[a-z]*|alzheimer[a-z]*|demans[a-z]* => akil
(?:ay|yil|gun) yat(?:ti|mis|ip)[a-z]*|(?:hapis|iceride|cezaevinde) yat[a-z]* => tutukla
buzdolab[a-z]*|camasir makine[a-z]*|televizyon[a-z]*|koltuk[a-z]*|mobilya[a-z]*|ev esya[a-z]* => urun ev
haberi(?:m|miz)? olma[a-z]*|haber vermeden|izni(?:m|miz)? olma[a-z]*|rizasi olma[a-z]* => habersiz
olunceye kadar bak[a-z]*|baki?m[ai]? karsilig[a-z]*|bana baka[a-z]* => bakim
haksiz sart[a-z]*|tek tarafli (?:madde|sart|hukum)[a-z]* => haksizsart sozlesme
yurutme(?:yi|nin)? durdur[a-z]* => yurutmedurdurma
el ?ko[yn][a-z]* => elkoyma
el (?:yazi|yazma) => elyazisi
yedek parca[a-z]* => yedekparca
ekran goruntu[a-z]* => ekrangoruntusu
israrli takip[a-z]*|israrla (?:takip|ara|mesaj|rahatsiz)[a-z]*|pesimi birakm[a-z]* => israrlitakip
(?:anne|ana) (?:karn|rahm)[a-z]*|dogmamis (?:cocu|bebe)[a-z]* => cenin
zor durum[a-z]*|zorda kal[a-z]*|caresiz[a-z]* => zordurum
ticaret unvan[a-z]* => ticaretunvani
veriler(?:i|e)?(?:m|n|miz|niz)?(?:in|i|e|den|de)?(?= )|kisisel (?:bilgi|veri)[a-z]* => veri
haciz ihbarname[a-z]* => hacizihbar haciz
limited[a-z]*|ltd => limited sirket
anonim sirket[a-z]*|(?:a s|as)(?= ) => anonim sirket
genel kurul[a-z]* => genelkurul
yonetim kurul[a-z]* => yonetimkurulu
kar pay[a-z]*|temettu[a-z]* => karpayi
hayat sigorta[a-z]* => hayatsigortasi
vergi daire[a-z]* => vergi
kaldirim[a-z]*|cukur[a-z]* => cukur
ikinci el[a-z]*|(?<![0-9])2 el[a-z]* => ikinciel
ev sahib[a-z]*|mal sahib[a-z]*|kiraya veren[a-z]*|mulk sahib[a-z]* => kiralayan
kira (?:sozlesme|kontrat)[a-z]* => kira sozlesme
is(?:ten|imden|inden|imizden|yerinden) (?:mi )?(?:cikar|at|kov|uzaklas)[a-z]* => isten_cikarma fesih isci
is(?:ten|imden|inden) (?:ayril|cik)[a-z]* => istifa isci
is soz[a-z]* => is sozlesme
is kaza[a-z]* => is kaza iskazasi
is(?:e|ine) iade[a-z]* => iseiade
is(?:e|ine) (?:geri )?(?:basla|baslat|don)[a-z]* => iseiade
is goremez[a-z]* => isgoremezlik
fazla (?:mesai|calis)[a-z]* => fazla mesai
yillik (?:ucretli )?izn?i?n?[a-z]* => yillik izin
hafta tatil[a-z]* => hafta tatil
resmi (?:tatil|bayram)[a-z]*|ulusal bayram[a-z]*|genel tatil[a-z]* => resmi tatil
emekli (?:maas|aylig|aylik)[a-z]* => emekli ucret emeklimaasi
(?:olum|dul|yetim) (?:maas|aylig|aylik)[a-z]* => olumayligi
issizlik (?:maas|odeneg)[a-z]* => issizlik
sigortasiz[a-z]*|sgk ?siz => sigortasiz sigorta
koruma karar[a-z]*|uzaklastirma(?: karar[a-z]*)? => uzaklastir koruma
(?:siddet|dayak) (?:uygul|gor|yi|at)[a-z]* => siddet
(?:kapi(?:m|ma|mi)|ev(?:im|ime|e)|yanim(?:a)?) (?:geldi|geliyor|dayan)[a-z]* => ihlal
(?:eve|yanima|evime) (?:gelme|yaklasma)[a-z]* => uzaklastir
ehliyet(?:i|im|in)? yok[a-z]*|ehliyet(?:i|im|in)? ol(?:ma|ama)[a-z]* => ehliyetsiz
hesa[bp][a-z]* (?:bloke|blokaj|haciz)[a-z]*(?: ko[a-z]*)? => hesap haciz
(?:almanya|fransa|hollanda|avusturya|belcika|ingiltere|amerika|isvicre)(?:da|ya|dan|de|ye|den)[a-z]* => yurtdisi
yabanci (?:es|koca|kari|uyruklu es)[a-z]* => yabanci es
harc(?:i|in|ini|a|lar|lari|larin|tan)?(?![a-z]) => harc masraf
trafik kaza[a-z]*|araba carp[a-z]*|arac carp[a-z]* => trafik kaza
hakem heyet[a-z]* => hakem heyet
tuketici mahkeme[a-z]* => tuketici mahkeme
anlasmali bosan[a-z]* => anlasmali bosan
eski (?:es|koca|kari)[a-z]* => es eskies
kac (?:gun|ay|yil|hafta|sene)[a-z]*|ne kadar sure[a-z]*|ne zamana kadar|suresi ne kadar => sure
ne kadar once|onceden haber => ihbar sure
kac yasinda[a-z]* => yas
yas sinir[a-z]* => yas
bana ait|ustume kayitli => mal
saldiriya ugra[a-z]* => yarala
soz(?:u|umu)? ver[a-z]* => taahhut
on ?odeme[a-z]* => onodeme
mal (?:paylas|rejim)[a-z]* => malrejimi mal paylas
evlen(?:meden|ilmeden|mezden) (?:once)?[a-z]*|evlilik(?:ten)? once[a-z]* => evlilikoncesi mal
aklil? (?:yerinde|basinda)[a-z]*|akil (?:hasta|saglig)[a-z]*|ayirt etme[a-z]* => akil
el yaz[a-z]* => elyazisi
sozlu[a-z]* => sozlu
mirastan (?:cikar|mahrum|men)[a-z]*|evlatliktan (?:ret|red)[a-z]* => miras cikarma
mal kacir[a-z]* => malkacirma
mirastan mal kacir[a-z]* => muris malkacirma miras
sosyal medya[a-z]* => sosyalmedya
adli yardim[a-z]*|avukat tut(?:a|acak|amay)[a-z]*|param(?:iz)? yok|maddi durum[a-z]*|parasi yok => adliyardim avukat
haber ver[a-z]* => bildir
soz(?:unu|umu|unde)? (?:tut|dur)[a-z]* => taahhut
ifadeye cag[a-z]*|ifade ver[a-z]*|karakol[a-z]* => ifade cagir
mesru (?:mudafaa|savun)[a-z]*|kend(?:im|in|is)i savun[a-z]* => savun
guveni kotu[a-z]*|emanet[a-z]* => emanet
kotuye kullan[a-z]* => kotuyekullan
denetimli serbest[a-z]* => denetimli
sabika[a-z]*|adli sicil[a-z]* => sabika
(?:gun|yil|ay|sene)(?:dir|lerdir|lardir) => sure
ortak (?:alan|yer)[a-z]* => ortakalan apartman
hisseli tapu[a-z]*|ortak tapu[a-z]* => hisse tapu
kat (?:malik|sahip)[a-z]* => katmaliki
apartman yonetici[a-z]*|site yonetici[a-z]* => apartman yonetici
geri (?:ver|al|iste|gonder|gel)[a-z]* => iade
sahip cik[a-z]* => -
ses kay[id][a-z]* => seskaydi
yurt ?dis[a-z]* => yurtdisi
istirahat[a-z]* => rapor
internet site[a-z]* => internet
"""

/** Bir kavramın yanında kendiliğinden anlaşılan kavramlar. */
internal val IMA: Map<String, List<String>> = mapOf(
    "kiralayan" to listOf("kiraci", "kira"), "kiraci" to listOf("kira", "kiralayan", "ev"), "kira" to listOf("kiraci", "kiralayan"), "depozito" to listOf("kira", "kiraci"),
    "isci" to listOf("isveren", "is"), "isveren" to listOf("isci", "is"), "isten_cikarma" to listOf("isveren"), "istifa" to listOf("is"), "kidem" to listOf("isci", "tazminat"), "ihbar" to listOf("isci"),
    "iskazasi" to listOf("isci"), "mesai" to listOf("isci"), "yillik" to listOf("isci"), "iseiade" to listOf("isci", "isveren"),
    "mirasci" to listOf("miras", "olum"), "miras" to listOf("olum", "mirasci"), "vasiyet" to listOf("miras", "olum"), "veraset" to listOf("miras"),
    "bosan" to listOf("es"), "es" to listOf("evlen"), "nafaka" to listOf("bosan"), "velayet" to listOf("cocuk", "bosan"), "bebek" to listOf("cocuk"),
    "haciz" to listOf("icra", "borc"), "icra" to listOf("takip", "borc"), "borc" to listOf("para"), "takip" to listOf("icra"), "alacak" to listOf("borc"), "kefil" to listOf("borc"),
    "aidat" to listOf("apartman"), "yonetici" to listOf("apartman"), "daire" to listOf("ev", "apartman"), "ev" to listOf("daire", "mal"), "arsa" to listOf("mal"), "tapu" to listOf("ev", "arsa"), "rehin" to listOf("ev"),
    "internet" to listOf("urun"), "garanti" to listOf("urun"), "kargo" to listOf("urun"), "servis" to listOf("tamir", "urun"), "ikinciel" to listOf("arac"), "hakem" to listOf("tuketici"),
    "kusur" to listOf("ayip"), "hata" to listOf("ayip"), "zamanasimi" to listOf("sure"), "baba" to listOf("olum"), "trafik" to listOf("arac"), "arac" to listOf("trafik"), "gozalti" to listOf("tutukla"),
    "hisse" to listOf("mal"), "limited" to listOf("hisse"), "anonim" to listOf("hisse"), "yarala" to listOf("suc"), "sahte" to listOf("suc"), "senet" to listOf("borc"), "cek" to listOf("senet"),
    "istifa" to listOf("is", "isci"), "devir" to listOf("satis"), "habersiz" to listOf("izinsiz"), "izinsiz" to listOf("habersiz"),
)

/** Kavramların kanun metnindeki karşılığı: gündelik söz metinde geçmese de madde bulunur. */
internal val KANUN_DILI: Map<String, List<String>> = mapOf(
    "kiralayan" to listOf("kiraya veren"), "tahliye" to listOf("tahliye", "kiralanan"), "depozito" to listOf("güvence"), "ucret" to listOf("ücret"), "isveren" to listOf("işveren"),
    "isten_cikarma" to listOf("fesih"), "istifa" to listOf("fesih"), "rapor" to listOf("hastalık"), "hamile" to listOf("gebe"), "ayip" to listOf("ayıplı"), "komsu" to listOf("komşu"),
    "aldat" to listOf("zina"), "olum" to listOf("ölüm"), "baba" to listOf("altsoy"), "kapora" to listOf("bağlanma parası"), "masraf" to listOf("gider"), "sikayet" to listOf("şikayet"),
    "kufur" to listOf("hakaret"), "gec" to listOf("temerrüt"), "internet" to listOf("mesafeli"), "muteahhit" to listOf("yüklenici"), "tanik" to listOf("tanık"), "apartman" to listOf("anagayrimenkul"),
    "mola" to listOf("ara dinlenmesi"), "bahsis" to listOf("yüzde"), "hisse" to listOf("paydaş"), "uzlasma" to listOf("uzlaşma"), "vazgec" to listOf("vazgeçme"), "bildir" to listOf("bildirim"),
)

/**
 * Günlük dilde yaşanan durumlar ve baktığı maddeler. Yazım TERIMLER gibidir: "durum, başka söyleyişi = KOD no, KOD no".
 * Söz sırası ve ekler önemsizdir; kavramlar karşılaştırılır. AramaTest her maddenin var olduğunu denetler.
 */
internal const val DURUMLAR = """
kiracı kira ödemiyor, kiracı kira ödemedi tahliye, kira ödenmedi, kira geç ödeniyor = TBK 315, TBK 352, IIK 269
kiracı tahliye, kiracıyı çıkarmak, kiracı evden çıkmıyor = TBK 350, TBK 352, TBK 347, TBK 315, IIK 272
ev sahibi kendisi oturacak tahliye, ev sahibi oturacak, çocuğu oturacak kiralayan, oğlu oturacak kiralayan, ev sahibi ihtiyaç = TBK 350
on yıl oturan kiracı tahliye, kiracı on yıl süre = TBK 347
ev satıldı kiracı, ev satılırsa kiracı tahliye, yeni ev sahibi kiracı, evi satın alan kiracıyı çıkarabilir = TBK 310, TBK 351
kira artış ne kadar, ev sahibi kira artırıyor, kira zam, kira yüzde kaç artar = TBK 344, TBK 345
tahliye taahhüt, tahliye taahhütnamesi imzalattı = TBK 352
depozito iade, depozito geri verilmiyor, depozito kaç aylık = TBK 342
kiracı erken çıkarsa, kiracı sözleşme bitmeden tahliye, kira sözleşmesi bitmeden taşınma = TBK 325
kiracı evi başkasına kiraya verdi, alt kiracı = TBK 322
kiracı eve zarar verdi, kiracı evi hor kullandı = TBK 316, TBK 334
kiracı boya, kiracı evi kirli bıraktı, evi teslim ederken boya = TBK 334, TBK 335
kiralık ev bozuk, kiralık evde arıza tamir kim yapar, ev sahibi tamir yaptırmıyor, kombi bozuldu kira = TBK 301, TBK 305, TBK 306, TBK 317
kiracı evde tadilat yaptı, kiracı evi değiştirdi = TBK 321
kiracı komşuları rahatsız ediyor, kiracı gürültü = TBK 316, KMK 18
kira sözleşmesi yenilenir, kira sözleşme süresi doldu = TBK 347, TBK 327
kiracı öldü = TBK 333
kira sözleşmesi yazılı değil, sözlü kira = TBK 299, TBK 12
iki kiracı biri ödemiyor, borçlulardan biri ödemezse, ortak borç, birlikte borçlu = TBK 162, TBK 163
ev sahibi eve izinsiz girdi = TCK 116, TBK 319
aidat ödemeyen, aidat ödenmedi, aidat borcu, aidat kim öder, aidat kiracı ödeme = KMK 20, KMK 22
apartman yönetici seçimi, daire yönetici atama = KMK 34
apartman yöneticisi görevleri, yönetici hesap vermiyor = KMK 35, KMK 39, KMK 41
apartman toplantı karar, kat malikleri karar iptal, apartman karar itiraz = KMK 33, KMK 32
apartman ortak alan işgal, ortak alana eşya, sığınak = KMK 4, KMK 16, KMK 19
apartmanda köpek, apartmanda hayvan = KMK 18, KMK 28
üst kattan su akıyor, apartmanda su sızıntı = KMK 19, KMK 23, TBK 69
evde iş yeri açmak apartman, dairede ofis = KMK 24
komşu gürültü, gürültü yapan komşu şikayet, komşu rahatsız ediyor = TMK 737, TCK 183, KMK 18, TCK 123
gürültü suç, gürültü ceza = TCK 183, TCK 123
komşu ağaç dalı bahçe, komşu ağaç kök taşma = TMK 740
komşu duvar, komşu zarar verdi, komşu arsama taştı, sınır anlaşmazlığı = TMK 737, TMK 725, TMK 730, TMK 749
maaş ödenmiyor, işveren ücret ödemiyor, ücret ödenmeyen işçi, maaş geç yatıyor = ISK 34, ISK 24, ISK 32
ücret ödenmeyen işçi çalışmaktan kaçınma, ücret ödenmezse çalışmama = ISK 34
maaş bankadan ödeme, ücret bankaya yatırma, maaş elden ödeme, ücret dolar, ücret senet, ücret kupon = ISK 32
ücret zamanaşımı, işçi alacağı süre, ücret alacağı süre = ISK 32, ISK Ek 3
ücret kesintisi ceza, işveren ücret kesti, maaştan ceza kesti, ücret gün kesme = ISK 38
maaş bordrosu, ücret pusulası = ISK 37
işten çıkarıldım, haksız işten çıkarma, işveren sebepsiz çıkardı, performans işten çıkarma, küçülme işten çıkarma = ISK 18, ISK 19, ISK 20, ISK 21
işveren tazminatsız çıkarma, tazminatsız işten çıkarma, işveren haklı fesih = ISK 25
devamsızlık işten çıkarma, işe gelmeyen işçi, izinsiz devamsızlık işçi = ISK 25
rapor işten çıkarma, hastalık işten çıkarma, uzun rapor işçi fesih = ISK 25
işçi tutuklandı fesih, işçi gözaltı sözleşme = ISK 25
hırsızlık yapan işçi, işyerinde kavga işçi fesih = ISK 25
hamile işten çıkarma, hamile işçi fesih, doğum işten çıkarma = ISK 5, ISK 18, ISK 74
işçi haklı fesih, işten haklı ayrılma, işyerinde taciz, işyerinde cinsel taciz istifa, hakaret işveren istifa = ISK 24
haklı fesih süre, haklı neden fesih kaç gün = ISK 26
istifa haber verme, işten ayrılma ihbar süre, işten çıkma kaç gün önce bildirme, işten çıkarma ihbar süre, istifa dilekçesi = ISK 17
ihbar tazminatı, ihbar süresine uymama = ISK 17
istifa kıdem tazminatı, kıdem tazminatı şartları = ISK 120, ISK Geçici 6, ISK 24
işten çıkarma dava süre, fesih bildirimi dava, işten çıkarma itiraz = ISK 20
işe iade davası = ISK 18, ISK 20, ISK 21
işe iade işe başlatmama, işe iade kararı işveren, işe iade başvuru süre = ISK 21
fazla mesai ücret, fazla mesai ödenmiyor, fazla mesai onay, fazla mesai yüzde = ISK 41
haftada kaç saat çalışma, günde kaç saat çalışma, çalışma süresi en çok = ISK 63
mola kaç dakika, mola süresi, yemek molası = ISK 68
gece çalışma kaç saat, gece vardiya süre = ISK 69
kadın gece çalışma, kadın gece vardiya = ISK 73, ISK 69
bayram çalışma zorunlu, resmi tatil çalışma zorunlu, bayramda çalışmak istemiyorum = ISK 44
bayram çalışma ücret, resmi tatil çalışma ücret, tatil günü çalışma ücret = ISK 47, ISK 46
hafta tatili ücret, pazar günü çalışma = ISK 46
yıllık izin kaç gün, yıllık izin süre hesap, yıllık izin hak kazanma, bir yıl dolmadan yıllık izin = ISK 53, ISK 54
yıllık izin bölme, yıllık izin parça parça, yıllık izin hafta tatili, yıllık izin yol = ISK 56
yıllık izin sayılan süreler, yıllık izin askerlik, yıllık izin rapor = ISK 55
yıllık izin ücret, izin ücreti ödenmedi, işten ayrılma yıllık izin ücret = ISK 57, ISK 59
izinde başka iş çalışma, yıllık izinde çalışmak = ISK 58
izin sigorta primi = ISK 61
doğum izni, doğum izni kaç hafta, hamile izin, hamile işçi hak, emzirme izni, doğum ücretsiz izin, süt izni kaç saat = ISK 74
eşi doğum yapan izin, babalık izni, evlilik izni, ölüm izni, mazeret izni = ISK Ek 2
işyeri değiştirme, başka şube gönderme, çalışma koşulu değişikliği, görev değişikliği, maaş düşürme, pozisyon kabul etmeme = ISK 22
işyeri devri işçi, işyeri satıldı işçi, işyeri devredildi alacak = ISK 6
taşeron işçi ücret, taşeron asıl işveren = ISK 2, ISK 36
geçici işçi, kiralık işçi, grev geçici işçi, geçici iş ilişkisi kurma = ISK 7
kadın erkek eşit ücret, kadın erkek ücret farkı, işyerinde ayrımcılık = ISK 5
çocuk çalıştırma yaş, çocuk işçi yaş = ISK 71
kadın maden çalışma = ISK 72
engelli işçi zorunlu = ISK 30
bahşiş, bahşiş işveren = ISK 51
telafi çalışması, bayram telafi = ISK 64
maaş haciz ne kadar, maaş haczedilir, ücretin tamamı haciz, maaşın dörtte biri haciz = IIK 83, ISK 35
iş kazası geçirdim, iş kazası bildirme, işyerinde yaralandım = SGK 13, SGK 21, TBK 417
sigortasız çalıştırma, sigorta yapılmadı, sigorta eksik yatırılmış, sigorta girişi yapılmamış = SGK 86, SGK 8
emekli olma yaş, ne zaman emekli, emekli kaç gün prim = SGK 28
emekli maaşı haciz = SGK 93, IIK 83/a
ölen eşten maaş, babadan maaş, ölüm aylığı kız çocuk = SGK 34, SGK 32
rapor ücreti, iş göremezlik ödeneği = SGK 18
işyerinde psikolojik baskı = TBK 417, ISK 24
boşanma davası açma, eşim boşanmak istemiyor, boşanma sebepleri = TMK 166, TMK 161, TMK 168
eş aldatma boşanma, zina boşanma = TMK 161
eşim evi terk etti, terk boşanma = TMK 164
eş dayak boşanma, eşim beni dövüyor = TMK 162, TCK 86, TCK 96
anlaşmalı boşanma şart, anlaşmalı boşanma protokol, anlaşmalı boşanma süre = TMK 166
boşanma tazminat, boşanma manevi tazminat, boşanma kusur tazminat = TMK 174
boşanma nafaka, eş nafaka, nafaka ne kadar = TMK 175, TMK 176
nafaka artırma, nafaka azaltma, nafaka kaldırma, nafaka değişir = TMK 176, TMK 331
çocuk nafaka, çocuk için nafaka = TMK 182, TMK 327, TMK 329
nafaka ödememe ceza, nafaka ödememe hapis, nafaka ödemeyen eş = IIK 344
çocuk velayet kime, velayet anne baba, boşanma çocuk kimde kalır = TMK 182, TMK 336
velayet değiştirme = TMK 183, TMK 349
çocuğu göstermiyor, çocuk görme hakkı, dede torun görme = TMK 323, TMK 325
boşanma mal paylaşımı, boşanmada ev kimde kalır = TMK 218, TMK 219, TMK 236
evlilik öncesi mal boşanma, evlilikten önce alınan ev, miras kalan mal boşanma paylaşım = TMK 220
düğün takı, takı kimin, ziynet eşyası iade = TMK 220, TMK 226
boşanma soyadı, eski eş soyadı kullanma, evlenen kadın soyadı = TMK 173, TMK 187
eş borç sorumlu, eşin borcu, eşin borcundan dolayı haciz = TMK 224, TMK 188, TMK 189
eşimin haberi olmadan evi sattı, eş rızasız ev satış, aile konutu satış = TMK 194
nişan bozma tazminat, nişan bozuldu = TMK 120, TMK 121, TMK 122
nişan takı iade, nişan hediye iade = TMK 122
çocuk babası belli değil, babalık davası, baba çocuğu kabul etmiyor = TMK 301, TMK 303
çocuk benden değil, soybağı reddi, dna = TMK 286, TMK 289
çocuk evlat edinme şart = TMK 305, TMK 306, TMK 308
isim değiştirme, soyadı değiştirme = TMK 27
akıl hastası baba vasi, yaşlı anneye vasi, kısıtlama kararı = TMK 405, TMK 408
babam öldü miras, miras kime kalır, miras eş çocuk pay, mirasçı kim = TMK 495, TMK 499, TMK 496
miras kardeş pay, çocuksuz ölen miras = TMK 496, TMK 499
miras reddi süre, miras reddetme kaç ay = TMK 606, TMK 605
ölen baba borç, miras borç, babanın borcu çocuklara geçer, borçlu miras = TMK 599, TMK 641, TMK 605
mirasçılıktan çıkarma, baba mirastan çıkarma, vasiyet miras çıkarma = TMK 510
el yazılı vasiyet, el yazısı vasiyet tarih, vasiyet imza yok = TMK 538
sözlü vasiyet, ölürken vasiyet = TMK 539
vasiyet iptal, vasiyet akıl, vasiyet geçersiz, vasiyet itiraz = TMK 557, TMK 559
vasiyet nasıl yapılır, noterde vasiyet = TMK 531, TMK 532, TMK 538
malı önce birine sonra başkasına bırakma, art mirasçı, yedek mirasçı = TMK 521, TMK 520
baba malı kardeşe verdi, baba sağken mal devri, mirastan mal kaçırma, muris muvazaası = TBK 19, TMK 565, TMK 560
kardeşler miras evi satmıyor, miras paylaşım anlaşmama, mirasçılar anlaşamıyor = TMK 642, TMK 698
miras kalan evi kardeş kullanıyor, mirasçı ev tek başına oturuyor = TMK 640, TMK 995, TMK 693
veraset ilamı nereden alınır = TMK 598
hisseli tapu satış, hisse satma, ortak hissesini sattı = TMK 688, TMK 732
hisseli tapu ortaklığı bitirme, ortaklar satmak istemiyor = TMK 698, TMK 699
tapu iptal, tapu iptal davası şart, sahte tapu, tapu yolsuz = TMK 1025, TMK 1024
tapusuz ev satış, noter ev satış, elden ev satış, haricen satış, ev satış sözleşmesi noter = TBK 237, TMK 706
yıllardır kullanılan arazi tapu, tapusuz arazi yirmi yıl = TMK 713
arazime izinsiz girme, arsamı işgal, işgalci çıkarma = TMK 683, TMK 995, TCK 154
yolu olmayan arsa, tarlaya yol yok = TMK 747
satın alınan ev gizli kusur, ev gizli ayıp, ikinci el araba kusur, araba ayıp çıktı = TBK 219, TBK 223, TBK 227, TBK 231
müteahhit geç teslim, daire geç teslim, müteahhit evi teslim etmedi = TBK 473, TBK 125, TBK 117
müteahhit kusurlu iş, müteahhit ayıplı inşaat, usta işi kötü yaptı = TBK 474, TBK 475, TBK 478
müteahhit işi yarım bıraktı = TBK 473, TBK 484
kapora iade, kapora satıcı vazgeçti, kapora yanar mı = TBK 177, TBK 178
borç para geri ödemiyor, verilen borç para iade, borç ödemiyor = TBK 392, TBK 386, TBK 117
borç senet yok ispat, borç belge yok, alacak ispat senetsiz = HMK 200, HMK 202
yanlış hesaba para, yanlışlıkla gönderilen para iade = TBK 77, TBK 78
kefil sorumluluk, kefil borç ödeme, kefil haciz = TBK 583, TBK 586, TBK 585
kefil eş rıza, eş imzası kefil = TBK 584
kefillikten çıkma = TBK 598, TBK 599
borç zamanaşımı, alacak kaç yıl = TBK 146, TBK 147
faiz ne kadar istenir, borç faiz = TBK 88, TBK 120
araba çarptı tazminat, trafik kazası yaralanma tazminat, trafik kaza tazminat = TBK 54, TBK 49, TBK 56
trafik kazası ölüm tazminat, yakın trafik kaza ölüm, kazada kaybeden yakın tazminat = TBK 53, TBK 56
zarar veren öder, zararımı kim öder, malıma zarar verdi tazminat = TBK 49, TBK 50
köpek ısırdı, hayvan zarar = TBK 67
işçinin verdiği zarar işveren = TBK 66
beraat tazminat, ceza davası tazminat davası etki = TBK 74
haksız zenginleşme = TBK 77
tehditle imzalattılar, zorla senet imzalatma = TBK 37, TCK 148
kandırıldım sözleşme iptal, hileyle sözleşme = TBK 36, TBK 39
sözleşmeye uymadı, sözleşmeden dönme, işi zamanında yapmadı = TBK 125, TBK 112, TBK 117
ödeme emri itiraz, ödeme emri geldi, icra takibi itiraz, borcum yok icra, haksız icra = IIK 62, IIK 72, IIK 60
icra itiraz süre kaçırma, gecikmiş itiraz = IIK 65
itiraz iptal, haksız itiraz tazminat, icra inkar yüzde yirmi = IIK 67
eve haciz, evdeki eşya haciz, haciz eşya alınmaz, buzdolabı haciz, haczedilemeyen = IIK 82
tek ev haciz, borçlunun evi haciz, oturulan ev haciz = IIK 82
ödenen borç haciz kalkmadı = IIK 110, IIK 71
başkasının malı haciz, eşimin borcu eşyam haciz = IIK 96, IIK 97
icra taahhüt ihlal, borç ödeme taahhüt ceza, borcu ödeme sözü hapis = IIK 340
icra taksit = IIK 111
borçlu mal kaçırma, borçlu evi devretti = IIK 277, IIK 280, IIK 331
borçlu hapis, borç yüzünden hapis = ANAYASA 38, IIK 340
mal beyanı ceza = IIK 74, IIK 76, IIK 337
haciz kapı, haciz memuru kapı zorla açma, evde kimse yok haciz = IIK 80
maaştan önce kim alır iflas, şirket iflas işçi alacağı, işveren iflas = IIK 206, ISK 33
ilamlı ilamsız icra = IIK 32, IIK 42
senet icra itiraz, senetteki imza benim değil = IIK 168, IIK 170
karşılıksız çek, çek ödenmedi = TTK 808, TTK 796
arabulucu zorunlu, arabulucuya gitme zorunlu dava = ARABULUCULUK 18/A, ARABULUCULUK 18/B, IMK 3
kira arabulucu, ortaklık giderme arabulucu = ARABULUCULUK 18/B
işçi arabulucu = IMK 3
boşanma arabulucu = ARABULUCULUK 1
avukat adli yardım, ücretsiz avukat, avukat tutamama = HMK 334, AVUKATLIK 176, CMK 150
avukat azil ücret, avukat azletme, avukatı değiştirme, avukat vazgeçme = AVUKATLIK 174
avukat ücreti ne kadar, avukatlık ücreti yüzde = AVUKATLIK 164
dava masraf, mahkeme masrafı kim öder = HMK 323, HMK 326
dava nerede açılır, hangi mahkeme yetkili = HMK 6, HMK 2
duruşmaya gitmeme, duruşmaya katılmama = HMK 150
davaya cevap süre = HMK 127
karara itiraz istinaf süre, mahkeme kararı itiraz, kararı beğenmedim = HMK 341, HMK 345
bilirkişi rapor itiraz = HMK 281
dava geri çekme, davadan vazgeçme = HMK 123, HMK 307
ifade çağrı gitmeme, polis ifadeye çağırdı = CMK 145, CMK 146
gözaltı süre, gözaltı kaç gün = CMK 91
gözaltı yakınlara haber = CMK 95
haksız tutuklama tazminat, haksız gözaltı tazminat, haksız tutuklandım = CMK 141
tutukluluk süre, tutuklu ne kadar kalır, tutukluluk itiraz = CMK 102, CMK 104
şikayetten vazgeçme, şikayet geri alma, şikayet süresi = TCK 73
savcı takipsizlik itiraz = CMK 173
şikayet nereye, suç duyurusu = CMK 158
telefonumu dinliyorlar = CMK 135, TCK 132
kasten öldürme ceza = TCK 81, TCK 82
trafik kazası ölüm ceza, kazada ölüme sebep, taksirle ölüm = TCK 85
trafik kazası yaralama ceza, araba çarptı yaralama ceza = TCK 89
alkollü araç, alkollü kaza = TCK 179
dövdüler, kavga yaralama, beni dövdü = TCK 86, TCK 87
kendini savunma, savunurken yaralama, hırsızı yaralama = TCK 25, TCK 27
tehdit ediyor, ölümle tehdit = TCK 106
şantaj, görüntülerle şantaj, tehdit şantaj = TCK 107, TCK 106
küfür etti, sosyal medyada hakaret, internette hakaret, küfür ceza = TCK 125
iftira attı, haksız şikayet etti = TCK 267
fotoğraf izinsiz paylaşma, özel görüntü yayma, gizli çekim, gizli kamera = TCK 134, TCK 136
ses kaydı alma, gizli ses kaydı = TCK 133, TCK 132
kişisel bilgiler yayma = TCK 136
ısrarla arıyor, eski eş takip ediyor, sürekli mesaj atıyor, telefonla rahatsız = TCK 123/A, TCK 123
banka hesabından para çekme, kart bilgisi çalındı, kredi kartı kopyalama, hesabım boşaltıldı = TCK 245, TCK 158, TCK 142
internetten dolandırıldım, ibana para gönderdim dolandırıcı, dolandırıcılık ceza = TCK 158, TCK 157
borç ödememe dolandırıcılık = TCK 157
hırsızlık ceza, eve hırsız girdi, telefon çalındı = TCK 141, TCK 142
hırsızlık emanet, emanet malı geri vermiyor = TCK 155, TCK 141
hesap çalındı, sosyal medya hesabı ele geçirme = TCK 243, TCK 244
uyuşturucu kullanma ceza = TCK 191
uyuşturucu satma ceza, uyuşturucu ticaret = TCK 188
arabamı çizdi, camımı kırdı, malıma zarar verdi = TCK 151
sahte imza, imzamı taklit = TCK 207, TCK 204
eve izinsiz girme = TCK 116
rüşvet istedi memur = TCK 250, TCK 252
memur görevini yapmıyor = TCK 257
yalan tanık = TCK 272
çocuk okul göndermeme, çocuğun eğitimi anne baba = TMK 340, TMK 339
mezar, ölüye saygısızlık, ölü hatıra hakaret = TCK 130, TCK 153
vekaletname sunma, vekaletsiz avukat dava = HMK 77, HMK 76
sahte kimlik kullanma = TCK 268, TCK 204
hayvan öldürme = TCK 151
hapis cezası erteleme, hapis kaç yıl altı yatmaz = TCK 51, TCK 50
cezaevinden erken çıkma, denetimli serbestlik ne zaman = INFAZ 105/A, INFAZ 107
ceza erteleme hastalık, infaz erteleme = INFAZ 16, INFAZ 17
açığa ayrılma cezaevi = INFAZ 14
ürün bozuk çıktı, telefon bozuk, alınan ürün ayıplı iade, ürün arızalı değişim, para iadesi ürün = TUKETICI 11, TUKETICI 8
internetten alınan ürün iade, internet alışveriş vazgeçme, on dört gün iade = TUKETICI 48
mağazadan alınan ürün iade = TUKETICI 11, TUKETICI 8
garanti ürün tamir, garanti süresi, tamir süresi, servis tamir etmiyor = TUKETICI 56, TUKETICI 58, TUKETICI 11
hakem heyeti başvuru, tüketici şikayet nereye = TUKETICI 68, TUKETICI 66
hakem heyeti karar itiraz = TUKETICI 70
kötü hizmet, tadilat ustası kötü tüketici, hizmet ayıplı = TUKETICI 13, TUKETICI 15
abonelik iptal, internet aboneliği sonlandırma, taahhüt cayma bedeli = TUKETICI 52
kredi erken kapatma, kredi masraf iade = TUKETICI 27, TUKETICI 37
kredi kartı aidat = TUKETICI 31
devre mülk iptal, devre tatil vazgeçme = TUKETICI 50
kapıdan satış vazgeçme = TUKETICI 47
tur iptal para iade = TUKETICI 51
kişisel veri silme, verilerimi sildirme, kişisel veri izinsiz kullanma = KVKK 7, KVKK 11, KVKK 5
kişisel veri şikayet = KVKK 14, KVKK 13
idare dava süre, idari işlem iptal süre, belediye işlem dava = IYUK 7, IYUK 2
idareye başvuru cevap yok, belediye cevap vermiyor = IYUK 10
memur disiplin ceza itiraz = IYUK 7, IYUK 11
yürütmeyi durdurma şart = IYUK 27
devlet hastanesi hata tazminat, belediye zarar tazminat = IYUK 13, IYUK 12
evim kamulaştırıldı = ANAYASA 46
vergi ceza uzlaşma, vergi ceza indirim = VUK Ek 1, VUK 376
vergi ceza itiraz, vergi dava süre = IYUK 7, VUK 377
fatura süre, fatura kesme kaç gün, fatura kesmeme ceza = VUK 231, VUK 353
defter saklama süre = VUK 253
vergi borç kaç yıl, vergi zamanaşımı = VUK 114
sahte fatura ceza = VUK 359
şirket ortağı çıkma, limited ortak ayrılma = TTK 638
limited şirket hisse devir = TTK 595
şirket borcu ortak sorumlu, limited ortak borç = TTK 573, TTK 602
anonim şirket genel kurul iptal = TTK 445, TTK 446
fatura itiraz süre = TTK 21
tebligat evde yok, tebligat muhtar, tebligat kapıya yapıştırma = TEBLIGAT 21
tebligat yanlış adres, usulsüz tebligat = TEBLIGAT 32
tebligat adres değiştirme = TEBLIGAT 35
komşuya tebligat, evde başkasına tebligat = TEBLIGAT 16
yarı zamanlı çalışma, part time çalışan = ISK 13, ISK 5
belirli süreli sözleşme uzatma, bir yıllık iş sözleşme yenileme = ISK 11, ISK 12
deneme süresi kaç ay, deneme süresinde çıkarma = ISK 15
çalışma belgesi vermiyor, işten ayrılırken belge = ISK 28
iş arama izni = ISK 27
toplu işten çıkarma = ISK 29
serviste geçen süre, yolda geçen süre çalışma sayılır, işe giderken geçen süre mesai = ISK 66
hava kötü fabrika kapandı ücret, zorunlu neden çalışmama yarım ücret = ISK 40, ISK 24
kapıcı çalışma koşulları, apartman görevlisi hak = ISK 110, KMK 35
işyerinde alkol, işyerinde sarhoş = ISK 84, ISK 25
ev işçisi temizlikçi, evde çalışan bakıcı iş kanunu = ISK 4, SGK Ek 9, TBK 393
rekabet yasağı işçi, rakip firmada çalışma, rakip şirkete geçme = TBK 444, TBK 445, TBK 447
prim ikramiye ödenmedi işçi = TBK 405, ISK 32
ibraname imzalattı, işçi ibra = TBK 420
cezai şart işçi, sözleşmede cezai şart = TBK 420, TBK 179, TBK 182
işçinin işverene verdiği zarar, işyerinde bir şey kırdım = TBK 400, ISK 25, ISK 38
işveren sigorta primi eksik gösteriyor, maaş düşük gösterme = SGK 86, SGK 80
kendi isteğiyle sigorta, isteğe bağlı sigorta = SGK 50
malulen emekli = SGK 25, SGK 26
yetim aylığı evlenince kesilir = SGK 34, SGK 37
sahte boşanma maaş kesme, boşandığı eşle birlikte yaşama = SGK 56
fazla ödenen maaş geri isteme sgk = SGK 96
bağkur prim borcu = SGK 88, SGK 89
genel sağlık sigortası borç, sağlık sigortası kimler yararlanır = SGK 60, SGK 67
meslek hastalığı = SGK 14
iş kazası sürekli iş göremezlik gelir = SGK 19
iş kazası ölüm aile = SGK 20, TBK 53
hizmet birleştirme = SGK 53
sipariş etmediğim ürün geldi = TUKETICI 7, TBK 7
konut kredisi faiz, konut kredisi erken ödeme ceza = TUKETICI 37, TUKETICI 36
kredi sigorta zorunlu, banka zorla sigorta = TUKETICI 29, TUKETICI 38
kredi kart taksit ödememe banka tüm borç istiyor = TUKETICI 28
projeden ev alma, topraktan daire teslim edilmedi = TUKETICI 40, TUKETICI 44, TUKETICI 45
etiket fiyat kasada farklı fiyat = TUKETICI 54
satıcı mal satmıyor, satıştan kaçınma = TUKETICI 6
yalan reklam, reklamda yazan farklı = TUKETICI 61, TUKETICI 62
saadet zinciri, piramit satış = TUKETICI 80
sözleşmede küçük yazı = TUKETICI 5, TBK 20
ayıplı mal kaç yıl süre, ürün iki yıl sonra bozuldu = TUKETICI 12
tüketici davası açmadan arabulucu = TUKETICI 73/A
taksitle alışveriş vazgeçme = TUKETICI 18
gazete dergi kampanya hediye = TUKETICI 53
arsa payı düzeltme = KMK 3
çatı kat çıkma, apartmana kat çıkma = KMK 44
asansör yaptırma apartman, apartmana ek yenilik mantolama = KMK 42, KMK 43
ortak alan reklam panosu kira, baz istasyonu apartman = KMK 45, KMK 44
kat mülkiyetine geçiş, iskan kat irtifakı = KMK 12, KMK 14
apartman toplantı çağrı kaç gün, toplantı yeter sayı = KMK 29, KMK 30
toplantıda vekil oy = KMK 31
kapıyı balkonu kapatma, balkon camla kapatma, dış cephe değiştirme klima = KMK 19
apartman yöneticisi aidatları zimmet, yönetici para yedi = KMK 38, TCK 155
apartmandan zorla çıkarma çekilmez komşu, sürekli sorun çıkaran kat maliki = KMK 25
site yönetimi toplu yapı = KMK 66, KMK 69
yeni malik eski aidat borç = KMK 20, KMK 22
ameliyat hatası, doktor hatası tazminat, yanlış tedavi = TBK 506, TBK 49, TBK 56
doktor hatası ceza, doktor yanlış ameliyat ceza = TCK 89, TCK 85
çocuğun verdiği zarar, çocuk cam kırdı aile sorumlu = TMK 369
akıl hastasının verdiği zarar = TBK 65
binadan düşen parça zarar, çatıdan düşen, kaldırım çukur düşme = TBK 69
maddi manevi tazminat kaç yıl süre = TBK 72
ölen kişi borç alacak = TMK 599
borcu başkası ödeme, borcu üstlenme = TBK 195, TBK 196
alacağı devretme, alacak satma başkasına = TBK 183, TBK 184
sözleşme değişen şart ekonomik kriz uyarlama, dolar artış sözleşme = TBK 138
borç karşılıklı mahsup, takas = TBK 139
zamanaşımını kesen, borcu kabul etme zamanaşımı = TBK 154
bağış geri alma, hediye geri isteme, bağışladığım evi geri alma = TBK 295, TBK 297
ölünceye kadar bakma, bakma karşılığı ev = TBK 611, TBK 612
emlakçı komisyon, emlakçı ücret = TBK 520, TBK 521
otelde eşya çalındı, otel eşya kayıp = TBK 576, TBK 577
otoparkta araba çizildi, otopark hasar = TBK 579
piyango bahis kumar borcu = TBK 604, TBK 606
adi ortaklık bozma, ortakla iş kurduk, ortağım para vermiyor = TBK 620, TBK 639, TBK 642
vekil hesap vermiyor, vekaletle evimi sattı, vekaletnameyi kötüye kullandı = TBK 506, TBK 508, TBK 504
vekalet iptal, vekaleti geri alma = TBK 512, TBK 42
eser bedel artırma, yüklenici fazla para istiyor = TBK 480, TBK 481
işsahibi vazgeçme tazminat = TBK 484
satış vaadi sözleşmesi = TBK 29, TBK 237
önalım süresi, şufa hakkı kaç ay = TMK 733, TMK 732, TMK 734
geçit hakkı bedel = TMK 747
tarla kira, tarla icara verme = TBK 357, TBK 368
kiracı ailesi ile otururken ölüm, kiracının ölümü eş devam = TBK 333, TBK 356
kiralık evi satma gösterme kiracı izin vermiyor = TBK 319
ihtiyaç tahliye sonra başkasına kiralama = TBK 355
kiraya veren sözleşme feshi eş rıza, kira aile konutu fesih bildirimi = TBK 349, TMK 194
kira iki ihtar, bir yıl iki haklı ihtar = TBK 352
kira alacak eşya hapis = TBK 336, IIK 270
kira ödeme günü, kira ne zaman ödenir = TBK 314
kira stopaj, kiracı yan gider ödememe = TBK 303, TBK 341, TBK 315
kira peşin ödeme, senet isteme kira = TBK 342, TBK 346
evin yarısı eşimin, evi eşinin üzerine yapma = TMK 222, TMK 219
eve para katkı, evin taksitlerini ben ödedim boşanma = TMK 227
boşanma mal davası süre, mal rejimi zamanaşımı = TMK 178, TBK 146
evlilik sözleşmesi, mal ayrılığı sözleşmesi noter = TMK 203, TMK 205, TMK 202
boşanma dava nerede açılır = TMK 168
boşanma dava sırasında nafaka, tedbir nafakası = TMK 169
ayrı yaşama nafaka boşanmadan = TMK 197
eşimin maaşı eve bakmıyor, eş masraf katılmıyor = TMK 196, TMK 186
akıl hastası eş boşanma = TMK 165
suç işleyen eş boşanma, kumar oynayan eş = TMK 163, TMK 166
boşandıktan sonra ne kadar süre evlenemez, üç yüz gün evlenme yasağı = TMK 132
kaç yaşında evlenilir, on altı yaş evlenme = TMK 124
kuzen evlenme, akraba evlenme = TMK 129
nafaka zamanaşımı boşanma sonrası tazminat süre = TMK 178
çocuk soyadı değişme boşanma sonra = TMK 321, TMK 27
çocuğa kötü davranıyor velayet kaldırma = TMK 348, TMK 346
evlat edinilen miras = TMK 500
üvey çocuk miras, üvey anne = TMK 338, TMK 500
evlilik dışı çocuk miras = TMK 498, TMK 301
anne babaya bakma, yardım nafakası, kardeşe nafaka = TMK 364, TMK 365
on sekiz yaşından sonra nafaka, üniversite okuyan çocuk nafaka = TMK 328
nafaka zam oran, nafaka her yıl artış = TMK 330, TMK 176
vasi izin satış, vasi ev satma = TMK 462, TMK 444
vasi değiştirme, vasi şikayet = TMK 461, TMK 483
kayıp kişi öldü sayma, gaiplik = TMK 32, TMK 33
yaş düzeltme, nüfus kayıt düzeltme = TMK 39
cinsiyet değiştirme = TMK 40
dernek kurma kaç kişi = TMK 56, TMK 57
dernek üyelikten çıkarma = TMK 67
vakıf kurma = TMK 101, TMK 102
ismim izinsiz kullanılıyor, kişilik hakkı saldırı gazete haber = TMK 24, TMK 25, TMK 26
saklı pay oran, mirastan mahrum pay ne kadar = TMK 505, TMK 506, TMK 560
babayı öldüren mirasçı, mirastan yoksun = TMK 578
vasiyet açma, vasiyet mahkeme okuma = TMK 596, TMK 597
vasiyeti değiştirme, vasiyetten dönme = TMK 542, TMK 543
hayat sigortası miras = TMK 567, TMK 509
miras açma dava nerede = TMK 576
miras ortaklığı temsilci = TMK 640
ölen kişinin bankadaki para mirasçı = TMK 599, TMK 640
sağken verilen mal hesaba katılır, denkleştirme = TMK 669
yolda para buldum, kayıp eşya buldum = TMK 769, TCK 160
define buldum = TMK 772
arazime ağaç dikti, başkasının arsasına bina yaptı = TMK 722, TMK 724
arsa sınır taşan bina = TMK 725
intifa hakkı oturma babaya, sükna = TMK 794, TMK 823
ipotek kaldırma, borç bitti ipotek = TMK 883
paydaş kira istemiyor, tek hissedar evi kullanıyor kira isteme = TMK 693, TMK 995
komşudan su geçirme, boru geçirme = TMK 744
kuyu kaynak su hakkı = TMK 756
imar tapu kısıtlama şerh = TMK 1009, TMK 1010
iyi niyetli tapu alan = TMK 1023
taşınmaz zilyetlik gasp araba geri = TMK 981, TMK 982
silah çekti, silah gösterme = TCK 106, TCK 170
havaya ateş = TCK 170
intihara teşvik = TCK 84
eşe tecavüz, tecavüz ceza = TCK 102
çocuk istismar = TCK 103
elle taciz, sözlü taciz, otobüste taciz = TCK 105, TCK 102
on beş yaşından büyük rıza = TCK 104
zorla alıkoyma, eve kilitledi, kaçırma ceza = TCK 109
çocuğu kaçırdı eş, velayet çocuk vermiyor ceza = TCK 234, IIK 341
yaşlı terk, hastayı terk ceza = TCK 97
yardım etmeme, kaza yapıp kaçma = TCK 98
kürtaj ceza = TCK 99, TCK 100
eğitim engelleme = TCK 112
iş yaptırmama işyerini basma = TCK 117
din inanç engelleme = TCK 115
ırkçılık nefret = TCK 122, TCK 216
mektup açma, eşimin telefonuna bakma, mesajları okuma = TCK 132, TCK 134, TCK 243
hakaret karşılıklı = TCK 129
gasp ceza, silahla para alma, yağma = TCK 148, TCK 149
çalınan mal satın alma = TCK 165
aç hırsızlık ekmek çalma = TCK 147, TCK 145
baba oğul hırsızlık ceza, eşin malını çalma = TCK 167
çalınan parayı geri ödeme ceza indirim, zararı giderme indirim, etkin pişmanlık = TCK 168
bulunan para vermeme, yanlış gelen para harcama = TCK 160
senedi ödendi tekrar kullandı = TCK 156
imzalı boş kağıt doldurma = TCK 209
iflas hile = TCK 161, TCK 162
yangın çıkarma, evi yakma = TCK 170, TCK 152
çöp dökme çevre kirletme = TCK 181, TCK 182
bozuk gıda satma, sahte içki = TCK 186, TCK 185
sahte para = TCK 197
doğrulanmamış haber yayma, yalan haber = TCK 217/A
kumar oynatma = TCK 228
dilencilik çocuk = TCK 229
nikahsız evlilik iki eş, imam nikahı = TCK 230
tefecilik faizle para verme = TCK 241
ticari sır = TCK 239
zimmet memur para = TCK 247
polis dövdü, polis şiddet = TCK 256, TCK 94
memura direnme, polise direnme = TCK 265
memura hakaret = TCK 125
polise yalan beyan, yanlış kimlik söyleme = TCK 206, TCK 268
suç uydurma = TCK 271
suçu bildirmeme = TCK 278
delil yok etme, delil karartma = TCK 281
suçluyu saklama = TCK 283
cezaevine telefon sokma = TCK 297
firar cezaevi = TCK 292
bayrak yakma = TCK 300
cumhurbaşkanı hakaret = TCK 299
suç örgütü = TCK 220, TCK 314
haksız tahrik indirim, kızgınlıkla vurma = TCK 29
on sekiz yaş altı ceza, çocuk suç kaç yaş = TCK 31
akıl hastası suç = TCK 32
suça teşebbüs = TCK 35
suç ortaklığı, yardım eden ceza, azmettirme = TCK 37, TCK 38, TCK 39
iyi hal indirimi = TCK 62
istemeden öldürme = TCK 22, TCK 85
suç kaç yıl dava zamanaşımı, dava düşme süre = TCK 66
ceza zamanaşımı = TCK 68
hapis para cezası çevrilme = TCK 50, TCK 52
eşya müsadere = TCK 54, TCK 55
polis evimi aradı, arama kararı, gece arama = CMK 116, CMK 118, CMK 119
telefon el konuldu, bilgisayar el koyma, eşya geri alma polis = CMK 134, CMK 127, CMK 131
susma hakkı, ifade verirken avukat = CMK 147, CMK 149
yakalama vatandaş suçüstü = CMK 90
dna örnek kan alma = CMK 75, CMK 76
tanıklık yapmama, eşime karşı tanıklık = CMK 45, CMK 48
tanık gelmezse zorla getirme = CMK 43, CMK 44
adli kontrol imza, yurt dışı yasağı kaldırma = CMK 109, CMK 110, CMK 111
davaya katılma mağdur, müdahil olma = CMK 237, CMK 238
mağdur avukat isteme = CMK 234, CMK 239
sanık duruşmaya gelmezse = CMK 193, CMK 195, CMK 199
hükmün açıklanması geri bırakma itiraz = CMK 231
uzlaştırma teklif kabul süre = CMK 253
savcı dava açmadı, kovuşturmaya yer yok = CMK 172, CMK 173
ceza istinaf süre, ceza kararı itiraz süre = CMK 273, CMK 272
ceza temyiz süre = CMK 291, CMK 286
yeniden yargılama, yeni delil çıktı dava yeniden = CMK 311, HMK 375, HMK 374
seri muhakeme = CMK 250
basit yargılama itiraz = CMK 252, CMK 251
hukuka aykırı delil = CMK 206, CMK 217, HMK 189
gizli kayıt delil olur, ses kaydı mahkeme delil = HMK 189, CMK 217, TCK 133
whatsapp mesajı delil = HMK 199, HMK 202
dava dilekçesi içerik, dava açarken neler yazılır = HMK 119
dava masraf yatırmadı, gider avansı = HMK 120, HMK 114
yanlış mahkemede dava, görevsiz mahkeme = HMK 20, HMK 1
dava değeri artırma, talep artırma, ıslah = HMK 176, HMK 177, HMK 107
belirsiz alacak = HMK 107
kısmi dava = HMK 109
davayı takip etmeme, dava düşer mi üç ay = HMK 150
dava sırasında taraf ölmesi = HMK 55
dava konusu mal satma dava sırasında = HMK 125
süre kaçırma eski hale = HMK 95, HMK 96
adli tatil süre, yaz tatil dava = HMK 102, HMK 103, HMK 104
süre tatile denk gelme = HMK 93, HMK 92
hakim tarafsız değil, hakim değiştirme = HMK 36, HMK 34
tanık listesi, tanık dinletme sınır = HMK 240, HMK 243
yemin teklif = HMK 225, HMK 227
keşif isteme = HMK 288, HMK 290
delil tespiti hızlı, kanıt kaybolmadan tespit = HMK 400, HMK 402
tedbir koydurma satış engelleme, satışı durdurma dava = HMK 389, HMK 390, HMK 394
karar düzeltme yazım hatası, kararda yanlış isim = HMK 304, HMK 305
mahkemede anlaşma, sulh = HMK 313, HMK 315
temyiz sınır, temyiz edilemeyen = HMK 362, HMK 361
adli yardım başvuru belge = HMK 336, HMK 334
haksız dava açana ceza, kötü niyetli dava = HMK 329
senet imza inkar = HMK 208, HMK 211
sahte senet dava = HMK 208, HMK 209, TCK 204
icra dairesi şikayet, icra memuru hata = IIK 16
icra takibi nasıl başlatılır = IIK 58, IIK 42
icra yetki itiraz = IIK 50
menfi tespit, borçlu olmadığını ispat = IIK 72
icraya ödenen parayı geri alma, istirdat = IIK 72
kesin haciz süre, satış isteme süre = IIK 106, IIK 110
bankadaki para haciz, üçüncü kişiye haciz ihbar = IIK 89
haczedilen malı satma ceza = IIK 86, TCK 289
haciz sıra, birden çok alacaklı = IIK 100, IIK 140
ihale itiraz, ihalenin feshi süre = IIK 134
ihtiyati haciz itiraz = IIK 265, IIK 257
rehin araç satış, ipotek satış icra = IIK 145, IIK 148
ipotekli ev icra ödeme emri = IIK 148, IIK 149
kira tahliye icra yolu, ödenmeyen kira icra = IIK 269, IIK 272
konkordato = IIK 285
iflas isteme = IIK 154, IIK 177
çocuk teslim icra = IIK 25, IIK 25/a, IIK 25/b
tahliye kararı erteleme istinaf, icranın durdurulması = IIK 36
ilam zamanaşımı on yıl = IIK 39
kambiyo senedi takip itiraz süre = IIK 168, IIK 169
haksız haciz tazminat = IIK 259, IIK 72
açık cezaevi izin, mahkum izin = INFAZ 92, INFAZ 93, INFAZ 95
mahkum ziyaret = INFAZ 83
mahkum telefon = INFAZ 66
cezanın evde çekilmesi, konutta infaz, ev hapsi = INFAZ 110
para cezası ödenmezse hapis = INFAZ 106
koşullu salıverilme oran, yatar hesaplama = INFAZ 107
infaz hakimi şikayet disiplin cezaevi = INFAZ 48, INFAZ 52
memur atama iptal dava, tayin iptal = IYUK 7, IYUK 33
idare mahkeme yetki = IYUK 32, IYUK 33
idari dava istinaf süre = IYUK 45, IYUK 46
idari dava dilekçe = IYUK 3
mahkeme kararını uygulamayan idare = IYUK 28
sınav iptal dava, ivedi yargılama = IYUK 20/A, IYUK 20/B
vergi inceleme süre, vergi inceleme tutanak = VUK 140, VUK 134
pişmanlıkla beyan = VUK 371
vergi hatası düzeltme = VUK 116, VUK 122, VUK 126
şüpheli alacak = VUK 323
amortisman = VUK 313, VUK 315
işe başlama bildirimi vergi = VUK 153, VUK 168
işi bırakma vergi = VUK 160, VUK 161
defter tutmayan, usulsüzlük cezası = VUK 351, VUK 352
vergi ziyaı = VUK 341, VUK 344
çek zamanaşımı = TTK 814
bono zamanaşımı, senet zamanaşımı = TTK 749, TTK 778
çek kaybolma iptal, senet kaybetme = TTK 757, TTK 818, TTK 651
çek ibraz süresi = TTK 796
şirket kurma sermaye = TTK 332, TTK 580
limited müdür sorumluluk = TTK 553, TTK 644
yönetim kurulu sorumluluk = TTK 553
ortak kar payı vermiyor = TTK 507, TTK 608
ortak bilgi alma, defter inceleme ortak = TTK 437, TTK 614
şirket fesih haklı sebep = TTK 531, TTK 636
limited ortak çıkarma = TTK 640
haksız rekabet, markamı taklit, rakip kötüleme = TTK 54, TTK 55, TTK 56
ticaret unvan benzer = TTK 52
tacir fatura teslim = TTK 21
ticari faiz = TTK 8, TTK 9
sigorta hasar ödemiyor, kasko ödemedi = TTK 1427, TTK 1409
sigorta zamanaşımı = TTK 1420
sigortaya yanlış bilgi = TTK 1435, TTK 1439
kargo kayıp, kargo hasar, nakliye eşya kırıldı = TTK 875, TTK 880, TTK 889
acente denkleştirme, acentelik bitti denkleştirme = TTK 122
avukat dosya vermiyor, avukat dosya saklama = AVUKATLIK 39
avukat iki taraf vekil = AVUKATLIK 38
avukat ücret haciz hapis, avukat ücret ödememe = AVUKATLIK 166, AVUKATLIK 165
avukat reklam = AVUKATLIK 55
avukatlık stajı = AVUKATLIK 15, AVUKATLIK 16
avukat şikayet baro = AVUKATLIK 134, AVUKATLIK 141
avukat olma şart = AVUKATLIK 3
uzlaşma tutanağı avukat ilam = AVUKATLIK 35/A
arabulucu ücret kim öder = ARABULUCULUK 18/A, ARABULUCULUK 7
arabuluculuk anlaşma belge icra = ARABULUCULUK 18
arabulucu toplantı katılmama = ARABULUCULUK 18/A
arabulucu konuşulanlar gizli = ARABULUCULUK 4, ARABULUCULUK 5
kamera kayıt işyeri kişisel veri = KVKK 5, KVKK 10
sağlık verisi = KVKK 6
veri yurt dışı aktarma = KVKK 9
veri sızıntı bildirme, veri güvenliği = KVKK 12
veri sorumlusu kayıt verbis = KVKK 16
izinsiz sms reklam = KVKK 5, KVKK 11
tebligat e tebligat = TEBLIGAT 7/a
tebligat adreste bulunamadı ilan = TEBLIGAT 28, TEBLIGAT 35
tebligat kabul etmeme, tebligat almama = TEBLIGAT 21
şirkete tebligat = TEBLIGAT 12, TEBLIGAT 13
avukata tebligat = TEBLIGAT 11
pazar günü tebligat = TEBLIGAT 33
gösteri yürüyüş izin = ANAYASA 34
anayasa mahkemesi bireysel başvuru = ANAYASA 148
ifade özgürlüğü = ANAYASA 26
özel hayat konut dokunulmaz = ANAYASA 20, ANAYASA 21
seyahat özgürlük yurt dışı çıkış = ANAYASA 23
bedelsiz el atma = ANAYASA 46, ANAYASA 35
işçi alacak dava zorunlu arabulucu = IMK 3
iş mahkemesi görev = IMK 5, IMK 6
hizmet tespiti sgk dava = IMK 4, SGK 86
boşanma istemiyorum ayrılık, ayrılık davası, ayrılık kararı süre = TMK 170, TMK 171, TMK 167
eşimin sevgilisinden tazminat, eşimi aldatan kişi tazminat, üçüncü kişiden manevi tazminat aldatma = TBK 49, TBK 58, TMK 174
kiracı artış oran, yıllık kira artış, beş yıllık kiracı artış, kira güncelleme dava, kira tespit davası = TBK 344, TBK 345
hisse başkasına satış, ortak payını sattı haberim yok, hissedar yabancıya sattı = TMK 732, TMK 733, TMK 734
malımı izinsiz kullanma, evimi işgal eden, işgal tazminatı, ecrimisil, izinsiz oturan çıkarma = TMK 683, TMK 995, TCK 154
oturduğum ev başkası satın aldı, ev satış yeni malik kiracı tahliye, yeni ev sahibi tahliye = TBK 351, TBK 310
kiracı süre bitmeden tahliye, kiracı erken tahliye tazminat, sözleşme bitmeden evden çıkma ne öder = TBK 325
kira sözleşme yazılı, kira sözleşmesi noter, kira kontratı yok = TBK 299, TBK 12
geçmiş kira alacağı süre, geriye dönük kira, kira alacağı zamanaşımı = TBK 147
babam ölmeden evi satış göstermiş, baba evi kardeşe satış, baba sahte satış, miras kaçırma tapu iptal = TBK 19, TMK 565, TMK 560
kiracı öldü tahliye, kiracı vefat eş çocuk oturmaya devam = TBK 333, TBK 356
ihtiyaç tahliye başkasına kira, çıkardıktan sonra yeniden kiraya verdi, kendi oturacaktı başkasına kiraya verdi = TBK 355
haksız işten çıkarma, işten çıkarıldım hak, işten çıkarma tazminat = ISK 18, ISK 17, ISK 21, ISK 20
iş kazası gelir, iş kazası maaş bağlama, iş kazası sakat kalma maaş = SGK 19, SGK 18, SGK 16
ölen yakın maaş, ölen baba maaş bağlama, ölen eş aylık, vefat eden aylık bağlama = SGK 34, SGK 32
malul aylık, malulen emekli çalışamayacak, hastalık çalışamaz emekli = SGK 25, SGK 26
bozuk ürün başvuru, ayıplı ürün şikayet, ürün bozuk satıcı değiştirmiyor = TUKETICI 11, TUKETICI 68, TUKETICI 8
aynı ürün sürekli bozuluyor, ürün tamirden sonra tekrar bozuldu = TUKETICI 11, TUKETICI 56
banka masraf iade, banka dosya masrafı, banka komisyon kesti, banka habersiz ücret kesti = TUKETICI 4, TUKETICI 31, TUKETICI 5
yeni daire kusur, sıfır ev kusur, yeni ev çatlak rutubet, müteahhitten alınan ev ayıp = TBK 478, TBK 475, TUKETICI 11, TBK 219
ikinci el araç gizli ayıp, ikinci el araç hasar, kilometre düşürme araç, ikinci el araba sorunlu çıktı = TBK 219, TBK 223, TBK 225, TBK 227
tamir süre teslim ürün, serviste bekleyen ürün, tamire verilen ürün kaç gün, servis yedek parça = TUKETICI 58, TUKETICI 56, TUKETICI 11
istemediğim ürün geldi, istemediğim ürün fatura, sipariş vermeden gönderme = TUKETICI 7, TBK 7
internetten alınan ürün kargo kırık, internetten alınan ürün gelmedi, internet sipariş teslim edilmedi, siparişim gelmiyor = TUKETICI 48, TUKETICI 8
kredi kart limit artırma, kart limit izinsiz = TUKETICI 31, TUKETICI 26
kredi taksit gecikme, kredi borcu geç ödeme banka tüm borç, kredi ödeyemiyorum = TUKETICI 28
kredi sözleşme cayma, krediden vazgeçme = TUKETICI 24
ölen borç mal çok, ölen kişinin borcu malından fazla, borca batık miras = TMK 605, TMK 606, TMK 609
miras ret süre kaçırma, mirası reddetmek için geç kaldım = TMK 606, TMK 605, TMK 615, TMK 610
mirasçı pay ayırma, miras tapu hisse ayırma, mirasçı ortaklık bitirme, miras tarla bölüşme = TMK 642, TMK 644, TMK 698
miras yönetim mirasçı anlaşamıyor, miras malları kim yönetir, miras temsilci atama = TMK 640
mirasçı ölene karşı suç, mirasçı babayı dövdü, mirasa layık değil, mirasçı kötülük yaptı = TMK 578, TMK 510
eşim öldü ev kimde kalır, ölen eşin evinde oturma hakkı, sağ kalan eş ev = TMK 652, TMK 240
eşim öldü miras pay, eş mirasta payı = TMK 499
doğmamış çocuk miras, cenin mirasçı = TMK 582, TMK 28, TMK 643
mirasçısı olmayan kişi, kimsesi olmayan mirasçı yok devlete kalır, hiç mirasçı yok = TMK 501
belirli malı vasiyet, vasiyetle ev bırakma, vasiyetle tek mal = TMK 517, TMK 600
vasiyet uygulama, vasiyet yerine getiren görevli = TMK 550, TMK 552
miras payını satma yabancı, mirasçı payını üçüncü kişiye sattı, miras hisse devir = TMK 677
hayat sigortası miras = TMK 509, TMK 567
haksız gözaltı beraat, haksız tutuklu kaldım beraat tazminat, suçsuz yere tutuklama = CMK 141, CMK 142
eşyama zarar verdi, araca zarar verdi, camı kırdı zarar, arabaya zarar, bilerek kırdı = TCK 151, TCK 152, TBK 49
çocuk ceza sorumluluk, çocuk kaç yaşında ceza alır, çocuk suç işlerse = TCK 31
önödeme, ön ödeme = TCK 75
suç zamanaşımı, suç kaç yılda düşer = TCK 66, TCK 67, TCK 68
kaza ölüm yakın tazminat, ölümlü kaza tazminat, kazada ölen yakın, ölüm destekten yoksun = TBK 53, TBK 56
kaza sakat kalma, kaza yaralanma tazminat, kaza kalıcı sakat, çalışma gücü kaybı tazminat = TBK 54, TBK 56
kaza ölüm ceza = TCK 85
kaza yaralama ceza, kazada birini yaralama = TCK 89
kaza kusur tazminat, kendi kusur tazminat azalma, ortak kusur = TBK 52
manevi tazminat ne kadar, manevi tazminat miktar = TBK 56, TBK 58
tazminat süre, tazminat dava süre, tazminat zamanaşımı = TBK 72
çukur araç zarar, yolda çukur, kaldırımda düştüm, belediye çukur = TBK 69, IYUK 13
hayvan kaza, yola çıkan hayvan araç zarar, inek araba kaza = TBK 67, TCK 177
sigorta yanlış beyan, sigorta poliçe eksik bilgi, sigorta poliçe geçersiz = TTK 1435, TTK 1439, TTK 1440
sigorta ödemiyor, sigorta hasar eksik ödeme, sigorta şirketi parayı vermiyor = TTK 1427, TTK 1409
tehlikeli araç kullanma, drift, makas atma, hız yapma suç, trafik tehlike = TCK 179, TCK 180
kaza yapıp kaçtı, çarpıp kaçan sürücü, sürücü kaçtı = TCK 98
taahhüt tutmama ödeme, ödeme taahhüdü bozma, icrada söz verip ödememe = IIK 340
hacizde başkasının eşyası, evdeki eşya bana ait değil haciz, babamın borcu eşyama haciz = IIK 96, IIK 97, IIK 99
borç yok ödedim iade, borçlu olmadığım para ödeme geri alma, fazla ödeme iade, yanlışlıkla ödeme = TBK 78, TBK 77, IIK 72
mal kaçırma tedbir, borçlu kaçıyor haciz, dava bitmeden haciz = IIK 257
haciz değer itiraz, kıymet takdiri itiraz, mal düşük değer itiraz icra = IIK 128/a, IIK 128, IIK 87
haczedilen mal kendim satma, borçlu haciz mal satış yetki = IIK 111/a
borçlunun malı yok, borçludan alacak mal çıkmadı, aciz belgesi, borçlu ödeyecek durumda değil alacak = IIK 143, IIK 105
borçlu malını devretti, borçlu malını başkasına sattı, borçlu evi karısına devretti = IIK 277, IIK 280, IIK 278
konkordato takip durma, konkordato süre haciz = IIK 294, IIK 288
icra eski zamanaşımı, eski icra dosyası, icra dosya kaç yıl = IIK 39, IIK 78, IIK 33/a, IIK 71
kefil doğrudan takip, alacaklı önce kefile gelir, borçlu dururken kefil takip = TBK 586, TBK 585, TBK 590
kefil ne kadar sorumlu, kefil sorumluluk sınır = TBK 589, TBK 583, TBK 586
sözleşme yazılı, sözlü sözleşme geçerli, sözlü anlaşma = TBK 12, TBK 13, TBK 14
borç geç ödeme, borcunu zamanında ödemeyen, borç gecikme faiz = TBK 117, TBK 120, TBK 118
alacak ne zaman düşer, alacak süre, alacak zamanaşımı, eski alacak = TBK 146, TBK 147
zarar tazminat, birine zarar verme tazminat, zararımı istiyorum dava = TBK 49, TBK 50
zor durum sözleşme, zor durumda imza, çaresizlikten imzaladım, çok ucuza sattırdılar = TBK 28
ticaret unvanı kullanma, şirket ismim kopyalandı = TTK 52, TTK 50
birlikte borçlanma, iki kişi borç, ticari birlikte borç = TBK 162, TBK 163, TTK 7
limited hisse satış, limited pay devir noter = TTK 595
limited ortak çıkma, limited şirketten ayrılma = TTK 638
şirket ortak çıkarma, ortağı şirketten atma = TTK 640
ortak şirket hesap göremiyor, ortak şirket bilgi alma, şirket defterini göstermiyor = TTK 437, TTK 614
şirket kar payı, kar payı dağıtmıyor = TTK 507, TTK 608, TTK 509
şirket ortaklar anlaşamıyor fesih, şirket kapatma dava, şirket haklı fesih = TTK 531, TTK 636
ticari mal ayıp süre, tacir ayıplı mal ihbar, toptan alınan mal bozuk = TTK 23
devlet arsama el koydu bedel, belediye arsamdan yol geçirdi, kamulaştırmasız el atma = ANAYASA 46, ANAYASA 35
idare işlem dava durdurma, dava açtım işlem devam, işlem uygulanmasın, yürütmeyi durdurma = IYUK 27
vergi dava kaybetme, vergi davası istinaf, idare davası reddedildi = IYUK 45, IYUK 46
beyan itiraz vergi, kendi beyanıma dava, ihtirazi kayıt = VUK 378
sınav soru hata, sınav sonuç itiraz, kpss iptal dava = IYUK 20/B, IYUK 7
memur disiplin ceza, disiplin cezası iptal = IYUK 7, IYUK 2, ANAYASA 129
idare hata zarar, devletin hatası zarar, kamu zarar tazminat = IYUK 13, IYUK 12, ANAYASA 125
vergi ceza indirim dava açmadan, vergi cezası erken ödeme = VUK 376
sahte banka link, sahte site bilgi girdim, kart bilgisi verdim dolandırıcı = TCK 158, TCK 245
hesap kiralama, hesabımı başkasına kullandırdım, iban kiralama suç = TCK 158, TCK 245, TCK 39
hesabımdan para çekildi, hesabımdan habersiz havale, bilgim dışında para transfer = TCK 245, TCK 158, TCK 142
veri izinsiz kullanma, veri şikayet başvuru, veri izinsiz işleme, bilgilerimi sattılar = KVKK 11, KVKK 13, KVKK 14, TCK 136
veri sızdırma, veri çalınma şirket, sitenin verileri sızdı = KVKK 12
veri rıza geri alma, veri izin geri alma, veri silme = KVKK 7, KVKK 11
veri sorumlu kayıt, veri sicil = KVKK 16
ekran görüntüsü delil, mesaj delil mahkeme, yazışma delil = HMK 199, HMK 202, HMK 189
telefon inceleme polis, bilgisayar inceleme, telefonuma bakabilir polis = CMK 134
mesaj izinsiz okuma, yazışma izinsiz paylaşma, özel mesaj yayma = TCK 132, TCK 134
ölü rahatsız, ölüye hakaret = TCK 130
vekaletname sunmama, vekaletnamesiz dava = HMK 77, HMK 76
kiracı boyasız, kiracı ev teslim boya = TBK 334, TBK 335
nafaka ödenmiyor, eski eş nafaka ödemiyor = IIK 344
kıdem ölüm işçi, ölen işçi kıdem aile, vefat işçi kıdem = ISK 120, ISK Geçici 6, TBK 440
evlenme kıdem, askerlik kıdem, emekli kıdem, kadın evlenince işten ayrılma = ISK 120, ISK Geçici 6
ücretsiz izin zorla, işveren ücretsiz izne çıkardı = ISK 22, ISK Geçici 10
asgari ücret gösterme sigorta, ücret elden sigorta düşük, bordroda düşük ücret = SGK 86, SGK 80, ISK 37, ISK 32
sgk prim yatırmıyor işveren, işveren sigortamı yatırmıyor = SGK 88, SGK 86, ISK 24
işveren baskı istifa, zorla istifa, zorla imza istifa dilekçe = ISK 24, TBK 37, ISK 18
işveren hakaret, işveren küfür = ISK 24, TCK 125
tatil günü çalışma, pazar çalışma zorunlu = ISK 46, ISK 44
yemek servis ücret kaldırma, işveren yemek parası kesti = ISK 22, ISK 62
fazla mesai kaç saat yıl, fazla mesai sınır = ISK 41
yıllık izin kullandırmıyor, yıllık izin vermiyor = ISK 53, ISK 56, ISK 103
fesih yazılı bildirim, işten çıkarma sebep göstermeden, savunma almadan işten çıkarma = ISK 19, ISK 18
işyeri kapandı tazminat, işyeri taşındı = ISK 22, ISK 6, ISK 17
otuz işçi altı işe iade, altı ay kıdem işe iade = ISK 18
anne baba vasi, alzheimer anne vasi, yaşlı baba malını satıyor = TMK 405, TMK 406, TMK 408
savurgan kumar vasi, alkol bağımlısı kısıtlama = TMK 406
çocuk mal anne baba satış, çocuğun parası = TMK 352, TMK 354, TMK 356
velayet teyze dede, velayet anneanne = TMK 337, TMK 348, TMK 404
çocuk yurt dışı çıkarma izin, çocuk pasaport baba izin = TMK 336, TMK 182, TMK 323
babalık dna test, evlilik dışı çocuk nüfus baba = TMK 301, TMK 295, TMK 303
çocuk tanıma = TMK 295
nafaka eski eş evlendi, nafaka evlenince kesilir, nafaka birlikte yaşıyor = TMK 176
iştirak nafaka süre, nafaka kaç yaşa kadar = TMK 328
eş çalışma izin, eşim çalışmama izin vermiyor = TMK 192
eş ev temsil borç, eşim adıma borç yaptı = TMK 188, TMK 189
evlenme yasak, nikah iptal, evlilik geçersiz = TMK 145, TMK 148, TMK 129
kandırarak evlenme, evlenirken hastalık gizleme = TMK 149, TMK 150
takı erkek kadın, altınlarımı geri istiyorum, bozdurulan altın = TMK 220, TMK 226
boşanma araba kime, boşanma banka para, emekli ikramiyesi boşanma = TMK 219, TMK 228, TMK 236
boşanma aile konutu kim oturur, boşanma ev tahsis = TMK 254, TMK 169, TMK 197
kamu davasının ertelenmesi, kdae karar itiraz, dava açılmasını erteleme beş yıl = CMK 171, CMK 173
işçi alacağı faiz, ücret faiz, kıdem faiz = ISK 34, ISK 120
devlet malına zarar, kamu malına zarar = TCK 152
kaza yeri terk, kazadan sonra kaçma = TCK 98
bağkur borcu ödememe, sgk borç taksit, prim borcu ödeyememe = SGK 88, SGK 89
aleyhe bozma, aleyhe bozma yasağı = CMK 283, CMK 307, IYUK 49
ceza mahsup, tutuklu kalınan gün cezadan düşer = TCK 63, TCK 16
dna testi mahkeme = HMK 292, CMK 75, CMK 78, TMK 284
kar payı, kar payı nasıl alınır = TTK 507, TTK 508, TTK 608, TTK 509
yurt dışı çıkış yasağı, yurt dışı yasak kaldırma = CMK 109, CMK 110, CMK 111
ceza dava açma, savcılığa şikayet = CMK 158, CMK 170, CMK 175
kiracı anahtar teslim, ev sahibi anahtar almıyor, ev sahibi parayı almıyor = TBK 334, TBK 106, TBK 107
vekaletname iptal, vekaletname çıkarma, avukata vekalet = TBK 512, TBK 504, HMK 76, HMK 81
tapu satıcı vazgeçti, ev satıcısı vazgeçti = TBK 237, TBK 177, TBK 178, TBK 29
kira sözleşme uzatma, kira sözleşme kaç yıl uzar = TBK 347, TBK 344
kira yükseltme, kira yükseldi, bölgede kira yükseldi, kira düşük kaldı, emsal kira = TBK 344, TBK 345
kiracı apartman şikayet, apartman kiracıdan şikayetçi = TBK 316, KMK 18, KMK 24
ev sahibi evde değişiklik, ev sahibi tadilat yapma kiracı izin = TBK 320
kombi tamir, musluk tamir, küçük tamir kiracı, tesisat gider tıkandı, su borusu patladı kiralık = TBK 301, TBK 317, TBK 305, TBK 306
kiracı senet verme, kira senet imzalama = TBK 342, TBK 346
ev sahibi hangi masraf, kiralık ev masraf kim öder, kiracı ev sahibi masraf = TBK 303, TBK 302, TBK 341, TBK 317
ev sahibi su kesti, ev sahibi elektrik kesti kiracı = TBK 301, TCK 113, TBK 309
rapor alan işçi ücret, hasta işçi ücret kesme, rapor gün ücret = SGK 18, ISK 48
haftada altı gün çalışma, haftada kaç gün çalışma = ISK 46, ISK 63
yıllık izin ihbar süre düşme, ihbar süresinde yıllık izin kullandırma = ISK 59
iş mahkeme hangi dava, iş mahkemesi görevli = IMK 5, IMK 6
derdestlik, aynı dava iki kere açma = HMK 114
tefrik, davaların ayrılması = HMK 167
terditli dava, kademeli dava = HMK 111
aynı ürün ayıp, ürün tekrar bozuldu = TUKETICI 11, TUKETICI 56, TUKETICI 8
mirasçı anlaşamıyor mal kim bakacak = TMK 640
mirasçı yok mal kime kalır, kimsesiz kişinin malı = TMK 501
veri izinsiz başvuru, verilerim nereye şikayet = KVKK 13, KVKK 14, KVKK 11
yabancı dil belge çeviri = HMK 223
hediye çeki, kampanya hediye verilmedi = TUKETICI 53
elektrik su aboneliği iptal, abonelik ölen kişi = TUKETICI 52
nafaka öder kadın, erkek nafaka alır = TMK 175
borcu ödemezsem hapse girer miyim, borçtan hapis = ANAYASA 38, IIK 340, IIK 76
evlilik vaadiyle kandırma, evlenme vaadiyle para alma = TCK 157, TCK 158
memur dilekçe almıyor, memur görevini yapmayan, memur işimi yapmıyor = TCK 257, TCK 121
ortak hesap vermiyor şirket, ortak parayı kendine alıyor şirket = TTK 437, TTK 614
ev ortak kardeş satmak istemiyor, tapu yarısı kardeş satış, tapuda ortak satmıyor = TMK 698, TMK 699, TMK 642
anne akıl hastası, baba akıl hastası, yaşlı anne işleri yürütme, yakınım kendi işini göremiyor = TMK 405, TMK 408, TMK 426
borçlu evi devir, borçlu mal devir, borçlu evi eşine devir, borçlu evi kardeşine devir = IIK 277, IIK 280, IIK 278
baba evi devir kardeş, baba tapu devir, anne evi kardeşe devir = TBK 19, TMK 565, TMK 560
icra eşya alma, icra ev eşya, haciz ev eşya = IIK 82
tapu devir sahte vekalet = TMK 1025, TMK 1024
işyeri devir işçi = ISK 6, TBK 428
alacak devir = TBK 183, TBK 184
kira sözleşme devir, kira devir = TBK 323
tenkis süre, tenkis zamanaşımı = TMK 571, TMK 560
eşim şiddet uyguluyor, kocam dövüyor, eşim dövüyor koruma, eş şiddet uzaklaştırma, evden uzaklaştırma, eşim tehdit ediyor uzaklaştırma, aile içi şiddet, şiddet gören kadın = AILE 5, AILE 4, AILE 8
uzaklaştırma kararı nasıl alınır, koruma kararı nereden alınır, uzaklaştırma başvuru = AILE 8, AILE 5, AILE 4
uzaklaştırma kararına uymama, uzaklaştırma ihlal = AILE 13
uzaklaştırma itiraz, uzaklaştırma kararını kaldırma = AILE 9, AILE 8
trafik ceza itiraz, park ceza itiraz, trafik cezasına nereye itiraz, para cezasına itiraz, idari ceza itiraz = KABAHATLER 27, KABAHATLER 28, KABAHATLER 29
trafik ceza ödeme süre, trafik cezası indirim = TRAFIK 115, KABAHATLER 17
trafik ceza tebliğ, plakaya ceza = TRAFIK 116, TRAFIK 114
alkollü araç ehliyet, alkol ehliyet el koyma, alkolmetre = TRAFIK 48, TCK 179
ehliyetsiz araç kullanma ceza, ehliyetsiz araç kullanma, ehliyetsiz = TRAFIK 36
hız ceza, hız yapma ceza, radar ceza = TRAFIK 51
kaza araç sahibi sorumlu, araç sahibi kaza tazminat, başkasına verilen araç kaza = TRAFIK 85, TRAFIK 86
kaza sigorta ödemiyor, trafik sigorta tazminat, kaza sigorta dava = TRAFIK 97, TRAFIK 99, TRAFIK 91
trafik kaza zamanaşımı, kaza tazminat zamanaşımı, kaza dava süre, kaza yıl tazminat = TRAFIK 109, TBK 72
trafik kaza mahkeme, kaza dava hangi mahkeme = TRAFIK 110
kaza yapınca ne yapmalı, kazaya karışan sürücü = TRAFIK 81
araç satış noter, araç devir noter = TRAFIK 20
yabancı ülkede boşanma, yurt dışında boşanma, yurt dışında boşanma tanıma, tanıma tenfiz dava, yurtdışı mahkeme karar, yabancı mahkeme karar = MOHUK 58, MOHUK 50, MOHUK 54
yabancı eş boşanma, yabancı eş boşanma hangi hukuk = MOHUK 14
yabancıyla evlenme, yabancı eş evlenme = MOHUK 13
yabancı miras, yurtdışı miras = MOHUK 20
vergi ödeme emri, vergi borcu icra = AATUHK 55, AATUHK 58, AATUHK 62
vergi dairesi haciz, vergi borcu banka hesap haciz, vergi borcu maaş haciz = AATUHK 79, AATUHK 62, AATUHK 71
vergi borcu taksit, vergi borcu erteleme, vergi borcu ödeyemiyorum = AATUHK 48
şirket vergi borcu ortak, limited ortak vergi borcu, şirket vergi borcu müdür = AATUHK 35, AATUHK Mükerrer 35, VUK 10
vergi borcu zamanaşımı = AATUHK 102, VUK 114
dava masrafı eksik yatırma, harç eksik, harç yatırmama = HARCLAR 30, HARCLAR 32, HMK 120
davadan vazgeçme harç, feragat harç, dava kabul harç, sulh harç = HARCLAR 22, HARCLAR 31
işçi dava harç, işçi harç muaf = HARCLAR 123, HARCLAR 33
yere çöp atma, çöp atma ceza, sokağa çöp = KABAHATLER 41
bıçak taşıma ceza, bıçak taşıma, bıçak yakalanma ceza, bıçak ceza = KABAHATLER 43/C, KABAHATLER 43
sokakta sarhoş ceza, sarhoş rahatsız etme = KABAHATLER 35
polise kimlik göstermeme, kimlik göstermeme ceza = KABAHATLER 40
duvara yazı ceza, duvara afiş = KABAHATLER 42
dilenci ceza, dilenme = KABAHATLER 33, TCK 229
üçüncü kişinin elindeki mal haciz = IIK 99, IIK 89
bina yıkılması sorumluluk, yıkılan bina tazminat = TBK 69
yasal faiz ne kadar, kanuni faiz oran, sözleşmede faiz yazmıyor = FAIZ 1, FAIZ 2
"""
