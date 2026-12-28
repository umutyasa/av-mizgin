#!/usr/bin/env python3
"""Yeni imza anahtarına geçişi dener: kayıt yerinde kalmalı, Android 9 ve üstünde eski anahtarla imzalı paket artık kurulamamalı.
Anahtar her derlemede üretilip atılır. kullanım: imza.py <eski imzalı.apk> <yeni imzalı.apk>"""
import subprocess, sys

from telefon import *

ESKI, YENI = sys.argv[1:]


def kur(apk, *ek):
    r = subprocess.run(["adb", "install", *ek, apk], capture_output=True, text=True)
    return r.stdout + r.stderr


kok()
sh("uninstall", PKG, kontrol=False)
assert "Success" in kur(ESKI)
izin_ver(); ileti_ertele()
ac(); bekle("Kanunlar", sn=90); ev(); kapat()
sahip = kabuk("stat", "-c", "%U:%G", VERI).strip()
kabuk(f"echo duruyor > {VERI}/files/isaret.txt && chown {sahip} {VERI}/files/isaret.txt")
o = kur(YENI, "-r")
if "Success" not in o:
    sys.exit("Yeni imzalı paket eskinin üzerine kurulmadı: " + o)
if "duruyor" not in kabuk("cat", f"{VERI}/files/isaret.txt", kontrol=False):
    sys.exit("İmza geçişinde kayıtlar silindi")
ac(); bekle("Kanunlar", sn=90)
o = kur(ESKI, "-r")
if API >= 28 and "Success" in o:
    sys.exit("Eski anahtarla imzalı paket hâlâ kurulabiliyor")
if API < 28 and "Success" not in o:
    sys.exit("Android 8 eski anahtarla güncellenemiyor: " + o)
print("İmza geçişi tamam;", "eski anahtarlı paket reddedildi: " + o.strip().split("\n")[-1][:160] if API >= 28 else "Android 8 eski anahtarda kaldı")
