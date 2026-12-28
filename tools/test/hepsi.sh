#!/bin/bash
# Sanal telefondaki bütün denetimler. Biri kalsa da ötekiler çalışır; sonuç birlikte döner.
mkdir -p ekranlar
s=0
calis() { # ad, komut...
  local ad=$1; shift
  "$@" 2>&1 | tee "ekranlar/$ad.txt"
  [ "${PIPESTATUS[0]}" -eq 0 ] || s=1
}
bash tools/test/ekran.sh cikti/test-uygulama.apk cikti/test.apk || s=1
calis yukseltme python3 -u tools/test/yukseltme.py v44.apk cikti/av-mizgin.apk
calis gezinti python3 -u tools/test/gezinti.py cikti/av-mizgin.apk
calis ozel python3 -u tools/test/ozel.py cikti/av-mizgin-deneme.apk com.umutyasa.avmizgin.deneme
calis imza python3 -u tools/test/imza.py cikti/av-mizgin.apk cikti/imza-denemesi.apk
exit $s
