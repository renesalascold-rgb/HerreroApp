# Cómo se hicieron las fotos

Las fotos son generadas con IA en Higgsfield (modelo `nano_banana_3`) a partir de los planos de la propia app. Por eso cada foto tiene las mismas patas, repisas, cajones y proporciones que el diseño, y cae en el mismo encuadre que su dibujo: en el catálogo la foto se funde en el plano.

| Archivo | Qué es | Tamaño |
|---|---|---|
| `foto_<id>.webp` | Cada mueble del catálogo (60) | 840 × 840 |
| `portada.webp` | Pantalla de bienvenida | 1200 × 900 |
| `guia_<tema>.webp` | Temas de la guía (11) | 1080 × 720 |
| `paso_<tarea>.webp` | Pasos de armado (5) | 1080 × 720 |
| `ic_launcher_foreground.webp`, `art/icono-512.png` | Ícono de la app y de la tienda | 432 y 512 |

Todas están en `app/src/main/res/drawable-nodpi`, menos el ícono.

## Agregar la foto de un mueble nuevo

1. Corre el flujo de GitHub Actions. La prueba `CapturasReferencias` dibuja los muebles de cuatro en cuatro y los deja en la rama `capturas` como `30_ref_XX.png`.
2. Sube esa lámina como referencia y usa este texto, en 1:1 y 2K:

   > Turn this 2 by 2 sheet of technical 3D drawings into four photorealistic studio product photographs, keeping the sheet layout exactly as it is: the same four pieces, each in its own quadrant, at the same position, size, camera angle and proportions as in the drawing.
   >
   > The pieces are handmade minimalist furniture welded from square steel tubing, finished in matte black paint, with solid oak tops and shelves, visible wood grain and a light matte oil finish. Top left: **…**. Top right: **…**. Bottom left: **…**. Bottom right: **…**.
   >
   > The number and placement of every leg, tube, shelf, door, drawer, handle and wheel match the drawing. Corner welds are ground flush with a faint trace of handwork. Each piece stands on a seamless light cool-grey studio floor and backdrop, one continuous even tone (hex #E3E7E8) across the whole sheet, with a soft natural contact shadow falling to the right. Large softbox from the upper left, calm daylight quality, sharp focus throughout, deep depth of field.
   >
   > No text, no labels, no borders or dividing lines between the quadrants, no props, no people, no watermark.

3. Compara la foto con el plano: número de patas, cajones y puertas, y si el tubo es cuadrado o redondo.
4. Recórtala: `python3 art/recortar_fotos.py foto.png 30_ref_XX.png id1 id2 id3 id4`
5. Agrega el id en `ui/Fotos.kt`. Un mueble sin foto se ve con su dibujo.

## Qué cuidar en las fotos del taller

Tienen que enseñar lo mismo que dice la guía: careta o pantalla facial, guantes y manga larga; mesa de acero y nada que arda cerca cuando hay chispas; la guarda puesta en el disco y las dos manos en el esmeril, una en la empuñadura lateral. Sin marcas ni letras.
