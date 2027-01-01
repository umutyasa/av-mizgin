#!/usr/bin/env python3
"""Sürüm 44'ü kurar, örnek kayıtlarla doldurur, yeni asıl sürümü üzerine kurar ve hiçbir kaydın kaybolmadığını denetler.
kullanım: yukseltme.py <v44.apk> <asil.apk>   (açık bir sanal telefon gerekir)"""
import hashlib, json, os, re, sqlite3, subprocess, sys, tempfile, time

from telefon import API, PKG, VERI, ac, acilis_suresi, cokme, hazirlik_suresi, ileti_ertele, izin_ver, kok, sh

DB = "mevzuat2.db"
TABLOLAR = ["dosya", "durusma", "tahsilat", "masraf", "belge", "madde_not", "favori", "karar_kayit"]
KIMLIKLI = TABLOLAR[:5]
T = tempfile.mkdtemp()


def bekle_yuklensin(surum):
    """Kanunların kullanıma hazır olmasını bekler, kaç saniye sürdüğünü döner."""
    bas = time.time()
    while time.time() - bas < 300:
        veri = sh("shell", "cat", f"{VERI}/shared_prefs/veri.xml", kontrol=False)
        # Eski sürümler sayı, yeniler "uygulama-kanun" sürümünü yazar
        if f'name="surum" value="{surum}"' in veri or f'name="baslikSurumu">{surum}-' in veri:
            return time.time() - bas
        time.sleep(0.3)
    sys.exit("Kanun verisi yüklenmedi:\n" + sh("logcat", "-d", "-b", "crash"))


def db_cek():
    for f in os.listdir(T):
        if f.startswith(DB):
            os.remove(os.path.join(T, f))
    for ek in ("", "-wal", "-shm"):
        sh("pull", f"{VERI}/databases/{DB}{ek}", T, kontrol=False)
    return sqlite3.connect(os.path.join(T, DB))


def dokum(c):
    """Bütün kayıtlar; sonradan eklenen sütunlar ayrıca denetlenir."""
    def sutun(t):
        return ",".join(r[1] for r in c.execute(f"PRAGMA table_info({t})") if r[1] not in ("kimlik", "telefon", "eposta", "hatirlat"))
    return {t: sorted(map(repr, c.execute(f"SELECT {sutun(t)} FROM {t}"))) for t in TABLOLAR}


kok()
sh("uninstall", PKG, kontrol=False)
sh("logcat", "-b", "crash", "-c")
print(sh("install", sys.argv[1]).strip())
ac(); eski_ilk = bekle_yuklensin(44); time.sleep(2)
sh("shell", "am", "force-stop", PKG)

