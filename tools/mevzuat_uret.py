#!/usr/bin/env python3
"""mevzuat.gov.tr PDF'lerinden tools/mevzuat.json'u üretir.
  mevzuat_uret.py <PDF klasörü>     dosya adları sitedeki gibi: 1.5.6098.pdf (tür.tertip.kanun no)
Gerekli: pdftohtml (poppler-utils). PDF'ler Word çıktısıdır: yazı boyu, kalınlık ve satır başı girintisi yapıyı verir.
  gövde 18 punto, dipnot 15-17 punto, metindeki dipnot işareti 12, dipnotun başındaki numara 10 punto
Üretilen kayıt: no, baslik, ust (üst başlık), metin (fıkralar satır satır, dipnot işaretleri ¹²³), dipnot."""
import collections, datetime, html, json, os, re, subprocess, sys, tempfile

K = os.path.dirname(os.path.abspath(__file__))
HEDEF = os.path.join(K, "mevzuat.json")
BILGI = os.path.join(K, "mevzuat_bilgi.json")  # metinlerin tarihi; "surum" telefondaki kanun dosyasının yeniliğini belirler
KANUNLAR = [
    ("TBK", "1.5.6098", "6098 sayılı Türk Borçlar Kanunu"), ("TCK", "1.5.5237", "5237 sayılı Türk Ceza Kanunu"),
    ("ANAYASA", "1.5.2709", "2709 sayılı Türkiye Cumhuriyeti Anayasası"), ("TMK", "1.5.4721", "4721 sayılı Türk Medeni Kanunu"),
    ("HMK", "1.5.6100", "6100 sayılı Hukuk Muhakemeleri Kanunu"), ("CMK", "1.5.5271", "5271 sayılı Ceza Muhakemesi Kanunu"),
    ("ISK", "1.5.4857", "4857 sayılı İş Kanunu"), ("IIK", "1.3.2004", "2004 sayılı İcra ve İflas Kanunu"),
    ("TTK", "1.5.6102", "6102 sayılı Türk Ticaret Kanunu"), ("TUKETICI", "1.5.6502", "6502 sayılı Tüketicinin Korunması Hakkında Kanun"),
    ("KVKK", "1.5.6698", "6698 sayılı Kişisel Verilerin Korunması Kanunu"), ("IYUK", "1.5.2577", "2577 sayılı İdari Yargılama Usulü Kanunu"),
    ("KMK", "1.5.634", "634 sayılı Kat Mülkiyeti Kanunu"), ("AVUKATLIK", "1.5.1136", "1136 sayılı Avukatlık Kanunu"),
    ("VUK", "1.4.213", "213 sayılı Vergi Usul Kanunu"), ("SGK", "1.5.5510", "5510 sayılı Sosyal Sigortalar ve Genel Sağlık Sigortası Kanunu"),
    ("IMK", "1.5.7036", "7036 sayılı İş Mahkemeleri Kanunu"), ("ARABULUCULUK", "1.5.6325", "6325 sayılı Hukuk Uyuşmazlıklarında Arabuluculuk Kanunu"),
    ("INFAZ", "1.5.5275", "5275 sayılı Ceza ve Güvenlik Tedbirlerinin İnfazı Hakkında Kanun"), ("TEBLIGAT", "1.3.7201", "7201 sayılı Tebligat Kanunu"),
    ("FAIZ", "1.5.3095", "3095 sayılı Kanuni Faiz ve Temerrüt Faizine İlişkin Kanun"), ("KABAHATLER", "1.5.5326", "5326 sayılı Kabahatler Kanunu"),
    ("AATUHK", "1.3.6183", "6183 sayılı Amme Alacaklarının Tahsil Usulü Hakkında Kanun"), ("TRAFIK", "1.5.2918", "2918 sayılı Karayolları Trafik Kanunu"),
    ("HARCLAR", "1.5.492", "492 sayılı Harçlar Kanunu"), ("AILE", "1.5.6284", "6284 sayılı Ailenin Korunması ve Kadına Karşı Şiddetin Önlenmesine Dair Kanun"),
    ("MOHUK", "1.5.5718", "5718 sayılı Milletlerarası Özel Hukuk ve Usul Hukuku Hakkında Kanun"),
]

