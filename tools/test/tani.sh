#!/bin/bash
P=com.umutyasa.avmizgin
adb install -r cikti/av-mizgin.apk; adb shell am start -W -n $P/$P.MainActivity; sleep 25
olay() { echo "=== olaylar: $1"; timeout 8 adb shell uiautomator events > o.txt 2>&1; adb shell pkill -f uiautomator; sort o.txt | sed -E 's/^[0-9: .-]+//; s/EventTime: [0-9]+//' | sort | uniq -c | sort -rn | cut -c1-420 | head -12; }
kare() { adb shell dumpsys gfxinfo $P reset >/dev/null; sleep 5; echo "=== 5 sn kare: $1 $(adb shell dumpsys gfxinfo $P | grep 'Total frames')"; }
kare ana; adb shell uiautomator dump /data/local/tmp/a.xml
adb shell input tap 325 1950; sleep 3; kare ara
adb shell input tap 500 380; sleep 3; kare odakta; olay odakta; adb shell uiautomator dump /data/local/tmp/a.xml
adb shell input text "tck%s81"; sleep 3; kare yazili; olay yazili; adb shell uiautomator dump /data/local/tmp/a.xml
adb shell input keyevent 4; sleep 2; kare klavyesiz; olay klavyesiz; adb shell uiautomator dump /data/local/tmp/a.xml
adb shell dumpsys window windows | grep -E "Window #|mFrame|Insets|mAttrs" | cut -c1-200 | head -60
adb logcat -d | grep -iE "$P|avmizgin" | tail -30 | cut -c1-250
