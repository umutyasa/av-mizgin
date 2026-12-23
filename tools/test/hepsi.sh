#!/bin/bash
# Sanal telefondaki bütün denetimler. Biri kalsa da ötekiler çalışır; sonuç birlikte döner.
mkdir -p ekranlar
s=0
bash tools/test/ekran.sh cikti/av-mizgin-deneme.apk cikti/test.apk || s=1
python3 tools/test/yukseltme.py v44.apk cikti/av-mizgin.apk 2>&1 | tee ekranlar/yukseltme.txt
[ "${PIPESTATUS[0]}" -eq 0 ] || s=1
exit $s
