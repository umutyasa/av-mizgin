#!/usr/bin/env python3
"""mevzuat_yama.json içindeki tam metinleri app/src/main/assets/mevzuat.json'a işler, kırıntı kayıtları ayıklar.
Dönüştürücünün boş ya da kesik bıraktığı maddeler içindir; dönüştürücü düzeltilince (Aşama 3) kaldırılır.
mevzuat_to_json.py her çalıştırıldığında ardından bunu da çalıştırın."""
import json, os, re

K = os.path.dirname(os.path.abspath(__file__))
HEDEF = os.path.join(K, "..", "app/src/main/assets/mevzuat.json")

data = json.load(open(HEDEF, encoding="utf-8"))
sayi = 0
for y in json.load(open(os.path.join(K, "mevzuat_yama.json"), encoding="utf-8")):
    kanun = next(k for k in data if k["kod"] == y["kod"])
    m = next(m for m in kanun["maddeler"] if m["no"] == y["no"])
    if m["metin"] != y["metin"]:
        m["metin"] = y["metin"]
        sayi += 1

# Kanunların sonundaki değişiklik tablosunda satır başına düşen "Geçici Madde 4" gibi sözler madde sanılmış.
# Numarası zaten varsa kayıt atılır; yoksa boş bırakılır, uygulama "metni eksik" der ve resmî metne yönlendirir.
atilan = bosalan = 0
for k in data:
    gorulen, kalan = set(), []
    for m in k["maddeler"]:
        if not m["metin"].strip() or re.match(r"(Geçici|Ek) Madde\b", m["metin"]):
            if m["no"] in gorulen:
                atilan += 1
                continue
            bosalan += bool(m["metin"] or m["baslik"])
            m["baslik"] = m["metin"] = ""
        gorulen.add(m["no"])
        kalan.append(m)
    k["maddeler"] = kalan

json.dump(data, open(HEDEF, "w", encoding="utf-8"), ensure_ascii=False, indent=0)
print(sayi, "madde güncellendi,", atilan, "kırıntı atıldı,", bosalan, "kırıntı boşaltıldı")