sahip = sh("shell", "stat", "-c", "%U:%G", VERI).strip()
gun = 86_400_000
simdi = int(time.time() * 1000)
c = db_cek()
c.executescript(f"""
INSERT INTO dosya(id,muvekkil,karsiTaraf,mahkeme,esas,konu,ucret,kapali,notlar,eklenme) VALUES
 (1,'Ayşe Yılmaz','Örnek Ltd.','Ankara 5. İş Mahkemesi','2026/12','İşe iade',45000.5,0,'not ''tırnaklı''',{simdi - 9 * gun}),
 (2,'Mehmet Demir','','İzmir 2. Aile Mahkemesi','2026/77','',30000,0,'',{simdi - 5 * gun}),
 (7,'Kapalı Dosya','','','','',0,1,'',{simdi - 90 * gun});
INSERT INTO durusma(id,dosyaId,zaman,aciklama) VALUES (9,77,5,'dosyası silinmiş eski kayıt'),(1,1,{simdi + 12 * gun},'Tanık'),(2,2,{simdi + 30 * gun},''),(3,7,{simdi + 15 * gun},'kapalı dosyada'),(4,1,{simdi - 40 * gun},'geçmiş');
INSERT INTO tahsilat(id,dosyaId,tutar,zaman,aciklama) VALUES (1,1,12500.75,{simdi - 3 * gun},'1. taksit'),(2,2,30000,{simdi - 2 * gun},''),(3,1,0.1,{simdi},'');
INSERT INTO masraf(id,dosyaId,tutar,zaman,aciklama) VALUES (1,1,1850,{simdi - gun},'harç');
INSERT INTO belge(id,dosyaId,ad,dosyaAdi,zaman) VALUES (1,1,'Vekâletname.pdf','1_vek.pdf',{simdi - gun});
INSERT INTO madde_not(kod,no,metin,renk,guncelleme) VALUES ('TMK','166','Kusur',1,{simdi}),('TTK','608','eksikti',2,{simdi}),('SGK','Geçici 6','boştu',0,{simdi}),('KMK','Geçici 3','taşınacak',3,{simdi}),('VUK','53','taşınacak',0,{simdi});
INSERT INTO favori(kod,no,baslik,eklenme) VALUES ('TCK','81','Kasten öldürme',{simdi}),('TBK','522','Ücretin belirlenmesi',{simdi}),('AVUKATLIK','32','eski başlık',{simdi});
INSERT INTO karar_kayit(id,daire,esas,karar,tarih,mahkeme,sonuc,tur,metin,eklenme) VALUES ('k1','12. Hukuk Dairesi','2024/1','2025/2','01.02.2025','Ankara','ONAMA','İtiraz','{"Uzun karar metni. " * 4000}',{simdi});
""")
c.execute("UPDATE sqlite_sequence SET seq = 25 WHERE name = 'dosya'")  # 8-25 numaralı dosyalar silinmiş
c.commit(); c.execute("PRAGMA wal_checkpoint(TRUNCATE)"); once = dokum(c); c.close()
sh("shell", "rm", "-f", f"{VERI}/databases/{DB}-wal", f"{VERI}/databases/{DB}-shm")
sh("push", os.path.join(T, DB), f"{VERI}/databases/{DB}")

belge = os.path.join(T, "vek"); open(belge, "wb").write(os.urandom(300_000)); ozet = hashlib.md5(open(belge, "rb").read()).hexdigest()
sh("shell", "mkdir", "-p", f"{VERI}/files/belgeler"); sh("push", belge, f"{VERI}/files/belgeler/1_vek.pdf")

# Sürüm 44 biçiminde üç hatırlatma: bir süre, bir açık dosyanın duruşması, bir kapalı dosyanın duruşması.
def hatirlatma_yaz(*kayitlar):
    hx = os.path.join(T, "hatirlatma.xml")
    satir = "".join("<string>" + "&#1;".join(map(str, (ms, kod, metin, "eski tarih"))) + "</string>" for ms, kod, metin in kayitlar)
    open(hx, "w", encoding="utf-8").write(
        f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n<set name=\"liste\">{satir}</set>\n</map>\n")
    sh("push", hx, f"{VERI}/shared_prefs/hatirlatma.xml")
    sh("shell", "chown", "-R", sahip, f"{VERI}/databases", f"{VERI}/files", f"{VERI}/shared_prefs")
    sh("shell", "restorecon", "-R", VERI, kontrol=False)


hatirlatma_yaz(
    (simdi + 10 * gun, 101, "Yarın son gün: İstinaf başvurusu"),
    (simdi + 11 * gun, 102, "Yarın duruşma: Ayşe Yılmaz"),
    (simdi + 14 * gun, 103, "Yarın duruşma: Kapalı Dosya"),
)

# Sürüm 44 doldurulmuş veritabanıyla açılabiliyor mu?
ac(); time.sleep(8)
if not sh("shell", "pidof", PKG, kontrol=False).strip():
    sys.exit("Sürüm 44 örnek kayıtlarla açılmadı:\n" + sh("logcat", "-d", "-b", "crash"))
eski_sure = acilis_suresi()
sh("shell", "am", "force-stop", PKG)

