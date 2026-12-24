#!/usr/bin/env python3
"""Kanun verisini denetler; bilinen listede olmayan yeni bir hata varsa derlemeyi durdurur.
  mevzuat_denetle.py            denetle
  mevzuat_denetle.py --kaydet   bugünkü hataları bilinen liste olarak yaz (yalnız hata azaldığında kullanın)"""
import json, os, re, sys
from collections import Counter

K = os.path.dirname(os.path.abspath(__file__))
VERI = os.path.join(K, "..", "app/src/main/assets/mevzuat.json")
BILINEN = os.path.join(K, "mevzuat_bilinen_hatalar.json")
KANUNLAR = os.path.join(K, "..", "app/src/main/java/com/umutyasa/avmizgin/Kanunlar.kt")

data = json.load(open(VERI, encoding="utf-8"))
bos, noktasiz, kirinti, sayi = [], [], [], {}
gorulen = Counter()
for k in data:
    sayi[k["kod"]] = len(k["maddeler"])
    for m in k["maddeler"]:
        ad = f'{k["kod"]} {m["no"]}'
        gorulen[ad] += 1
        if gorulen[ad] > 1:
            ad += f" ({gorulen[ad]})"
        metin = m["metin"].strip()
        if not metin:
            bos.append(ad)
        elif re.match(r"(Geçici|Ek) Madde\b", metin):
            kirinti.append(ad)
        elif not re.search(r'[.;:)\]”"\'’…!?]\s*$', metin):
            noktasiz.append(ad)
durum = {"kayit_sayisi": sayi, "bos": bos, "sonu_noktasiz": noktasiz, "tekrar": sorted(a for a, n in gorulen.items() if n > 1)}

if "--kaydet" in sys.argv:
    json.dump(durum, open(BILINEN, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("Bilinen hatalar yazıldı")
    sys.exit()

eski = json.load(open(BILINEN, encoding="utf-8"))
hata = []
for tur in ("bos", "sonu_noktasiz", "tekrar"):
    hata += [f"{tur}: {a}" for a in durum[tur] if a not in set(eski[tur])]
for kod, n in eski["kayit_sayisi"].items():
    if sayi.get(kod, 0) < n:
        hata.append(f"{kod}: {n} kayıt vardı, {sayi.get(kod, 0)} kaldı")
# Ana maddelerde boş metin hiç kabul edilmez.
hata += [f"boş ana madde: {a}" for a in bos if not re.search(r" (Geçici|Ek|GEÇİCİ|EK) ", a)]
# Değişiklik tablosundan madde sanılan satır da kabul edilmez (mevzuat_yama.py ayıklar).
hata += [f"tablo kırıntısı: {a}" for a in kirinti]
# Uygulamadaki kanun listesiyle veri aynı kanunları içermeli.
listede = set(re.findall(r'Kanun\("([A-Z]+)"', open(KANUNLAR, encoding="utf-8").read()))
hata += [f"uygulama listesinde var, veride yok: {k}" for k in listede - set(sayi)]
hata += [f"veride var, uygulama listesinde yok: {k}" for k in set(sayi) - listede]

print(f"{len(sayi)} kanun, {sum(sayi.values())} kayıt. Bilinen: {len(bos)} boş ek/geçici, {len(noktasiz)} sonu noktasız, {len(durum['tekrar'])} tekrar eden numara.")
if hata:
    print("\nYENİ HATA:")
    print("\n".join(hata[:50]))
    sys.exit(1)
