"""Sürüm 44'ün üstüne kurulan pakette tek seferlik ileti: ilk açılıştan sonra bildirim gelir, dokununca madde açılır, kartı durur. Metni günlüğe yazmaz, görüntü almaz.

kullanım: ozel.py <v44.apk> <yeni.apk> <paket>"""
import re, sys, time
import telefon
from telefon import API, sh, kabuk, dugumler

ESKI, APK, PKG = sys.argv[1:4]


def var(desen, sn=60):
    bas = time.time()
    while time.time() - bas < sn:
        for d in dugumler():
            if re.search(desen, d[0] or ""):
                return d
        time.sleep(2)
    return None


def bildirim():
    return any(PKG in s and "tag=ozel" in s for s in kabuk("dumpsys", "notification").split("\n") if "NotificationRecord" in s)


AC = ("am", "start", "-W", "-n", f"{PKG}/com.umutyasa.avmizgin.MainActivity")
VERI = f"/data/data/{PKG}/shared_prefs/veri.xml"
sh("uninstall", PKG, kontrol=False); sh("install", ESKI); kabuk(*AC); time.sleep(40)
# Sürüm 44'te bakılmış bir madde: güncellemeden sonra da ana ekranda durmalı.
kabuk("am", "force-stop", PKG)
kabuk(f"""run-as {PKG} sh -c 'mkdir -p shared_prefs; echo "<?xml version=\\"1.0\\" encoding=\\"utf-8\\" standalone=\\"yes\\" ?><map><string name=\\"son\\">TCK|81</string></map>" > shared_prefs/veri.xml'""")
if "TCK|81" not in kabuk("run-as", PKG, "cat", VERI):
    sys.exit("eski kayıt hazırlanamadı")
# Gerçekte güncelleme uygulama açıkken başlar; zorla durdurulmuş uygulamaya Android haber vermez.
kabuk(*AC); time.sleep(8)
sh("install", "-r", APK)
print("Sürüm:", kabuk("dumpsys", "package", PKG).split("versionCode=")[1].split()[0])
if API >= 33:
    kabuk("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
kabuk("logcat", "-b", "crash", "-c", kontrol=False)
bas = time.time()  # uygulama açılmadan
while not bildirim():
    if time.time() - bas > 300:
        sys.exit("İLETİ BİLDİRİMİ GELMEDİ")
    time.sleep(3)
print(f"İleti bildirimi geldi: {time.time() - bas:.0f} saniye, uygulama açılmadan")
kabuk("cmd", "statusbar", "expand-notifications"); time.sleep(3)
d = var("^Yeni bir ", 30)
if not d:
    sys.exit("BİLDİRİM ÇEKMECEDE BULUNAMADI")
kabuk("input", "tap", str(d[4][0]), str(d[4][1]))
if not var(r"^Madde \d+$", 40):
    sys.exit("BİLDİRİM MADDEYİ AÇMADI")
kabuk("input", "keyevent", "KEYCODE_BACK"); time.sleep(2)
if bildirim():
    sys.exit("OKUNAN İLETİNİN BİLDİRİMİ KALKMADI")
kabuk("am", "force-stop", PKG); kabuk(*AC); time.sleep(6)
if not var("^Maddeyi aç$", 60):
    sys.exit("KART YENİDEN AÇILIŞTA GÖRÜNMEDİ")
if "TCK|81" not in kabuk("run-as", PKG, "cat", VERI):
    sys.exit("ESKİ KAYIT GÜNCELLEMEDEN SONRA SİLİNMİŞ")
for _ in range(4):
    if var("TCK m.81", 6):
        break
    kabuk("input", "swipe", "500", "1500", "500", "700", "400"); time.sleep(1)
else:
    sys.exit("ESKİ KAYIT EKRANDA GÖRÜNMEDİ")
print("Eski kayıt duruyor")
if bildirim():
    sys.exit("İLETİ İKİNCİ KEZ BİLDİRİLDİ")
c = kabuk("logcat", "-d", "-b", "crash", kontrol=False)
if PKG in c:
    sys.exit("çökme kaydı var:\n" + c[-1500:])
# İzin verilmemiş, ilk kez kurulan telefonda da kart çıkar, izin bir kez sorulur.
sh("uninstall", PKG); sh("install", APK); kabuk(*AC)
if API >= 33:
    if not var("(?i)^(don.t allow|izin verme)$", 90):
        sys.exit("BİLDİRİM İZNİ SORULMADI")
    kabuk("input", "keyevent", "KEYCODE_BACK")
time.sleep(150)


def ac_yeniden():
    kabuk("am", "force-stop", PKG); kabuk(*AC); time.sleep(5)


def dokun(desen):
    d = var(desen, 40)
    if not d:
        sys.exit("ÖĞE YOK: " + desen)
    kabuk("input", "tap", str(d[4][0]), str(d[4][1])); time.sleep(3)


# Madde açılana kadar pencere her girişte çıkar; "Sonra" yalnız o girişi geçer, kart yine durur.
for _ in range(2):
    ac_yeniden()
    if not var("^Sonra$", 60):
        sys.exit("BİLDİRİMSİZ TELEFONDA PENCERE GÖRÜNMEDİ")
    dokun("^Sonra$")
    if var("^Sonra$", 4) or not var("^Maddeyi aç$", 30):
        sys.exit("PENCERE KAPANMADI YA DA KART GÖRÜNMEDİ")
ac_yeniden(); var("^Sonra$", 60); dokun("^Maddeyi aç$")
if not var(r"^Madde \d+$", 40):
    sys.exit("PENCERE MADDEYİ AÇMADI")
ac_yeniden()
if not var("^Maddeyi aç$", 60) or var("^Sonra$", 6):
    sys.exit("OKUNDUKTAN SONRA PENCERE YENİDEN ÇIKTI YA DA KART KAYBOLDU")
print("Pencere tamam: açılana kadar her girişte çıkıyor, okununca çıkmıyor")
c = kabuk("logcat", "-d", "-b", "crash", kontrol=False)
if PKG in c:
    sys.exit("çökme kaydı var:\n" + c[-1500:])
sh("uninstall", PKG)
print("İleti tamam")
