#!/usr/bin/env python3
"""mevzuat_yama.json içindeki tam metinleri app/src/main/assets/mevzuat.json'a işler.
Dönüştürücünün boş ya da kesik bıraktığı maddeler içindir; dönüştürücü düzeltilince (Aşama 3) kaldırılır.
mevzuat_to_json.py her çalıştırıldığında ardından bunu da çalıştırın."""
import json, os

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
json.dump(data, open(HEDEF, "w", encoding="utf-8"), ensure_ascii=False, indent=0)
print(sayi, "madde güncellendi")
