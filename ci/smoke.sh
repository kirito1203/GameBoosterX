#!/usr/bin/env bash
# Instala o APK final (otimizado), passa por todas as abas e captura as telas.
set -euo pipefail
mkdir -p out
adb uninstall com.ultragaming.control >/dev/null 2>&1 || true
adb install out/BoosterUltra.apk
adb logcat -c
adb shell am start -W -n com.ultragaming.control/.MainActivity
sleep 15
fail=0
for t in Central Painel Turbo Jogos FPS Mais; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb pull /sdcard/ui.xml out/ui.xml >/dev/null
  xy=$(python3 -c "
import re,sys,xml.etree.ElementTree as E
n=[e for e in E.parse('out/ui.xml').iter('node') if e.get('text')=='$t']
a,b,c,d=map(int,re.findall(r'\d+',n[-1].get('bounds')))
print((a+c)//2,(b+d)//2)")
  adb shell input tap $xy
  sleep 4
  adb exec-out screencap -p > out/$t.png
done
adb logcat -d -b crash > out/crash.txt
if grep -q "com.ultragaming" out/crash.txt; then echo "FALHA o app travou"; cat out/crash.txt; fail=1; else echo "OK APK final abriu todas as abas sem travar"; fi
for t in Central Painel Turbo Jogos FPS Mais; do echo "--- INICIO $t"; base64 -w 200 out/$t.png; echo "--- FIM $t"; done
exit $fail
