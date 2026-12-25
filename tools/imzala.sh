#!/bin/bash
# Paketi yeni anahtara geçirerek imzalar. Android 9 ve üstü yeni anahtarı tanır, Android 8 eski anahtarla güncellenmeye devam eder.
# Eski anahtar herkese açık depoda durduğu için güvenli değildir; geçişten sonra Android 9 ve üstünde eski anahtarla imzalı paket kurulamaz.
# kullanım: ANAHTAR=<base64 PKCS12> ANAHTAR_PAROLA=<parola> imzala.sh <girdi.apk> <çıktı.apk>
set -euo pipefail
IMZACI=$(ls "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -1)
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
export ESKI=avmizgin
base64 -d <<<"$ANAHTAR" > "$T/yeni.p12"
"$IMZACI" rotate --out "$T/gecis" --old-signer --ks app/dev.keystore --ks-key-alias dev --ks-pass env:ESKI --new-signer --ks "$T/yeni.p12" --ks-pass env:ANAHTAR_PAROLA
"$IMZACI" sign --lineage "$T/gecis" --rotation-min-sdk-version 28 --out "$T/cikti.apk" \
  --ks app/dev.keystore --ks-key-alias dev --ks-pass env:ESKI \
  --next-signer --ks "$T/yeni.p12" --ks-pass env:ANAHTAR_PAROLA "$1"
"$IMZACI" verify --min-sdk-version 26 --print-certs "$T/cikti.apk" | grep -i "SHA-256 digest"
mv "$T/cikti.apk" "$2"
