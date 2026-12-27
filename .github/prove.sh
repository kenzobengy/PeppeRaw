#!/bin/bash
mkdir -p esiti
adb install -r app/build/outputs/apk/debug/*.apk; adb install -r app/build/outputs/apk/androidTest/debug/*.apk
adb logcat -c
adb shell settings put secure immersive_mode_confirmations confirmed
P="it.pepperaw.test/it.pepperaw.Prova"
# .github/filtro: per provare solo alcune cose mentre si cerca un errore (i nomi con . al posto degli spazi)
F=""; [ -s .github/filtro ] && F="-e filtro $(cat .github/filtro)"
prova(){ timeout 1500 adb shell am instrument -w -e solo $1 $F $P > esiti/$1.txt 2>&1; }
prova motore
adb shell wm size 1080x2340; adb shell wm density 420; sleep 4; prova telefono
if [ "$1" != 30 ]; then
adb shell wm size 2560x1600; adb shell wm density 320; sleep 4; prova tablet
adb shell wm size 1600x2560; sleep 4; prova tabletverticale
fi
adb root; sleep 3; adb pull /sdcard/Android/data/it.pepperaw/files/prove esiti/
adb logcat -d -v time | grep -E 'PROVA|AndroidRuntime|FATAL|DEBUG  |libc  ' | tail -400 > esiti/log.txt
true
