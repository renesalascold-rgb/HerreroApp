#!/usr/bin/env python3
"""
Usa la app en un teléfono simulado, como lo haría una persona:
hace un mueble, borra la app, la vuelve a instalar y recupera el proyecto desde la carpeta.
Deja una captura de cada paso. Termina con error si algo no está donde debe.

uso: telefono.py <versión de API> <apk> <carpeta de salida>
"""
import io
import json
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

from PIL import Image

API, APK, OUT = int(sys.argv[1]), sys.argv[2], sys.argv[3]
APP = "com.rene.herrero"
# En Android 8 y 9 se elige en el selector, que en un teléfono nuevo abre en la raíz
FOLDER = "/sdcard/Documents/HerreroApp" if API >= 29 else "/sdcard/HerreroApp"
shots = 0
wrong = []


def adb(*args, text=True, check=True, timeout=90):
    r = subprocess.run(["adb", *args], capture_output=True, text=text, timeout=timeout)
    if check and r.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)}: {r.stdout} {r.stderr}")
    return r.stdout


def screen():
    """Lo que hay en la pantalla: [(texto, (x, y), nodo)]"""
    for _ in range(8):
        out = adb("exec-out", "uiautomator", "dump", "/dev/tty", check=False)
        i, j = out.find("<?xml"), out.rfind("</hierarchy>")
        if i >= 0 and j > 0:
            items = []
            for n in ET.fromstring(out[i:j + 12]).iter("node"):
                t = n.get("text") or n.get("content-desc") or ""
                b = list(map(int, re.findall(r"-?\d+", n.get("bounds"))))
                if t:
                    items.append((t, ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2), n))
            return items
        time.sleep(1)
    raise RuntimeError("no se pudo leer la pantalla")


def find(pattern, items=None):
    for t, xy, n in items if items is not None else screen():
        if re.search(pattern, t, re.I):
            return t, xy, n
    return None


def wait(pattern, seconds=45):
    end = time.time() + seconds
    while time.time() < end:
        items = screen()
        hit = find(pattern, items)
        if hit:
            return hit
        # El simulador es lento y Android a veces pregunta si se cierra algo
        slow = find(r"^(Esperar|Wait)$", items)
        if slow:
            adb("shell", "input", "tap", *map(str, slow[1]))
        time.sleep(1)
    shot("no-encontrado")
    raise AssertionError(f"No apareció «{pattern}». Se ve: {[t for t, _, _ in screen()][:40]}")


def tap(pattern, seconds=45):
    t, (x, y), _ = wait(pattern, seconds)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.2)
    return t


def picture():
    return Image.open(io.BytesIO(adb("exec-out", "screencap", "-p", text=False))).convert("RGB")


