#!/usr/bin/env python3
"""Kanun verisini denetler; bir hata varsa derleme durur. Veriyi mevzuat_uret.py üretir.
  mevzuat_denetle.py [PDF klasörü]   klasör verilirse metin, PDF'in ikinci bir kitaplıkla (pdfminer) okunmuş haliyle harf harf karşılaştırılır"""
import collections, json, os, re, sys

K = os.path.dirname(os.path.abspath(__file__))
KOTLIN = os.path.join(K, "..", "app/src/main/java/com/umutyasa/avmizgin")
data = json.load(open(os.path.join(K, "mevzuat.json"), encoding="utf-8"))
UST = "⁰¹²³⁴⁵⁶⁷⁸⁹"
hata = []
# Kanunun numaralı son maddesi; araya giren harfli maddelerle birlikte sıra kesintisiz olmalı.
SON = {"TBK": 649, "TCK": 345, "ANAYASA": 177, "TMK": 1030, "HMK": 452, "CMK": 335, "ISK": 122, "IIK": 370, "TTK": 1535, "TUKETICI": 88, "KVKK": 33,
       "IYUK": 65, "KMK": 76, "AVUKATLIK": 201, "VUK": 417, "SGK": 109, "IMK": 39, "ARABULUCULUK": 38, "INFAZ": 124, "TEBLIGAT": 64,
       "FAIZ": 7, "KABAHATLER": 45, "AATUHK": 118, "TRAFIK": 138, "HARCLAR": 141, "AILE": 25, "MOHUK": 66}
# Resmî metinde de noktasız biten maddeler
NOKTASIZ = {"TMK 717", "HMK 230", "AVUKATLIK 79", "VUK 321"}
# PDF ile gözle karşılaştırıldı: araya gövde boyunda basılmış dipnot giriyor, eski "(1)" küçük punto ya da liste iki sayfaya bölünmüş
GOZLE = {"ARABULUCULUK 17/B", "TEBLIGAT 21", "AATUHK 55", "TRAFIK Ek 19", "TRAFIK 1 Sayılı Liste"}

for k in data:
    kod, sira = k["kod"], 0
    gor = collections.Counter(m["no"] for m in k["maddeler"])
    hata += [f"{kod}: {n} iki kez var" for n, a in gor.items() if a > 1]
    for m in k["maddeler"]:
        ad, metin = f'{kod} {m["no"]}', m["metin"].strip()
        if not metin:
            hata.append(f"{ad}: metin boş")
            continue
        if ad not in NOKTASIZ and not re.search(r'[.;:)\]”"\'’…!?]$', metin.rstrip(UST + " \u202f\n")) and "Cetvel" not in ad and "Liste" not in ad:
            hata.append(f"{ad}: sonu noktasız: …{metin[-60:]}")
        if re.search(r"\bMADDE\b|(?<!\()\bMadde \d+\s*[-–]", metin):
            hata.append(f"{ad}: içine başka madde karışmış")
        if re.search(r"[^\W\d_]-\n", metin):
            hata.append(f"{ad}: satır sonunda bölünmüş sözcük")
        isaret = {int(x.translate(str.maketrans(UST, "0123456789"))) for x in re.findall(f"[{UST}]+", metin)} if kod != "SGK" or m["no"] != "40" else set()
        notlar = {int(x) for x in re.findall(r"^(\d+)\) ", m.get("dipnot", ""), re.M)}
        if isaret - notlar:
            hata.append(f"{ad}: karşılığı olmayan dipnot {sorted(isaret - notlar)}")
        d = re.fullmatch(r"(\d+)(?:/\S)?(?:-(\d+))?", m["no"])
        if d:
            if int(d[1]) not in (sira, sira + 1):
                hata.append(f"{ad}: {sira}. maddeden sonra geliyor")
            sira = int(d[2] or d[1])
    for tur in ("Ek", "Geçici"):
        n = {int(x[1]) for m in k["maddeler"] if (x := re.match(rf"{tur} (\d+)", m["no"]))}
        if n and n != set(range(1, max(n) + 1)):
            hata.append(f"{kod}: {tur} maddelerde atlanan numara {sorted(set(range(1, max(n) + 1)) - n)}")
    if sira != SON.get(kod):
        hata.append(f"{kod}: son madde {sira}, {SON.get(kod)} olmalı")

listede = set(re.findall(r'Kanun\("([A-Z]+)"', open(os.path.join(KOTLIN, "Kanunlar.kt"), encoding="utf-8").read()))
bilgide = set(json.load(open(os.path.join(K, "mevzuat_bilgi.json"), encoding="utf-8"))["kanun"])
veride = {k["kod"] for k in data}
if not listede == bilgide == veride:
    hata.append(f"kanun listeleri tutmuyor: uygulama {listede ^ veride}, metin bilgisi {bilgide ^ veride}")


def pdf_ile(klasor):
    from pdfminer.high_level import extract_pages
    from pdfminer.layout import LAParams, LTChar, LTTextLine
    from mevzuat_uret import KANUNLAR
    duz = lambda t: "".join(c for c in t.replace("İ", "i").replace("I", "ı").lower() if c.isalnum() and c not in UST)
    cizelge = {(c["kod"], c["no"]) for c in json.load(open(os.path.join(K, "mevzuat_cizelge.json"), encoding="utf-8"))}
    for kod, dosya, _ in KANUNLAR:
        # gövde 12 punto; dipnotlar, işaretler ve sayfa numaraları daha küçük
        C, blok = "", []

        def gez(o, l):
            if isinstance(o, LTTextLine):
                l.append((-round(o.y1), o.x0, "".join(duz(c.get_text()) for c in o if isinstance(c, LTChar) and c.size >= 11.4)))
            elif hasattr(o, "__iter__"):
                for x in o:
                    gez(x, l)

        for s in extract_pages(os.path.join(klasor, dosya + ".pdf"), laparams=LAParams(boxes_flow=None, line_margin=0.1, char_margin=60)):
            l = []
            gez(s, l)
            C += "".join(x[2] for x in sorted(l))
        p = tam = 0
        for m in next(k for k in data if k["kod"] == kod)["maddeler"]:
            if (kod, m["no"]) in cizelge:
                continue
            T = duz(m["metin"])
            q = C.find(T, p)
            if q >= 0:
                p, tam = q + len(T), tam + 1
                continue
            # Sayfa altındaki 12 puntoluk dipnot metni bölmüş olabilir: baş ve son ayrı ayrı aranır
            b = next((b for b in range(len(T), 19, -1) if C.find(T[:b], p) >= 0), 0) if C.find(T[:20], p) >= 0 else 0
            q = C.find(T[b:], p) if b else -1
            if q >= 0:
                p, tam = q + len(T) - b, tam + 1
            elif f"{kod} {m['no']}" not in GOZLE:
                hata.append(f"{kod} {m['no']}: PDF'teki metinle aynı değil")
        print(f"{kod}: {tam} madde PDF ile harfi harfine aynı", flush=True)


if len(sys.argv) > 1:
    pdf_ile(sys.argv[1])
print(f"{len(data)} kanun, {sum(len(k['maddeler']) for k in data)} kayıt")
if hata:
    sys.exit("HATA:\n" + "\n".join(hata[:60]))
