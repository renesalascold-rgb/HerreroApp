"""Ilustraciones de HerreroApp dibujadas con cairo (estilo oscuro, acero y chispas naranjas)."""
import math
import random
import sys

import cairocffi as cairo
from PIL import Image

OUT = sys.argv[1] if len(sys.argv) > 1 else "out"

ORANGE = (1.0, 0.478, 0.102)
STEEL = (0.60, 0.64, 0.68)
WOOD = (0.73, 0.52, 0.31)


def hexrgb(h):
    h = h.lstrip("#")
    if len(h) == 3:
        h = "".join(ch * 2 for ch in h)
    return tuple(int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))


def shade(c, k):
    return tuple(max(0.0, min(1.0, v * k)) for v in c)


def background(ctx, w, h, glow=(0.7, 0.45), glow_r=0.75, glow_a=0.32):
    g = cairo.LinearGradient(0, 0, 0, h)
    g.add_color_stop_rgb(0, *hexrgb("#1b1d20"))
    g.add_color_stop_rgb(1, *hexrgb("#0f1011"))
    ctx.set_source(g)
    ctx.paint()
    gx, gy = glow[0] * w, glow[1] * h
    r = cairo.RadialGradient(gx, gy, 0, gx, gy, glow_r * max(w, h))
    r.add_color_stop_rgba(0, *ORANGE, glow_a)
    r.add_color_stop_rgba(0.35, *ORANGE, glow_a * 0.3)
    r.add_color_stop_rgba(1, *ORANGE, 0)
    ctx.set_source(r)
    ctx.paint()


def floor_grid(ctx, w, h, horizon, color=(1, 1, 1), alpha=0.05):
    ctx.save()
    ctx.set_line_width(1)
    ctx.set_source_rgba(*color, alpha)
    for i in range(-20, 21):
        ctx.move_to(w / 2 + i * w * 0.08, horizon)
        ctx.line_to(w / 2 + i * w * 0.5, h)
    ctx.stroke()
    y = horizon
    step = 6
    while y < h:
        ctx.move_to(0, y)
        ctx.line_to(w, y)
        y += step
        step *= 1.35
    ctx.stroke()
    ctx.restore()


class Iso:
    def __init__(self, cx, cy, s):
        self.cx, self.cy, self.s = cx, cy, s
        self.c = math.cos(math.radians(30))
        self.n = math.sin(math.radians(30))

    def p(self, x, y, z):
        return (self.cx + (x - y) * self.c * self.s, self.cy + (x + y) * self.n * self.s - z * self.s)

    def box(self, ctx, x0, y0, z0, x1, y1, z1, color, edge=0.08, alpha=1.0):
        P = self.p
        faces = [
            ([P(x0, y0, z1), P(x1, y0, z1), P(x1, y1, z1), P(x0, y1, z1)], 1.25),  # arriba
            ([P(x1, y0, z0), P(x1, y1, z0), P(x1, y1, z1), P(x1, y0, z1)], 0.72),  # lado +x
            ([P(x0, y1, z0), P(x1, y1, z0), P(x1, y1, z1), P(x0, y1, z1)], 0.95),  # lado +y
        ]
        for pts, k in faces:
            ctx.move_to(*pts[0])
            for q in pts[1:]:
                ctx.line_to(*q)
            ctx.close_path()
            ctx.set_source_rgba(*shade(color, k), alpha)
            ctx.fill_preserve()
            ctx.set_source_rgba(0, 0, 0, 0.55 * alpha)
            ctx.set_line_width(max(0.8, self.s * edge * 0.25))
            ctx.stroke()


def draw_boxes(ctx, iso, boxes):
    for b in sorted(boxes, key=lambda b: (b[0] + b[3]) / 2 + (b[1] + b[4]) / 2 + (b[2] + b[5]) / 2 * 0.3):
        iso.box(ctx, *b[:6], b[6] if len(b) > 6 else STEEL)