ileti_ertele()
surum = re.search(r"versionCode='(\d+)'", subprocess.run([sorted(__import__("glob").glob(os.environ["ANDROID_HOME"] + "/build-tools/*/aapt2"))[-1], "dump", "badging", sys.argv[2]], capture_output=True, text=True).stdout).group(1)
print("yeni sürüm:", surum, sh("install", "-r", sys.argv[2]).strip())
izin_ver(); ac(); yeni_ilk = bekle_yuklensin(surum); time.sleep(3)
kurulu = sh("shell", "cat", f"{VERI}/shared_prefs/hatirlatma.xml", kontrol=False)
alarm = sh("shell", "dumpsys", "alarm")
sh("shell", "am", "force-stop", PKG)
c = db_cek(); sonra = dokum(c)
tablolar = {r[0]: r[1] for r in c.execute("SELECT name, sql FROM sqlite_master WHERE type = 'table'")}
sayac = c.execute("SELECT seq FROM sqlite_sequence WHERE name = 'dosya'").fetchone()[0]

hata = []
# Kanunlar artık ayrı dosyada; kişisel veritabanında kalmamalı. Tutarlar kuruş, silinmiş dosyaların numarası yeniden verilmez.
if "madde" in tablolar or "taslak" not in tablolar or any(x.endswith("_yeni") for x in tablolar):
    hata.append(f"tablolar yanlış: {sorted(tablolar)}")
if sayac != 25:
    hata.append(f"dosya numarası sayacı {sayac}, 25 kalmalıydı")
kanun = sh("shell", "ls", f"{VERI}/no_backup", kontrol=False).split()
if kanun != [f"kanun-{surum}.db"]:
    sys.exit(f"kanun dosyası açılmamış: {kanun}")
sh("pull", f"{VERI}/no_backup/{kanun[0]}", os.path.join(T, "kanun.db"))
maddeler = sqlite3.connect(os.path.join(T, "kanun.db")).execute("SELECT COUNT(*) FROM madde").fetchone()[0]
if c.execute("SELECT COUNT(*) FROM dosya WHERE telefon != '' OR eposta != ''").fetchone()[0] or c.execute("SELECT COUNT(*) FROM durusma WHERE hatirlat != '1'").fetchone()[0] or "gorev" not in tablolar:
    hata.append("yeni sütun ya da iş tablosu yanlış")
for t in KIMLIKLI:
    k = [r[0] for r in c.execute(f"SELECT kimlik FROM {t}")]
    if not k or len(set(k)) != len(k) or not all(re.fullmatch(r"e\d+(-\d+){1,2}", x) for x in k):
        hata.append(f"{t} kimlikleri yanlış: {k}")
kopya = sh("shell", "ls", f"{VERI}/files/db_kopya", kontrol=False).split()
if len(kopya) != 1 or not kopya[0].startswith("v6-"):
    hata.append(f"değişiklikten önceki kopya alınmadı: {kopya}")
else:
    sh("pull", f"{VERI}/files/db_kopya/{kopya[0]}", os.path.join(T, "kopya.db"))
    k = sqlite3.connect(os.path.join(T, "kopya.db"))
    if k.execute("PRAGMA integrity_check").fetchone()[0] != "ok" or dokum(k) != once:
        hata.append("değişiklikten önceki kopya kayıtlarla aynı değil")
# Numarası düzelen maddenin notu ve favorisi yeni numaraya geçer, favorinin başlığı bugünkü metinden gelir; başka hiçbir şey değişmez.
veri = {(k["kod"], m["no"]): m["baslik"] for k in json.load(open("tools/mevzuat.json", encoding="utf-8")) for m in k["maddeler"]}
TASINAN = {("KMK", "Geçici 3"): "5711:Geçici 3", ("VUK", "53"): "53-55", ("AVUKATLIK", "32"): "32-33"}
TUTAR = {"dosya": 6, "tahsilat": 2, "masraf": 2}  # tutar sütununun yeri
def yeni(t, satir):
    r = list(eval(satir))
    if t in TUTAR:
        r[TUTAR[t]] = round(r[TUTAR[t]] * 100)
        return repr(tuple(r))
    r[1] = TASINAN.get((r[0], r[1]), r[1])
    if t == "favori":
        r[2] = veri[r[0], r[1]]
    return repr(tuple(r))
for t in TABLOLAR:
    olmali = sorted(yeni(t, x) for x in once[t]) if t in ("madde_not", "favori") or t in TUTAR else once[t]
    if olmali != sonra[t]:
        hata.append(f"{t} değişti:\n beklenen {olmali}\n gelen {sonra[t]}")
