package com.rene.herrero.model

import kotlin.math.max
import kotlin.math.roundToInt

private fun yes(v: Boolean) = if (v) 1.0 else 0.0
private fun toggle(key: String, label: String, on: Boolean) = Param(key, label, yes(on), 0.0, 1.0, unit = "", toggle = true)
private fun count(key: String, label: String, def: Int, min: Int, max: Int) =
    Param(key, label, def.toDouble(), min.toDouble(), max.toDouble(), unit = "", integer = true)

/**
 * Marco en forma de rectángulo vertical (en el plano Y–Z) a la altura x:
 * travesaño de piso, dos postes y travesaño superior entre largueros.
 */
private fun Builder.frameLeg(name: String, x: Double, oy: Double, depth: Double, topZ: Double, postsToTop: Boolean = false) {
    val postLen = if (postsToTop) topZ else topZ - s
    bar("$name: piso", Axis.Y, x, oy, 0.0, depth)
    bar("$name: poste frente", Axis.Z, x, oy, s, postLen)
    bar("$name: poste atrás", Axis.Z, x, oy + depth - s, s, postLen)
    bar("$name: travesaño sup.", Axis.Y, x, oy + s, topZ, depth - 2 * s)
}

/** Mesa o banca con patas de marco (estilo trineo). */
private fun sledTable(b: Builder, topName: String) {
    val s = b.s
    val l = b.v("largo")
    val w = b.v("ancho")
    val h = b.v("alto")
    val top = b.v("cubierta")
    val vuelo = b.v("vuelo").coerceAtMost(minOf(l, w) / 4)
    val inset = b.v("retiro").coerceIn(0.0, l / 3)
    val lf = l - 2 * vuelo
    val wf = w - 2 * vuelo
    val zRail = h - top - s
    b.bar("Larguero frente", Axis.X, vuelo, vuelo, zRail, lf)
    b.bar("Larguero atrás", Axis.X, vuelo, vuelo + wf - s, zRail, lf)
    b.frameLeg("Marco izq.", vuelo + inset, vuelo, wf, zRail)
    b.frameLeg("Marco der.", vuelo + lf - inset - s, vuelo, wf, zRail)
    if (b.on("central")) {
        b.bar("Viga inferior", Axis.X, vuelo + inset + s, vuelo + (wf - s) / 2, 0.0, lf - 2 * inset - 2 * s)
    }
    if (top > 0) b.panel(topName, "Madera", 0.0, 0.0, h - top, l, w, top)
}

private fun sledParams(l: Double, w: Double, h: Double, top: Double, vuelo: Double, retiro: Double, central: Boolean) = listOf(
    Param("largo", "Largo", l, 300.0, 3000.0),
    Param("ancho", "Fondo", w, 250.0, 1200.0),
    Param("alto", "Alto total", h, 200.0, 1100.0),
    Param("cubierta", "Grosor de cubierta", top, 0.0, 80.0),
    Param("vuelo", "Vuelo de cubierta", vuelo, 0.0, 150.0),
    Param("retiro", "Retiro de las patas", retiro, 0.0, 600.0, help = "Distancia de cada marco a la orilla"),
    toggle("central", "Viga inferior entre marcos", central),
)

