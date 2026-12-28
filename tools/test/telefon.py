"""Açık sanal telefonu bilgisayardan yönetmek için ortak işlevler. Uygulamanın içine girmez: ekrandaki yazıyı okur, dokunur."""
import os, re, sqlite3, subprocess, sys, tempfile, time
import xml.etree.ElementTree as ET

PKG = "com.umutyasa.avmizgin"
VERI = f"/data/data/{PKG}"


def sh(*a, kontrol=True):
    r = subprocess.run(["adb", *a], capture_output=True, text=True)
    if kontrol and r.returncode:
        sys.exit(f"adb {' '.join(a)}\n{r.stdout}{r.stderr}")
    return r.stdout.replace("\r", "")


def kabuk(*a, kontrol=True):
    return sh("shell", *a, kontrol=kontrol)


API = int(kabuk("getprop", "ro.build.version.sdk") or 0)


def kok():
    # Bağlantı yeniden kurulurken komut arada bir "closed" diye dönüyor.
    for _ in range(8):
        sh("root", kontrol=False); time.sleep(3); sh("wait-for-device")
        if kabuk("id", "-u", kontrol=False).strip() == "0":
            return
    sys.exit("sanal telefonda yönetici bağlantısı kurulamadı")


def ac():
    return kabuk("am", "start", "-W", "-n", f"{PKG}/com.umutyasa.avmizgin.MainActivity")


def izin_ver():
    """Bildirim izni sorusu ekranı kapatmasın."""
    if API >= 33:
        kabuk("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")


def ileti_ertele():
    """Tek seferlik iletiyi bir yıl sonraya kurar: penceresi başka denetimlerin önüne çıkmasın, görüntüye girmesin. ozel.py onu ayrıca dener."""
    sahip = kabuk("stat", "-c", "%U:%G", VERI).strip()
    vakit = int(time.time() * 1000) + 365 * 86_400_000
    with tempfile.NamedTemporaryFile("w", suffix=".xml") as f:
        f.write(f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map><string name=\"icerik\">{{}}</string><long name=\"vakit\" value=\"{vakit}\" /></map>\n"); f.flush()
        os.chmod(f.name, 0o644)
        kabuk("mkdir", "-p", f"{VERI}/shared_prefs"); sh("push", f.name, f"{VERI}/shared_prefs/ozel.xml")
    kabuk("chown", "-R", sahip, f"{VERI}/shared_prefs"); kabuk("chmod", "660", f"{VERI}/shared_prefs/ozel.xml"); kabuk("chmod", "771", f"{VERI}/shared_prefs")
    kabuk("restorecon", "-R", VERI, kontrol=False)


def kapat():
    kabuk("am", "force-stop", PKG)


def acilis_suresi():
    """Kapalı uygulamanın ilk görüntüyü vermesi (milisaniye), beş denemenin ortancası."""
    l = []
    for _ in range(5):
        kapat(); time.sleep(1)
        l.append(int(re.search(r"TotalTime: (\d+)", ac())[1]))
        time.sleep(2)
    return sorted(l)[2]


def hazirlik_suresi():
    """Uygulamanın günlüğe yazdığı süreler: kanunlar ve arama kaç milisaniyede hazır oldu."""
    kapat(); ac(); time.sleep(20)
    return ", ".join([x.split("SURE ")[1] for x in sh("logcat", "-d", "-s", "AvMizgin").split("\n") if "SURE " in x][-2:])


def veritabani(sorgu):
    """Uygulamayı kapatıp kişisel veritabanında sorgu çalıştırır."""
    kapat(); time.sleep(1)
    with tempfile.TemporaryDirectory() as t:
        for ek in ("", "-wal", "-shm"):
            sh("pull", f"{VERI}/databases/mevzuat2.db{ek}", t, kontrol=False)
        return sqlite3.connect(os.path.join(t, "mevzuat2.db")).execute(sorgu).fetchall()


def dugumler():
    """Ekrandaki öğeler: (yazı, açıklama, sınıf, paket, orta nokta)."""
    for _ in range(8):
        o = kabuk("uiautomator", "dump", "/data/local/tmp/ekran.xml", kontrol=False)
        if "dumped" in o:
            x = kabuk("cat", "/data/local/tmp/ekran.xml", kontrol=False)
            try:
                kok_ = ET.fromstring(x)
            except ET.ParseError:
                continue
            l = []
            for n in kok_.iter("node"):
                a, b, c, d = map(int, re.findall(r"-?\d+", n.get("bounds")))
                l.append((n.get("text") or "", n.get("content-desc") or "", n.get("class") or "", n.get("package") or "", ((a + c) // 2, (b + d) // 2), n.get("enabled") == "true"))
            return l
        time.sleep(1)
    return []


def yazilar():
    return [y for n in dugumler() for y in n[:2] if y]


def ara(metin, l=None):
    """Önce tam aynısı, sonra yazısında geçen, en son görünmeyen açıklamasında geçen öğe."""
    l = l if l is not None else dugumler()
    for uyar in (lambda n: metin in n[:2], lambda n: metin in n[0], lambda n: metin in n[1]):
        for n in l:
            if uyar(n):
                return n
    return None


def goruntu(ad):
    with open(f"ekranlar/{ad}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


class Hata(Exception):
    pass


def bekle(*metinler, sn=30):
    """Yazılardan biri görünene kadar bekler, görüneni döner."""
    bitis = time.time() + sn
    while True:
        l = dugumler()
        for m in metinler:
            n = ara(m, l)
            if n:
                return m, n
        if time.time() > bitis:
            goruntu("HATA_" + re.sub(r"\W+", "_", metinler[0])[:30])
            raise Hata(f"{metinler} görünmedi. Ekranda: {[y for n in l for y in n[:2] if y][:40]}")
        time.sleep(1)


def dokun(nokta):
    kabuk("input", "tap", str(nokta[0]), str(nokta[1]))


def bas(metin, sn=30):
    dokun(bekle(metin, sn=sn)[1][4])


def kaydir(yukari=True):
    a, b = ("1500", "600") if yukari else ("600", "1500")
    kabuk("input", "swipe", "540", a, "540", b, "300")
    time.sleep(0.7)


def kaydirarak_bul(metin, deneme=8):
    for _ in range(deneme):
        n = ara(metin)
        if n:
            return n
        kaydir()
    raise Hata(f"{metin} bulunamadı. Ekranda: {yazilar()[:40]}")


def yaz(metin):
    kabuk("input", "text", metin.replace(" ", "%s"))


def geri():
    kabuk("input", "keyevent", "4"); time.sleep(0.7)


def ev():
    kabuk("input", "keyevent", "3"); time.sleep(1)


def klavye_acik():
    return "mInputShown=true" in kabuk("dumpsys", "input_method")


def klavye_kapat():
    for _ in range(3):
        if not klavye_acik():
            return
        geri()


def kutuya_yaz(sira, metin):
    dokun([n for n in dugumler() if n[2].endswith("EditText")][sira][4]); time.sleep(1); yaz(metin); time.sleep(1)


def cokme():
    c = sh("logcat", "-d", "-b", "crash")
    return c if PKG in c else ""
