#!/usr/bin/env python3
"""Ekran görüntülerini küçültüp günlüğe yazar; depo dışına dosya indirilemeyen yerde günlükten okunur.
Okumak için: iki işaret arasındaki satırlar | base64 -d > ekranlar.tar"""
import base64, glob, io, os, sys, tarfile
from PIL import Image

b = io.BytesIO()
with tarfile.open(fileobj=b, mode="w") as t:
    for f in sorted(glob.glob("ekranlar/*.png")):
        try:
            r = Image.open(f).convert("RGB")
        except OSError:  # gizli ekranda Android 8 boş dosya veriyor
            continue
        r = r.resize((480, round(r.height * 480 / r.width)), Image.LANCZOS)
        o = io.BytesIO(); r.save(o, "WEBP", quality=60)
        i = tarfile.TarInfo(os.path.basename(f)[:-4] + ".webp"); i.size = o.tell(); o.seek(0)
        t.addfile(i, o)
v = base64.b64encode(b.getvalue()).decode()
print("GORUNTU-BAS")
for i in range(0, len(v), 4000):
    print(v[i:i + 4000])
print("GORUNTU-SON")
