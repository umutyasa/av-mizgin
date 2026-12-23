#!/bin/bash
# Sanal telefonda deneme uygulamasını kurar, bütün testleri çalıştırır, ekran görüntülerini ekranlar/ altına çeker.
# kullanım: ekran.sh <deneme.apk> <deneme-androidTest.apk>
set -u
PKG=com.umutyasa.avmizgin.deneme
KOS="adb shell am instrument -w"
RUNNER=$PKG.test/androidx.test.runner.AndroidJUnitRunner
API=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
mkdir -p ekranlar
sonuc=0
kos() { # ad, ek seçenekler
  local ad=$1; shift
  echo "=== $ad"
  $KOS "$@" $RUNNER | tee ekranlar/$ad.txt
  grep -q "^OK (" ekranlar/$ad.txt || sonuc=1
}
adb root >/dev/null; sleep 3; adb wait-for-device
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb install -r "$1" && adb install -r "$2" || exit 1
[ "$API" -ge 33 ] && adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS

adb shell cmd uimode night no >/dev/null 2>&1
kos acik -e on acik
adb shell cmd uimode night yes >/dev/null 2>&1
kos koyu -e on koyu -e class com.umutyasa.avmizgin.EkranTesti#ekranlar
adb shell cmd uimode night no >/dev/null 2>&1
if [ "$API" -lt 33 ]; then
  adb shell appops set $PKG POST_NOTIFICATION ignore
  kos bildirim -e on acik -e bildirim kapali -e class com.umutyasa.avmizgin.EkranTesti#bildirim_kapaliyken_soyler
  adb shell appops set $PKG POST_NOTIFICATION allow
fi
adb pull /sdcard/Android/data/$PKG/files/ekranlar/. ekranlar/ >/dev/null 2>&1 || adb pull /data/media/0/Android/data/$PKG/files/ekranlar/. ekranlar/
ls ekranlar | wc -l
adb logcat -d -b crash > ekranlar/cokme.txt
exit $sonuc
