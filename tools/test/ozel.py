"""Yayınlanacak pakette tek seferlik ileti: ilk açılıştan sonra bildirim gelir, dokununca madde açılır, kartı durur. Metni günlüğe yazmaz, görüntü almaz.

kullanım: ozel.py <apk> <paket>"""
import re, sys, time
import telefon
from telefon import API, sh, kabuk, dugumler

APK, PKG = sys.argv[1:3]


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


sh("uninstall", PKG, kontrol=False); sh("install", APK)
if API >= 33:
    kabuk("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
kabuk("logcat", "-b", "crash", "-c", kontrol=False)
AC = ("am", "start", "-W", "-n", f"{PKG}/com.umutyasa.avmizgin.MainActivity")
kabuk(*AC); time.sleep(12); kabuk("input", "keyevent", "KEYCODE_HOME")
bas = time.time()
while not bildirim():
    if time.time() - bas > 300:
        sys.exit("İLETİ BİLDİRİMİ GELMEDİ")
    time.sleep(3)
print(f"İleti bildirimi geldi: {time.time() - bas:.0f} saniye, uygulama ekranda değilken")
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
if not var("^Maddeyi aç$", 40):
    sys.exit("KART YENİDEN AÇILIŞTA GÖRÜNMEDİ")
if bildirim():
    sys.exit("İLETİ İKİNCİ KEZ BİLDİRİLDİ")
c = kabuk("logcat", "-d", "-b", "crash", kontrol=False)
if PKG in c:
    sys.exit("çökme kaydı var:\n" + c[-1500:])
sh("uninstall", PKG)
print("İleti tamam")
