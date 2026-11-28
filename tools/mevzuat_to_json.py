#!/usr/bin/env python3
"""Kullanım: mevzuat_to_json.py <pdf> <KOD> "<Kanun adı>"
mevzuat.gov.tr PDF'sini madde madde ayırıp app/src/main/assets/mevzuat.json'a ekler/günceller."""
import json, re, subprocess, sys, os

pdf, kod, ad = sys.argv[1], sys.argv[2], sys.argv[3]
out = os.path.join(os.path.dirname(__file__), "..", "app/src/main/assets/mevzuat.json")
txt = subprocess.run(["pdftotext", "-layout", pdf, "-"], capture_output=True, text=True).stdout

lines = []
for page in txt.split("\f"):
    pl = [l.rstrip() for l in page.split("\n")]
    # sayfa sonu dipnotları: tek başına rakam olan satırdan sayfa sonuna kadar
    cut = None
    for i, l in enumerate(pl):
        if re.fullmatch(r"\s*\d{1,3}\s*", l) and i > 0 and pl[i - 1].strip() == "":
            cut = i
    if cut is not None:
        pl = pl[:cut]
    lines += pl + [""]

M = re.compile(r"^\s*((?:Ge[çÇ][iİ]c[iİ]|Ek)\s+)?(?:Madde|MADDE)\s+(\d+(?:/[A-Za-zÇĞİÖŞÜçğıöşü])?)\s*([-–.]*)\s*(.*)")
idx = []
_son = 0
for i, l in enumerate(lines):
    m = M.match(l)
    if not m:
        continue
    if not m.group(3) and not m.group(1):  # ayraçsız satır: sadece beklenen sıradaki numara kabul
        b = int(re.match(r"\d+", m.group(2)).group())
        if b != _son + 1:
            continue
    if not m.group(1):
        _son = max(_son, int(re.match(r"\d+", m.group(2)).group()))
    idx.append(i)

def title_start(i):
    j = i
    while j > 0 and lines[j - 1].strip() != "":
        j -= 1
    return j

def is_caps(s):
    s = s.strip()
    return len(s) > 3 and s == s.upper().replace("i", "İ") and any(c.isalpha() for c in s) and not re.search(r"\d", s)

maddeler = []
son = 0
for n, i in enumerate(idx):
    ts = title_start(i)
    baslik = lines[i - 1].strip() if i > ts else ""
    if not baslik:  # başlık önceki sayfanın sonunda kalmış olabilir
        j = ts - 1
        while j >= 0 and lines[j].strip() == "":
            j -= 1
        if j >= 0:
            c = lines[j].strip()
            if len(c) < 80 and not re.search(r"[.;:)]$", c) and not is_caps(c) and not re.fullmatch(r"\d+", c):
                baslik = c
    end = title_start(idx[n + 1]) if n + 1 < len(idx) else len(lines)
    body = lines[i:end]
    # sondaki kitap/kısım/bölüm başlıklarını at
    for k in range(1, len(body)):
        if body[k - 1].strip() == "" and is_caps(body[k]):
            body = body[:k]
            break
    metin = " ".join(l.strip() for l in body if l.strip())
    metin = re.sub(r"^(?:Ge[çÇ][iİ]c[iİ]\s+|Ek\s+)?(?:Madde|MADDE)\s+\S+\s*[-–.]+\s*", "", metin)
    mm = M.match(lines[i])
    no = (mm.group(1).strip() + " " if mm.group(1) else "") + mm.group(2)
    if not mm.group(1):  # normal maddeler artan sırada gelir; sondaki dipnot eşleşmelerini at
        base = int(re.match(r"\d+", no).group())
        if base < son:
            continue
        son = base
    baslik = re.sub(r"^(?:[IVXLC]+|[A-ZÇĞİÖŞÜ]|\d+|[a-zçğıöşü])[.)]\s+", "", baslik)
    maddeler.append({"no": no, "baslik": baslik, "metin": metin})

data = json.load(open(out, encoding="utf-8")) if os.path.exists(out) else []
data = [k for k in data if k["kod"] not in (kod, "ORNEK")]
data.append({"kod": kod, "ad": ad, "maddeler": maddeler})
json.dump(data, open(out, "w", encoding="utf-8"), ensure_ascii=False, indent=0)
print(kod, len(maddeler), "madde")