beklenen = len(veri)
if maddeler != beklenen:
    hata.append(f"madde sayısı {maddeler}, beklenen {beklenen}")
if sh("shell", "md5sum", f"{VERI}/files/belgeler/1_vek.pdf").split()[0] != ozet:
    hata.append("belge dosyası değişti")
if "durusma:1" not in kurulu or "durusma:2" not in kurulu:
    hata.append("açık dosyaların duruşma hatırlatması kurulmadı:\n" + kurulu)
if "son gün: İstinaf başvurusu" not in kurulu:
    hata.append("sürüm 44'te kurulan süre hatırlatması kayboldu:\n" + kurulu)
if "Kapalı Dosya" in kurulu or "durusma:3" in kurulu or "durusma:4" in kurulu:
    hata.append("kapalı dosyaya ya da geçmiş duruşmaya hatırlatma kuruldu:\n" + kurulu)
if alarm.count(f"{PKG}/.HatirlatAlici") + alarm.count(f"{PKG}/com.umutyasa.avmizgin.HatirlatAlici") < 2:
    hata.append("alarm kurulmadı")
if cokme():
    hata.append("çökme kaydı var:\n" + cokme()[-3000:])
if hata:
    sys.exit("YÜKSELTME BAŞARISIZ\n" + "\n".join(hata))
print("Yükseltme tamam:", {t: len(v) for t, v in sonra.items()}, "madde", maddeler)
print(f"Kanunların hazır olması: sürüm 44 {eski_ilk:.1f} sn, yeni sürüm {yeni_ilk:.1f} sn (güncellemeden sonraki ilk açılış). Yeni sürümde sonraki açılış: {hazirlik_suresi()}")
print(f"Açılış: sürüm 44 {eski_sure} ms, yeni sürüm {acilis_suresi()} ms. Paket: {os.path.getsize(sys.argv[1]) / 1e6:.1f} MB, {os.path.getsize(sys.argv[2]) / 1e6:.1f} MB")

# Telefon yeniden başladı, uygulama hiç açılmadı: hatırlatma yine de gelmeli.
sh("shell", "am", "force-stop", PKG)
hatirlatma_yaz((int(sh("shell", "date", "+%s")) * 1000 + 75_000, 101, "Yarın son gün: Hatırlatma denemesi"))
sh("shell", "am", "broadcast", "-a", "android.intent.action.BOOT_COMPLETED", "-f", "32", "-n", f"{PKG}/com.umutyasa.avmizgin.BootAlici")
bas = time.time()
while "Hatırlatma denemesi" not in sh("shell", "dumpsys", "notification", "--noredact"):
    if time.time() - bas > 360:
        sys.exit("HATIRLATMA GELMEDİ\n" + "\n".join(x for x in sh("shell", "dumpsys", "alarm").split("\n") if PKG in x)[:3000])
    time.sleep(5)
print(f"Hatırlatma geldi: {time.time() - bas:.0f} saniye (75 saniye sonrasına kurulmuştu), uygulama açılmadan")

# Yeni sürüm bakışı da uygulama açılmadan kurulmuş olmalı; küçültülmüş pakette çalıştırılıp bittiği görülür.
if "GuncelIsi" not in sh("shell", "dumpsys", "jobscheduler", PKG):
    sys.exit("GÜNLÜK SÜRÜM BAKIŞI KURULMADI")
once = sh("logcat", "-d", "-s", "AvMizgin").count("GUNCEL bitti")
print(sh("shell", "cmd", "jobscheduler", "run", "-f", PKG, "7001").strip())
bas = time.time()
while (g := sh("logcat", "-d", "-s", "AvMizgin")).count("GUNCEL bitti") <= once:
    if time.time() - bas > 90:
        sys.exit("SÜRÜM BAKIŞI BİTMEDİ\n" + g[-2000:])
    time.sleep(2)
print("Günlük sürüm bakışı:", re.findall(r"GUNCEL bitti .*", g)[-1])
if cokme():
    sys.exit("çökme kaydı var:\n" + cokme()[-3000:])
