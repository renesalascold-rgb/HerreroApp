#!/bin/bash
# Enciende un teléfono simulado y corre telefono.py en él.
# uso: telefono.sh <versión de API> <apk> <carpeta de salida>
set -euo pipefail
API=$1; APK=$2; OUT=$3
export ANDROID_HOME=${ANDROID_HOME:-$ANDROID_SDK_ROOT}
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
export ANDROID_AVD_HOME="$HOME/telefonos"; mkdir -p "$ANDROID_AVD_HOME"
IMAGEN="system-images;android-$API;google_apis;x86_64"

# Sin esto el simulador corre sin aceleración y no termina nunca
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules && sudo udevadm trigger --name-match=kvm

(yes || true) | sdkmanager --licenses > /dev/null 2>&1 || true
sdkmanager "platform-tools" "emulator" "$IMAGEN" > /dev/null
echo no | avdmanager create avd --force -n tel -k "$IMAGEN" -d pixel_5 > /dev/null
echo "disk.dataPartition.size=3G" >> "$ANDROID_AVD_HOME/tel.avd/config.ini"

mkdir -p "$OUT"
# Que el simulador ofrezca OpenGL ES 3.1 (el 3D realista lo necesita)
mkdir -p "$HOME/.android" && echo "GLESDynamicVersion = on" >> "$HOME/.android/advancedFeatures.ini"
nohup emulator -avd tel -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu ${GPU:-swangle_indirect} \
  -camera-back none -camera-front none -memory 4096 > "$OUT/emulador.txt" 2>&1 &

enciende() {
  for _ in $(seq 1 150); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && adb shell pm path android > /dev/null 2>&1; then return 0; fi
    sleep 2
  done
  echo "El teléfono no encendió"; return 1
}
# Cambiar de usuario reinicia la conexión con el teléfono, y a veces tarda
conecta() {
  for _ in 1 2 3 4 5 6; do
    if adb "$1" > /dev/null 2>&1; then sleep 4; timeout 60 adb wait-for-device && return 0; fi
    sleep 3
  done
  echo "No se pudo: adb $1"; return 1
}
timeout 180 adb wait-for-device
enciende
# En español, para ver los mismos botones que ve la gente
conecta root
adb shell "setprop persist.sys.locale es-MX; setprop sys.boot_completed 0; stop; sleep 2; start"
enciende
conecta unroot
enciende
sleep 5
echo "Android $(adb shell getprop ro.build.version.release | tr -d '\r'), idioma $(adb shell getprop persist.sys.locale | tr -d '\r')"
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
python3 -m venv "$HOME/venv" && "$HOME/venv/bin/pip" install -q pillow
R=0
"$HOME/venv/bin/python" "$(dirname "$0")/${GUION:-telefono.py}" "$API" "$APK" "$OUT" || R=$?
# El PDF de verdad, para verlo
conecta root
for F in $(adb shell 'ls /data/data/com.rene.herrero/cache/shared/*.pdf 2>/dev/null | tr " " "?"' | tr -d '\r'); do adb exec-out "cat $F" > "$OUT/plano.pdf"; done
exit $R
