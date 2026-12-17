# HerreroApp

App Android para diseñar muebles de herrería minimalista y hacerlos tú mismo. Sin internet, sin anuncios y sin cuentas.

![Inicio, catálogo, medidas, tubos y armado](art/pantallas.webp)

## Qué hace

- **Catálogo de 60 muebles** con foto y plano: mesas, escritorios, bancos, libreros, cajoneras, carritos, camas, bancos de trabajo, portones y más. Le pones tus medidas con un flexómetro en pantalla y la foto se vuelve plano.
- **Plano** en 3D que se gira con el dedo, y vistas de frente, lado y arriba con medidas. Puedes cambiar, mover o agregar cada barra, tablero y herraje.
- **Tubos**: cuántos comprar y qué sale de cada uno, con los retazos que todavía sirven.
- **Cortes**: la lista para ir tachando en el taller, cómo salen los tableros de la hoja y los herrajes que faltan. Con tus precios te dice el costo.
- **Armado**: un paso a la vez, con lo que ya va armado en 3D y los puntos de soldadura marcados.
- **PDF para la herrería**: vista general, vistas con medidas, cortes con casilla para marcar, tableros y tabla de pedido. Cada hoja trae una cinta que mide centímetros reales si se imprime al 100 %.
- **Guía de soldadura** y asistente para saber a cuánto poner la soldadora.
- **Ver en 3D realista** y, en teléfonos con ARCore, en tu cuarto a tamaño real.

## Tus proyectos no se borran con la app

Cada cambio se copia solo a la carpeta `Documentos/HerreroApp` del teléfono: un archivo por día con todos los proyectos, precios y perfiles, y se conservan los de los últimos siete días con cambios. Esa carpeta se queda aunque se borre la app. Al instalarla otra vez, la app la encuentra y ofrece **Recuperar mis proyectos**; Android pide señalar la carpeta esa única vez.

En Android 8 y 9 la carpeta se elige al principio, porque esas versiones no dejan usar Documentos sin permiso. Desde **Ajustes, Respaldo** se puede cambiar de carpeta, recuperar, o guardar un archivo para pasar todo a otro celular.

## Instalar y actualizar

Cada push a `main` compila la app y publica una versión nueva en **Releases** (`v1.0.N`) con el archivo `HerreroApp.apk`.
La app revisa sola si hay versión nueva al abrirse y se actualiza desde **Ajustes, Actualizaciones**.

Todas las versiones se firman con la misma llave para poder instalar encima sin perder los proyectos.
La llave no está en el repositorio: vive en los secretos del repo (`HERRERO_KEYSTORE_B64` y `HERRERO_KEYSTORE_PASSWORD`).
Sin esos secretos el APK se compila con llave de prueba y no se publica versión.

## Cómo está hecha

Kotlin y Jetpack Compose (Material 3), con SceneView para el 3D realista. Los datos se guardan en archivos JSON dentro de la app y `data/Backup.kt` los copia a la carpeta del teléfono.

| Carpeta | Qué hay |
|---|---|
| `model` | Muebles, cortes, acomodo en tubos y hojas, pasos de armado. Sin nada de pantalla. |
| `ui` | Pantallas. `Tema.kt` tiene colores y letras, `Common.kt` las piezas que se repiten, `Flexometro.kt` la cinta, `PlanRenderer.kt` el dibujo. |
| `export` | El PDF. |
| `guide` | Textos de la guía y valores de la soldadora. |
| `art` | Ícono de la tienda y cómo se hicieron las [fotos](art/FOTOS.md). |

El flujo de GitHub Actions corre las pruebas y toma una captura de cada pantalla, que queda en la rama `capturas`. Sirve para revisar cambios sin emulador.
Al lanzarlo a mano también usa la app en teléfonos simulados (Android 9, 10 y 14): hace un mueble, borra la app, la reinstala y recupera el proyecto ([telefono.py](.github/telefono.py)).

Letras: [Barlow y Barlow Condensed](art/OFL-Barlow.txt), con licencia OFL. Las fotos están generadas con IA.
