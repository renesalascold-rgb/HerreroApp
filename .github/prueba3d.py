#!/usr/bin/env python3
"""Temporal: ver el 3D realista y lo que dice Filament."""
import re, sys, time
sys.argv_real = sys.argv
src = open(__file__.replace("prueba3d.py", "telefono.py")).read().split("# ------------------------------------------------------------------ La prueba")[0]
exec(compile(src, "telefono.py", "exec"))
install(); launch()
wait(r"Haz tus propios muebles|siguen aquí")
make("Mesa de comedor")
tap(r"^Crear proyecto$")
wait(r"^Plano$")
adb("logcat", "-c", check=False)
tap(r"^Ver realista en 3D$")
for i, t in enumerate((6, 10)):
    time.sleep(t); shot(f"3d-{i}")
for v in ("Frente", "Arriba"):
    tap(rf"^{v}$"); time.sleep(5); shot("3d-" + v)
log = adb("logcat", "-d", check=False)
open(f"{OUT}/log3d.txt", "w").write(log)
for l in log.splitlines():
    if re.search(r"filament|sceneview|GLES|OpenGL|EGL|HerreroApp|ktx|environment|Surface.*herrero", l, re.I):
        print(l[:260])