object MoreTemplates {
    val list: List<FurnitureTemplate> = listOf(
        FurnitureTemplate(
            "silla", "Silla minimalista", "Asientos",
            "Silla de 4 patas: las traseras suben y forman el respaldo con dos travesaños.",
            "tc_1_16",
            listOf(
                Param("ancho", "Ancho", 420.0, 340.0, 600.0),
                Param("fondo", "Fondo", 420.0, 340.0, 600.0),
                Param("asiento", "Altura del asiento", 450.0, 380.0, 800.0),
                Param("respaldo", "Altura del respaldo", 820.0, 600.0, 1200.0, help = "Desde el piso"),
                Param("grosor", "Grosor del asiento", 18.0, 0.0, 40.0),
                toggle("inferior", "Travesaños inferiores", true),
                toggle("tabla", "Respaldo de madera", false),
            ),
            listOf(
                "Asiento a 43–46 cm y respaldo a 80–85 cm del piso es lo más cómodo para comedor.",
                "En sillas usa cal 16 o PTR: el tubular cal 18 se dobla con el uso.",
                "Inclina un poco el respaldo (8–10°) si sabes doblar o cortar en ángulo; la app lo dibuja recto.",
            ),
        ) { b ->
            val s = b.s
            val w = b.v("ancho")
            val d = b.v("fondo")
            val t = b.v("grosor")
            val hs = b.v("asiento") - t
            val hb = max(b.v("respaldo"), hs + 4 * s)
            b.bar("Pata delantera izq.", Axis.Z, 0.0, 0.0, 0.0, hs)
            b.bar("Pata delantera der.", Axis.Z, w - s, 0.0, 0.0, hs)
            b.bar("Pata-respaldo izq.", Axis.Z, 0.0, d - s, 0.0, hb)
            b.bar("Pata-respaldo der.", Axis.Z, w - s, d - s, 0.0, hb)
            b.ringBetweenLegs(0.0, 0.0, w, d, hs - s, "Asiento")
            b.bar("Respaldo superior", Axis.X, s, d - s, hb - s, w - 2 * s)
            b.bar("Respaldo inferior", Axis.X, s, d - s, hb - 150.0, w - 2 * s)
            if (b.on("inferior")) {
                b.bar("Travesaño lado izq.", Axis.Y, 0.0, s, 150.0, d - 2 * s)
                b.bar("Travesaño lado der.", Axis.Y, w - s, s, 150.0, d - 2 * s)
                b.bar("Travesaño frente", Axis.X, s, 0.0, 220.0, w - 2 * s)
            }
            if (t > 0) b.panel("Asiento", "Madera", 0.0, 0.0, hs, w, d - s, t)
            if (b.on("tabla")) b.panel("Respaldo", "Madera", s, d - s - 15.0, hb - 150.0 + s, w - 2 * s, 15.0, 150.0 - 2 * s)
        },
        FurnitureTemplate(
            "mesa_marco", "Mesa con patas de marco", "Mesas",
            "Mesa moderna con dos marcos rectangulares como patas, unidos por largueros.",
            "ptr_112_14",
            sledParams(1800.0, 900.0, 760.0, 35.0, 30.0, 150.0, false),
            listOf(
                "Es el estilo de mesa industrial más pedido: pocas piezas y muy estable.",
                "Con un retiro de 15–25 cm las patas no estorban a las sillas de las puntas.",
            ),
        ) { sledTable(it, "Cubierta") },
        FurnitureTemplate(
            "banca_marco", "Banca con patas de marco", "Asientos",
            "Banca larga con patas de marco y viga inferior. Combina con la mesa de patas de marco.",
            "ptr_1_14",
            sledParams(1400.0, 360.0, 450.0, 35.0, 0.0, 120.0, true),
            listOf("Hazla 20–40 cm más corta que la mesa para que entre debajo."),
        ) { sledTable(it, "Asiento") },
        FurnitureTemplate(
            "mesa_c", "Mesa lateral en C", "Mesas",
            "Mesa auxiliar que se mete debajo del sillón: base y cubierta unidas por postes atrás.",
            "tc_1_18",
            listOf(
                Param("ancho", "Ancho", 450.0, 250.0, 800.0),
                Param("fondo", "Fondo", 350.0, 200.0, 600.0),
                Param("alto", "Alto", 600.0, 400.0, 800.0, help = "Un poco más alto que el descansabrazos"),
                Param("cubierta", "Grosor de cubierta", 18.0, 0.0, 40.0),
            ),
            listOf("Mide el hueco bajo tu sillón: la base debe entrar ahí (muchos tienen 10–12 cm libres)."),
        ) { b ->
            val s = b.s
            val w = b.v("ancho"); val d = b.v("fondo"); val h = b.v("alto"); val t = b.v("cubierta")
            b.ring(0.0, 0.0, w, d, 0.0, "Base")
            b.ring(0.0, 0.0, w, d, h - t - s, "Marco sup.")
            b.bar("Poste izq.", Axis.Z, 0.0, d - s, s, h - t - 2 * s)
            b.bar("Poste der.", Axis.Z, w - s, d - s, s, h - t - 2 * s)
            if (t > 0) b.panel("Cubierta", "Madera", 0.0, 0.0, h - t, w, d, t)
        },
        FurnitureTemplate(
            "mueble_tv", "Mueble de TV", "Almacenaje",
            "Mueble bajo con patas, repisa abajo y divisiones verticales.",
            "tc_1_18",
            listOf(
                Param("largo", "Largo", 1600.0, 600.0, 2400.0),
                Param("ancho", "Fondo", 400.0, 250.0, 600.0),
                Param("alto", "Alto", 500.0, 300.0, 800.0),
                Param("patas", "Altura de patas", 150.0, 0.0, 300.0),
                count("divisiones", "Divisiones verticales", 2, 0, 5),
                toggle("media", "Repisa intermedia", false),
                Param("tabla", "Grosor de tablas", 18.0, 0.0, 40.0),
            ),
            listOf(
                "La pantalla debe quedar con el centro a la altura de tus ojos sentado (~1 m): un mueble de 45–55 cm funciona para la mayoría.",
                "Deja 5 cm libres atrás para los cables.",
            ),
        ) { b ->
            val s = b.s
            val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
            val zb = b.v("patas").coerceIn(0.0, h - 3 * s)
            val t = b.v("tabla")
            b.legs(0.0, 0.0, l, w, 0.0, h)
            b.ringBetweenLegs(0.0, 0.0, l, w, h - s, "Marco sup.")
            b.ringBetweenLegs(0.0, 0.0, l, w, zb, "Marco inf.")
            val zm = (zb + h - s) / 2
            val media = b.on("media")
            if (media) b.ringBetweenLegs(0.0, 0.0, l, w, zm, "Marco medio")
            val n = b.v("divisiones").roundToInt()
            for (i in 1..n) {
                val x = (l - s) * i / (n + 1)
                for ((y, side) in listOf(0.0 to "frente", w - s to "atrás")) {
                    if (media) {
                        b.bar("División $i $side (abajo)", Axis.Z, x, y, zb + s, zm - zb - s)
                        b.bar("División $i $side (arriba)", Axis.Z, x, y, zm + s, h - s - zm - s)
                    } else {
                        b.bar("División $i $side", Axis.Z, x, y, zb + s, h - s - zb - s)
                    }
                }
            }
            if (t > 0) {
                b.panel("Cubierta", "Madera", 0.0, 0.0, h, l, w, t)
                b.panel("Repisa inferior", "Madera", s, 0.0, zb + s, l - 2 * s, w, t)
                if (media) b.panel("Repisa media", "Madera", s, 0.0, zm + s, l - 2 * s, w, t)
            }
        },
        FurnitureTemplate(
            "zapatera", "Zapatera", "Almacenaje",
            "Estante bajo de niveles con barras como apoyo (sin tablas), ideal para la entrada.",
            "tc_34_18",
            listOf(
                Param("largo", "Largo", 800.0, 400.0, 1500.0),
                Param("ancho", "Fondo", 320.0, 220.0, 450.0),
                Param("alto", "Alto", 520.0, 250.0, 1200.0),
                count("niveles", "Niveles", 3, 2, 6),
                count("barras", "Barras de apoyo por nivel", 2, 1, 4),
                toggle("tabla", "Tabla arriba (para sentarse o llaves)", true),
            ),
            listOf("Separa los niveles 15–18 cm para zapato bajo y 25 cm para botas."),
        ) { b ->
            val s = b.s
            val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
            val n = b.v("niveles").roundToInt().coerceAtLeast(2)
            val k = b.v("barras").roundToInt().coerceAtLeast(1)
            b.legs(0.0, 0.0, l, w, 0.0, h)
            val z0 = 60.0
            for (i in 0 until n) {
                val z = z0 + (h - s - z0) * i / (n - 1)
                b.ringBetweenLegs(0.0, 0.0, l, w, z, "Nivel ${i + 1}")
                for (j in 1..k) {
                    val y = s + (w - 3 * s) * j / (k + 1)
                    b.bar("Nivel ${i + 1} barra ${j}", Axis.X, s, y, z, l - 2 * s)
                }
            }
            if (b.on("tabla")) b.panel("Tabla superior", "Madera", 0.0, 0.0, h, l, w, 25.0)
        },
        FurnitureTemplate(
            "barra", "Barra / desayunador", "Mesas",
            "Mesa alta con reposapiés al frente, para cocina o terraza.",
            "ptr_112_14",
            tableParams(1400.0, 450.0, 1050.0, 35.0, 40.0, true, 300.0, false),
            listOf(
                "Barra a 1.00–1.10 m con bancos de 70–75 cm; a 90 cm con bancos de 60–65 cm.",
                "El marco inferior a 30 cm del piso sirve de reposapiés.",
                "Deja 30–40 cm de vuelo al frente si van a sentarse de ese lado.",
            ),
        ) { tableLike(it, "Madera", "Cubierta") },
        FurnitureTemplate(
            "escritorio_l", "Escritorio en L", "Mesas",
            "Escritorio esquinero de dos cubiertas que comparten una pata.",
            "ptr_1_14",
            listOf(
                Param("largoA", "Largo del lado principal", 1500.0, 900.0, 2400.0),
                Param("largoB", "Largo del lado corto (total)", 1200.0, 800.0, 2000.0),
                Param("ancho", "Fondo de cubiertas", 600.0, 450.0, 800.0),
                Param("alto", "Alto", 750.0, 650.0, 800.0),
                Param("cubierta", "Grosor de cubierta", 25.0, 0.0, 40.0),
            ),
            listOf("Pon la parte larga frente a la ventana o pared con contactos y la corta para papeles o impresora."),
        ) { b ->
            val s = b.s
            val a = b.v("largoA")
            val w = b.v("ancho")
            val bb = max(b.v("largoB"), w + 3 * s)
            val top = b.v("cubierta")
            val hl = b.v("alto") - top
            val z = hl - s
            b.legs(0.0, 0.0, a, w, 0.0, hl)
            b.ringBetweenLegs(0.0, 0.0, a, w, z, "Marco principal")
            b.bar("Pata esquina lejana", Axis.Z, a - w, bb - s, 0.0, hl)
            b.bar("Pata lado corto", Axis.Z, a - s, bb - s, 0.0, hl)
            b.bar("Lado corto: riel interior", Axis.Y, a - w, w, z, bb - w - s)
            b.bar("Lado corto: riel exterior", Axis.Y, a - s, w, z, bb - w - s)
            b.bar("Lado corto: frente", Axis.X, a - w + s, bb - s, z, w - 2 * s)
            if (top > 0) {
                b.panel("Cubierta principal", "Madera", 0.0, 0.0, hl, a, w, top)
                b.panel("Cubierta lado corto", "Madera", a - w, w, hl, w, bb - w, top)
            }
        },
        FurnitureTemplate(
            "cabecera", "Cabecera de cama", "Recámara",
            "Cabecera de postes con barrotes verticales o tablero de madera.",
            "tc_1_18",
            listOf(
                Param("ancho", "Ancho", 1450.0, 900.0, 2200.0, help = "Ancho del colchón + 10 cm aprox."),
                Param("alto", "Alto", 1100.0, 700.0, 1600.0),
                Param("base", "Altura del travesaño bajo", 450.0, 200.0, 800.0, help = "A la altura del colchón"),
                count("barrotes", "Barrotes", 6, 0, 20),
                toggle("tabla", "Tablero de madera", false),
            ),
            listOf("Atornilla la cabecera a la base de la cama o a la pared para que no se mueva."),
        ) { b ->
            val s = b.s
            val w = b.v("ancho"); val h = b.v("alto")
            val zb = b.v("base").coerceIn(s, h - 3 * s)
            b.bar("Poste izq.", Axis.Z, 0.0, 0.0, 0.0, h)
            b.bar("Poste der.", Axis.Z, w - s, 0.0, 0.0, h)
            b.bar("Travesaño superior", Axis.X, s, 0.0, h - s, w - 2 * s)
            b.bar("Travesaño bajo", Axis.X, s, 0.0, zb, w - 2 * s)
            val n = b.v("barrotes").roundToInt()
            for (i in 1..n) {
                val x = s + (w - 3 * s) * i / (n + 1)
                b.bar("Barrote $i", Axis.Z, x, 0.0, zb + s, h - s - zb - s)
            }
            if (b.on("tabla")) b.panel("Tablero", "Madera", s, s, zb + s, w - 2 * s, 18.0, h - zb - 2 * s)
        },
        FurnitureTemplate(
            "pergola", "Pérgola", "Estructuras",
            "Estructura de 4 postes con vigas y listones para sombra en patio o azotea.",
            "ptr_2_14",
            listOf(
                Param("largo", "Largo", 3000.0, 1500.0, 6000.0),
                Param("ancho", "Fondo", 2500.0, 1500.0, 5000.0),
                Param("alto", "Alto libre", 2400.0, 2000.0, 3200.0),
                Param("volado", "Volado de vigas y listones", 200.0, 0.0, 600.0),
                count("listones", "Listones", 10, 3, 30),
            ),
            listOf(
                "Ancla cada poste con placa base de 1/4\" y taquetes expansivos o químicos a una losa o dado de concreto.",
                "Con más de 3 m entre postes usa PTR de 3\" o más para las vigas.",
                "El viento empuja mucho una pérgola con techo: si le pondrás policarbonato o lona, consulta a alguien con experiencia en estructuras.",
            ),
        ) { b ->
            val s = b.s
            val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
            val vol = b.v("volado")
            b.legs(0.0, 0.0, l, w, 0.0, h, "Poste")
            b.bar("Viga frente", Axis.X, -vol, 0.0, h, l + 2 * vol)
            b.bar("Viga atrás", Axis.X, -vol, w - s, h, l + 2 * vol)
            val n = b.v("listones").roundToInt().coerceAtLeast(2)
            for (i in 0 until n) {
                val x = -vol + (l + 2 * vol - s) * i / (n - 1)
                b.bar("Listón ${i + 1}", Axis.Y, x, -vol, h + s, w + 2 * vol)
            }
        },
        FurnitureTemplate(
            "base_tinaco", "Base para tinaco", "Estructuras",
            "Torre de 4 postes con anillos de refuerzo y cruz arriba para apoyar el tinaco.",
            "ptr_2_11",
            listOf(
                Param("lado", "Lado de la base", 1100.0, 600.0, 1800.0, help = "Al menos el diámetro del tinaco"),
                Param("alto", "Alto", 1500.0, 500.0, 3000.0),
                count("anillos", "Anillos intermedios", 2, 0, 5),
                toggle("placa", "Placa o tablero arriba", true),
            ),
            listOf(
                "Un tinaco de 1,100 L lleno pesa más de una tonelada. Una base así carga muchísimo: usa PTR de 2\" cal 11 o más grueso y suelda todo el perímetro de cada unión.",
                "Pon contravientos en diagonal (cruces) en los cuatro lados: la app todavía no dibuja diagonales, agrégalos al armar.",
                "Si la base va a ir alta o sobre una losa vieja, pide revisión a un herrero o ingeniero con experiencia.",
            ),
        ) { b ->
            val s = b.s
            val a = b.v("lado"); val h = b.v("alto")
            b.legs(0.0, 0.0, a, a, 0.0, h - s, "Poste")
            b.ring(0.0, 0.0, a, a, h - s, "Anillo superior")
            val n = b.v("anillos").roundToInt()
            for (i in 1..n) {
                val z = (h - s) * i / (n + 1)
                b.ringBetweenLegs(0.0, 0.0, a, a, z, "Anillo ${i}")
            }
            val c = (a - s) / 2
            b.bar("Cruz larga", Axis.X, s, c, h - s, a - 2 * s)
            b.bar("Cruz corta 1", Axis.Y, c, s, h - s, c - s)
            b.bar("Cruz corta 2", Axis.Y, c, c + s, h - s, a - c - 2 * s)
            if (b.on("placa")) b.panel("Placa superior", "Placa de acero", 0.0, 0.0, h, a, a, 6.0)
        },
        FurnitureTemplate(
            "macetero", "Macetero escalonado", "Exterior",
            "Bases para plantas en escalera: módulos de distintas alturas juntos.",
            "tc_34_18",
            listOf(
                count("modulos", "Módulos", 3, 2, 5),
                Param("lado", "Lado de cada módulo", 320.0, 200.0, 600.0),
                Param("bajo", "Altura del más bajo", 300.0, 150.0, 800.0),
                Param("paso", "Diferencia de altura", 200.0, 50.0, 500.0),
                toggle("tabla", "Tablas de apoyo", true),
            ),
            listOf("Pinta con primer anticorrosivo y esmalte para exterior; el agua de riego oxida rápido las uniones."),
        ) { b ->
            val s = b.s
            val n = b.v("modulos").roundToInt().coerceAtLeast(1)
            val a = b.v("lado")
            for (i in 0 until n) {
                val h = b.v("bajo") + b.v("paso") * i
                val ox = i * a
                b.legs(ox, 0.0, a, a, 0.0, h - s, "Módulo ${i + 1} pata")
                b.ring(ox, 0.0, a, a, h - s, "Módulo ${i + 1} marco")
                if (b.on("tabla")) b.panel("Tabla módulo ${i + 1}", "Madera", ox, 0.0, h, a, a, 18.0)
            }
        },
        FurnitureTemplate(
            "estante_industrial", "Estante industrial", "Almacenaje",
            "Estante robusto de dos secciones para cochera o bodega, con postes compartidos.",
            "ptr_112_14",
            listOf(
                Param("largo", "Largo total", 1800.0, 1000.0, 3000.0),
                Param("ancho", "Fondo", 500.0, 300.0, 800.0),
                Param("alto", "Alto", 1800.0, 900.0, 2400.0),
                count("niveles", "Niveles", 4, 2, 7),
                Param("primer", "Altura del primer nivel", 120.0, 0.0, 500.0),
                Param("tabla", "Grosor de tablas", 18.0, 0.0, 30.0),
            ),
            listOf(
                "Para cosas pesadas usa triplay de 18 mm o lámina cal 14 en los niveles.",
                "Ancla los postes traseros a la pared.",
            ),
        ) { b ->
            val s = b.s
            val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
            val n = b.v("niveles").roundToInt().coerceAtLeast(2)
            val z0 = b.v("primer").coerceIn(0.0, h - 2 * s)
            val xs = listOf(0.0, (l - s) / 2, l - s)
            val names = listOf("izq.", "centro", "der.")
            for ((i, x) in xs.withIndex()) {
                b.bar("Poste frente ${names[i]}", Axis.Z, x, 0.0, 0.0, h)
                b.bar("Poste atrás ${names[i]}", Axis.Z, x, w - s, 0.0, h)
            }
            for (k in 0 until n) {
                val z = z0 + (h - s - z0) * k / (n - 1)
                for ((i, x) in xs.withIndex()) b.bar("Nivel ${k + 1} lado ${names[i]}", Axis.Y, x, s, z, w - 2 * s)
                for (j in 0..1) {
                    val xa = xs[j] + s
                    val len = xs[j + 1] - xs[j] - s
                    b.bar("Nivel ${k + 1} frente ${j + 1}", Axis.X, xa, 0.0, z, len)
                    b.bar("Nivel ${k + 1} atrás ${j + 1}", Axis.X, xa, w - s, z, len)
                    val t = b.v("tabla")
                    if (t > 0) b.panel("Nivel ${k + 1} tabla ${j + 1}", "Triplay", xa, 0.0, z + s, len, w, t)
                }
            }
        },
        FurnitureTemplate(
            "perchero_arbol", "Perchero de pie", "Recámara",
            "Poste de tubo redondo con base en cruz y cuatro ganchos arriba.",
            "tr_112_16",
            listOf(
                Param("alto", "Alto", 1750.0, 1200.0, 2000.0),
                Param("base", "Ancho de la base", 500.0, 350.0, 700.0),
                Param("gancho", "Largo de ganchos", 120.0, 60.0, 250.0),
                Param("bajada", "Altura de ganchos desde arriba", 120.0, 40.0, 400.0),
            ),
            listOf(
                "Una base de 50 cm es estable para 1.75 m de alto; si colgarás abrigos pesados, súbela a 60 cm o suelda placa abajo.",
                "Tapa el tubo arriba con un tapón o una placa redonda soldada.",
            ),
        ) { b ->
            val s = b.s
            val a = b.v("base"); val h = b.v("alto"); val g = b.v("gancho")
            val c = (a - s) / 2
            b.bar("Base larga", Axis.X, 0.0, c, 0.0, a)
            b.bar("Base corta frente", Axis.Y, c, 0.0, 0.0, c)
            b.bar("Base corta atrás", Axis.Y, c, c + s, 0.0, a - c - s)
            b.bar("Poste", Axis.Z, c, c, s, h - s)
            val zg = h - b.v("bajada")
            b.bar("Gancho der.", Axis.X, c + s, c, zg, g)
            b.bar("Gancho izq.", Axis.X, c - g, c, zg, g)
            b.bar("Gancho atrás", Axis.Y, c, c + s, zg - 60.0, g)
            b.bar("Gancho frente", Axis.Y, c, c - g, zg - 60.0, g)
        },
        FurnitureTemplate(
            "mesa_bistro", "Mesa bistró", "Mesas",
            "Mesa chica de café con patas de tubo redondo y aro inferior.",
            "tr_112_16",
            tableParams(650.0, 650.0, 750.0, 25.0, 30.0, true, 180.0, false),
            listOf("Para dos personas basta 60–70 cm por lado; para cuatro, 80 cm."),
        ) { tableLike(it, "Madera", "Cubierta") },
        FurnitureTemplate(
            "taburete_redondo", "Taburete de tubo redondo", "Asientos",
            "Banco alto de tubo redondo con reposapiés, estilo cafetería.",
            "tr_1_18",
            tableParams(340.0, 340.0, 650.0, 25.0, 0.0, true, 260.0, false),
            listOf(
                "El tubo redondo cal 18 es ligero: refuerza con el reposapiés y suelda todo el contorno de cada unión.",
                "Para unir tubo redondo a tope, haz un corte de boca de pescado (media luna) para que asiente.",
            ),
        ) { tableLike(it, "Madera", "Asiento") },
        FurnitureTemplate(
            "barandal", "Barandal recto", "Estructuras",
            "Barandal de postes y pasamanos de tubo redondo, con travesaños intermedios.",
            "tr_112_16",
            listOf(
                Param("largo", "Largo", 2400.0, 600.0, 6000.0),
                Param("alto", "Alto", 900.0, 600.0, 1200.0, help = "En balcones se recomienda 90 cm o más"),
                count("postes", "Postes", 3, 2, 10),
                count("travesanos", "Travesaños intermedios", 2, 0, 6),
            ),
            listOf(
                "Separa los postes máximo 1.2–1.5 m.",
                "Si hay niños, deja los huecos de máximo 10 cm (agrega más travesaños o barrotes).",
                "Ancla cada poste con placa y taquetes expansivos; en losa delgada usa taquete químico.",
            ),
        ) { b ->
            val s = b.s
            val l = b.v("largo"); val h = b.v("alto")
            val n = b.v("postes").roundToInt().coerceAtLeast(2)
            val k = b.v("travesanos").roundToInt()
            val xs = (0 until n).map { (l - s) * it / (n - 1) }
            xs.forEachIndexed { i, x -> b.bar("Poste ${i + 1}", Axis.Z, x, 0.0, 0.0, h - s) }
            b.bar("Pasamanos", Axis.X, 0.0, 0.0, h - s, l)
            for (j in 1..k) {
                val z = (h - s) * j / (k + 1) - s / 2
                for (i in 0 until n - 1) {
                    b.bar("Travesaño $j tramo ${i + 1}", Axis.X, xs[i] + s, 0.0, z, xs[i + 1] - xs[i] - s)
                }
            }
        },
        FurnitureTemplate(
            "toallero", "Toallero de pie", "Recámara",
            "Dos marcos laterales unidos por barras de tubo redondo para colgar toallas.",
            "tr_1_18",
            listOf(
                Param("largo", "Largo", 650.0, 400.0, 1200.0),
                Param("ancho", "Fondo", 300.0, 200.0, 450.0),
                Param("alto", "Alto", 850.0, 600.0, 1200.0),
                count("barras", "Barras", 3, 1, 6),
            ),
            listOf("Usa pintura epóxica o acero inoxidable: el baño tiene mucha humedad."),
        ) { b ->
            val s = b.s
            val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
            b.frameLeg("Lado izq.", 0.0, 0.0, w, h - s, postsToTop = true)
            b.frameLeg("Lado der.", l - s, 0.0, w, h - s, postsToTop = true)
            val n = b.v("barras").roundToInt().coerceAtLeast(1)
            for (i in 0 until n) {
                val z = (h - 2 * s) * (i + 1) / (n + 1) + s / 2
                val y = if (i % 2 == 0) 0.0 else w - s
                b.bar("Barra ${i + 1}", Axis.X, s, y, z, l - 2 * s)
            }
        },
        FurnitureTemplate(
            "rack_bicis", "Soporte para bicicletas", "Exterior",
            "Base de piso con ranuras para la rueda delantera y barra superior para recargar.",
            "tr_1_18",
            listOf(
                count("lugares", "Lugares", 3, 1, 6),
                Param("separacion", "Separación entre bicis", 380.0, 300.0, 600.0),
                Param("ancho", "Fondo de la base", 500.0, 350.0, 700.0),
                Param("alto", "Alto de la barra", 700.0, 500.0, 900.0),
                Param("ranura", "Ancho de ranura (llanta)", 70.0, 40.0, 120.0),
            ),
            listOf("Mide tu llanta: urbana ~40 mm, montaña 55–65 mm. Deja 10–15 mm de holgura."),
        ) { b ->
            val s = b.s
            val n = b.v("lugares").roundToInt().coerceAtLeast(1)
            val sep = b.v("separacion"); val w = b.v("ancho"); val h = b.v("alto")
            val gap = max(b.v("ranura"), 10.0)
            val l = n * sep
            b.ring(0.0, 0.0, l, w, 0.0, "Base")
            val c = (w - s) / 2
            b.bar("Poste izq.", Axis.Z, 0.0, c, s, h - 2 * s)
            b.bar("Poste der.", Axis.Z, l - s, c, s, h - 2 * s)
            b.bar("Barra superior", Axis.X, 0.0, c, h - s, l)
            for (i in 0 until n) {
                val xc = sep * i + sep / 2
                b.bar("Ranura ${i + 1} izq.", Axis.Z, xc - gap / 2 - s, 0.0, s, 280.0)
                b.bar("Ranura ${i + 1} der.", Axis.Z, xc + gap / 2, 0.0, s, 280.0)
            }
        },
        FurnitureTemplate(
            "perchero_pared", "Perchero de pared", "Recámara",
            "Barra para atornillar a la pared con ganchos y repisa opcional arriba.",
            "rs_12",
            listOf(
                Param("largo", "Largo", 800.0, 300.0, 1600.0),
                count("ganchos", "Ganchos", 5, 2, 10),
                Param("gancho", "Largo de ganchos", 100.0, 50.0, 200.0),
                toggle("repisa", "Repisa arriba", true),
                Param("fondo", "Fondo de repisa", 200.0, 120.0, 300.0),
            ),
            listOf(
                "Con redondo sólido de 1/2\" los ganchos aguantan mochilas y abrigos.",
                "Barrena la barra antes de soldar los ganchos para atornillarla a la pared.",
            ),
        ) { b ->
            val s = b.s
            val l = b.v("largo"); val g = b.v("gancho")
            val n = b.v("ganchos").roundToInt().coerceAtLeast(1)
            b.bar("Barra de pared", Axis.X, 0.0, 0.0, 0.0, l)
            for (i in 1..n) {
                val x = s + (l - 3 * s) * i / (n + 1)
                b.bar("Gancho $i", Axis.Y, x, s, 0.0, g)
                b.bar("Punta gancho $i", Axis.Z, x, s + g - s, s, 30.0)
            }
            if (b.on("repisa")) {
                val f = b.v("fondo"); val zr = 250.0
                b.bar("Soporte izq.", Axis.Z, 0.0, 0.0, s, zr - s)
                b.bar("Soporte der.", Axis.Z, l - s, 0.0, s, zr - s)
                b.bar("Ménsula izq.", Axis.Y, 0.0, 0.0, zr, f)
                b.bar("Ménsula der.", Axis.Y, l - s, 0.0, zr, f)
                b.panel("Repisa", "Madera", 0.0, 0.0, zr + s, l, f, 18.0)
            }
        },
        FurnitureTemplate(
            "banco_escalera", "Banco escalera", "Taller",
            "Escalón de dos o tres niveles para alcanzar alacenas o trabajar en alto.",
            "ptr_1_14",
            listOf(
                count("escalones", "Escalones", 2, 2, 4),
                Param("ancho", "Ancho", 450.0, 300.0, 800.0),
                Param("huella", "Fondo de cada escalón", 240.0, 180.0, 350.0),
                Param("peralte", "Altura de cada escalón", 230.0, 150.0, 300.0),
            ),
            listOf(
                "Usa PTR cal 14: carga el peso de una persona parada.",
                "Pon antiderrapante en cada escalón y regatones de hule en las patas.",
            ),
        ) { b ->
            val s = b.s
            val n = b.v("escalones").roundToInt().coerceAtLeast(1)
            val w = b.v("ancho"); val d = b.v("huella"); val ph = b.v("peralte")
            for (i in 0 until n) {
                val oy = d * i
                val h = ph * (i + 1)
                b.legs(0.0, oy, w, d, 0.0, h - s, "Escalón ${i + 1} pata")
                b.ring(0.0, oy, w, d, h - s, "Escalón ${i + 1} marco")
                b.panel("Huella ${i + 1}", "Madera", 0.0, oy, h, w, d, 18.0)
            }
        },
        FurnitureTemplate(
            "porta_garrafones", "Porta garrafones", "Almacenaje",
            "Estante bajo para garrafones de 20 L, con niveles a la medida.",
            "ptr_1_14",
            listOf(
                count("lugares", "Garrafones por nivel", 2, 1, 4),
                count("niveles", "Niveles", 2, 1, 3),
                Param("lugar", "Ancho por garrafón", 340.0, 280.0, 420.0, help = "Un garrafón de 20 L mide ~27 cm de diámetro"),
                Param("separacion", "Altura entre niveles", 560.0, 450.0, 700.0, help = "El garrafón mide ~49 cm de alto"),
            ),
            listOf("Cada garrafón lleno pesa 20 kg: usa PTR cal 14 y triplay de 18 mm o placa en los niveles."),
        ) { b ->
            val s = b.s
            val n = b.v("lugares").roundToInt().coerceAtLeast(1)
            val lv = b.v("niveles").roundToInt().coerceAtLeast(1)
            val l = n * b.v("lugar") + 2 * s
            val w = b.v("lugar")
            val sep = b.v("separacion")
            val z0 = 80.0
            val h = z0 + sep * (lv - 1) + s
            b.legs(0.0, 0.0, l, w, 0.0, h)
            for (i in 0 until lv) {
                val z = z0 + sep * i
                b.ringBetweenLegs(0.0, 0.0, l, w, z, "Nivel ${i + 1}")
                b.panel("Nivel ${i + 1} tabla", "Triplay", s, 0.0, z + s, l - 2 * s, w, 18.0)
            }
        },
        FurnitureTemplate(
            "mesa_asador", "Mesa para asador", "Exterior",
            "Mesa de trabajo para la parrilla con cubierta de placa y repisa abajo.",
            "ptr_1_14",
            tableParams(1000.0, 600.0, 850.0, 6.0, 0.0, true, 200.0, true),
            listOf(
                "Cubierta de placa de acero de 1/8\" o 3/16\": aguanta calor y se limpia fácil.",
                "Pinta con esmalte para altas temperaturas cerca del asador.",
            ),
        ) { tableLike(it, "Placa de acero", "Cubierta") },
        FurnitureTemplate(
            "mueble_lavabo", "Mueble para lavabo", "Recámara",
            "Base para lavabo de sobreponer con repisa para toallas.",
            "tc_1_16",
            tableParams(600.0, 460.0, 850.0, 25.0, 0.0, true, 150.0, true),
            listOf(
                "Altura cómoda con lavabo de sobreponer: 85–90 cm hasta el borde del lavabo.",
                "Sella la madera con barniz marino o usa una cubierta de piedra; haz el hueco del lavabo con la plantilla que trae.",
            ),
        ) { tableLike(it, "Madera", "Cubierta") },
    )
}
