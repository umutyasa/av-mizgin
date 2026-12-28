#!/usr/bin/env python3
"""Ekran görüntülerini (günlük kesilirse önemliler kalsın diye yayın paketininkiler önce) küçültüp günlüğe yazar; depo dışına dosya indirilemeyen yerde günlükten okunur.
Okumak için: iki işaret arasındaki satırlar | base64 -d > ekranlar.tar"""
import base64, glob, io, os, sys, tarfile
from PIL import Image

b = io.BytesIO()
with tarfile.open(fileobj=b, mode="w") as t:
    for f in sorted(glob.glob("ekranlar/*.png"), key=lambda f: ("/yayin_" not in f and "/HATA_" not in f, f)):
        try:
            r = Image.open(f).convert("RGB")
        except OSError:  # gizli ekranda Android 8 boş dosya veriyor
            continue
        r = r.resize((400, round(r.height * 400 / r.width)), Image.LANCZOS)
        o = io.BytesIO(); r.save(o, "WEBP", quality=45)
        i = tarfile.TarInfo(os.path.basename(f)[:-4] + ".webp"); i.size = o.tell(); o.seek(0)
        t.addfile(i, o)
v = base64.b64encode(b.getvalue()).decode()
print("GORUNTU-BAS")
for i in range(0, len(v), 4000):
    print(v[i:i + 4000])
print("GORUNTU-SON")
