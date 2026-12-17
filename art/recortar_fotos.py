#!/usr/bin/env python3
"""Convierte una lámina de 4 fotos (2 × 2) en las fotos del catálogo.

    python3 art/recortar_fotos.py foto.png dibujo.png mesa_comedor mesa_marco escritorio escritorio_l

  foto.png    lámina que salió del generador de imágenes
  dibujo.png  la lámina de planos con la que se hizo (30_ref_XX.png, rama "capturas")
  nombres     ids de los muebles: arriba izquierda, arriba derecha, abajo izquierda, abajo derecha

Deja parejo el fondo en #E3E7E8 y difumina las sombras hacia las orillas, para que la foto se
pierda en el cuadro de la app. El dibujo dice dónde está el mueble, que no se toca.
Pide: pip install numpy opencv-python-headless pillow
"""
import sys
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

FONDO = np.array([0xE3, 0xE7, 0xE8], np.float32)
SALIDA = Path(__file__).resolve().parent.parent / "app/src/main/res/drawable-nodpi"
LADO = 900


def cuadrantes(ruta):
    im = np.array(Image.open(ruta).convert("RGB").resize((LADO * 2, LADO * 2), Image.LANCZOS))
    return [im[r * LADO:(r + 1) * LADO, c * LADO:(c + 1) * LADO] for r in (0, 1) for c in (0, 1)]


def emparejar(a):
    """Ajusta una superficie suave a las orillas y la lleva al color del fondo de la app."""
    a = a.astype(np.float32)
    yy, xx = np.mgrid[0:LADO, 0:LADO].astype(np.float32)
    x, y = xx / LADO * 2 - 1, yy / LADO * 2 - 1
    base = np.stack([np.ones_like(x), x, y, x * x, y * y, x * y], -1)
    orilla = np.zeros((LADO, LADO), bool)
    b = 46
    orilla[:b] = orilla[-b:] = True
    orilla[:, :b] = orilla[:, -b:] = True
    luz = a.mean(-1)
    orilla &= luz > np.median(luz[orilla]) * 0.955
    fondo = np.stack([base @ np.linalg.lstsq(base[orilla], a[..., c][orilla], rcond=None)[0] for c in range(3)], -1)
    return a * np.clip(FONDO / np.maximum(fondo, 1), 0.85, 1.25)


def mueble(dibujo):
    """1 donde hay mueble en el dibujo: ni fondo ni sombra."""
    k = dibujo.astype(np.float32) / FONDO
    plano = (k.max(-1) - k.min(-1) < 0.028) & (k.mean(-1) > 0.74)
    m = cv2.morphologyEx((~plano).astype(np.uint8), cv2.MORPH_OPEN, np.ones((3, 3), np.uint8))
    m = cv2.dilate(m, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (19, 19)))
    return cv2.GaussianBlur(m.astype(np.float32), (0, 0), 4)


def difuminar(foto, m, alcance=150):
    yy, xx = np.mgrid[0:LADO, 0:LADO].astype(np.float32)
    d = np.minimum(np.minimum(xx, LADO - 1 - xx), np.minimum(yy, LADO - 1 - yy))
    t = np.clip((d - 6) / alcance, 0, 1)
    t = np.maximum(t * t * (3 - 2 * t), m)[..., None]
    return np.clip(foto * t + FONDO * (1 - t) + 0.5, 0, 255).astype(np.uint8)


def main():
    if len(sys.argv) != 7:
        sys.exit(__doc__)
    foto, dibujo, *ids = sys.argv[1:]
    for nombre, f, d in zip(ids, cuadrantes(foto), cuadrantes(dibujo)):
        destino = SALIDA / f"foto_{nombre}.webp"
        Image.fromarray(difuminar(emparejar(f), mueble(d))).resize((840, 840), Image.LANCZOS).save(destino, quality=80, method=6)
        print(destino.name, destino.stat().st_size // 1024, "KB")


if __name__ == "__main__":
    main()