# Metnin içindeki iki çizelge. Hücreleri satırlardan ayırmak güvenilir olmadığı için gözle okunup yazıldı; sözcükleri PDF ile karşılaştırılır.
CIZELGE = json.load(open(os.path.join(K, "mevzuat_cizelge.json"), encoding="utf-8"))

ON = r"(?:(?:Ek|EK|Geçici|GEÇİCİ|Mükerrer|MÜKERRER)\s+)"
MADDE = re.compile(rf"^\s*({ON}*)(?:Madde|MADDE)\s+((?=l?\d)[\dl]+(?:\s*/\s*[A-Za-zÇĞİÖŞÜçğıöşü])?)(?![\w/])\s*[-–—.]?\s*[-–—.]?\s*")
NUMARASIZ = re.compile(rf"^\s*({ON}+)(?:Madde|MADDE|madde)\s*[-–—]\s*")
ARALIK = re.compile(r"\s*(?:ila\s+)?(\d+)\s*[-–—]\s*(?=\()")          # "Madde 53 – 55 – (Mülga"
# Harçlar Kanunu'nun tarifeleri alınmaz: PDF'te geçen yılın tutarları yazılıdır, güncelleri uygulamanın harç hesabındadır.
SON = re.compile(r"SAYILI KANUNA EK VE DEĞİŞİKLİK|SAYILI TÜKETİCİNİN KORUNMASI HAKKINDA$|^\(I\) SAYILI CETVEL|^\(1\) SAYILI TARİFE|DEĞİŞİKLİKLER CETVELİ$")
EKBASLIK = re.compile(r"^\(?\d+\s*[-–)]\s*(?:\d{1,2}[/.]\d{1,2}[/.]\d{4}\s+[Tt]arih(?:li)?\s+ve\s+)?(\d{3,4})\s+[Ss]ayılı\s+(?:Kanunun|KHK)")
ISARET = re.compile("\x01(\\d+)\x02")
UST = str.maketrans("0123456789", "⁰¹²³⁴⁵⁶⁷⁸⁹")

Parca = collections.namedtuple("Parca", "ust sol gen yuk punto kalin italik metin")
Satir = collections.namedtuple("Satir", "sayfa ust sol p punto tur")
Par = collections.namedtuple("Par", "t kalin italik harf ilk sol sayfa")


def birlesik(ps):
    return re.sub(r"\s+", " ", "".join(p.metin for p in ps)).strip()


def isaret_mi(p):
    return p.punto <= 14 and re.fullmatch(r"\s*\d+(\s+\d+)*\s*", p.metin) is not None