def spark(ctx, x, y, size, seed=1, n=46, glow=True):
    rnd = random.Random(seed)
    if glow:
        r = cairo.RadialGradient(x, y, 0, x, y, size * 1.6)
        r.add_color_stop_rgba(0, 1, 1, 0.92, 1)
        r.add_color_stop_rgba(0.08, 1, 0.85, 0.5, 0.95)
        r.add_color_stop_rgba(0.25, *ORANGE, 0.55)
        r.add_color_stop_rgba(1, *ORANGE, 0)
        ctx.set_source(r)
        ctx.arc(x, y, size * 1.6, 0, 2 * math.pi)
        ctx.fill()
    ctx.set_line_cap(cairo.LINE_CAP_ROUND)
    for _ in range(n):
        a = rnd.uniform(-math.pi * 0.95, -math.pi * 0.05) if rnd.random() < 0.75 else rnd.uniform(0, 2 * math.pi)
        d0 = rnd.uniform(0.1, 0.5) * size
        d1 = d0 + rnd.uniform(0.3, 1.6) * size
        # trayectoria curva por gravedad
        x0, y0 = x + math.cos(a) * d0, y + math.sin(a) * d0
        x1, y1 = x + math.cos(a) * d1, y + math.sin(a) * d1 + (d1 / size) ** 2 * size * 0.25
        g = cairo.LinearGradient(x0, y0, x1, y1)
        g.add_color_stop_rgba(0, 1, 0.95, 0.75, 0.95)
        g.add_color_stop_rgba(1, *ORANGE, 0)
        ctx.set_source(g)
        ctx.set_line_width(rnd.uniform(0.6, 1.8) * size / 40)
        ctx.move_to(x0, y0)
        ctx.curve_to(x0 + (x1 - x0) * 0.5, y0 + (y1 - y0) * 0.3, x1, y1 - size * 0.05, x1, y1)
        ctx.stroke()
    for _ in range(n // 2):
        a = rnd.uniform(0, 2 * math.pi)
        d = rnd.uniform(0.6, 2.2) * size
        ctx.set_source_rgba(1, rnd.uniform(0.55, 0.85), 0.3, rnd.uniform(0.4, 0.9))
        ctx.arc(x + math.cos(a) * d, y + math.sin(a) * d * 0.7 + d * 0.15, rnd.uniform(0.6, 1.6) * size / 40, 0, 2 * math.pi)
        ctx.fill()


def save(surface, name, quality=82):
    png = f"{OUT}/{name}.png"
    surface.write_to_png(png)
    Image.open(png).convert("RGB").save(f"{OUT}/{name}.webp", "WEBP", quality=quality, method=6)


def new(w, h):
    s = cairo.ImageSurface(cairo.FORMAT_ARGB32, w, h)
    ctx = cairo.Context(s)
    ctx.set_antialias(cairo.ANTIALIAS_BEST)
    return s, ctx


# ------------------------------------------------------------------ Portada

def hero():
    w, h = 1200, 600
    s, ctx = new(w, h)
    background(ctx, w, h, glow=(0.72, 0.48), glow_r=0.6, glow_a=0.30)
    floor_grid(ctx, w, h, h * 0.70)
    iso = Iso(w * 0.70, h * 0.50, 0.27)
    L, W, H, t = 1100, 600, 740, 38
    boxes = []
    for (x, y) in [(0, 0), (L - t, 0), (0, W - t), (L - t, W - t)]:
        boxes.append((x, y, 0, x + t, y + t, H - 30))
    boxes += [
        (t, 0, H - 30 - t, L - t, t, H - 30),
        (t, W - t, H - 30 - t, L - t, W, H - 30),
        (0, t, H - 30 - t, t, W - t, H - 30),
        (L - t, t, H - 30 - t, L, W - t, H - 30),
    ]
    # sombra en el piso
    ctx.save()
    pts = [iso.p(-60, -60, 0), iso.p(L + 60, -60, 0), iso.p(L + 60, W + 60, 0), iso.p(-60, W + 60, 0)]
    ctx.move_to(*pts[0])
    for q in pts[1:]:
        ctx.line_to(*q)
    ctx.close_path()
    ctx.set_source_rgba(0, 0, 0, 0.35)
    ctx.fill()
    ctx.restore()
    draw_boxes(ctx, iso, [b + (hexrgb("#3a3f45"),) for b in boxes])
    # cubierta de madera flotando un poco (a medio armar)
    iso.box(ctx, -30, -30, H + 60, L + 30, W + 30, H + 95, WOOD, alpha=0.9)
    # punto de soldadura en la esquina frontal
    px, py = iso.p(L, W - t, H - 30 - t / 2)
    spark(ctx, px, py, 70, seed=7, n=70)
    save(s, "hero")


# ------------------------------------------------------------------ Guía

def card_base(glow=(0.5, 0.55)):
    w, h = 720, 400
    s, ctx = new(w, h)
    background(ctx, w, h, glow=glow, glow_r=0.65, glow_a=0.26)
    return s, ctx, w, h


def ill_seguridad():
    s, ctx, w, h = card_base()
    cx, cy = w / 2, h / 2 + 10
    # careta de soldar
    ctx.save()
    ctx.translate(cx, cy)
    ctx.scale(1.0, 1.12)
    ctx.move_to(-120, -110)
    ctx.curve_to(-150, -20, -140, 90, -60, 130)
    ctx.line_to(60, 130)
    ctx.curve_to(140, 90, 150, -20, 120, -110)
    ctx.curve_to(60, -150, -60, -150, -120, -110)
    ctx.close_path()
    ctx.restore()
    g = cairo.LinearGradient(cx - 140, cy - 140, cx + 140, cy + 140)
    g.add_color_stop_rgb(0, *hexrgb("#4a5057"))
    g.add_color_stop_rgb(1, *hexrgb("#1f2226"))
    ctx.set_source(g)
    ctx.fill_preserve()
    ctx.set_source_rgba(0, 0, 0, 0.6)
    ctx.set_line_width(3)
    ctx.stroke()
    # visor con reflejo naranja
    ctx.rectangle(cx - 80, cy - 40, 160, 62)
    gv = cairo.LinearGradient(cx - 80, cy - 40, cx + 80, cy + 22)
    gv.add_color_stop_rgb(0, *hexrgb("#1a1205"))
    gv.add_color_stop_rgb(0.5, *hexrgb("#7a3a08"))
    gv.add_color_stop_rgb(1, *hexrgb("#120c04"))
    ctx.set_source(gv)
    ctx.fill_preserve()
    ctx.set_source_rgb(*hexrgb("#0b0b0b"))
    ctx.set_line_width(8)
    ctx.stroke()
    spark(ctx, cx + 30, cy - 12, 26, seed=3, n=10)
    # escudo
    ctx.save()
    ctx.translate(cx + 150, cy + 90)
    ctx.move_to(0, -48); ctx.line_to(40, -32); ctx.line_to(36, 14); ctx.curve_to(30, 36, 10, 46, 0, 52)
    ctx.curve_to(-10, 46, -30, 36, -36, 14); ctx.line_to(-40, -32); ctx.close_path()
    ctx.set_source_rgb(*ORANGE); ctx.fill()
    ctx.move_to(-16, 2); ctx.line_to(-4, 16); ctx.line_to(20, -12)
    ctx.set_source_rgb(0.1, 0.06, 0.02); ctx.set_line_width(7); ctx.set_line_cap(cairo.LINE_CAP_ROUND); ctx.stroke()
    ctx.restore()
    save(s, "guia_seguridad")


def ill_procesos():
    s, ctx, w, h = card_base(glow=(0.5, 0.5))
    # dos placas y dos herramientas: portaelectrodo (izq) y antorcha MIG (der)
    iso = Iso(w / 2, h * 0.62, 0.26)
    draw_boxes(ctx, iso, [(-500, -300, 0, 0, 300, 40, hexrgb("#4a5057")), (0, -300, 0, 500, 300, 40, hexrgb("#4a5057"))])
    # electrodo
    ctx.set_line_cap(cairo.LINE_CAP_ROUND)
    x0, y0 = iso.p(-120, 0, 40)
    ctx.set_source_rgb(*hexrgb("#c9a96b")); ctx.set_line_width(7)
    ctx.move_to(x0, y0); ctx.line_to(x0 - 120, y0 - 170); ctx.stroke()
    ctx.set_source_rgb(*hexrgb("#222")); ctx.set_line_width(26)
    ctx.move_to(x0 - 115, y0 - 165); ctx.line_to(x0 - 175, y0 - 250); ctx.stroke()
    spark(ctx, x0, y0, 34, seed=11, n=24)
    # antorcha
    x1, y1 = iso.p(160, 60, 40)
    ctx.set_source_rgb(*hexrgb("#b0b5ba")); ctx.set_line_width(22)
    ctx.move_to(x1 + 14, y1 - 26); ctx.line_to(x1 + 70, y1 - 120); ctx.stroke()
    ctx.set_source_rgb(*hexrgb("#1c1c1c")); ctx.set_line_width(30)
    ctx.move_to(x1 + 70, y1 - 120); ctx.curve_to(x1 + 110, y1 - 190, x1 + 190, y1 - 200, x1 + 240, y1 - 260); ctx.stroke()
    spark(ctx, x1 + 4, y1 - 6, 34, seed=12, n=24)
    save(s, "guia_procesos")


def ill_electrodos():
    s, ctx, w, h = card_base(glow=(0.3, 0.5))
    ctx.set_line_cap(cairo.LINE_CAP_BUTT)
    colors = [hexrgb("#d8c08a"), hexrgb("#bfc6cc"), hexrgb("#8fa9b8")]
    for i, col in enumerate(colors):
        x = 120 + i * 70
        ctx.save(); ctx.translate(x, h / 2 + 10); ctx.rotate(math.radians(-22))
        ctx.rectangle(-9, -150, 18, 260); ctx.set_source_rgb(*col); ctx.fill()
        ctx.rectangle(-5, 110, 10, 40); ctx.set_source_rgb(*hexrgb("#6b6f73")); ctx.fill()
        ctx.rectangle(-9, -150, 18, 10); ctx.set_source_rgb(*ORANGE); ctx.fill()
        ctx.restore()
    # carátula de amperaje
    cx, cy, r = w * 0.70, h * 0.52, 120
    ctx.arc(cx, cy, r, 0, 2 * math.pi); ctx.set_source_rgb(*hexrgb("#24272b")); ctx.fill_preserve()
    ctx.set_source_rgb(*hexrgb("#3b4046")); ctx.set_line_width(8); ctx.stroke()
    for i in range(0, 11):
        a = math.radians(150 + i * 24)
        ctx.move_to(cx + math.cos(a) * (r - 14), cy + math.sin(a) * (r - 14))
        ctx.line_to(cx + math.cos(a) * (r - (30 if i % 5 == 0 else 22)), cy + math.sin(a) * (r - (30 if i % 5 == 0 else 22)))
        ctx.set_source_rgb(0.8, 0.8, 0.8); ctx.set_line_width(3); ctx.stroke()
    ctx.arc(cx, cy, r - 40, math.radians(150), math.radians(150 + 24 * 6))
    ctx.set_source_rgb(*ORANGE); ctx.set_line_width(10); ctx.stroke()
    a = math.radians(150 + 24 * 6)
    ctx.move_to(cx, cy); ctx.line_to(cx + math.cos(a) * (r - 30), cy + math.sin(a) * (r - 30))
    ctx.set_source_rgb(1, 1, 1); ctx.set_line_width(6); ctx.set_line_cap(cairo.LINE_CAP_ROUND); ctx.stroke()
    ctx.arc(cx, cy, 14, 0, 2 * math.pi); ctx.set_source_rgb(*hexrgb("#111")); ctx.fill()
    ctx.select_font_face("sans-serif", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_font_size(30); ctx.set_source_rgb(*ORANGE)
    te = ctx.text_extents("A"); ctx.move_to(cx - te[2] / 2, cy + 62); ctx.show_text("A")
    save(s, "guia_electrodos")


def ill_tecnica():
    s, ctx, w, h = card_base(glow=(0.62, 0.45))
    iso = Iso(w * 0.45, h * 0.55, 0.28)
    draw_boxes(ctx, iso, [(-600, -260, 0, 0, 260, 50, hexrgb("#50565c")), (0, -260, 0, 600, 260, 50, hexrgb("#50565c"))])
    # cordón con ondas desde y=-260 hasta y=60 sobre la unión x=0
    for i in range(18):
        y = -240 + i * 20
        px, py = iso.p(0, y, 52)
        ctx.save(); ctx.translate(px, py); ctx.scale(1.0, 0.55)
        ctx.arc(0, 0, 16, 0, 2 * math.pi); ctx.restore()
        g = cairo.RadialGradient(px - 4, py - 4, 2, px, py, 18)
        hot = i > 13
        g.add_color_stop_rgb(0, *(hexrgb("#ffd9a0") if hot else hexrgb("#c7ccd1")))
        g.add_color_stop_rgb(1, *(hexrgb("#b4510e") if hot else hexrgb("#6a7076")))
        ctx.set_source(g); ctx.fill()
    px, py = iso.p(0, 120, 56)
    spark(ctx, px, py, 60, seed=5, n=50)
    save(s, "guia_tecnica")


def ill_armado():
    s, ctx, w, h = card_base(glow=(0.5, 0.5))
    # marco cuadrado visto de frente con diagonales iguales y escuadra
    x0, y0, x1, y1, t = 190, 70, 530, 340, 26
    ctx.set_source_rgb(*hexrgb("#4d535a"))
    for r in [(x0, y0, x1 - x0, t), (x0, y1 - t, x1 - x0, t), (x0, y0, t, y1 - y0), (x1 - t, y0, t, y1 - y0)]:
        ctx.rectangle(*r)
    ctx.fill()
    ctx.set_source_rgba(0, 0, 0, 0.5); ctx.set_line_width(2)
    for r in [(x0, y0, x1 - x0, y1 - y0), (x0 + t, y0 + t, x1 - x0 - 2 * t, y1 - y0 - 2 * t)]:
        ctx.rectangle(*r)
    ctx.stroke()
    ctx.set_dash([10, 8]); ctx.set_line_width(3); ctx.set_source_rgb(*ORANGE)
    ctx.move_to(x0 + t, y0 + t); ctx.line_to(x1 - t, y1 - t)
    ctx.move_to(x1 - t, y0 + t); ctx.line_to(x0 + t, y1 - t); ctx.stroke(); ctx.set_dash([])
    ctx.select_font_face("sans-serif", cairo.FONT_SLANT_NORMAL, cairo.FONT_WEIGHT_BOLD)
    ctx.set_font_size(30); ctx.set_source_rgb(1, 1, 1)
    ctx.move_to(w / 2 - 12, h / 2 + 10); ctx.show_text("=")
    # escuadra en la esquina inferior izquierda
    ctx.move_to(x0 - 30, y1 + 30); ctx.line_to(x0 - 30, y1 - 150); ctx.line_to(x0 - 4, y1 - 150); ctx.line_to(x0 - 4, y1 + 4)
    ctx.line_to(x0 + 150, y1 + 4); ctx.line_to(x0 + 150, y1 + 30); ctx.close_path()
    ctx.set_source_rgb(*hexrgb("#c9ced3")); ctx.fill()
    for i in range(1, 9):
        ctx.move_to(x0 - 30, y1 - i * 16); ctx.line_to(x0 - 22, y1 - i * 16)
        ctx.move_to(x0 + i * 16, y1 + 30); ctx.line_to(x0 + i * 16, y1 + 22)
    ctx.set_source_rgb(0.2, 0.2, 0.2); ctx.set_line_width(2); ctx.stroke()
    for (sx, sy) in [(x0 + t / 2, y0 + t / 2), (x1 - t / 2, y0 + t / 2), (x1 - t / 2, y1 - t / 2)]:
        spark(ctx, sx, sy, 16, seed=int(sx), n=8)
    save(s, "guia_armado")


def ill_minimalista():
    s, ctx, w, h = card_base(glow=(0.55, 0.5))
    floor_grid(ctx, w, h, h * 0.72)
    iso = Iso(w * 0.34, h * 0.46, 0.24)
    t = 36
    # banca
    L, W, H = 900, 360, 450
    boxes = [(0, 0, 0, t, t, H), (L - t, 0, 0, L, t, H), (0, W - t, 0, t, W, H), (L - t, W - t, 0, L, W, H),
             (t, 0, H - t, L - t, t, H), (t, W - t, H - t, L - t, W, H), (0, t, H - t, t, W - t, H), (L - t, t, H - t, L, W - t, H)]
    draw_boxes(ctx, iso, [b + (hexrgb("#2b2f33"),) for b in boxes])
    iso.box(ctx, 0, 0, H, L, W, H + 34, WOOD)
    # repisa alta a la derecha
    iso2 = Iso(w * 0.78, h * 0.66, 0.13)
    L2, W2, H2 = 700, 300, 1500
    b2 = [(0, 0, 0, t, t, H2), (L2 - t, 0, 0, L2, t, H2), (0, W2 - t, 0, t, W2, H2), (L2 - t, W2 - t, 0, L2, W2, H2)]
    draw_boxes(ctx, iso2, [b + (hexrgb("#2b2f33"),) for b in b2])
    for z in (300, 750, 1200):
        iso2.box(ctx, 0, 0, z, L2, W2, z + 30, WOOD)
    save(s, "guia_minimalista")


def ill_acabado():
    s, ctx, w, h = card_base(glow=(0.3, 0.5))
    # nube de pintura
    rnd = random.Random(4)
    for _ in range(900):
        a = rnd.uniform(-0.5, 0.5)
        d = rnd.uniform(20, 300)
        x = 380 - math.cos(a) * d
        y = 180 + math.sin(a) * d * 0.9
        ctx.set_source_rgba(0.08, 0.08, 0.09, rnd.uniform(0.2, 0.8) * (1 - d / 330))
        ctx.arc(x, y, rnd.uniform(1, 3.5), 0, 2 * math.pi); ctx.fill()
    # tubo negro mate a medio pintar
    ctx.rectangle(40, 250, 640, 46)
    g = cairo.LinearGradient(0, 0, 640, 0)
    g.add_color_stop_rgb(0, *hexrgb("#141414")); g.add_color_stop_rgb(0.55, *hexrgb("#1c1c1c"))
    g.add_color_stop_rgb(0.62, *hexrgb("#7a8188")); g.add_color_stop_rgb(1, *hexrgb("#8d949b"))
    ctx.set_source(g); ctx.fill()
    # lata de aerosol
    ctx.save(); ctx.translate(500, 160); ctx.rotate(math.radians(-12))
    ctx.rectangle(-45, -60, 90, 190)
    gl = cairo.LinearGradient(-45, 0, 45, 0)
    gl.add_color_stop_rgb(0, *hexrgb("#c25a0c")); gl.add_color_stop_rgb(0.4, *hexrgb("#ff8a33")); gl.add_color_stop_rgb(1, *hexrgb("#8c3f06"))
    ctx.set_source(gl); ctx.fill()
    ctx.rectangle(-45, 10, 90, 50); ctx.set_source_rgb(0.1, 0.1, 0.1); ctx.fill()
    ctx.move_to(-45, -60); ctx.curve_to(-40, -100, 40, -100, 45, -60); ctx.close_path()
    ctx.set_source_rgb(*hexrgb("#c9ced3")); ctx.fill()
    ctx.rectangle(-14, -112, 28, 22); ctx.set_source_rgb(0.95, 0.95, 0.95); ctx.fill()
    ctx.restore()
    save(s, "guia_acabado")


def ill_herramientas():
    s, ctx, w, h = card_base(glow=(0.4, 0.5))
    # esmeriladora: disco + cuerpo
    cx, cy = 260, 200
    ctx.rectangle(cx, cy - 34, 330, 68)
    gb = cairo.LinearGradient(0, cy - 34, 0, cy + 34)
    gb.add_color_stop_rgb(0, *hexrgb("#ff8a33")); gb.add_color_stop_rgb(1, *hexrgb("#a6480a"))
    ctx.set_source(gb); ctx.fill()
    ctx.rectangle(cx + 250, cy - 40, 100, 80); ctx.set_source_rgb(0.12, 0.12, 0.12); ctx.fill()
    ctx.arc(cx, cy, 120, 0, 2 * math.pi)
    gd = cairo.RadialGradient(cx, cy, 10, cx, cy, 120)
    gd.add_color_stop_rgb(0, *hexrgb("#6d737a")); gd.add_color_stop_rgb(1, *hexrgb("#2b2e32"))
    ctx.set_source(gd); ctx.fill()
    ctx.arc(cx, cy, 22, 0, 2 * math.pi); ctx.set_source_rgb(*hexrgb("#bfc5ca")); ctx.fill()
    ctx.arc(cx, cy, 120, math.radians(200), math.radians(250))
    ctx.set_source_rgba(1, 1, 1, 0.25); ctx.set_line_width(4); ctx.stroke()
    spark(ctx, cx - 70, cy + 95, 50, seed=21, n=40)
    # flexómetro
    ctx.rectangle(470, 290, 110, 80); ctx.set_source_rgb(*hexrgb("#ffcc33")); ctx.fill()
    ctx.rectangle(330, 352, 140, 14); ctx.set_source_rgb(*hexrgb("#f2e6a0")); ctx.fill()
    for i in range(14):
        ctx.move_to(332 + i * 10, 352); ctx.line_to(332 + i * 10, 358 if i % 5 else 364)
    ctx.set_source_rgb(0.1, 0.1, 0.1); ctx.set_line_width(1.5); ctx.stroke()
    save(s, "guia_herramientas")


def ill_glosario():
    s, ctx, w, h = card_base(glow=(0.5, 0.45))
    cx, cy = w / 2, h / 2 + 20
    for side in (-1, 1):
        ctx.move_to(cx, cy - 110)
        ctx.curve_to(cx + side * 80, cy - 135, cx + side * 170, cy - 125, cx + side * 220, cy - 100)
        ctx.line_to(cx + side * 220, cy + 110)
        ctx.curve_to(cx + side * 170, cy + 85, cx + side * 80, cy + 80, cx, cy + 110)
        ctx.close_path()
        ctx.set_source_rgb(*hexrgb("#e9e4da")); ctx.fill_preserve()
        ctx.set_source_rgba(0, 0, 0, 0.4); ctx.set_line_width(2); ctx.stroke()
        for i in range(7):
            yy = cy - 70 + i * 24
            ctx.move_to(cx + side * 30, yy); ctx.line_to(cx + side * (150 if i % 3 else 110), yy - 6)
        ctx.set_source_rgba(0.3, 0.3, 0.3, 0.6); ctx.set_line_width(4); ctx.stroke()
    ctx.move_to(cx, cy - 110); ctx.line_to(cx, cy + 110); ctx.set_source_rgba(0, 0, 0, 0.5); ctx.stroke()
    # perfil PTR encima como separador
    ctx.rectangle(cx - 30, cy - 160, 60, 60); ctx.set_source_rgb(*hexrgb("#5a6066")); ctx.fill()
    ctx.rectangle(cx - 22, cy - 152, 44, 44); ctx.set_source_rgb(0.08, 0.08, 0.08); ctx.fill()
    spark(ctx, cx + 30, cy - 100, 22, seed=9, n=12)
    save(s, "guia_glosario")


def ill_ajuste():
    s, ctx, w, h = card_base(glow=(0.5, 0.5))
    # frente de soldadora con dos perillas
    ctx.rectangle(110, 60, 500, 290)
    g = cairo.LinearGradient(0, 60, 0, 350)
    g.add_color_stop_rgb(0, *hexrgb("#3a3f45")); g.add_color_stop_rgb(1, *hexrgb("#1f2226"))
    ctx.set_source(g); ctx.fill()
    ctx.rectangle(110, 60, 500, 38); ctx.set_source_rgb(*ORANGE); ctx.fill()
    for (cx, val) in [(250, 0.55), (470, 0.35)]:
        cy, r = 215, 78
        ctx.arc(cx, cy, r, 0, 2 * math.pi); ctx.set_source_rgb(*hexrgb("#141516")); ctx.fill()
        for i in range(11):
            a = math.radians(135 + i * 27)
            ctx.move_to(cx + math.cos(a) * (r + 8), cy + math.sin(a) * (r + 8))
            ctx.line_to(cx + math.cos(a) * (r + 18), cy + math.sin(a) * (r + 18))
        ctx.set_source_rgb(0.85, 0.85, 0.85); ctx.set_line_width(3); ctx.stroke()
        a = math.radians(135 + val * 270)
        ctx.arc(cx, cy, r + 13, math.radians(135), a); ctx.set_source_rgb(*ORANGE); ctx.set_line_width(5); ctx.stroke()
        ctx.move_to(cx, cy); ctx.line_to(cx + math.cos(a) * (r - 14), cy + math.sin(a) * (r - 14))
        ctx.set_source_rgb(1, 1, 1); ctx.set_line_width(8); ctx.set_line_cap(cairo.LINE_CAP_ROUND); ctx.stroke()
    save(s, "guia_ajuste")


def empty_state():
    w, h = 720, 520
    s, ctx = new(w, h)
    background(ctx, w, h, glow=(0.5, 0.5), glow_r=0.6, glow_a=0.22)
    floor_grid(ctx, w, h, h * 0.70)
    iso = Iso(w * 0.36, h * 0.42, 0.24)
    t = 38
    # tubos sueltos en el piso, listos para cortar
    tubes = [(0, 0 + i * 70, 0, 1200, t + i * 70, t) for i in range(4)]
    draw_boxes(ctx, iso, [b + (hexrgb("#4a5057"),) for b in tubes])
    # una pata ya parada con punto de soldadura
    iso.box(ctx, 300, 420, 0, 300 + t, 420 + t, 700, hexrgb("#3a3f45"))
    iso.box(ctx, 300 + t, 420, 700 - t, 900, 420 + t, 700, hexrgb("#3a3f45"))
    px, py = iso.p(300 + t, 420 + t, 700 - t / 2)
    spark(ctx, px, py, 50, seed=13, n=44)
    save(s, "empty")


if __name__ == "__main__":
    import os
    os.makedirs(OUT, exist_ok=True)
    hero()
    empty_state()
    for f in [ill_seguridad, ill_procesos, ill_electrodos, ill_tecnica, ill_armado, ill_minimalista,
              ill_acabado, ill_herramientas, ill_glosario, ill_ajuste]:
        f()
    print("ok")


def ill_mecanismos():
    s, ctx, w, h = card_base(glow=(0.5, 0.5))
    # rodaja
    cx, cy = 190, 250
    ctx.rectangle(cx - 55, cy - 120, 110, 16); ctx.set_source_rgb(*hexrgb("#b0b5ba")); ctx.fill()
    ctx.move_to(cx - 40, cy - 104); ctx.line_to(cx - 30, cy - 10); ctx.line_to(cx + 30, cy - 10); ctx.line_to(cx + 40, cy - 104); ctx.close_path()
    ctx.set_source_rgb(*hexrgb("#8a9096")); ctx.fill()
    ctx.arc(cx, cy, 62, 0, 2 * math.pi); ctx.set_source_rgb(*hexrgb("#1e1e1e")); ctx.fill()
    ctx.arc(cx, cy, 30, 0, 2 * math.pi); ctx.set_source_rgb(*hexrgb("#c62828")); ctx.fill()
    ctx.arc(cx, cy, 9, 0, 2 * math.pi); ctx.set_source_rgb(*hexrgb("#ddd")); ctx.fill()
    # corredera telescópica
    for i, (yy, ww, col) in enumerate([(120, 360, "#7d868f"), (138, 300, "#a3abb3"), (156, 240, "#c9ced3")]):
        ctx.rectangle(330 + i * 40, yy, ww, 22); ctx.set_source_rgb(*hexrgb(col)); ctx.fill()
        ctx.set_source_rgba(0, 0, 0, 0.4); ctx.set_line_width(2); ctx.rectangle(330 + i * 40, yy, ww, 22); ctx.stroke()
    for k in range(6):
        ctx.arc(360 + k * 55, 131, 4, 0, 2 * math.pi); ctx.set_source_rgb(0.15, 0.15, 0.15); ctx.fill()
    # bisagra
    bx, by = 420, 250
    ctx.rectangle(bx, by, 70, 110); ctx.set_source_rgb(*hexrgb("#d4a64a")); ctx.fill()
    ctx.rectangle(bx + 82, by, 70, 110); ctx.set_source_rgb(*hexrgb("#c19235")); ctx.fill()
    ctx.rectangle(bx + 70, by - 6, 12, 122); ctx.set_source_rgb(*hexrgb("#8c6a22")); ctx.fill()
    for (hx, hy) in [(bx + 35, by + 30), (bx + 35, by + 80), (bx + 117, by + 30), (bx + 117, by + 80)]:
        ctx.arc(hx, hy, 7, 0, 2 * math.pi); ctx.set_source_rgb(0.2, 0.15, 0.05); ctx.fill()
    spark(ctx, bx + 76, by + 110, 30, seed=31, n=20)
    save(s, "guia_mecanismos")


if __name__ == "__main__" and len(sys.argv) > 2 and sys.argv[2] == "mec":
    ill_mecanismos()
