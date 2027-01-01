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
    kapat()
    for p in ("com.android.documentsui", "com.google.android.documentsui"):  # önceki bölümden açık kalmış dosya seçici
        kabuk("am", "force-stop", p, kontrol=False)
    ac(); bekle("Kanunlar", sn=60)


def gizli():
    """Uygulama penceresi ekran görüntüsüne kapalı mı?"""
    for b in kabuk("dumpsys", "window", "windows").split("Window #"):
        if f"{PKG}/com.umutyasa.avmizgin.MainActivity" in b.split("\n")[0]:
            m = re.search(r"\bfl=#?([0-9a-fA-F]+)\b", b)  # Android 8 sayı, yenileri ad yazıyor
            if re.search(r"\bfl=[^\n]*\bSECURE\b", b) or (m and int(m[1], 16) & 0x2000):
                return True
    return False


def ekranlar():
    acilis()
    bas("Ara"); bekle("Sık arananlar")
    kutuya_yaz(0, "tck 81")
    bas("Kasten"); bekle("Notum"); time.sleep(1)
    goruntu("yayin_madde")
    if klavye_acik():
        raise Hata("madde açıldı, klavye üstünde kaldı")
    geri()
    time.sleep(2)
    if klavye_acik():
        raise Hata("maddeden aramaya dönünce klavye kendiliğinden açıldı")
    bas("Hesap"); bekle("Süre Hesaplama"); bas("Faiz"); bekle("Basit faiz")
    bas("İçtihat"); bekle("Künye", "künye")
    bas("Dosyalar"); bas("Ayşe Yılmaz"); bekle("KALAN BAKİYE")
    if not gizli():
        raise Hata("Dosyalar ekranı gizlenmemiş")
    geri(); bas("Kanunlar"); time.sleep(2)
    if gizli():
        raise Hata("Kanunlar ekranı da gizlenmiş")


def dosyayi_ac():
    bas("Dosyalar"); bas("Ayşe Yılmaz"); bekle("KALAN BAKİYE")


def taslak():
    """Dilekçe yazılırken telefon uygulamayı öldürse de metin durur."""
    acilis(); dosyayi_ac()
    dokun(kaydirarak_bul("Dilekçe hazırla")[4]); bas("Cevap dilekçesi"); bekle("DAVALI")
    kutuya_yaz(0, "TASLAKDENEME"); time.sleep(1); goruntu("yayin_dilekce_klavye")
    if not ara("TASLAKDENEME"):
        raise Hata("yazılan görünmüyor: " + str(yazilar()[:20]))
    acilis(); dosyayi_ac()  # acilis() uygulamayı zorla kapatır
    dokun(kaydirarak_bul("Dilekçe hazırla")[4]); bekle("Devam et"); bas("Taslak, "); bekle("TASLAKDENEME")
    geri(); geri()


def klavye():
    """Klavye açıkken Kaydet düğmesine basılabilmeli."""
    acilis(); bas("Ara"); bekle("Sık arananlar"); kutuya_yaz(0, "tck 82"); bas("Nitelikli"); bekle("Madde 82"); klavye_kapat()
    dokun(kaydirarak_bul("Bu madde için not ekleyin")[4]); time.sleep(2); yaz("klavyenotu"); time.sleep(1.5)
    if not klavye_acik():
        raise Hata("klavye açılmadı, deneme bir şey göstermez")
    goruntu("yayin_not_klavye"); bas("Kaydet"); time.sleep(1.5)
    n = veritabani("SELECT metin FROM madde_not WHERE kod = 'TCK' AND no = '82'")
    if n != [("klavyenotu",)]:
        raise Hata(f"klavye açıkken Kaydet'e basılamadı: {n}")
    acilis(); dosyayi_ac(); bas("Düzenle"); bekle("Dosyayı düzenle")
    kutuya_yaz(2, "X")  # E-posta
    if not klavye_acik():
        raise Hata("formda klavye açılmadı")
    form = yazilar()
    bas("Kaydet"); time.sleep(1.5); sonra = yazilar()
    m = veritabani("SELECT eposta FROM dosya WHERE id = 1")
    if "X" not in m[0][0]:
        raise Hata(f"klavye açıkken form kaydedilemedi: {m}\nönce {form}\nsonra {sonra}")
    acilis(); dosyayi_ac(); bas("Düzenle"); kutuya_yaz(0, "Q"); geri(); geri(); bas("Kaydetme"); bekle("KALAN BAKİYE")


