#!/usr/bin/env bash
# Pruebas en el emulador: las del juego, y luego el APK final con toques al azar
set -euo pipefail
APP=io.github.sebasgl1.espectro
mkdir -p pantallas
foto() { adb exec-out screencap -p > "pantallas/$1.png"; }
trap 'adb logcat -d -t 1500 > pantallas/logcat.txt || true' EXIT
adb shell settings put secure immersive_mode_confirmations confirmed

if ! ./gradlew connectedDebugAndroidTest --stacktrace; then
  # La causa queda como anotación en la página de la ejecución
  python3 .github/scripts/causa.py
  adb logcat -d | grep -E "chromium|AndroidRuntime" | tail -12 | cut -c1-400 | sed 's/^/::error title=registro::/'
  adb shell dumpsys webviewupdate | grep -i "current webview" | sed 's/^/::error title=webview::/'
  foto 0-falla
  exit 1
fi
adb uninstall $APP || true

adb install -r espectro.apk
adb shell am start -W -n $APP/.MainActivity
sleep 6; foto 1-vertical
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 4; foto 2-acostado
adb shell pidof $APP
adb logcat -c
adb shell monkey -p $APP --pct-syskeys 0 --ignore-crashes --ignore-timeouts -s 42 --throttle 40 1000 > monkey.txt 2>&1 || true
foto 3-toques
if grep -qE "CRASH: $APP|ANR in $APP" monkey.txt; then cat monkey.txt; adb logcat -d -b crash; exit 1; fi
if adb logcat -d | grep -E "chromium.*(Uncaught|SyntaxError)"; then echo "Error de JavaScript"; exit 1; fi
echo "Sin cierres de la app"
