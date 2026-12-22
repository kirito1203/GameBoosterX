#!/usr/bin/env bash
set -euo pipefail
mkdir -p out
adb install -r out/BoosterUltra.apk
adb logcat -c
adb shell am start -W -n com.ultragaming.control/.MainActivity
sleep 20
adb exec-out screencap -p > out/tela.png
adb shell uiautomator dump /sdcard/ui.xml >/dev/null
adb pull /sdcard/ui.xml out/ui.xml >/dev/null
adb logcat -d -b crash > out/crash.txt
{
  echo "Android do emulador: $(adb shell getprop ro.build.version.release)"
  fail=0
  for t in "ULTRA GAMING CONTROL" "ESTADO GERAL" "RAM" "BATERIA" "temperatura"; do
    if grep -q "$t" out/ui.xml; then echo "OK    $t"; else echo "FALHA $t"; fail=1; fi
  done
  # Rola até o fim para conferir os painéis de baixo.
  for i in 1 2 3; do adb shell input swipe 300 900 300 200 300; sleep 2; done
  adb exec-out screencap -p > out/tela2.png
  adb shell uiautomator dump /sdcard/ui2.xml >/dev/null
  adb pull /sdcard/ui2.xml out/ui2.xml >/dev/null
  for t in "ARMAZENAMENTO" "HARDWARE" "Processador" "GPU" "Link creator"; do
    if grep -q "$t" out/ui2.xml; then echo "OK    $t"; else echo "FALHA $t"; fail=1; fi
  done
  if grep -q "com.ultragaming" out/crash.txt; then echo "FALHA o app travou"; fail=1; else echo "OK    sem travamentos"; fi
  echo "RESULTADO=$fail"
} | tee out/teste.txt
# Evidências no próprio registro, para conferir sem baixar arquivos.
echo "--- TEXTOS DA TELA ---"
cat out/ui.xml out/ui2.xml | grep -o 'text="[^"]\+"' || true
for f in tela tela2; do
  echo "--- INICIO $f"; base64 -w 200 out/$f.png; echo "--- FIM $f"
done
grep -q "RESULTADO=0" out/teste.txt
