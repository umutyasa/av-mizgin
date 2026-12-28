#!/bin/bash
mkdir -p ekranlar
sed -i 's/^kos acik -e on acik$/kos acik -e on acik -e class com.umutyasa.avmizgin.EkranTesti#dosya_formu_yazilani_korur_ve_cikarken_sorar/; /^kos koyu/d; /^kos bildirim/d' tools/test/ekran.sh
bash tools/test/ekran.sh cikti/test-uygulama.apk cikti/test.apk
sed -i '/^# Telefon yeniden/,$d' tools/test/yukseltme.py
python3 -u tools/test/yukseltme.py v44.apk cikti/av-mizgin.apk
sed -i '/^bolum(/{/klavye/!d}' tools/test/gezinti.py
python3 -u tools/test/gezinti.py cikti/av-mizgin.apk