def satirlar(pdf):
    """Sayfa sayfa satırlar ve sol kenar. tür: g gövde, d dipnot, b boş, n sayfa numarası"""
    with tempfile.TemporaryDirectory() as t:
        subprocess.run(["pdftohtml", "-xml", "-i", "-q", pdf, os.path.join(t, "x")], check=True)
        s = open(os.path.join(t, "x.xml"), encoding="utf-8").read()
    yazi, ham = {}, []
    for pg in re.finditer(r'<page number="(\d+)"[^>]*>(.*?)</page>', s, re.S):
        for f in re.finditer(r'<fontspec id="(\d+)" size="(-?\d+)"', pg[2]):
            yazi[f[1]] = int(f[2])
        l = []
        for t in re.finditer(r'<text top="(-?\d+)" left="(-?\d+)" width="(-?\d+)" height="(-?\d+)" font="(\d+)">(.*?)</text>', pg[2], re.S):
            m = html.unescape(re.sub(r"<[^>]+>", "", t[6]))
            if m:
                l.append(Parca(int(t[1]), int(t[2]), int(t[3]), int(t[4]), yazi[t[5]], "<b>" in t[6], "<i>" in t[6], m))
        l.sort(key=lambda p: (p.ust + p.yuk / 2, p.sol))
        grup = []
        for p in l:
            orta = p.ust + p.yuk / 2
            if grup and abs(orta - grup[-1][0]) <= 9:
                grup[-1][1].append(p)
            else:
                grup.append((orta, [p]))
        ham.append((int(pg[1]), [sorted(g, key=lambda p: p.sol) for _, g in grup]))
    dolu = lambda g: [p for p in g if p.metin.strip()]
    kenar = min(x for x, _ in collections.Counter(dolu(g)[0].sol for _, l in ham for g in l if dolu(g)).most_common(4))
    out, sonnot = [], 0
    for no, l in ham:
        sat = []
        for g in l:
            d = dolu(g)
            if not d:
                sat.append(Satir(no, g[0].ust, g[0].sol, g, max(p.punto for p in g), "b"))
                continue
            c = collections.Counter()
            for p in d:
                if not isaret_mi(p):
                    c[p.punto] += sum(x.isalnum() for x in p.metin) or 1
            pt = c.most_common(1)[0][0] if c else 18
            n = sat and pt < 18 and d[0].sol > 250 and re.fullmatch(r"\d{1,3}", birlesik(g))
            sat.append(Satir(no, d[0].ust, d[0].sol, g, pt, "n" if n else "g"))
        # Dipnotlar: soldan numarayla başlayan ilk küçük puntolu satır ve sonrası; üstündeki küçük puntolu satırlar önceki sayfanın devamı
        ilk = None
        for i, s in enumerate(sat):
            if s.tur != "g" or s.sol > kenar + 8:
                continue
            q = dolu(s.p)[0]
            if not re.fullmatch(r"\s*\d+\s*", q.metin) or q.punto > 12:
                continue
            if q.punto <= 10 or (sat[i - 1].tur == "b" and int(q.metin) == sonnot + 1 and len(birlesik(s.p)) > 20):
                ilk = i
                break
        if ilk is None:
            ilk = len(sat)
        while ilk > 0 and (sat[ilk - 1].tur in "bn" or sat[ilk - 1].punto < 18):
            ilk -= 1
        for i, s in enumerate(sat):
            if i >= ilk and s.tur == "g":
                s = s._replace(tur="d")
                q = dolu(s.p)[0]
                if q.punto <= 12 and re.fullmatch(r"\s*\d+\s*", q.metin):
                    sonnot = int(q.metin)
            out.append(s)
    return out, kenar


def bol(d, son, gecerli):
    """Yapışık dipnot işaretlerini ayırır: son görülen 17 iken "1819" 18 ve 19'dur."""
    if int(d) == son + 1 and int(d) in gecerli:
        return [int(d)]

    def ara(k, alt):  # artan, var olan ve son görülene yakın numaralara bölme
        if not k:
            yield []
        for i in range(1, len(k) + 1):
            v = int(k[:i])
            if k[0] != "0" and v in gecerli and v > alt and abs(v - son) <= 12:
                for r in ara(k[i:], v):
                    yield [v] + r

    tek = [int(d)] if int(d) in gecerli else []
    coklu = [r for r in ara(d, 0) if len(r) > 1]
    if tek and (tek[0] <= son or not coklu or tek[0] - son <= 3):
        return tek
    if not tek and not coklu and len(d) % 2 == 0:  # resmî metinde sırası karışmış işaretler: "201921"
        r = [int(d[i:i + 2]) for i in range(0, len(d), 2)]
        if len(set(r)) == len(r) and all(v in gecerli and abs(v - son) <= 12 for v in r):
            return sorted(r)
    return min(coklu, key=lambda r: (r[0] != son + 1, len(r)), default=tek)


