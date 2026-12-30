"""Yayınlanacak pakette tek seferlik ileti: sürüm 44'ün üstüne kurulunca uygulama açılmadan bildirimi gelir, dokununca madde açılır, kartı durur;
madde açılana kadar her girişte pencere çıkar. Metni günlüğe yazmaz, görüntü almaz.

kullanım: ozel.py <v44.apk> <yeni.apk> <paket> [v111.apk]"""
import os, re, sys, time
from telefon import API, sh, kabuk, dugumler

ESKI, APK, PKG = sys.argv[1:4]
ARA = sys.argv[4] if len(sys.argv) > 4 and os.path.exists(sys.argv[4]) else None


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
sh("uninstall", PKG, kontrol=False); sh("install", ESKI); kabuk(*AC); time.sleep(40)
# Gerçekte güncelleme uygulama açıkken başlar; zorla durdurulmuş uygulamaya Android haber vermez.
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
if bildirim():
    sys.exit("İLETİ İKİNCİ KEZ BİLDİRİLDİ")
c = kabuk("logcat", "-d", "-b", "crash", kontrol=False)
if PKG in c:
    sys.exit("çökme kaydı var:\n" + c[-1500:])


def ac_yeniden():
    kabuk("am", "force-stop", PKG); kabuk(*AC); time.sleep(5)


def dokun(desen):
    d = var(desen, 40)
    if not d:
        sys.exit("ÖĞE YOK: " + desen)
    kabuk("input", "tap", str(d[4][0]), str(d[4][1])); time.sleep(3)


# Sürüm 111'de iletisi gelmiş ama okunmamış telefon: yeni sürümde yine pencere çıkar, ikinci bildirim gelmez.
if ARA:
    sh("uninstall", PKG); sh("install", ARA)
    if API >= 33:
        kabuk("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
    kabuk(*AC); time.sleep(10); kabuk("input", "keyevent", "KEYCODE_HOME"); bas = time.time()
    while not bildirim():
        if time.time() - bas > 300:
            sys.exit("SÜRÜM 111'DE BİLDİRİM GELMEDİ")
        time.sleep(3)
    sh("install", "-r", APK); ac_yeniden()
    if not var("^Sonra$", 60):
        sys.exit("SÜRÜM 111'DEN GEÇİNCE PENCERE ÇIKMADI")
    dokun("^Maddeyi aç$")
    if not var(r"^Madde \d+$", 40):
        sys.exit("SÜRÜM 111'DEN GEÇİNCE MADDE AÇILMADI")
    if not var("^Kabul tarihi", 10):
        sys.exit("SÜRÜM 111'DEN GEÇİNCE ESKİ METİN KALDI")
    ac_yeniden()
    if not var("^Maddeyi aç$", 60) or var("^Sonra$", 6) or bildirim():
        sys.exit("SÜRÜM 111'DEN GEÇİNCE OKUNAN İLETİ YENİDEN ÇIKTI")
    print("Sürüm 111'den geçiş tamam")
# İzin verilmemiş, ilk kez kurulan telefonda da kart çıkar, izin bir kez sorulur.
sh("uninstall", PKG); sh("install", APK); kabuk(*AC)
if API >= 33:
    if not var("(?i)^(don.t allow|izin verme)$", 90):
        sys.exit("BİLDİRİM İZNİ SORULMADI")
    kabuk("input", "keyevent", "KEYCODE_BACK")
time.sleep(150)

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