def shot(name):
    global shots
    shots += 1
    im = picture()
    im.resize((540, im.height * 540 // im.width), Image.LANCZOS).save(f"{OUT}/{shots:02d}_{name}.webp", quality=85)
    print(f"  captura {shots:02d} {name}")


def back():
    adb("shell", "input", "keyevent", "4")
    time.sleep(1)


def install():
    adb("install", "-r", APK, timeout=240)


def launch():
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")
    time.sleep(2)


def files():
    out = adb("shell", f"ls {FOLDER} 2>/dev/null", check=False)
    return sorted(l.strip() for l in out.splitlines() if l.strip())


def copies():
    """Contenido de cada copia que hay en la carpeta."""
    return {f: json.loads(adb("shell", f"cat '{FOLDER}/{f}'")) for f in files()}


def names(copy):
    return sorted(d["name"] for d in copy["designs"])


def wait_copy(test, what, seconds=25):
    end = time.time() + seconds
    c = {}
    while time.time() < end:
        c = copies()
        if any(test(v) for v in c.values()):
            return c
        time.sleep(1)
    raise AssertionError(f"La carpeta no quedó como debía ({what}): " + str({f: names(v) for f, v in c.items()}))


def pid():
    return adb("shell", "pidof", APP, check=False).strip()


def top():
    """La actividad que está al frente."""
    out = adb("shell", "dumpsys", "activity", "activities")
    m = re.search(r"(?:topResumedActivity|mResumedActivity).*", out)
    return m.group(0) if m else ""


def check(ok, text):
    print(("  bien  " if ok else "  MAL   ") + text)
    if not ok:
        wrong.append(text)
        shot("mal")


def step(text):
    print(f"\n== {text}")


def make(furniture):
    """Del catálogo a un proyecto nuevo."""
    tap(r"^Catálogo$")
    tap(rf"^{furniture}$")
    wait(r"^Crear proyecto$")
    time.sleep(1)


def pick_folder():
    """El selector de carpetas de Android, ya abierto en la carpeta correcta."""
    t = wait(r"^(Usar esta carpeta|Permitir el acceso a .*|Seleccionar)$")[0]
    shot("selector")
    tap(re.escape(t))
    allow = find(r"^(Permitir|Allow)$") or (wait(r"^(Permitir|Allow)$", 15) if API >= 29 else None)
    if allow:
        shot("permiso")
        tap(r"^(Permitir|Allow)$")


# ------------------------------------------------------------------ La prueba

step("Instalar y hacer una mesa")
install()
launch()
wait(r"Haz tus propios muebles")
shot("bienvenida")
check(files() == [], "una app recién instalada no deja archivos")
make("Mesa de comedor")
shot("mesa")

step("Jalar el flexómetro")
wait(r"^Largo$")
size_of = lambda node: [int(v) for v in re.findall(r"-?\d+", node.get("bounds"))]
tape = max((size_of(n) for t, _, n in screen() if t == "Largo"), key=lambda b: b[2] - b[0])
width = int(re.search(r"(\d+)x(\d+)", adb("shell", "wm", "size")).group(1))
tape_y = str((tape[1] + tape[3]) // 2)
before = [t for t, _, _ in screen() if re.fullmatch(r"\d+(\.\d+)? cm", t)]
adb("shell", "input", "swipe", str(width * 3 // 5), tape_y, str(width * 2 // 5), tape_y, "600")
time.sleep(2)
after = [t for t, _, _ in screen() if re.fullmatch(r"\d+(\.\d+)? cm", t)]
shot("flexometro")
check(before != after, f"la medida cambió al jalar la cinta: {before[:1]} -> {after[:1]}")
tap(r"^Crear proyecto$")
wait(r"^Plano$")
shot("proyecto")
back()
wait(r"^Empieza otro mueble$")
size = wait(r"\d+(\.\d+)? × \d+(\.\d+)? × \d+(\.\d+)? cm")[0]
shot("inicio")

if API < 29:
    step("Android 8 y 9: elegir la carpeta")
    tap(r"^Elige una carpeta")
    time.sleep(2)
    shot("elegir")
    pick_folder()
    wait(r"^Empieza otro mueble$")
    check(find(r"^Elige una carpeta") is None, "el aviso se quita al elegirla")

step("La copia se hace sola")
wait_copy(lambda v: names(v) == ["Mesa de comedor"], "una mesa")
time.sleep(2)
c = copies()
check(len(c) == 1, f"un solo archivo: {list(c)}")
first = next(iter(c.values()))
mesa = first["designs"][0]
tap(r"^Ajustes y actualizaciones$")
wait(r"^Respaldo$")
adb("shell", "input", "swipe", str(width // 2), "1500", str(width // 2), "700", "400")
time.sleep(1)
shot("ajustes")
wait(r"^Última copia: hoy")
back()

step("Borrar la app")
adb("uninstall", APP)
check(files() == list(c), f"la copia sigue en el teléfono: {files()}")
check(f"package:{APP}" not in adb("shell", "pm", "list", "packages", APP), "la app ya no está")

step("Reinstalar y recuperar")
install()
launch()
wait(r"^Tus proyectos siguen aquí$")
shot("de-regreso")
tap(r"^Recuperar mis proyectos$")
time.sleep(2)
pick_folder()
wait(r"^Empieza otro mueble$")
shot("recuperado")
check(find(re.escape(size)) is not None, f"volvió la mesa con sus medidas: {size}")
c = wait_copy(lambda v: v["install"] != first["install"] and names(v) == ["Mesa de comedor"], "la mesa, copiada otra vez")
again = next(v for v in c.values() if v["install"] != first["install"])["designs"][0]
check(again == mesa, "el proyecto quedó idéntico, hasta la fecha")

step("Otro proyecto, borrar el primero y repetir")
make("Escritorio")
tap(r"^Crear proyecto$")
wait(r"^Plano$")
back()
wait(r"^Tus otros proyectos$")
# El de más abajo es la mesa; el escritorio, recién hecho, está arriba en grande
adb("shell", "input", "swipe", str(width // 2), "1500", str(width // 2), "500", "400")
time.sleep(1.5)
options = max((xy for t, xy, _ in screen() if t == "Opciones del proyecto"), key=lambda xy: xy[1])
adb("shell", "input", "tap", *map(str, options))
tap(r"^Eliminar$")
wait(r"^¿Eliminar «Mesa de comedor»\?$")
shot("eliminar")
tap(r"^Eliminar$")
time.sleep(1)
check(find(r"^Mesa de comedor$") is None, "se eliminó la mesa")
adb("shell", "input", "keyevent", "3")  # al inicio del teléfono: lo pendiente se copia en ese momento
wait_copy(lambda v: names(v) == ["Escritorio"], "solo el escritorio", 10)
adb("uninstall", APP)
install()
launch()
tap(r"^Recuperar mis proyectos$")
time.sleep(2)
pick_folder()
wait(r"^Empieza otro mueble$")
shot("segunda-vez")
check(find(r"^Escritorio$") is not None, "volvió el escritorio")
check(find(r"^Mesa de comedor$") is None, "la mesa que se borró a propósito no regresó")

step("Ya recuperado, la siguiente vez que se abre no vuelve a preguntar")
adb("shell", "am", "force-stop", APP)
launch()
wait(r"^Empieza otro mueble$")
check(find(r"Quedaron proyectos|siguen aquí") is None, "no insiste")

step("De paso: girar el dibujo, PDF, 3D realista y teléfono acostado")
tap(r"^Escritorio$")
wait(r"^Plano$")
adb("shell", "input", "swipe", str(width * 3 // 4), "800", str(width // 4), "700", "500")
time.sleep(1)
shot("girado")
adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
adb("shell", "settings", "put", "system", "user_rotation", "1")
time.sleep(4)
check(find(r"^Plano$") is not None, "acostado sigue en el proyecto")
shot("acostado")
adb("shell", "settings", "put", "system", "user_rotation", "0")
time.sleep(4)
tap(r"^Cortes$")
for _ in range(4):
    if find(r"^Compartir PDF$"):
        break
    adb("shell", "input", "swipe", str(width // 2), "1600", str(width // 2), "900", "400")
    time.sleep(1)
tap(r"^Compartir PDF$")
time.sleep(6)
shot("compartir")
check(APP not in top(), f"se abrió el menú de compartir: {top()[-90:]}")
back()
before = pid()
tap(r"^Plano$")
tap(r"^Ver realista en 3D$")
time.sleep(15)
shot("realista")
check(pid() == before and APP in top(), "el 3D realista abre sin cerrar la app")
im = picture()
drawn = len(im.crop((im.width // 8, im.height // 5, im.width * 7 // 8, im.height * 3 // 5)).resize((200, 200)).getcolors(40000))
check(drawn > 100, f"el mueble se ve sin tocar la pantalla ({drawn} colores)")
tap(r"^Frente$")
time.sleep(6)
shot("realista-frente")
tap(r"^3D$")
time.sleep(6)
adb("shell", "input", "swipe", str(width * 2 // 3), "900", str(width // 3), "800", "600")
time.sleep(4)
shot("realista-girado")
back()
wait(r"^Plano$")

crash = adb("logcat", "-b", "crash", "-d", check=False)
check(APP not in crash, "ningún cierre inesperado en toda la prueba")
if APP in crash:
    print(crash[-4000:])

print("\n" + ("TODO BIEN" if not wrong else "FALLÓ: " + "; ".join(wrong)))
sys.exit(1 if wrong else 0)
