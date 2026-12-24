#!/usr/bin/env python3
"""Yayınlanacak (küçültülmüş) paketi dışarıdan dolaşır: ekranlar, gerçek dosya seçiciyle yedek, uygulama kilidi, Google yedeği.
yukseltme.py'den sonra çalışır; onun kurduğu uygulamayı ve kayıtları kullanır. kullanım: gezinti.py <asil.apk>"""
import json, os, re, sqlite3, subprocess, sys, tempfile, time, traceback

from telefon import *

APK = sys.argv[1]
hatalar = []


def bolum(ad, f):
    bas_ = time.time()
    try:
        f()
        print(f"tamam: {ad} ({time.time() - bas_:.0f} sn)", flush=True)
    except (Exception, SystemExit) as e:
        hatalar.append(ad)
        goruntu("HATA_" + re.sub(r"\W+", "_", ad))
        print(f"KALDI: {ad}: {e if isinstance(e, Hata) else traceback.format_exc()}", flush=True)
    if cokme():
        hatalar.append(ad + " (çökme)")
        print(cokme()[-3000:])
        sh("logcat", "-b", "crash", "-c")


def acilis():
    kapat(); ac(); bas("Teşekkürler", sn=60); bekle("Kanunlar")


def ekranlar():
    acilis()
    bas("Ara"); bekle("Sık arananlar")
    dokun(next(n for n in dugumler() if n[2].endswith("EditText"))[4]); time.sleep(1); yaz("tck 81"); time.sleep(1)
    kabuk("input", "keyevent", "111")  # klavyeyi kapat
    bas("Kasten"); bekle("Madde 81"); goruntu("yayin_madde"); geri()
    bas("Hesap"); bekle("Süre Hesaplama"); bas("Faiz hesabı"); bekle("Basit faiz")
    bas("İçtihat"); bekle("İçtihat")
    bas("Dosyalar"); bas("Ayşe Yılmaz"); bekle("KALAN BAKİYE")
    # Müvekkil ekranı son uygulamalar görüntüsüne giremez; kanun ekranında engel yok.
    def gizli():
        o = kabuk("dumpsys", "window", "windows")
        p = [b for b in o.split("Window #") if f"{PKG}/com.umutyasa.avmizgin.MainActivity" in b.split("\n")[0]]
        return any("SECURE" in b for b in p)
    if not gizli():
        raise Hata("Dosyalar ekranı gizlenmemiş")
    geri(); bas("Kanunlar"); time.sleep(2)
    if gizli():
        raise Hata("Kanunlar ekranı da gizlenmiş")


def ayarlar():
    if not ara("Yedekleme"):
        bas("Ayarlar"); bekle("Yedekleme")


def yedek():
    acilis(); ayarlar(); bas("Yedek al"); bekle("Yedek parolası")
    for i in (0, 1):
        dokun([n for n in dugumler() if n[2].endswith("EditText")][i][4]); time.sleep(1); yaz("Parola1234"); time.sleep(0.5)
    kabuk("input", "keyevent", "111"); time.sleep(1)
    bas("Devam")
    # Telefonun kendi dosya seçicisi
    m, n = bekle("SAVE", "Save", sn=60)
    goruntu("yayin_dosya_secici")
    dokun(n[4])
    bekle("Yedek kaydedildi: 3 dosya", sn=60)
    dosya = kabuk("find", "/data/media/0", "/storage/emulated/0", "-name", "*.avmyedek", kontrol=False).split()
    if not dosya:
        raise Hata("yedek dosyası telefonda bulunamadı")
    icerik = subprocess.run(["adb", "exec-out", "cat", dosya[0]], capture_output=True).stdout
    if not icerik.startswith(b"AVMIZGIN") or "Ayşe".encode() in icerik:
        raise Hata("yedek şifresiz ya da bozuk")
    bas("Geri yükle"); n = bekle("avmyedek", sn=30)[1]; dokun(n[4])
    bekle("Yedeğin parolası", sn=30)
    dokun(next(n for n in dugumler() if n[2].endswith("EditText"))[4]); time.sleep(1); yaz("Parola1234")
    kabuk("input", "keyevent", "111"); time.sleep(0.5); bas("Aç")
    bekle("zaten var", sn=60); goruntu("yayin_yedek")
    geri()


PIN = "1234"


def pin_gir():
    # Telefonun kilit ekranı uygulamanın değil; uygulamadan hiçbir yazı görünmemeli.
    for _ in range(30):
        l = dugumler()
        if l and not any(n[3] == PKG for n in l):
            break
        time.sleep(1)
    else:
        raise Hata("telefonun kilit ekranı çıkmadı: " + str(yazilar()[:30]))
    yaz(PIN); kabuk("input", "keyevent", "66"); time.sleep(2)


def kilitli_mi():
    y = " ".join(yazilar())
    if "Ayşe" in y or "KALAN" in y or "Mevzuat ve" in y:
        raise Hata("kilitliyken içerik görünüyor: " + y[:300])