def paragraflar(kod, pdf, uyari):
    L, kenar = satirlar(pdf)
    ciz = [c for c in CIZELGE if c["kod"] == kod]
    atilan = collections.defaultdict(list)
    for c in ciz:  # çizelgenin kapladığı satırlar
        for sayfa, ust, alt in c["yer"]:
            kalan = []
            for s in L:
                (atilan[c["no"]] if s.sayfa == sayfa and ust <= s.ust <= alt else kalan).append(s)
            # Uzun çizelge sayfanın altındaki dipnot bölgesine karışmış olabilir; satırlar çıkınca kalanlar yerindedir
            L = kalan
    for c in ciz:
        say = lambda t: collections.Counter(re.findall(r"[^\W\d_]{3,}|\d+", t))
        a = say(" ".join("".join(p.metin for p in s.p if not isaret_mi(p) or p.punto > 12) for s in atilan[c["no"]] for _ in [0]))
        b = say(" ".join(re.sub("[⁰¹²³⁴⁵⁶⁷⁸⁹]", "", x) for x in c["satir"]))
        fark = [(w, n) for w, n in (b - a).items() if w not in c.get("ekli", [])]
        if fark:
            uyari(f"{kod} {c['no']}: çizelgede olup PDF'te bulunmayan sözcükler {fark[:12]}")
    son = next((i for i, s in enumerate(L) if (s.tur == "g" and i > len(L) / 2 or kod == "HARCLAR" and s.tur in "gd" and "SAYILI TARİFE" in birlesik(s.p)) and SON.search(birlesik(s.p))), len(L))
    sonsayfa = L[son].sayfa if son < len(L) else 10 ** 6
    notlar, cur = {}, None
    for s in L[:son] if kod == "HARCLAR" else L:  # ilk tarifeyle aynı sayfadaki dipnotlar tarifenindir
        if s.tur != "d" or s.sayfa > sonsayfa:
            continue
        q = next(p for p in s.p if p.metin.strip())
        ham = "".join(p.metin for p in s.p)
        m = re.match(r"\s*(\d+)\s*(.*)", ham, re.S)
        yeni = q.punto <= 12 and re.fullmatch(r"\s*\d+\s*", q.metin)
        if yeni:
            m = [ham, q.metin, "".join(p.metin for p in s.p[s.p.index(q) + 1:])]
        elif m and s.sol <= kenar + 8 and int(m[1]) == max(notlar, default=0) + 1 and re.match(r"\s*\d+\s+(?=[\dA-ZÇĞİÖŞÜ“\"(])", ham):
            yeni = True
        if yeni:
            cur = int(m[1])
            notlar[cur] = m[2]
        elif cur:
            notlar[cur] = ekle(notlar[cur], ham, kod == "KMK")
    notlar = {n: re.sub(r"\s+", " ", t).strip() for n, t in notlar.items()}

    out, sonis, bos = [], 0, False
    for s in L[:son]:
        if s.tur == "b":
            bos = True
        if s.tur != "g":
            continue
        t, kl, it, hr = "", 0, 0, 0
        for p in s.p:
            if isaret_mi(p):
                for d in p.metin.split():
                    r = bol(d, sonis, notlar)
                    if not r:
                        uyari(f"{kod} s.{s.sayfa}: {d} numaralı dipnot yok")
                    t += "".join(f"\x01{n}\x02" for n in r)
                    sonis = max([sonis] + r)
                t += " " if p.metin.endswith(" ") else ""
                continue
            h = sum(c.isalpha() for c in p.metin)
            t += p.metin
            hr, kl, it = hr + h, kl + h * p.kalin, it + h * p.italik
        ilk = any(x.kalin and any(c.isalnum() for c in x.metin) for x in s.p[:3])
        yeni = not out or s.sol > kenar + 25
        if not yeni and bos and hr and not kl and out[-1][1] > .95 * out[-1][3] > 0 and not re.match(r"\(", out[-1][0]) and not MADDE.match(sade(out[-1][0])):
            yeni = True  # başlığın altında sola dayalı başlayan metin
        if yeni:
            out.append([t.strip(), kl, it, hr, ilk, s.sol, s.sayfa])
        else:
            o = out[-1]
            o[0] = ekle(o[0], t, kod == "KMK")
            o[1], o[2], o[3] = o[1] + kl, o[2] + it, o[3] + hr
        bos = False
    r = [Par(re.sub(r"\s+", " ", o[0]).strip(), o[1] / o[3] if o[3] else 0, o[2] / o[3] if o[3] else 0, o[3], o[4], o[5] - kenar, o[6]) for o in out]
    return [p for p in r if p.t], notlar