def konum():
    """Telefon arka plandaki uygulamayı kapatınca kaldığı madde ve menü geri gelir."""
    acilis(); bas("Ara"); bekle("Sık arananlar"); kutuya_yaz(0, "tmk 166"); bas("Evlilik birliğinin"); bekle("Notum", "Madde 166"); time.sleep(1)
    kaydir(); onceki = [y for y in yazilar() if len(y) > 40][:3]

    def oldur():
        ev(); time.sleep(3); kabuk("kill", "-9", kabuk("pidof", PKG).strip()); time.sleep(2)
        if kabuk("pidof", PKG, kontrol=False).strip():
            raise Hata("uygulama arka planda kapanmadı")
        ac()

    oldur(); bekle("TMK · Madde 166", sn=60); time.sleep(2); goruntu("yayin_konum")
    simdi = [y for y in yazilar() if len(y) > 40][:3]
    if onceki[0] not in simdi and simdi[0] not in onceki:
        raise Hata(f"maddenin başka yeri açıldı:\n{onceki}\n{simdi}")
    geri(); bekle("tmk 166")  # Ara menüsü, yazılan aramayla
    bas("Kanunlar"); dosyayi_ac(); oldur(); bekle("KALAN BAKİYE", sn=60)
    geri(); bekle("Dosyalarım")


def ictihat():
    """Küçültülmüş pakette gerçek Yargıtay araması. Servise ulaşılamazsa atlanır."""
    acilis(); bas("İçtihat"); bekle("Künye", "künye"); bas("Kira tahliye")
    m = bekle(" sonuç", "ulaşılamadı", sn=60)[0]
    goruntu("yayin_ictihat")
    if m != " sonuç":
        print("   Yargıtay servisine ulaşılamadı, atlandı"); return
    bas(" E., "); bekle("Kaynak: Yargıtay", " K.", sn=40); time.sleep(3); goruntu("yayin_karar")
    if ara("Karar metni alınamadı") or len("".join(yazilar())) < 500:
        raise Hata("karar metni gelmedi: " + str(yazilar()[:10]))


def ayarlar():
    if not ara("Yedekleme"):
        bas("Ayarlar"); bekle("Yedekleme")


def yedek():
    acilis(); ayarlar(); kaydir(); dokun(kaydirarak_bul("Yedek al")[4]); bekle("Yedek parolası")
    kutuya_yaz(0, "Parola1234"); kutuya_yaz(1, "Parola1234"); klavye_kapat()
    bas("Devam")
    # Telefonun kendi dosya seçicisi
    n = bekle("SAVE", "Save", sn=60)[1]
    goruntu("yayin_dosya_secici")
    dokun(n[4])
    bekle("Yedek kaydedildi: 3 dosya", sn=60)
    dosya = kabuk("find", "/data/media/0", "-name", "*.avmyedek", kontrol=False).split()
    if not dosya:
        raise Hata("yedek dosyası telefonda bulunamadı")
    icerik = subprocess.run(["adb", "exec-out", "cat", dosya[0]], capture_output=True).stdout
    if not icerik.startswith(b"AVMIZGIN") or "Ayşe".encode() in icerik:
        raise Hata(f"yedek şifresiz ya da bozuk: {icerik[:40]}")
    bas("Geri yükle"); bas(".avmyedek")
    bekle("Yedeğin parolası", sn=30)
    kutuya_yaz(0, "Parola1234"); klavye_kapat(); bas("Aç")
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
        bas("Dosyalar", sn=30); bekle("Ayşe Yılmaz")
        # Kısa ayrılıkta yeniden sorulmaz.
        ev(); time.sleep(4); ac(); bekle("Ayşe Yılmaz")
        # Uzun ayrılıkta sorulur; vazgeçince içerik görünmez, düğmeyle yeniden sorulur.
        ev(); time.sleep(65); ac(); time.sleep(3); kilitli_mi()
        for _ in range(3):
            if ara("Kilidi aç"):
                break
            geri(); time.sleep(1)
        bekle("Av.Mizgin kilitli"); kilitli_mi(); goruntu("yayin_kilit_vazgec")
        bas("Kilidi aç"); time.sleep(2); pin_gir(); bekle("Ayşe Yılmaz", sn=30)
        # Uygulama arkadayken yazı boyutu ya da tema değişince ekran baştan kurulur; kilit bununla atlanamaz.
        bas("Kanunlar"); time.sleep(1)
        ev(); kabuk("settings", "put", "system", "font_scale", "1.15"); time.sleep(65); ac(); time.sleep(3); kilitli_mi()
        for _ in range(3):
            if ara("Kilidi aç"):
                break
            geri(); time.sleep(1)
        goruntu("yayin_kilit_ekrani"); bas("Kilidi aç"); time.sleep(2)
        # Soru ekrandayken de değişirse tek PIN yeter.
        kabuk("settings", "put", "system", "font_scale", "1.0"); time.sleep(3); kilitli_mi(); pin_gir()
        bekle("Kanunlar", sn=30)
    finally:
        kabuk("settings", "put", "system", "font_scale", "1.0"); kabuk("locksettings", "clear", "--old", PIN)
    # Telefonun kilidi kaldırılınca uygulama kullanıcıyı dışarıda bırakmaz.
    kapat(); ac(); bekle("Kanunlar", sn=30)


