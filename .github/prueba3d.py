#!/usr/bin/env python3
import re, sys, time
src = open(__file__.replace("prueba3d.py", "telefono.py")).read().split("# ------------------------------------------------------------------ La prueba")[0]
exec(compile(src, "telefono.py", "exec"))
install(); launch()
wait(r"Haz tus propios muebles|siguen aquí")
make("Mesa de comedor")
tap(r"^Crear proyecto$")
wait(r"^Plano$"); back(); wait(r"^Empieza otro mueble$")
for modo in (0, 1, 2, 3):
    adb("shell", "am", "force-stop", APP)
    adb("logcat", "-c", check=False)
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity", "--ei", "modo3d", str(modo))
    wait(r"^Empieza otro mueble$"); tap(r"^Mesa de comedor$"); wait(r"^Plano$")
    tap(r"^Ver realista en 3D$"); time.sleep(12); shot(f"3d-modo{modo}")
    adb("shell", "input", "tap", "540", "1000"); time.sleep(3); shot(f"3d-modo{modo}-toque")
    print("toque:", [t for t, _, _ in screen()][:14])
    for l in adb("logcat", "-d", check=False).splitlines():
        if "HerreroApp" in l and "3D" in l: print(l[:600])