def ekle(a, b, heceli=False):
    """Satırları birleştirir. Satır sonundaki tire yalnız Kat Mülkiyeti Kanunu'nda hece bölmesidir; ötekilerde sözcüğün kendisindendir (Yİ-ÜFE)."""
    a, b = a.rstrip(), b.strip()
    if re.search(r"[^\W\d_]-$", a) and re.match(r"[^\W\d_]", b):
        return (a[:-1] if heceli else a) + b
    return a + " " + b


def sade(t):
    return ISARET.sub("", t)


def numara(m):
    on = " ".join({"EK": "Ek", "GEÇİCİ": "Geçici", "MÜKERRER": "Mükerrer"}.get(x, x) for x in m[1].split())
    # VUK'un resmî metninde "Madde 4l7" yazıyor (bir yerine l); harfli maddeye dokunulmaz (309/l)
    no = re.sub(r"(?<!/)l(?=\d)", "1", re.sub(r"\s", "", m[2])) if m.re is MADDE else ""
    return f"{on} {no}".strip()


BASLIK_NO = re.compile(r"^(?:[IVXLC]+|[A-ZÇĞİÖŞÜ]|\d{1,2}|[a-zçğıöşü]{1,2})\s*(?:[.)]\s*[-–]?|[-–])\s*(?=\S)")


SIRA_BASLIK = re.compile(r"^\S+\s+(KISIM|BÖLÜM|KİTAP|AYIRIM|BAP|FASIL|Kısım|Bölüm|Kitap|Ayırım|Bap|Fasıl)\b")


def temiz_baslik(t):
    t = re.sub(r":\s*\(\d\)$", "", BASLIK_NO.sub("", sade(t).strip()).strip())  # "Ödeme emri: (1)": eski dipnot işareti
    return re.sub(r"\s*:$", "", t).strip()


