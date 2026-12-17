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
nohup emulator -avd tel -no-window -no-audio -no-boot-anim -no-snapshot -no-metrics -gpu swiftshader_indirect \
  -camera-back none -camera-front none -memory 4096 > "$OUT/emulador.txt" 2>&1 &

enciende() {
  for _ in $(seq 1 150); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && adb shell pm path android > /dev/null 2>&1; then return 0; fi
    sleep 2
  done
  echo "El teléfono no encendió"; return 1
}
timeout 180 adb wait-for-device
enciende
# En español, para ver los mismos botones que ve la gente
adb root > /dev/null; sleep 4; adb wait-for-device
adb shell "setprop persist.sys.locale es-MX; setprop sys.boot_completed 0; stop; sleep 2; start"
enciende
adb unroot > /dev/null; sleep 4; adb wait-for-device
enciende
sleep 5
echo "Android $(adb shell getprop ro.build.version.release | tr -d '\r'), idioma $(adb shell getprop persist.sys.locale | tr -d '\r')"
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
python3 -m venv "$HOME/venv" && "$HOME/venv/bin/pip" install -q pillow
R=0
"$HOME/venv/bin/python" "$(dirname "$0")/telefono.py" "$API" "$APK" "$OUT" || R=$?
# El PDF de verdad, para verlo
adb root > /dev/null 2>&1 && sleep 4 && adb wait-for-device
for F in $(adb shell 'ls /data/data/com.rene.herrero/cache/shared/*.pdf 2>/dev/null | tr " " "?"' | tr -d '\r'); do adb exec-out "cat $F" > "$OUT/plano.pdf"; done
exit $R
