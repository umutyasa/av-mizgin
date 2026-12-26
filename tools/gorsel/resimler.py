#!/usr/bin/env python3
"""Uygulamadaki üç boyutlu resimleri hazırlar: res/drawable-nodpi/e_*.webp (yazılardaki emojiler), b_*.webp (boş ekranlar) ve EmojiResim.kt.
Emoji kaynağı: Microsoft Fluent Emoji 3D (MIT), npm paketi @lobehub/fluent-emoji-3d
  npm pack @lobehub/fluent-emoji-3d && tar xf lobehub-*.tgz
  python3 tools/gorsel/resimler.py package/assets
Kotlin kodunda yeni emoji kullanılınca yeniden çalıştırılır; resmi olmayan emoji telefonun kendi emojisiyle görünür."""
import glob, os, re, sys
from PIL import Image
import numpy as np

KAYNAK = sys.argv[1]
KOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "app", "src", "main")
KOD = os.path.join(KOK, "java", "com", "umutyasa", "avmizgin")
RES = os.path.join(KOK, "res", "drawable-nodpi")
IRI = {"2764": 256}  # açılıştaki kalp büyük görünür
BUYUK = {"yildiz": "2b50", "buyutec": "1f50e", "bulut": "2601", "kilit": "1f512"}
# Kaynakta siyaha yakın siluetler; koyu zeminde kaybolmasın diye aynı ışıkla maviye boyanır.
SILUET = {"1f393", "1f5e3"}
PIC = "[\U0001F000-\U0001FAFF\u2139\u2194-\u21FF\u2300-\u23FF\u25A0-\u27BF\u2934\u2935\u2B00-\u2BFF]"
RE = re.compile(f"(?:[\U0001F1E6-\U0001F1FF]{{2}}|{PIC}(?:[\U0001F3FB-\U0001F3FF]|\uFE0F)?(?:\u200D{PIC}\uFE0F?)*)")
kod = lambda e: "-".join(f"{ord(c):04x}" for c in e if c != "\uFE0F")
var = {os.path.basename(f)[:-5].replace("-fe0f", ""): f for f in glob.glob(os.path.join(KAYNAK, "*.webp"))}


def boya(im):
    a = np.asarray(im).astype(float).copy()
    l = a[..., :3] @ np.array([.299, .587, .114])
    dip, tepe = np.percentile(l[a[..., 3] > 40], [2, 98])
    t = np.clip((l - dip) / (tepe - dip), 0, 1)[..., None]
    a[..., :3] = (1 - t) * np.array([44, 96, 170]) + t * np.array([176, 214, 252])
    return Image.fromarray(a.astype("uint8"), "RGBA")


def yaz(kaynak, ad, n, siluet=False):
    im = Image.open(kaynak).convert("RGBA")
    (boya(im) if siluet else im).resize((n, n), Image.LANCZOS).save(os.path.join(RES, ad + ".webp"), quality=80, alpha_quality=85, method=6)


os.makedirs(RES, exist_ok=True)
for f in glob.glob(os.path.join(RES, "[eb]_*.webp")):
    os.remove(f)
metin = "".join(open(f, encoding="utf8").read() for f in glob.glob(os.path.join(KOD, "*.kt")) if not f.endswith("EmojiResim.kt"))
bulunan = sorted({kod(e) for e in RE.findall(metin)} & set(var))
for k in bulunan:
    yaz(var[k], "e_" + k.replace("-", "_"), IRI.get(k, 96), k in SILUET)
for ad, k in BUYUK.items():
    yaz(var[k], "b_" + ad, 288)
with open(os.path.join(KOD, "EmojiResim.kt"), "w", encoding="utf8") as f:
    f.write("package com.umutyasa.avmizgin\n\n// tools/gorsel/resimler.py yazar, elle değiştirilmez. Anahtar: emojinin kod noktaları (FE0F olmadan).\nval EMOJI_RESIM = mapOf(\n")
    f.write("".join(f'    "{k}" to R.drawable.e_{k.replace("-", "_")},\n' for k in bulunan) + ")\n")
print(len(bulunan), "emoji,", sum(os.path.getsize(f) for f in glob.glob(os.path.join(RES, "*.webp"))) // 1024, "KB")