def kanun(kod, pdf, uyari):
    ps, notlar = paragraflar(kod, pdf, uyari)

    def baslik_mi(p):
        t = sade(p.t).strip()
        return p.harf > 0 and (p.kalin > .93 or kod == "ANAYASA" and p.italik > .93) and not t.startswith("(") and not MADDE.match(t) and not NUMARASIZ.match(t)

    def basliklari_ayir(l):
        """Maddenin sonundaki başlıklar bir sonraki maddenindir."""
        i = len(l)
        while i > 0:
            t = sade(l[i - 1].t).strip()
            if baslik_mi(l[i - 1]):
                i -= 1
                continue
            j = i
            while j > 0 and sade(l[j - 1].t).strip() == "(…)":  # mülga alt başlıkların yeri
                j -= 1
            if 0 < j < i and baslik_mi(l[j - 1]):
                i = j
                continue
            # "(Ek: …)" ya da kalın yazılmamış alt başlık: ancak hemen üstünde başlık varsa
            kisa = len(t) < 110 and (t.startswith("(") or not re.search(r"[.;:,]$", t))
            if kisa and i > 1 and baslik_mi(l[i - 2]) and (l[i - 2].sol > 60 or not t.startswith("(")):
                i -= 1
                continue
            # tek başına kalın yazılmamış alt başlık: "c. İntifa hakkı sahibinin durumu"
            if i == len(l) and i > 1 and len(t) < 90 and BASLIK_NO.match(t) and not re.search(r"[.;:,)]$", t) and re.search(r"[.)]$", sade(l[i - 2].t).strip()):
                i -= 1
                continue
            break
        r = l[i:]
        del l[i:]
        return r

    M, cur, on, ek, ekad, bekleyen = [], None, [], None, None, []
    for p in ps:
        t = sade(p.t)
        if p.kalin > .9 and re.search("İŞLENEM[Eİ]YEN", t):
            if cur:
                bekleyen += [x for q in basliklari_ayir(cur["p"]) for x in ISARET.findall(q.t)]
            ek, cur = "?", None
            bekleyen += ISARET.findall(p.t)
            continue
        if ek:
            m = EKBASLIK.match(t)
            if m:
                ek, ekad, cur = m[1], t, None
                bekleyen += ISARET.findall(p.t)
                continue
            if not cur and re.match(r"1\s*[-–]\s", t):  # "Geçici Madde" sözü yazılmamış tek madde (492'de 4008)
                cur = {"no": f"{ek}:Geçici 1", "bas": [], "p": [p._replace(t=re.sub(r"^1\s*[-–]\s*", "", p.t), kalin=0, italik=0)], "ek": ekad, "is": bekleyen + ISARET.findall(p.t)}
                bekleyen = []
                M.append(cur)
                continue
        cz = re.match(r"^(\d) Sayılı (.*?)\s*(?:Cetvel)$", t) if kod == "VUK" else re.match(r"^\((\d)\) Sayılı Liste()$", t) if kod == "TRAFIK" else None
        m = MADDE.match(t) or NUMARASIZ.match(t)
        if m and p.ilk or cz:
            bas = basliklari_ayir(cur["p"]) if cur else [x for x in on if baslik_mi(x)]
            once = [] if cur or M or ek else [x for x in on if not baslik_mi(x) or x is on[0]]
            on = []
            if cz:
                cur = {"no": f"{cz[1]} Sayılı {'Cetvel' if kod == 'VUK' else 'Liste'}", "bas": [], "p": [], "ad": (cz[2] + " Cetvel").strip() if cz[2] else "", "ek": None, "is": ISARET.findall(p.t)}
                if kod == "TRAFIK" and sade(M[-1]["p"][-1].t).startswith("(Ek:"):  # listenin adının üstünde yazan "(Ek: …)" listenindir
                    cur["p"].append(M[-1]["p"].pop())
                M.append(cur)
                continue
            no, u = numara(m), m.end()
            ar = ARALIK.match(t[u:]) if m.re is MADDE and not m[1] else None
            if ar:
                no, u = f"{no}-{ar[1]}", u + ar.end()
            i = j = 0
            while j < u:
                if p.t[i] == "\x01":
                    i = p.t.index("\x02", i) + 1
                else:
                    i, j = i + 1, j + 1
            cur = {"no": (ek + ":" if ek else "") + no, "bas": bas, "p": [], "ek": ekad if ek else None, "is": bekleyen + ISARET.findall(p.t[:i])}
            bekleyen = []
            if p.t[i:].strip():
                cur["p"].append(p._replace(t=p.t[i:].strip(), kalin=0, italik=0))
            if once and not M:
                if kod == "ANAYASA":
                    M.append({"no": "Başlangıç", "bas": [], "p": once[1:], "ek": None, "is": [x for q in on_baslik(ps) for x in ISARET.findall(q.t)]})
                else:
                    cur["is"] = [x for q in once for x in ISARET.findall(q.t)] + cur["is"]
            M.append(cur)
            continue
        if ek and not cur and ek != "?" and not baslik_mi(p):
            uyari(f"{kod} s.{p.sayfa}: işlenemeyen hükümlerde maddesi bulunamayan metin: {t[:60]}")
        (cur["p"] if cur else on).append(p)
    if cur:
        basliklari_ayir(cur["p"])

    # Aynı numarayı iki ayrı kanun eklemişse ikincisi ekleyen kanunla ayrılır (5510 geçici 79)
    gor = set()
    for m in M:
        if m["no"] in gor:
            e = re.match(r"\(Ek:\s*\d+/\d+/\d+-(\d+)/", sade(m["p"][0].t))
            m["no"] += f" ({e[1]} s.K.)"
        gor.add(m["no"])

    yol, out, kull = Yol(), [], set()
    for m in M:
        for c in CIZELGE:
            if c["kod"] == kod and c["no"] == m["no"]:
                yer = next((i for i, q in enumerate(m["p"]) if sade(q.t).startswith(c["once"])), None) if c["once"] else len(m["p"])
                if yer is None:
                    uyari(f"{kod} {m['no']}: çizelgenin yeri bulunamadı")
                    continue
                m["p"][yer:yer] = [Par(re.sub("[⁰¹²³⁴⁵⁶⁷⁸⁹]+", lambda x: f"\x01{x[0].translate(str.maketrans('⁰¹²³⁴⁵⁶⁷⁸⁹', '0123456789'))}\x02", x), 0, 0, 1, False, 0, 0) for x in c["satir"]]
        ust = ""
        sol = [q for q in m["bas"] if q.sol < 100]
        if m.get("ad"):
            baslik = m["ad"]
        elif m["ek"]:
            baslik = temiz_baslik(sol[-1].t) if sol else re.sub(r"\s*:$", "", re.sub(r"^\(?\d+\s*[-–)]\s*", "", m["ek"])).strip()
        else:
            sol = [q for q in sol if re.search(r"[^\W\d_]", sade(q.t))]  # "(…)" gibi boş kalan başlık yerleri atlanır
            for q in m["bas"]:
                if re.search(r"[^\W\d_]", sade(q.t)):
                    yol.ekle(q)
            baslik = temiz_baslik(sol[-1].t) if sol else ""
            ust = yol.ust() if sol else ""
            if not sol and m["bas"] and not SIRA_BASLIK.match(sade(m["bas"][-1].t)):
                baslik = sade(m["bas"][-1].t).strip()  # kendi başlığı yok, hemen üstünde bölümün adı var
        govde = [q.t for q in m["p"]]
        nolar = sorted({int(x) for x in m["is"] + [y for q in m["bas"] for y in ISARET.findall(q.t)] + [y for g in govde for y in ISARET.findall(g)]})
        kull |= set(nolar)
        kayit = {"no": m["no"], "baslik": baslik, "metin": "\n".join(isaretle(g) for g in govde)}
        if ust:
            kayit["ust"] = ust
        if nolar:
            kayit["dipnot"] = "\n".join(f"{n}) {notlar[n]}" for n in nolar if n in notlar)
        out.append(kayit)
    if set(notlar) - kull:
        uyari(f"{kod}: metinde yeri bulunamayan dipnotlar {sorted(set(notlar) - kull)}")
    return out