def kablo():
    sh("unroot", kontrol=False); time.sleep(3); sh("wait-for-device")
    for _ in range(5):  # bağlantı daha oturmadıysa yanıt telefondan değil adb'den gelir
        r = subprocess.run(["adb", "shell", "run-as", PKG, "ls", "databases"], capture_output=True, text=True)
        o = r.stdout + r.stderr
        if "run-as" in o or r.returncode == 0:
            break
        time.sleep(3)
    kok()
    if "debuggable" not in o:
        raise Hata("telefon kabloyla erişimi reddetmedi: " + o)


def google():
    if API < 28:
        print("  Android 8: Google yedeği kapalı, atlandı"); return
    m = re.search(r"\S+LocalTransport", kabuk("bmgr", "list", "transports"))
    if not m:
        raise Hata("deneme yedekleme servisi yok: " + kabuk("bmgr", "list", "transports"))
    T = m[0]
    # Zorla durdurulan uygulama yedeklenmez; ana ekrana dönmek yeter.
    acilis(); time.sleep(3); ev()
    if not kabuk("ls", f"{VERI}/files/oto_yedek/kayitlar.json", kontrol=False).strip():
        raise Hata("Google'a girecek kopya yazılmamış")
    kabuk("bmgr", "enable", "true"); kabuk("bmgr", "transport", T)

    def dene(sifreli):
        kabuk("settings", "put", "secure", "backup_local_transport_parameters", f"is_encrypted={'true' if sifreli else 'false'}")
        kabuk("bmgr", "wipe", T, PKG, kontrol=False)
        o = kabuk("bmgr", "backupnow", PKG)
        print(f"   şifreli={sifreli}:", " | ".join(x for x in o.split("\n") if "result" in x))
        if sifreli and f"Package {PKG} with result: Success" not in o:
            raise Hata("yedek alınmadı: " + o[-600:])
        sh("uninstall", PKG); sh("install", APK)
        kabuk("bmgr", "restore", "1", PKG, kontrol=False)
        # Komut dönse de dosyalar yavaş telefonda biraz sonra yerleşebiliyor.
        for _ in range(10 if sifreli else 1):
            l = [x for x in kabuk("find", VERI, "-type", "f", kontrol=False).split() if "/cache/" not in x and "/code_cache/" not in x]
            if l:
                break
            time.sleep(2)
        izin_ver(); ileti_ertele()
        return l

    l = dene(False)
    if any("oto_yedek" in x or "databases" in x for x in l):
        raise Hata(f"şifrelenemeyen yedeğe veri gitti: {l}")
    if API < 31:
        print("   Deneme servisi bu Android'de şifreli yedeği taklit edemiyor; yalnız şifresiz yedeğe veri gitmediği denendi"); return
    # Kayıtları geri koymak için şifreli denemeden önce uygulamayı doldur.
    sahip = kabuk("stat", "-c", "%U:%G", VERI).strip()
    kabuk("mkdir", "-p", f"{VERI}/files/oto_yedek"); sh("push", DOLU, f"{VERI}/files/oto_yedek/kayitlar.json")
    kabuk("chown", "-R", sahip, f"{VERI}/files"); kabuk("restorecon", "-R", VERI, kontrol=False)
    ac(); bekle("Kayıtlarınız geri geldi", sn=90); time.sleep(3); ev()
    l = dene(True)
    if not any(x.endswith("oto_yedek/kayitlar.json") for x in l) or any("databases" in x or "belgeler" in x for x in l):
        raise Hata(f"şifreli yedekten yalnız küçük kopya gelmeliydi: {l}")
    ac(); bekle("Kayıtlarınız geri geldi", sn=90); goruntu("yayin_google"); bas("Dosyalar"); bekle("Ayşe Yılmaz")


def sil():
    acilis(); ayarlar(); dokun(kaydirarak_bul("Tüm verileri sil")[4]); bas("Hepsini sil"); time.sleep(5)
    kalan = kabuk("find", VERI, "-type", "f", kontrol=False).split()
    if any("mevzuat2" in x or "hatirlatma" in x or "belgeler" in x for x in kalan):
        raise Hata(f"silinmeyen dosya var: {kalan}")
    izin_ver(); ileti_ertele(); ac(); bas("Dosyalar", sn=60); time.sleep(2)
    if ara("Ayşe"):
        raise Hata("silinen kayıt görünüyor")


kok()
kabuk("svc", "power", "stayon", "true"); kabuk("logcat", "-b", "crash", "-c")
bolum("ekranlar", ekranlar)
DOLU = os.path.join(tempfile.mkdtemp(), "kayitlar.json")
sh("pull", f"{VERI}/files/oto_yedek/kayitlar.json", DOLU, kontrol=False)
bolum("yarım dilekçe", taslak)
bolum("klavye", klavye)
bolum("kaldığı yer", konum)
bolum("içtihat", ictihat)
bolum("yedek", yedek)
bolum("uygulama kilidi", kilit)
bolum("kabloyla kopyalama", kablo)
bolum("google yedeği", google)
bolum("tüm verileri sil", sil)
if hatalar:
    sys.exit("GEZİNTİ BAŞARISIZ: " + ", ".join(hatalar))
print("Gezinti tamam")
