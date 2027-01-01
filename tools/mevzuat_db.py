#!/usr/bin/env python3
"""tools/mevzuat.json'dan, uygulamayla hazır gelen kanun dosyasını üretir: app/src/main/assets/kanun.db
Aynı dosya "veri" yayınıyla uygulama güncellenmeden de gönderilir (Veri.kt); sürümü mevzuat_bilgi.json'daki "surum"dur.
Dosya depoya girmez; build.yml derlemeden önce çalıştırır. Uygulamada KanunDb (Data.kt) okur."""
import json, os, sqlite3

K = os.path.dirname(os.path.abspath(__file__))
HEDEF = os.path.join(K, "..", "app/src/main/assets/kanun.db")
os.makedirs(os.path.dirname(HEDEF), exist_ok=True)
if os.path.exists(HEDEF):
    os.remove(HEDEF)
satirlar = [(k["kod"], k["ad"], m["no"], m["baslik"], m["metin"], m.get("ust", ""), m.get("dipnot", ""))
            for k in json.load(open(os.path.join(K, "mevzuat.json"), encoding="utf-8")) for m in k["maddeler"]]
bilgi = json.load(open(os.path.join(K, "mevzuat_bilgi.json"), encoding="utf-8"))
with sqlite3.connect(HEDEF) as c:
    # duzen: tabloların biçimi değişirse artar, Veri.DUZEN ile aynı olmalı
    c.execute("CREATE TABLE ozellik (ad TEXT PRIMARY KEY, deger INTEGER NOT NULL)")
    c.executemany("INSERT INTO ozellik VALUES (?,?)", [("duzen", 1), ("surum", bilgi["surum"])])
    c.execute("CREATE TABLE bilgi (kod TEXT PRIMARY KEY, tarih TEXT NOT NULL, son TEXT NOT NULL, kanun TEXT NOT NULL)")
    c.executemany("INSERT INTO bilgi VALUES (?,?,?,?)", [(k, b["tarih"], b["son"], b["kanun"]) for k, b in bilgi["kanun"].items()])
    c.execute("CREATE TABLE madde (id INTEGER PRIMARY KEY, kanunKodu TEXT NOT NULL, kanunAdi TEXT NOT NULL, maddeNo TEXT NOT NULL, "
              "baslik TEXT NOT NULL, metin TEXT NOT NULL, ust TEXT NOT NULL, dipnot TEXT NOT NULL)")
    c.execute("CREATE INDEX madde_kanun ON madde (kanunKodu)")
    c.executemany("INSERT INTO madde (kanunKodu, kanunAdi, maddeNo, baslik, metin, ust, dipnot) VALUES (?,?,?,?,?,?,?)", satirlar)
c.execute("VACUUM")
assert c.execute("PRAGMA integrity_check").fetchone()[0] == "ok" and c.execute("SELECT COUNT(*) FROM madde").fetchone()[0] == len(satirlar)
c.close()
print(f"kanun.db: {len(satirlar)} madde, {os.path.getsize(HEDEF) / 1e6:.1f} MB")