def kilit():
    acilis()
    kabuk("locksettings", "set-pin", PIN)
    try:
        ayarlar(); dokun(kaydirarak_bul("Uygulama kilidi")[4]); time.sleep(1)
        kapat(); ac(); time.sleep(3); kilitli_mi(); goruntu("yayin_kilit"); pin_gir()
        bas("Teşekkürler", sn=30); bas("Dosyalar"); bekle("Ayşe Yılmaz")
        # Kısa ayrılıkta yeniden sorulmaz.
        kabuk("input", "keyevent", "3"); time.sleep(5); ac(); bas("Teşekkürler"); bekle("Ayşe Yılmaz")
        # Uzun ayrılıkta sorulur; vazgeçince içerik görünmez, düğmeyle yeniden sorulur.
        kabuk("input", "keyevent", "3"); time.sleep(65); ac(); time.sleep(3); kilitli_mi()
        for _ in range(3):
            if ara("Kilidi aç"):
                break
            geri(); time.sleep(1)
        bekle("Av.Mizgin kilitli"); kilitli_mi(); goruntu("yayin_kilit_vazgec")
        bas("Kilidi aç"); time.sleep(2); pin_gir(); bas("Teşekkürler", sn=30); bekle("Ayşe Yılmaz")
    finally:
        kabuk("locksettings", "clear", "--old", PIN)
    # Telefonun kilidi kaldırılınca uygulama kullanıcıyı dışarıda bırakmaz.
    kapat(); ac(); bas("Teşekkürler", sn=30); bekle("Kanunlar")


def kablo():
    sh("unroot", kontrol=False); time.sleep(3); sh("wait-for-device")
    o = subprocess.run(["adb", "shell", "run-as", PKG, "ls", "databases"], capture_output=True, text=True)
    kok()
    if o.returncode == 0 or "mevzuat2" in o.stdout:
        raise Hata("kabloyla veritabanına ulaşıldı: " + o.stdout)


def google():
    if API < 28:
        print("  Android 8: Google yedeği kapalı, atlandı"); return
    T = "com.android.localtransport/.LocalTransport"
    if T not in kabuk("bmgr", "list", "transports"):
        raise Hata("deneme yedekleme servisi yok: " + kabuk("bmgr", "list", "transports"))
    acilis(); time.sleep(3); kapat()
    if not kabuk("ls", f"{VERI}/files/oto_yedek/kayitlar.json", kontrol=False).strip():
        raise Hata("Google'a girecek kopya yazılmamış")
    kabuk("bmgr", "enable", "true"); kabuk("bmgr", "transport", T)

    def dene(sifreli):
        kabuk("settings", "put", "secure", "backup_local_transport_parameters", f"is_encrypted={'true' if sifreli else 'false'}")
        kabuk("bmgr", "wipe", T, PKG, kontrol=False)
        print("  ", kabuk("bmgr", "backupnow", PKG).strip().split("\n")[-2:])
        sh("uninstall", PKG); sh("install", APK)
        print("  ", kabuk("bmgr", "restore", "1", PKG, kontrol=False).strip().split("\n")[-2:])
        l = kabuk("find", VERI, "-type", "f", kontrol=False)
        return [x for x in l.split() if "/cache/" not in x and "/code_cache/" not in x]

    l = dene(False)
    if any("oto_yedek" in x or "databases" in x for x in l):
        raise Hata(f"şifrelenemeyen yedeğe veri gitti: {l}")
    # Kayıtları geri koymak için şifreli denemeden önce uygulamayı doldur.
    sh("push", DOLU, f"{VERI}/files/oto_yedek_kopya.json", kontrol=False)
    sahip = kabuk("stat", "-c", "%U:%G", VERI).strip()
    kabuk("mkdir", "-p", f"{VERI}/files/oto_yedek"); sh("push", DOLU, f"{VERI}/files/oto_yedek/kayitlar.json")
    kabuk("chown", "-R", sahip, f"{VERI}/files"); kabuk("restorecon", "-R", VERI, kontrol=False)
    ac(); bas("Teşekkürler", sn=90); bekle("Kayıtlarınız geri geldi", sn=30); time.sleep(3); kapat()
    l = dene(True)
    if not any(x.endswith("oto_yedek/kayitlar.json") for x in l) or any("databases" in x or "belgeler" in x for x in l):
        raise Hata(f"şifreli yedekten yalnız küçük kopya gelmeliydi: {l}")
    ac(); bas("Teşekkürler", sn=90); bekle("Kayıtlarınız geri geldi", sn=30); goruntu("yayin_google"); bas("Dosyalar"); bekle("Ayşe Yılmaz")


def sil():
    acilis(); ayarlar(); dokun(kaydirarak_bul("Tüm verileri sil")[4]); bas("Hepsini sil"); time.sleep(5)
    kalan = kabuk("find", VERI, "-type", "f", kontrol=False).split()
    if any("mevzuat2" in x or "hatirlatma" in x or "belgeler" in x for x in kalan):
        raise Hata(f"silinmeyen dosya var: {kalan}")
    ac(); bas("Teşekkürler", sn=60); bas("Dosyalar"); time.sleep(2)
    if ara("Ayşe"):
        raise Hata("silinen kayıt görünüyor")


kok()
kabuk("svc", "power", "stayon", "true"); kabuk("logcat", "-b", "crash", "-c")
bolum("ekranlar", ekranlar)
DOLU = os.path.join(tempfile.mkdtemp(), "kayitlar.json")
sh("pull", f"{VERI}/files/oto_yedek/kayitlar.json", DOLU, kontrol=False)
bolum("yedek", yedek)
bolum("uygulama kilidi", kilit)
bolum("kabloyla kopyalama", kablo)
bolum("google yedeği", google)
bolum("tüm verileri sil", sil)
if hatalar:
    sys.exit("GEZİNTİ BAŞARISIZ: " + ", ".join(hatalar))
print("Gezinti tamam")