def isaretle(t):
    """Dipnot işareti sözcüğe bitişik üst simge olur; yan yana duranların arasına dar boşluk girer."""
    t = re.sub("\\s*\x01", "\x01", t).replace("\x02\x01", "\x02\u202f\x01")
    return ISARET.sub(lambda x: x[1].translate(UST), t).strip()


def on_baslik(ps):
    r = []
    for p in ps:
        if MADDE.match(sade(p.t)):
            break
        r.append(p)
    return r


ROMA = {r: i for i, r in enumerate("I II III IV V VI VII VIII IX X XI XII XIII XIV XV XVI XVII XVIII XIX XX".split(), 1)}
HARF = "ABCÇDEFGĞHIİJKLMNOÖPRSŞTUÜVYZ"


class Yol:
    """Numaralı alt başlıkların ("A. … / I. … / 1. …") hangisinin hangisinin altında olduğunu izler."""

    def __init__(self):
        self.y = []  # (tür, sıra, ad)

    def ekle(self, p):
        t = sade(p.t).strip()
        if p.sol >= 100:  # ortalanmış kısım, bölüm başlığı: alt başlıklar baştan başlar
            self.y = []
            return
        m = re.match(r"^([IVXLC]+|[A-ZÇĞİÖŞÜ]|\d{1,2}|[a-zçğıöşü]{1,2})\s*(?:[.)]|[-–])", t)
        ad = temiz_baslik(t)
        if not m:
            self.y = [("yok", 0, ad)]
            return
        x, aday = m[1], []
        if x in ROMA:
            aday.append(("roma", ROMA[x]))
        if len(x) == 1 and x in HARF:
            aday.append(("harf", HARF.index(x)))
        if x.isdigit():
            aday.append(("sayı", int(x)))
        if x.islower():
            aday.append(("küçük" if len(x) == 1 else "çift", ord(x[0]) if len(x) > 1 else HARF.lower().replace("i̇", "i").find(x)))
        # varsa süren sıranın devamı, yoksa yeni alt düzey
        for i in range(len(self.y) - 1, -1, -1):
            for tur, s in aday:
                if self.y[i][0] == tur and (0 < s - self.y[i][1] <= 3 if tur != "çift" else True):
                    self.y = self.y[:i] + [(tur, s, ad)]
                    return
        tur, s = next(((a, b) for a, b in aday if b in (0, 1)), aday[0])
        for i, (a, _, _) in enumerate(self.y):
            if a == tur or a == "yok":
                self.y = self.y[:i]
                break
        self.y.append((tur, s, ad))

    def ust(self):
        return " › ".join(a for _, _, a in self.y[:-1])


