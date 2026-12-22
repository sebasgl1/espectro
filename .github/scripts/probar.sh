#!/usr/bin/env bash
# Pruebas en el emulador: las del juego, y luego el APK final con toques al azar
set -euo pipefail
APP=io.github.sebasgl1.espectro
mkdir -p pantallas
foto() { adb exec-out screencap -p > "pantallas/$1.png"; }
trap 'adb logcat -d -t 1500 > pantallas/logcat.txt || true' EXIT
adb shell settings put secure immersive_mode_confirmations confirmed
# El escritorio del emulador a veces se traba al arrancar y su aviso tapa el juego. Las fallas de Espectro se siguen
# detectando: las pruebas no avanzarían, y al final se buscan sus cierres y bloqueos en el registro
adb shell settings put global hide_error_dialogs 1
sleep 10
if adb shell dumpsys window | grep mCurrentFocus | grep -q "Not Responding: com.google.android.apps.nexuslauncher"; then
  adb shell am force-stop com.google.android.apps.nexuslauncher; sleep 5
fi

if ! ./gradlew connectedDebugAndroidTest --stacktrace; then
  # La causa queda como anotación en la página de la ejecución
  python3 .github/scripts/causa.py
  adb shell dumpsys webviewupdate | grep -i "current webview" | sed 's/^/::error title=webview::/'
  foto 0-falla
  exit 1
fi
adb uninstall $APP || true

# Actualización de principio a fin: la app de pruebas encuentra una versión más nueva, la baja y Android la instala
adb install -r actual.apk
adb shell appops set $APP REQUEST_INSTALL_PACKAGES allow
python3 -m http.server 8000 -d servidor > /dev/null 2>&1 &
adb shell am start -W -n $APP/.MainActivity --es servidor http://10.0.2.2:8000
sleep 5
for i in 1 2 3 4 5 6; do adb shell input swipe 540 1700 540 300 300; sleep 1; done # hasta el final: antes, el botón queda detrás de Jugar
foto 4-final-del-inicio
python3 .github/scripts/tocar.py '.*Buscar actualización'
sleep 3; foto 5-hay-version
python3 .github/scripts/tocar.py 'Actualizar'
python3 .github/scripts/tocar.py '(?i)update|install'
for i in $(seq 1 30); do adb shell dumpsys package $APP | grep -q "versionCode=999" && break; sleep 1; done
adb shell dumpsys package $APP | grep -q "versionCode=999" || { foto 6-no-actualizo; echo "::error title=actualizar::No quedó instalada la versión nueva"; exit 1; }
echo "Se actualizó desde la app"
adb uninstall $APP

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
