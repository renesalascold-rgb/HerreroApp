# HerreroApp

App Android para diseñar muebles y estructuras de herrería minimalista y hacerlos tú mismo. Offline, sin anuncios y sin cuentas.

## Qué hace

- **Diseñador de planos**: arma la estructura con barras de perfil (PTR, tubular, ángulo, solera, redondo…) y tableros de madera, vidrio o MDF. Vista 3D que se gira con el dedo y vistas de frente, lateral y planta con cotas.
- **Plantillas con medidas editables**: mesa de comedor, escritorio, mesa de centro, buró, consola, banca, banco alto, banco de trabajo, librero, base de cama, perchero y repisa de pared.
- **Lista de cortes y material**: cortes agrupados (cantidad × largo, recto o 45°), acomodo en tramos de 6 m descontando el disco, kilos de acero, uniones a soldar y costo con tus propios precios.
- **Exportar a PDF**: plano en hoja carta con vista 3D, vistas con cotas y lista de cortes para llevar al taller o a la herrería.
- **Guía de soldadura**: seguridad, electrodo vs microalambre, amperajes, técnica, armado a escuadra, diseño minimalista, acabado y glosario.
- **Asistente de ajuste**: punto de partida de electrodo, amperaje o voltaje según tu proceso (electrodo, microalambre sin gas, MIG con gas) y el grosor del perfil.

## Instalar y actualizar

Cada push a `main` compila la app y publica una versión nueva en **Releases** (`v1.0.N`) con el archivo `HerreroApp.apk`.
La app revisa sola si hay versión nueva al abrirse y se actualiza desde **Inicio → ⚙ Ajustes y actualizaciones**.

Todas las versiones se firman con la misma llave para poder instalar encima sin perder los proyectos.
La llave no está en el repositorio: vive en los secretos del repo (`HERRERO_KEYSTORE_B64` y `HERRERO_KEYSTORE_PASSWORD`).
Sin esos secretos el APK se compila con llave de prueba y no se publica versión.

Stack: Kotlin + Jetpack Compose (Material 3). Los datos se guardan en archivos JSON dentro de la app.
