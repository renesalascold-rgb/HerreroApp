# HerreroApp

App Android para diseñar muebles y estructuras de herrería minimalista y hacerlos tú mismo. Offline, sin anuncios y sin cuentas.

## Qué hace

- **Diseñador de planos**: arma la estructura con barras de perfil (PTR, tubular, ángulo, solera, redondo…) y tableros de madera, vidrio o MDF. Vista 3D que se gira con el dedo y vistas de frente, lateral y planta con cotas.
- **Plantillas con medidas editables**: mesa de comedor, escritorio, mesa de centro, buró, consola, banca, banco alto, banco de trabajo, librero, base de cama, perchero y repisa de pared.
- **Lista de cortes y material**: cortes agrupados (cantidad × largo, recto o 45°), acomodo en tramos de 6 m descontando el disco, kilos de acero, uniones a soldar y costo con tus propios precios.
- **Exportar a PDF**: plano en hoja carta con vista 3D, vistas con cotas y lista de cortes para llevar al taller o a la herrería.
- **Guía de soldadura**: seguridad, electrodo vs microalambre, amperajes, técnica, armado a escuadra, diseño minimalista, acabado y glosario.
- **Asistente de ajuste**: punto de partida de electrodo, amperaje o voltaje según tu proceso (electrodo, microalambre sin gas, MIG con gas) y el grosor del perfil.

## Compilar

Cada push a `main` compila el APK con GitHub Actions. Descárgalo en **Actions → último run → Artifacts → HerreroApp-debug-apk**.

Stack: Kotlin + Jetpack Compose (Material 3). Los datos se guardan en archivos JSON dentro de la app.