def bilgi(kod, pdf, maddeler):
    """Metnin hangi değişikliğe kadar işlendiği ve PDF'in tarihi."""
    p = subprocess.run(["pdfinfo", "-isodates", pdf], capture_output=True, text=True).stdout
    tarih = re.search(r"ModDate:\s*(\d{4}-\d\d-\d\d)", p) or re.search(r"CreationDate:\s*(\d{4}-\d\d-\d\d)", p)
    en = (0, 0, 0, "")
    for m in maddeler:
        for d in re.finditer(r"(\d{1,2})/(\d{1,2})/(\d{4})\s*(?:[-–—]\s*(\d{4})\s*/\s*\d|tarihli ve (\d{4}) sayılı Kanun)", m["metin"] + "\n" + m.get("dipnot", "")):
            en = max(en, (int(d[3]), int(d[2]), int(d[1]), d[4] or d[5]))
    return {"pdf": tarih[1], "son": f"{en[2]:02d}.{en[1]:02d}.{en[0]}" if en[0] else "", "sonKanun": en[3]}  # hiç değişmemişse boş


if __name__ == "__main__":
    uyarilar, data, bilgiler = [], [], {}
    for kod, dosya, ad in KANUNLAR:
        pdf = os.path.join(sys.argv[1], dosya + ".pdf")
        m = kanun(kod, pdf, uyarilar.append)
        b = bilgi(kod, pdf, m)
        data.append({"kod": kod, "ad": ad, "maddeler": m})
        bilgiler[kod] = {"tarih": f'{b["pdf"][8:]}.{b["pdf"][5:7]}.{b["pdf"][:4]}', "son": b["son"], "kanun": b["sonKanun"]}
        print(f"{kod:13} {len(m):5} kayıt, son değişiklik {b['son']} ({b['sonKanun']}), PDF {b['pdf']}")
    print(sum(len(k["maddeler"]) for k in data), "kayıt")
    if uyarilar:
        sys.exit("\n".join(["Yazılmadı. Önce bunlara bakın:"] + uyarilar))
    json.dump(data, open(HEDEF, "w", encoding="utf-8"), ensure_ascii=False, indent=0)
    json.dump({"surum": int(datetime.date.today().strftime("%Y%m%d")), "kanun": bilgiler}, open(BILGI, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
