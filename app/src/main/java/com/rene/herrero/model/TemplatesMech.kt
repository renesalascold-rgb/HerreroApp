package com.rene.herrero.model

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------------
// Ayudantes
// ---------------------------------------------------------------------------------------------

private fun p(key: String, label: String, def: Double, min: Double, max: Double, help: String = "") =
    Param(key, label, def, min, max, help = help)

private fun n(key: String, label: String, def: Int, min: Int, max: Int, help: String = "") =
    Param(key, label, def.toDouble(), min.toDouble(), max.toDouble(), unit = "", integer = true, help = help)

private fun sw(key: String, label: String, on: Boolean) =
    Param(key, label, if (on) 1.0 else 0.0, 0.0, 1.0, unit = "", toggle = true)

/** Apertura del mecanismo de 0 a 100 %. */
private fun motion(label: String = "Apertura", def: Double = 0.0) =
    Param("apertura", label, def, 0.0, 100.0, unit = "%", motion = true)

/** Abierto / cerrado. */
private fun openSwitch(label: String = "Abierto", on: Boolean = true) =
    Param("abierto", label, if (on) 1.0 else 0.0, 0.0, 1.0, unit = "", toggle = true, motion = true)

private fun Builder.open01(): Double = (v("apertura") / 100.0).coerceIn(0.0, 1.0)

private const val WHEEL_H = 100.0

/** Rodajas bajo cuatro esquinas (las del frente con freno). */
private fun Builder.wheels(ox: Double, oy: Double, lx: Double, ly: Double, z: Double = 0.0, size: Double = 60.0) {
    val hz = WHEEL_H
    val pts = listOf(ox to oy, ox + lx - s to oy, ox to oy + ly - s, ox + lx - s to oy + ly - s)
    pts.forEachIndexed { i, (x, y) ->
        val type = if (i < 2) HardwareType.RODAJA_FRENO else HardwareType.RODAJA
        hw(type, if (i < 2) "Rodaja con freno ${i + 1}" else "Rodaja ${i - 1}", x + s / 2 - size / 2, y + s / 2 - size / 2, z, size, size, hz)
    }
}

/** Marco rectangular vertical en el plano X–Z (puertas, portones, biombos). */
private fun Builder.vRing(name: String, x0: Double, y0: Double, z0: Double, w: Double, h: Double, mids: Int = 0) {
    bar("$name: abajo", Axis.X, x0, y0, z0, w)
    bar("$name: arriba", Axis.X, x0, y0, z0 + h - s, w)
    bar("$name: lado izq.", Axis.Z, x0, y0, z0 + s, h - 2 * s)
    bar("$name: lado der.", Axis.Z, x0 + w - s, y0, z0 + s, h - 2 * s)
    for (i in 1..mids) {
        bar("$name: travesaño ${i}", Axis.X, x0 + s, y0, z0 + (h - s) * i / (mids + 1), w - 2 * s)
    }
}

/**
 * Cajón: frente, fondo, costados y trasera de tablero, más un par de correderas y jaladera.
 * [x0]..[x1] es el hueco entre postes, [y0] el frente del mueble, [depth] el fondo útil,
 * [zb] la parte de abajo del hueco y [h] su altura. [out] cuánto está jalado hacia el frente.
 */
private fun Builder.drawer(name: String, x0: Double, x1: Double, y0: Double, depth: Double, zb: Double, h: Double, out: Double, material: String = "MDF") {
    val w = x1 - x0
    // De tablero: frente de 18 mm y caja de 12 mm. De lámina doblada: frente cal 16 y caja cal 18
    val metal = material == "Lámina"
    val tf = if (metal) 1.5 else 18.0
    val tb = if (metal) 1.2 else 12.0
    val fy = y0 - tf - out
    panel("$name: frente", material, x0 + 2, fy, zb + 3, w - 4, tf, h - 6)
    val bx0 = x0 + 15; val bw = w - 30
    val by0 = y0 - out
    val bd = depth - 20
    val bh = max(h - 40, 40.0)
    val zc = zb + 10
    panel("$name: fondo", material, bx0, by0, zc, bw, bd, tb)
    panel("$name: costado izq.", material, bx0, by0, zc + tb, tb, bd, bh - tb)
    panel("$name: costado der.", material, bx0 + bw - tb, by0, zc + tb, tb, bd, bh - tb)
    panel("$name: trasera", material, bx0 + tb, by0 + bd - tb, zc + tb, bw - 2 * tb, tb, bh - tb)
    hw(HardwareType.CORREDERA, "$name: corredera izq.", x0, y0, zb + 20, 15.0, depth, 45.0)
    hw(HardwareType.CORREDERA, "$name: corredera der.", x1 - 15, y0, zb + 20, 15.0, depth, 45.0)
    hw(HardwareType.JALADERA, "$name: jaladera", x0 + w / 2 - 64, fy - 25, zb + h / 2 - 10, 128.0, 25.0, 20.0)
}

/** Tapa o plataforma con marco que gira 90° sobre su orilla trasera (baúles, canapé). */
private fun Builder.lidRing(name: String, ox: Double, oy: Double, lx: Double, ly: Double, z: Double, open: Boolean) {
    if (!open) {
        ring(ox, oy, lx, ly, z, name)
    } else {
        // Vertical, parado sobre la orilla de atrás
        val yb = oy + ly - s
        bar("$name frente", Axis.X, ox, yb, z + ly - s, lx)
        bar("$name atrás", Axis.X, ox, yb, z, lx)
        bar("$name lado izq.", Axis.Z, ox, yb, z + s, ly - 2 * s)
        bar("$name lado der.", Axis.Z, ox + lx - s, yb, z + s, ly - 2 * s)
    }
}

// ---------------------------------------------------------------------------------------------
// Generadores
// ---------------------------------------------------------------------------------------------

enum class Doors { NONE, HINGED, SLIDING }

/** Gabinete de marco con cajones arriba y, abajo, repisas abiertas o puertas. */
private class CabinetSpec(
    val doors: Doors = Doors.NONE,
    val glass: Boolean = false,
    val wheels: Boolean = false,
    val handle: Boolean = false,
    val topMaterial: String = "Madera",
    val drawerMaterial: String = "MDF",
)

private fun cabinetParams(
    l: Double, w: Double, h: Double, legs: Double, drawers: Int, drawerH: Double, shelves: Int,
    top: Double = 25.0, overhang: Double = 0.0, maxDrawers: Int = 8,
) = listOf(
    p("largo", "Largo", l, 300.0, 2400.0),
    p("ancho", "Fondo", w, 250.0, 900.0),
    p("alto", "Alto", h, 300.0, 2200.0),
    p("patas", "Altura de patas", legs, 0.0, 400.0, "0 = sin patas (colgado o al piso)"),
    n("cajones", "Cajones", drawers, 0, maxDrawers),
    p("altoCajon", "Alto de cada cajón", drawerH, 80.0, 400.0),
    n("repisas", "Repisas abajo", shelves, 0, 5),
    p("cubierta", "Grosor de cubierta", top, 0.0, 50.0),
    p("vuelo", "Vuelo de cubierta", overhang, 0.0, 400.0),
    motion("Abrir cajones y puertas"),
)

private fun cabinet(b: Builder, spec: CabinetSpec) {
    val s = b.s
    val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
    val zw = if (spec.wheels) WHEEL_H else 0.0
    val legs = b.v("patas")
    val o = b.open01()
    val topZ = zw + h - s                    // parte de abajo del marco superior
    val zBot = zw + legs.coerceIn(0.0, h - 3 * s)
    b.legs(0.0, 0.0, l, w, zw, h)
    b.ringBetweenLegs(0.0, 0.0, l, w, topZ, "Marco sup.")
    b.ringBetweenLegs(0.0, 0.0, l, w, zBot, "Marco inf.")
    if (spec.wheels) b.wheels(0.0, 0.0, l, w)

    // Cajones apilados desde arriba
    val hc = b.v("altoCajon")
    val room = topZ - (zBot + s)
    val nd = min(b.v("cajones").roundToInt(), (room / hc).toInt())
    for (i in 0 until nd) {
        val zb = topZ - (i + 1) * hc
        // Riel de apoyo a los lados para las correderas (si no choca con el marco de abajo)
        if (zb - (zBot + s) >= s && i < nd) {
            b.bar("Riel cajón ${i + 1} izq.", Axis.Y, 0.0, s, zb, w - 2 * s)
            b.bar("Riel cajón ${i + 1} der.", Axis.Y, l - s, s, zb, w - 2 * s)
        }
        b.drawer("Cajón ${i + 1}", s, l - s, 0.0, w - 2 * s, zb, hc, o * (w - 2 * s) * 0.8, spec.drawerMaterial)
    }
    val z0 = zBot + s
    val z1 = topZ - nd * hc
    val zone = z1 - z0
    if (zone > 80) {
        // Repisas en la zona de abajo (riel a cada lado + tabla)
        val ns = b.v("repisas").roundToInt()
        for (k in 1..ns) {
            val z = z0 + zone * k / (ns + 1)
            if (z - z0 < s + 20 || z1 - z < 2 * s) continue
            b.bar("Riel repisa $k izq.", Axis.Y, 0.0, s, z, w - 2 * s)
            b.bar("Riel repisa $k der.", Axis.Y, l - s, s, z, w - 2 * s)
            b.panel("Repisa $k", "Madera", s, s, z + s, l - 2 * s, w - 2 * s, 18.0)
        }
        b.panel("Piso", "Madera", s, s, z0, l - 2 * s, w - 2 * s, 15.0)
        val mat = if (spec.glass) "Vidrio" else "MDF"
        val t = if (spec.glass) 6.0 else 15.0
        when (spec.doors) {
            Doors.NONE -> Unit
            Doors.HINGED -> {
                val leaves = if (l - 2 * s > 650) 2 else 1
                val lw = (l - 2 * s) / leaves - 2
                val open = o >= 0.5
                for (k in 0 until leaves) {
                    val left = k == 0
                    val hingeX = if (left) s else l - s
                    if (!open) {
                        val x = if (left) s + 1 else l - s - lw - 1
                        b.panel("Puerta ${k + 1}", mat, x, -t, z0 + 2, lw, t, zone - 4)
                    } else {
                        val x = if (left) hingeX else hingeX - t
                        b.panel("Puerta ${k + 1}", mat, x, -t - lw, z0 + 2, t, lw, zone - 4)
                    }
                    for ((j, zz) in listOf(z0 + 60, z1 - 100).withIndex()) {
                        b.hw(HardwareType.BISAGRA, "Puerta ${k + 1} bisagra ${j + 1}", hingeX - 8, -22.0, zz, 16.0, 22.0, 40.0)
                    }
                    val jx = if (open) (if (left) hingeX + t else hingeX - t - 20) else (if (left) s + lw - 40 else l - s - lw + 20)
                    val jy = if (open) -lw - t + 20 else -t - 25
                    b.hw(HardwareType.JALADERA, "Puerta ${k + 1} jaladera", jx, jy, z0 + zone / 2 - 50, 20.0, 25.0, 100.0)
                }
            }
            Doors.SLIDING -> {
                val dw = (l - 2 * s) / 2 + 30
                val slide = o * (dw - 60)
                b.panel("Puerta corrediza trasera", mat, s, -16 - t, z0 + 12, dw, t, zone - 24)
                b.panel("Puerta corrediza frontal", mat, l - s - dw - slide, -32 - t, z0 + 12, dw, t, zone - 24)
                b.hw(HardwareType.RIEL, "Riel superior", s, -40.0, z1 - 12, l - 2 * s, 40.0, 12.0)
                b.hw(HardwareType.RIEL, "Riel inferior", s, -40.0, z0, l - 2 * s, 40.0, 12.0)
            }
        }
    }
    val top = b.v("cubierta")
    val vuelo = b.v("vuelo")
    if (top > 0) b.panel("Cubierta", spec.topMaterial, -vuelo, -vuelo.coerceAtMost(40.0), zw + h, l + 2 * vuelo, w + vuelo.coerceAtMost(40.0) * 2, top)
    if (spec.handle) handle(b, l, w, zw + h - 160)
}

/** Jaladera de empuje a un lado (carritos). */
private fun handle(b: Builder, l: Double, w: Double, z: Double) {
    val s = b.s
    b.bar("Manija brazo frente", Axis.X, l, 0.0, z, 120.0)
    b.bar("Manija brazo atrás", Axis.X, l, w - s, z, 120.0)
    b.bar("Manija", Axis.Y, l + 120, 0.0, z, w)
}

/** Carrito: niveles con tablas, rodajas y manija opcional. */
private fun cart(b: Builder, extra: (Builder, Double, Double, Double) -> Unit = { _, _, _, _ -> }) {
    val s = b.s
    val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
    val zw = WHEEL_H
    val nl = b.v("niveles").roundToInt().coerceAtLeast(1)
    val border = b.on("borde")
    b.legs(0.0, 0.0, l, w, zw, h - zw + if (border) 80.0 else 0.0)
    b.wheels(0.0, 0.0, l, w)
    val z0 = zw + 40
    val zTop = h - s
    for (i in 0 until nl) {
        val z = if (nl == 1) zTop else z0 + (zTop - z0) * i / (nl - 1)
        b.ringBetweenLegs(0.0, 0.0, l, w, z, "Nivel ${i + 1}")
        b.panel("Tabla nivel ${i + 1}", if (b.on("placa")) "Placa de acero" else "Madera", s, 0.0, z + s, l - 2 * s, w, if (b.on("placa")) 3.0 else 15.0)
        if (border) {
            val zr = z + s + 60
            val next = if (i == nl - 1) h + 80 else z0 + (zTop - z0) * (i + 1) / (nl - 1)
            if (zr + s <= next) {
                b.bar("Borde nivel ${i + 1} frente", Axis.X, s, 0.0, zr, l - 2 * s)
                b.bar("Borde nivel ${i + 1} atrás", Axis.X, s, w - s, zr, l - 2 * s)
            }
        }
    }
    if (b.on("manija")) handle(b, l, w, h - 160)
    extra(b, l, w, h)
}

private fun cartParams(l: Double, w: Double, h: Double, levels: Int, handle: Boolean, border: Boolean, plate: Boolean = false) = listOf(
    p("largo", "Largo", l, 300.0, 1500.0),
    p("ancho", "Fondo", w, 250.0, 900.0),
    p("alto", "Alto", h, 250.0, 1300.0, "Incluye las rodajas (10 cm)"),
    n("niveles", "Niveles", levels, 1, 5),
    sw("manija", "Manija para empujar", handle),
    sw("borde", "Borde para que no se caigan las cosas", border),
    sw("placa", "Niveles de lámina en vez de madera", plate),
)

/** Mesa de altura ajustable con columnas telescópicas (tubo dentro de tubo) y perilla. */
private fun liftTable(b: Builder, topName: String, topMaterial: String = "Madera") {
    val s = b.s
    val inner = ProfileCatalog.innerOf(b.profile) ?: b.profile
    val si = inner.sectionW
    val l = b.v("largo"); val w = b.v("ancho")
    val top = b.v("cubierta")
    val hMin = b.v("altoMin")
    val hMax = max(b.v("altoMax"), hMin + 50)
    val h = hMin + (hMax - hMin) * b.open01()
    val lo = max(hMin - top - 2 * s - 50, 2 * s)   // largo del tubo exterior
    val yc = (w - s) / 2
    val zFrame = h - top - s
    for ((side, x) in listOf("izq." to 0.0, "der." to l - s)) {
        b.bar("Pie $side", Axis.Y, x, 0.0, 0.0, w)
        b.bar("Columna exterior $side", Axis.Z, x, yc, s, lo)
        b.barP(inner, "Columna interior $side", Axis.Z, x + (s - si) / 2, yc + (s - si) / 2, zFrame - lo, lo)
        b.hw(HardwareType.PERILLA, "Perilla $side", x + s / 2 - 20, yc - 35, s + lo - 60, 40.0, 35.0, 40.0)
    }
    b.bar("Travesaño bajo", Axis.X, s, yc, s + lo * 0.35, l - 2 * s)
    b.ring(0.0, 0.0, l, w, zFrame, "Marco")
    if (top > 0) b.panel(topName, topMaterial, 0.0, 0.0, h - top, l, w, top)
}

private fun liftParams(l: Double, w: Double, hMin: Double, hMax: Double, top: Double) = listOf(
    p("largo", "Largo", l, 300.0, 2200.0),
    p("ancho", "Fondo", w, 250.0, 1000.0),
    p("altoMin", "Altura mínima", hMin, 150.0, 1100.0),
    p("altoMax", "Altura máxima", hMax, 250.0, 1400.0),
    p("cubierta", "Grosor de cubierta", top, 0.0, 50.0),
    motion("Altura (ajuste)"),
)

/** Mesa o repisa abatible de pared: riel fijo, marco con bisagras y ménsulas plegables. */
private fun foldWall(b: Builder, topName: String, topMaterial: String = "Madera", rods: Int = 0) {
    val s = b.s
    val l = b.v("largo"); val d = b.v("fondo"); val h = b.v("alto")
    val top = b.v("cubierta")
    val zt = h - top - s
    val open = b.on("abierto")
    b.bar("Riel de pared", Axis.X, 0.0, 0.0, zt, l)
    if (open) {
        b.ring(0.0, s, l, d, zt, "Marco")
        for (k in 1..rods) b.bar("Varilla $k", Axis.X, s, s + (d - s) * k / (rods + 1), zt, l - 2 * s)
        if (top > 0) b.panel(topName, topMaterial, 0.0, s, zt + s, l, d, top)
    } else {
        b.bar("Marco atrás", Axis.X, 0.0, s, zt, l)
        b.bar("Marco frente", Axis.X, 0.0, s, zt + s - d, l)
        b.bar("Marco lado izq.", Axis.Z, 0.0, s, zt + 2 * s - d, d - 2 * s)
        b.bar("Marco lado der.", Axis.Z, l - s, s, zt + 2 * s - d, d - 2 * s)
        for (k in 1..rods) b.bar("Varilla $k", Axis.X, s, s, zt - (d - s) * k / (rods + 1), l - 2 * s)
        if (top > 0) b.panel(topName, topMaterial, 0.0, 2 * s, zt + s - d, l, top, d)
    }
    val md = min(d * 0.7, 400.0)
    for ((k, x) in listOf(l * 0.2, l * 0.8 - 25).withIndex()) {
        if (open) b.hw(HardwareType.MENSULA, "Ménsula ${k + 1}", x, s, zt - md, 25.0, md, md)
        else b.hw(HardwareType.MENSULA, "Ménsula ${k + 1}", x, s, zt - md, 25.0, 30.0, md)
    }
    for (k in 0..2) b.hw(HardwareType.BISAGRA, "Bisagra ${k + 1}", 60 + (l - 180) * k / 2, s - 8, zt + s, 60.0, 16.0, 16.0)
}

private fun foldWallParams(l: Double, d: Double, h: Double, top: Double, extra: List<Param> = emptyList()) = listOf(
    p("largo", "Largo", l, 300.0, 2000.0),
    p("fondo", "Fondo abierta", d, 150.0, 900.0),
    p("alto", "Altura abierta", h, 300.0, 1400.0),
    p("cubierta", "Grosor de cubierta", top, 0.0, 40.0),
) + extra + openSwitch("Abierta", true)

/** Mesa extensible: dos mitades de cubierta corren sobre correderas y aparece la hoja central. */
private fun extendTable(b: Builder) {
    val s = b.s
    val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
    val top = b.v("cubierta")
    val ext = b.v("extension")
    val o = ext / 2 * b.open01()
    val legH = h - top
    b.legs(0.0, 0.0, l, w, 0.0, legH)
    b.ringBetweenLegs(0.0, 0.0, l, w, legH - s, "Marco sup.")
    b.ringBetweenLegs(0.0, 0.0, l, w, 150.0, "Marco inf.")
    if (top > 0) {
        b.panel("Cubierta izq.", "Madera", -o, 0.0, legH, l / 2, w, top)
        b.panel("Cubierta der.", "Madera", l / 2 + o, 0.0, legH, l / 2, w, top)
        if (o > 1) b.panel("Hoja de extensión", "Madera", l / 2 - o, 0.0, legH, 2 * o, w, top)
    }
    for ((k, y) in listOf(s + 20, w - s - 33).withIndex()) {
        b.hw(HardwareType.CORREDERA, "Corredera de mesa ${k + 1}", s, y, legH - 45, l - 2 * s, 13.0, 45.0)
    }
}

/** Mesa o banca con patas plegables (giran bajo la cubierta sobre pernos). */
private fun foldLegs(b: Builder, topName: String) {
    val s = b.s
    val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
    val top = b.v("cubierta")
    val zr = h - top - s
    val legLen = zr
    b.ring(0.0, 0.0, l, w, zr, "Marco")
    val open = b.on("abierto")
    val ys = listOf(0.0, w - s)
    for ((k, y) in ys.withIndex()) {
        val side = if (k == 0) "frente" else "atrás"
        if (open) {
            b.bar("Pata izq. $side", Axis.Z, 0.0, y, 0.0, legLen)
            b.bar("Pata der. $side", Axis.Z, l - s, y, 0.0, legLen)
        } else {
            val overlap = s + legLen > l - s - legLen
            b.bar("Pata izq. $side", Axis.X, s, y, zr - s, legLen)
            b.bar("Pata der. $side", Axis.X, l - s - legLen, y, if (overlap) zr - 2 * s else zr - s, legLen)
        }
        b.hw(HardwareType.PERNO, "Perno izq. $side", s, y - 30 + (if (k == 0) 0.0 else s + 30), zr - 30, 30.0, 30.0, 30.0)
        b.hw(HardwareType.PERNO, "Perno der. $side", l - s - 30, y - 30 + (if (k == 0) 0.0 else s + 30), zr - 30, 30.0, 30.0, 30.0)
    }
    b.hw(HardwareType.PASADOR, "Seguro izq.", s + 10, w / 2 - 10, zr - 20, 40.0, 20.0, 20.0)
    b.hw(HardwareType.PASADOR, "Seguro der.", l - s - 50, w / 2 - 10, zr - 20, 40.0, 20.0, 20.0)
    if (top > 0) b.panel(topName, "Madera", 0.0, 0.0, h - top, l, w, top)
}

private fun foldLegParams(l: Double, w: Double, h: Double, top: Double) = listOf(
    p("largo", "Largo", l, 500.0, 2400.0),
    p("ancho", "Fondo", w, 250.0, 1000.0),
    p("alto", "Alto", h, 300.0, 1000.0),
    p("cubierta", "Grosor de cubierta", top, 0.0, 40.0),
    openSwitch("Patas abiertas", true),
)

/** Gabinete o mesa con puertas/cubierta corrediza sobre riel (granero, portón). */
private fun slidingPanel(b: Builder, barrotes: Boolean) {
    val s = b.s
    val w = b.v("ancho"); val h = b.v("alto")
    val slide = w * b.open01()
    val zDoor = if (barrotes) WHEEL_H else 20.0
    b.vRing("Hoja", slide, 0.0, zDoor, w, h - zDoor, mids = if (barrotes) 0 else 1)
    if (barrotes) {
        val nb = b.v("barrotes").roundToInt()
        for (i in 1..nb) {
            val x = slide + s + (w - 3 * s) * i / (nb + 1)
            b.bar("Barrote $i", Axis.Z, x, 0.0, zDoor + s, h - zDoor - 2 * s)
        }
        b.hw(HardwareType.RIEL, "Riel de piso", -w * 0.1, -10.0, 0.0, 2.2 * w, s + 20, 15.0)
        b.hw(HardwareType.RUEDA_RIEL, "Rueda 1", slide + 100, -5.0, 15.0, 90.0, s + 10, zDoor - 15)
        b.hw(HardwareType.RUEDA_RIEL, "Rueda 2", slide + w - 190, -5.0, 15.0, 90.0, s + 10, zDoor - 15)
    } else {
        b.panel("Tablero de la puerta", "Madera", slide + s, s, zDoor + s, w - 2 * s, 18.0, h - zDoor - 2 * s)
        b.hw(HardwareType.RIEL, "Riel superior", -w * 0.05, -30.0, h + 40, 2.1 * w, 30.0, 50.0)
        b.hw(HardwareType.RUEDA_RIEL, "Carro 1", slide + 120, -30.0, h, 80.0, 30.0, 90.0)
        b.hw(HardwareType.RUEDA_RIEL, "Carro 2", slide + w - 200, -30.0, h, 80.0, 30.0, 90.0)
        b.hw(HardwareType.JALADERA, "Jaladera", slide + w - 120, -25.0, zDoor + (h - zDoor) / 2 - 150, 25.0, 25.0, 300.0)
    }
}

// ---------------------------------------------------------------------------------------------
// Plantillas
// ---------------------------------------------------------------------------------------------

private const val CAJ = "Cajones y puertas"
private const val RUE = "Con ruedas"
private const val ALT = "Altura ajustable"
private const val ABA = "Abatibles y plegables"
private const val EXT = "Extensibles y corredizos"
private const val CAM = "Camas y baúles"
private const val GIR = "Giratorios"

private val drawerTips = listOf(
    "Las correderas se venden por par y por largo: compra del largo del fondo del cajón (35, 40, 45, 50 cm…).",
    "Deja 12.7 mm (1/2\") de holgura a cada lado del cajón para la corredera.",
)
private val doorTips = listOf(
    "Para puertas de MDF usa bisagra bidimensional de cazoleta; en puertas de lámina, bisagra de libro soldada.",
    "Pon un cierre magnético o un iman para que la puerta no se abra sola.",
)
private val wheelTips = listOf(
    "Rodajas de 3\" con placa aguantan ~50 kg cada una; para herramienta pesada usa de 4\" o 5\".",
    "Suelda una placa de 1/8\" en la punta de cada pata para atornillar la rodaja.",
)

object MechTemplates {
    val list: List<FurnitureTemplate> = listOf(
        // ---------------- Cajones y puertas ----------------
        FurnitureTemplate("cajonera", "Cajonera", CAJ, "Mueble de 4 cajones sobre correderas telescópicas.", "tc_1_16",
            cabinetParams(500.0, 450.0, 800.0, 80.0, 4, 165.0, 0), drawerTips) { cabinet(it, CabinetSpec()) },
        FurnitureTemplate("comoda", "Cómoda", CAJ, "Cómoda ancha de 4 cajones grandes.", "tc_1_16",
            cabinetParams(1000.0, 480.0, 900.0, 120.0, 4, 180.0, 0), drawerTips + "Para que se vean dos columnas, pon dos frentes por cajón o una división al centro.") { cabinet(it, CabinetSpec()) },
        FurnitureTemplate("buro_cajon", "Buró con cajón", CAJ, "Buró con un cajón arriba y repisa abierta abajo.", "tc_1_18",
            cabinetParams(450.0, 400.0, 560.0, 120.0, 1, 150.0, 0, 20.0), drawerTips) { cabinet(it, CabinetSpec()) },
        FurnitureTemplate("archivero", "Archivero", CAJ, "Archivero de 3 cajones altos para carpetas colgantes.", "ptr_1_14",
            cabinetParams(470.0, 600.0, 1050.0, 50.0, 3, 300.0, 0, 15.0),
            listOf("Para folders colgantes tamaño carta el hueco interior debe medir 31–32 cm de ancho.", "Usa correderas de extensión total y de 45 kg por par.")) { cabinet(it, CabinetSpec()) },
        FurnitureTemplate("gabinete_cocina", "Gabinete de cocina", CAJ, "Gabinete bajo con un cajón y dos puertas abatibles.", "ptr_1_14",
            cabinetParams(800.0, 580.0, 870.0, 100.0, 1, 150.0, 1, 30.0, 20.0), drawerTips + doorTips) { cabinet(it, CabinetSpec(doors = Doors.HINGED, topMaterial = "Piedra")) },
        FurnitureTemplate("alacena_corrediza", "Alacena de puertas corredizas", CAJ, "Alacena alta con repisas y dos puertas que corren sobre riel.", "tc_1_18",
            cabinetParams(1000.0, 400.0, 1800.0, 80.0, 0, 150.0, 4, 18.0),
            listOf("Las puertas corredizas no necesitan espacio para abrir: ideales en pasillos.", "Ancla la alacena a la pared.")) { cabinet(it, CabinetSpec(doors = Doors.SLIDING)) },
        FurnitureTemplate("locker", "Locker", CAJ, "Locker de una puerta con repisa arriba.", "tc_1_18",
            cabinetParams(400.0, 450.0, 1800.0, 60.0, 0, 150.0, 1, 0.0),
            listOf("Haz ranuras de ventilación en la puerta si guardarás ropa deportiva.", "Pon un pasador para candado.")) { cabinet(it, CabinetSpec(doors = Doors.HINGED)) },
        FurnitureTemplate("vitrina", "Vitrina", CAJ, "Vitrina con puertas de vidrio y repisas, para exhibir.", "tc_34_18",
            cabinetParams(800.0, 350.0, 1600.0, 120.0, 0, 150.0, 3, 15.0),
            listOf("Usa vidrio templado de 6 mm en puertas.", "Bisagras de pinza para vidrio: no hay que barrenarlo.")) { cabinet(it, CabinetSpec(doors = Doors.HINGED, glass = true)) },
        FurnitureTemplate("credenza", "Credenza corrediza", CAJ, "Mueble bajo largo con puertas corredizas, para sala o comedor.", "tc_1_18",
            cabinetParams(1600.0, 420.0, 700.0, 180.0, 0, 150.0, 1, 25.0), listOf("Altura cómoda para servir: 70–80 cm.")) { cabinet(it, CabinetSpec(doors = Doors.SLIDING)) },
        FurnitureTemplate("mueble_bano_puertas", "Mueble de baño con puertas", CAJ, "Base de lavabo cerrada con dos puertas y repisa.", "tc_1_16",
            cabinetParams(720.0, 460.0, 850.0, 150.0, 0, 150.0, 1, 25.0), doorTips + "Sella todo contra humedad; deja el fondo abierto para la tubería.") { cabinet(it, CabinetSpec(doors = Doors.HINGED)) },
        FurnitureTemplate("banco_trabajo_cajones", "Banco de trabajo con cajones", CAJ, "Banco de taller robusto con tres cajones para herramienta.", "ptr_112_14",
            cabinetParams(1500.0, 650.0, 900.0, 150.0, 3, 130.0, 1, 40.0), drawerTips + "Correderas de uso pesado (45–70 kg) para herramienta.") { cabinet(it, CabinetSpec(topMaterial = "Madera")) },
        FurnitureTemplate("carro_herramientas", "Carro de herramientas", CAJ, "Gabinete con 5 cajones, rodajas y manija lateral.", "ptr_1_14",
            cabinetParams(700.0, 450.0, 950.0, 0.0, 5, 120.0, 0, 3.0), drawerTips + wheelTips) { cabinet(it, CabinetSpec(wheels = true, handle = true, topMaterial = "Placa de acero", drawerMaterial = "Lámina")) },
        FurnitureTemplate("isla_movil", "Isla de cocina con ruedas", CAJ, "Isla con cajón, repisas y cubierta volada; se mueve con rodajas con freno.", "ptr_1_14",
            cabinetParams(1000.0, 550.0, 900.0, 0.0, 1, 150.0, 1, 30.0, 150.0), drawerTips + wheelTips) { cabinet(it, CabinetSpec(wheels = true)) },
        FurnitureTemplate("gabinete_colgante", "Gabinete colgante", CAJ, "Gabinete para colgar en la pared con dos puertas.", "tc_1_18",
            cabinetParams(800.0, 320.0, 600.0, 0.0, 0, 150.0, 1, 0.0), doorTips + "Cuélgalo de un riel francés o de taquetes a la pared con al menos 4 puntos.") { cabinet(it, CabinetSpec(doors = Doors.HINGED)) },
        FurnitureTemplate("mueble_tv_cajones", "Mueble de TV con cajón", CAJ, "Mueble bajo con un cajón ancho para controles y cables, y repisa abierta.", "tc_1_18",
            cabinetParams(1600.0, 420.0, 520.0, 150.0, 1, 150.0, 0, 25.0), drawerTips) { cabinet(it, CabinetSpec()) },
        FurnitureTemplate("zapatera_puertas", "Zapatera con puertas", CAJ, "Zapatera cerrada con puertas y tres repisas.", "tc_1_18",
            cabinetParams(800.0, 350.0, 1000.0, 100.0, 0, 150.0, 3, 25.0), doorTips) { cabinet(it, CabinetSpec(doors = Doors.HINGED)) },

        // ---------------- Con ruedas ----------------
        FurnitureTemplate("carrito_servicio", "Carrito de servicio", RUE, "Carrito de dos niveles con manija, para cocina o terraza.", "tc_1_18",
            cartParams(750.0, 450.0, 850.0, 2, true, true), wheelTips) { cart(it) },
        FurnitureTemplate("carrito_bar", "Carrito de bar", RUE, "Carrito de tres niveles con borde para botellas.", "tc_34_18",
            cartParams(700.0, 400.0, 850.0, 3, true, true), wheelTips + "Usa vidrio templado o madera sellada en los niveles.") { cart(it) },
        FurnitureTemplate("carrito_plantas", "Carrito para plantas", RUE, "Plataforma baja con ruedas para mover macetas grandes.", "tc_1_18",
            cartParams(450.0, 450.0, 180.0, 1, false, false), listOf("Rodajas de hule para no rayar el piso.")) { cart(it) },
        FurnitureTemplate("carrito_soldadora", "Carrito para soldadora", RUE, "Carrito de dos niveles con plataforma y seguro para tanque de gas.", "ptr_1_14",
            cartParams(600.0, 450.0, 850.0, 2, true, false, true),
            listOf("El tanque siempre amarrado con cadena: si se cae puede romper la válvula.", "Deja la plataforma del tanque a ras de piso para subirlo fácil.")) { b ->
            cart(b) { bb, l, w, _ ->
                val s = bb.s
                bb.bar("Plataforma tanque izq.", Axis.Y, 0.0, w, WHEEL_H, 250.0)
                bb.bar("Plataforma tanque der.", Axis.Y, l - s, w, WHEEL_H, 250.0)
                bb.bar("Plataforma tanque fondo", Axis.X, s, w + 250 - s, WHEEL_H, l - 2 * s)
                bb.panel("Placa para tanque", "Placa de acero", 0.0, w, WHEEL_H + s, l, 250.0, 4.0)
                bb.bar("Barra de seguro del tanque", Axis.X, 0.0, w, 750.0, l)
                bb.hw(HardwareType.PASADOR, "Cadena del tanque", l / 2 - 20, w + s, 740.0, 40.0, 20.0, 20.0)
            }
        },
        FurnitureTemplate("carrito_taller", "Carrito multiusos de taller", RUE, "Carrito de tres niveles de lámina con borde, para piezas y herramienta.", "ptr_1_14",
            cartParams(800.0, 500.0, 900.0, 3, true, true, true), wheelTips) { cart(it) },
        FurnitureTemplate("base_movil", "Base móvil para máquina", RUE, "Bastidor bajo con rodajas con freno para mover una herramienta pesada.", "ptr_112_14",
            cartParams(700.0, 500.0, 160.0, 1, false, false, true), listOf("Mide la base de tu máquina y deja 2 cm por lado.", "Las cuatro rodajas con freno si la máquina vibra.")) { cart(it) },
        FurnitureTemplate("carrito_lena", "Carrito para leña", RUE, "Carrito con niveles abiertos y borde alto para leña o garrafas.", "ptr_1_14",
            cartParams(700.0, 450.0, 800.0, 2, true, true), listOf("Deja los niveles abiertos (sin tabla) si la leña está húmeda.")) { cart(it) },
        FurnitureTemplate("carrito_garrafones", "Carrito para garrafones", RUE, "Carrito bajo para mover dos garrafones de 20 L.", "ptr_1_14",
            cartParams(700.0, 360.0, 200.0, 1, true, true), listOf("Cada garrafón pesa 20 kg: usa rodajas de 3\" de 50 kg cada una.")) { cart(it) },

        // ---------------- Altura ajustable ----------------
        FurnitureTemplate("escritorio_ajustable", "Escritorio de altura ajustable", ALT, "Escritorio para trabajar sentado o de pie: columnas telescópicas con perilla.", "ptr_2_14",
            liftParams(1200.0, 650.0, 700.0, 1150.0, 25.0),
            listOf("De pie, la cubierta va a la altura de tus codos (~100–115 cm para 1.70 m de estatura).", "Barrena el tubo interior cada 5 cm y usa la perilla o un pasador.")) { liftTable(it, "Cubierta") },
        FurnitureTemplate("mesa_dibujo", "Mesa de dibujo elevable", ALT, "Mesa de trabajo con altura ajustable para dibujar, cortar tela o planos.", "ptr_112_14",
            liftParams(1000.0, 700.0, 750.0, 1050.0, 18.0), listOf("Para cortar tela o planos conviene una cubierta de MDF de 18 mm muy lisa.")) { liftTable(it, "Tablero", "MDF") },
        FurnitureTemplate("banco_trabajo_ajustable", "Banco de trabajo ajustable", ALT, "Banco de taller que sube y baja según el trabajo.", "ptr_2_11",
            liftParams(1400.0, 700.0, 800.0, 1050.0, 40.0), listOf("Con columnas de PTR 2\" cal 11 y tubo interior de 1½\" aguanta trabajo pesado.")) { liftTable(it, "Cubierta") },
        FurnitureTemplate("mesa_centro_elevable", "Mesa de centro elevable", ALT, "Mesa de sala que sube para comer o trabajar en el sillón.", "ptr_1_14",
            liftParams(1000.0, 550.0, 420.0, 650.0, 25.0), listOf("Para comer en el sillón la mesa debe subir a 60–65 cm.")) { liftTable(it, "Cubierta") },
        FurnitureTemplate("soporte_laptop", "Soporte de laptop ajustable", ALT, "Soporte que va sobre el escritorio para subir la pantalla.", "tc_1_18",
            liftParams(500.0, 300.0, 120.0, 250.0, 12.0), listOf("La parte de arriba de la pantalla debe quedar a la altura de tus ojos.")) { liftTable(it, "Charola", "MDF") },
        FurnitureTemplate("soporte_tv", "Soporte de TV con altura ajustable", ALT, "Mueble con placa para TV que sube y baja.", "ptr_112_14",
            liftParams(900.0, 450.0, 600.0, 1000.0, 6.0), listOf("Atornilla la TV con soporte VESA a la placa y revisa el peso que aguanta.")) { liftTable(it, "Placa para TV", "Placa de acero") },
        FurnitureTemplate("banco_ajustable", "Banco de altura ajustable", ALT, "Banco con asiento que sube y baja con pasador.", "ptr_1_14",
            liftParams(380.0, 380.0, 450.0, 750.0, 25.0), listOf("Pon un pasador de resorte además de la perilla para que no baje de golpe.")) { liftTable(it, "Asiento") },

        // ---------------- Abatibles y plegables ----------------
        FurnitureTemplate("mesa_abatible", "Mesa abatible de pared", ABA, "Mesa que se dobla contra la pared con ménsulas plegables.", "tc_1_18",
            foldWallParams(900.0, 600.0, 750.0, 25.0),
            listOf("Atornilla el riel a la pared con taquetes de 3/8\" cada 30 cm.", "Las ménsulas plegables tienen seguro: revisa que trabe antes de cargar la mesa.")) { foldWall(it, "Cubierta") },
        FurnitureTemplate("escritorio_abatible", "Escritorio abatible", ABA, "Escritorio de pared que se cierra cuando no lo usas.", "tc_1_18",
            foldWallParams(1000.0, 500.0, 750.0, 25.0), listOf("Deja los contactos por arriba del escritorio para que no estorben al cerrar.")) { foldWall(it, "Cubierta") },
        FurnitureTemplate("repisa_abatible", "Repisa abatible", ABA, "Repisa de pared que se dobla hacia abajo.", "tc_34_18",
            foldWallParams(800.0, 300.0, 1100.0, 18.0), listOf("Ideal en pasillos o lavandería donde casi no hay espacio.")) { foldWall(it, "Repisa") },
        FurnitureTemplate("barra_abatible", "Barra abatible para balcón", ABA, "Barra alta que se dobla contra la pared o el barandal.", "tc_1_16",
            foldWallParams(1200.0, 350.0, 1050.0, 25.0), listOf("En exterior usa madera tratada o placa con pintura para intemperie.")) { foldWall(it, "Cubierta") },
        FurnitureTemplate("mesa_lavanderia", "Mesa abatible de lavandería", ABA, "Mesa para doblar ropa que se cierra sobre la pared.", "tc_1_18",
            foldWallParams(1000.0, 550.0, 900.0, 18.0), listOf("Altura para doblar ropa de pie: 85–95 cm.")) { foldWall(it, "Cubierta", "MDF") },
        FurnitureTemplate("tendedero_pared", "Tendedero de pared abatible", ABA, "Marco con varillas que se abre para tender y se cierra contra la pared.", "tc_34_18",
            foldWallParams(1000.0, 500.0, 1500.0, 0.0, listOf(n("varillas", "Varillas", 5, 2, 10))),
            listOf("Usa pintura epóxica o acero inoxidable: va a estar mojado.")) { b -> foldWall(b, "Tablero", rods = b.v("varillas").roundToInt()) },
        FurnitureTemplate("cama_abatible", "Cama abatible (Murphy)", ABA, "Cama que se levanta contra la pared con pistones y patas plegables.", "ptr_112_14",
            listOf(
                p("colchonL", "Largo del colchón", 1900.0, 1800.0, 2100.0),
                p("colchonA", "Ancho del colchón", 1350.0, 900.0, 1600.0),
                p("altura", "Altura de la base abierta", 300.0, 200.0, 450.0),
                openSwitch("Abierta (bajada)", true),
            ),
            listOf(
                "Los pistones deben equilibrar el peso de la base más el colchón: pide la fuerza correcta al comprarlos.",
                "Ancla los postes a la pared con taquetes químicos: la cama ejerce mucha palanca.",
                "Es un mecanismo con carga: si es tu primer proyecto con pistones, pide consejo a alguien con experiencia.",
            ),
        ) { b ->
            val s = b.s
            val l = b.v("colchonL") + 2 * s
            val w = b.v("colchonA") + 2 * s
            val zf = b.v("altura") - s
            val open = b.on("abierto")
            val hp = l + 150
            b.bar("Poste de pared izq.", Axis.Z, -s, 0.0, 0.0, hp)
            b.bar("Poste de pared der.", Axis.Z, w, 0.0, 0.0, hp)
            b.bar("Cabezal superior", Axis.X, -s, 0.0, hp, w + 2 * s)
            if (open) {
                b.bar("Base cabecera", Axis.X, 0.0, 0.0, zf, w)
                b.bar("Base pies", Axis.X, 0.0, l - s, zf, w)
                b.bar("Base lado izq.", Axis.Y, 0.0, s, zf, l - 2 * s)
                b.bar("Base lado der.", Axis.Y, w - s, s, zf, l - 2 * s)
                b.bar("Pata plegable izq.", Axis.Z, 0.0, l - s, 0.0, zf)
                b.bar("Pata plegable der.", Axis.Z, w - s, l - s, 0.0, zf)
                b.panel("Base de triplay", "Triplay", 0.0, 0.0, zf + s, w, l, 15.0)
                b.hw(HardwareType.PISTON, "Pistón izq.", -s - 25, 30.0, zf - 40, 25.0, 450.0, 25.0)
                b.hw(HardwareType.PISTON, "Pistón der.", w + s, 30.0, zf - 40, 25.0, 450.0, 25.0)
            } else {
                val z0 = 50.0
                b.bar("Base cabecera", Axis.X, 0.0, 0.0, z0, w)
                b.bar("Base pies", Axis.X, 0.0, 0.0, z0 + l - s, w)
                b.bar("Base lado izq.", Axis.Z, 0.0, 0.0, z0 + s, l - 2 * s)
                b.bar("Base lado der.", Axis.Z, w - s, 0.0, z0 + s, l - 2 * s)
                b.bar("Pata plegable izq.", Axis.Z, 0.0, s, z0 + l - s - zf, zf)
                b.bar("Pata plegable der.", Axis.Z, w - s, s, z0 + l - s - zf, zf)
                b.panel("Base de triplay", "Triplay", 0.0, s, z0, w, 15.0, l)
                b.hw(HardwareType.PISTON, "Pistón izq.", -s - 25, 30.0, z0 + 100, 25.0, 25.0, 450.0)
                b.hw(HardwareType.PISTON, "Pistón der.", w + s, 30.0, z0 + 100, 25.0, 25.0, 450.0)
            }
            b.hw(HardwareType.PERNO, "Pivote izq.", -s - 30, 0.0, 40.0, 30.0, 30.0, 30.0)
            b.hw(HardwareType.PERNO, "Pivote der.", w + s, 0.0, 40.0, 30.0, 30.0, 30.0)
        },
        FurnitureTemplate("mesa_plegable", "Mesa plegable", ABA, "Mesa con patas que se doblan bajo la cubierta, para guardar o llevar.", "tc_1_16",
            foldLegParams(1200.0, 600.0, 740.0, 18.0),
            listOf("Pon tope y pasador en cada pata para que no se cierre con el peso.", "Usa tornillo con tuerca de seguridad (con nylon) en los pernos.")) { foldLegs(it, "Cubierta") },
        FurnitureTemplate("banca_plegable", "Banca plegable", ABA, "Banca de patas abatibles, ligera para fiestas o campamento.", "tc_1_16",
            foldLegParams(1200.0, 300.0, 450.0, 25.0), listOf("Una banca de 1.20 m aguanta a 3 personas con tubular cal 16.")) { foldLegs(it, "Asiento") },

        // ---------------- Extensibles y corredizos ----------------
        FurnitureTemplate("mesa_extensible", "Mesa extensible", EXT, "Mesa de comedor que se abre al centro y recibe una hoja extra.", "ptr_112_14",
            listOf(p("largo", "Largo cerrada", 1400.0, 800.0, 2200.0), p("ancho", "Fondo", 900.0, 600.0, 1100.0),
                p("alto", "Alto", 760.0, 700.0, 800.0), p("cubierta", "Grosor de cubierta", 30.0, 15.0, 45.0),
                p("extension", "Largo de la hoja extra", 500.0, 200.0, 800.0), motion("Extender")),
            listOf("Las correderas de mesa extensible son especiales (sincronizadas); búscalas por el largo de la mesa.", "Guarda la hoja extra debajo de la cubierta con dos ménsulas.")) { extendTable(it) },
        FurnitureTemplate("mesa_centro_extensible", "Mesa de centro extensible", EXT, "Mesa de sala que se alarga cuando llegan visitas.", "ptr_1_14",
            listOf(p("largo", "Largo cerrada", 1000.0, 600.0, 1600.0), p("ancho", "Fondo", 550.0, 400.0, 800.0),
                p("alto", "Alto", 420.0, 350.0, 550.0), p("cubierta", "Grosor de cubierta", 25.0, 15.0, 40.0),
                p("extension", "Largo de la hoja extra", 400.0, 200.0, 600.0), motion("Extender")),
            listOf("Una mesa de centro extensible sirve de comedor chico si la subes a 60 cm.")) { extendTable(it) },
        FurnitureTemplate("escritorio_extension", "Escritorio extensible", EXT, "Escritorio que se abre para tener más superficie de trabajo.", "ptr_1_14",
            listOf(p("largo", "Largo cerrado", 1100.0, 700.0, 1800.0), p("ancho", "Fondo", 600.0, 450.0, 800.0),
                p("alto", "Alto", 750.0, 700.0, 800.0), p("cubierta", "Grosor de cubierta", 25.0, 15.0, 40.0),
                p("extension", "Largo de la hoja extra", 400.0, 200.0, 700.0), motion("Extender")),
            listOf("Si trabajas con monitor, deja fija la mitad donde va la pantalla.")) { extendTable(it) },
        FurnitureTemplate("puerta_granero", "Puerta de granero", EXT, "Puerta corrediza colgada de un riel superior.", "tc_1_16",
            listOf(p("ancho", "Ancho de la puerta", 900.0, 600.0, 1400.0, "El hueco + 5 cm por lado"), p("alto", "Alto de la puerta", 2100.0, 1800.0, 2500.0), motion("Abrir puerta")),
            listOf("El riel debe medir el doble del ancho de la puerta.", "Pon una guía de piso para que la puerta no se columpie.")) { slidingPanel(it, barrotes = false) },
        FurnitureTemplate("porton_corredizo", "Portón corredizo pequeño", EXT, "Portón de barrotes que corre sobre riel de piso con guía arriba.", "ptr_1_14",
            listOf(p("ancho", "Ancho", 1500.0, 800.0, 3500.0), p("alto", "Alto", 1500.0, 900.0, 2400.0),
                n("barrotes", "Barrotes", 10, 3, 30), motion("Abrir portón")),
            listOf("Deja libre a un lado el mismo largo del portón para que corra.", "Pon topes al final del riel y una guía superior con rodillos en el poste para que no se caiga.", "Un portón grande pesa mucho: usa ruedas de riel con balero de buena carga.")) { slidingPanel(it, barrotes = true) },
        FurnitureTemplate("biombo_ruedas", "Biombo con ruedas", EXT, "Separador de ambientes de tres hojas unidas por bisagras, sobre rodajas.", "tc_34_18",
            listOf(p("ancho", "Ancho de cada hoja", 500.0, 300.0, 800.0), p("alto", "Alto", 1700.0, 1000.0, 2000.0), n("hojas", "Hojas", 3, 2, 5)),
            listOf("Rellena las hojas con tela tensada, triplay calado o lámina perforada.")) { b ->
            val s = b.s
            val wd = b.v("ancho"); val h = b.v("alto")
            val nh = b.v("hojas").roundToInt().coerceAtLeast(1)
            for (i in 0 until nh) {
                val x = i * wd
                b.vRing("Hoja ${i + 1}", x, 0.0, WHEEL_H, wd, h - WHEEL_H, mids = 1)
                b.panel("Relleno hoja ${i + 1}", "Tela", x + s, s, WHEEL_H + s, wd - 2 * s, 6.0, h - WHEEL_H - 2 * s)
                b.hw(HardwareType.RODAJA, "Rodaja hoja ${i + 1}", x + wd / 2 - 30, s / 2 - 30, 0.0, 60.0, 60.0, WHEEL_H)
                if (i > 0) {
                    b.hw(HardwareType.BISAGRA, "Bisagra ${i}a", x - 8, -10.0, WHEEL_H + 200, 16.0, s + 20, 50.0)
                    b.hw(HardwareType.BISAGRA, "Bisagra ${i}b", x - 8, -10.0, h - 250, 16.0, s + 20, 50.0)
                }
            }
        },

        // ---------------- Camas y baúles ----------------
        FurnitureTemplate("cama_nido", "Cama nido", CAM, "Cama individual con una segunda cama abajo que sale sobre rodajas.", "ptr_1_14",
            listOf(p("colchonL", "Largo del colchón", 1900.0, 1800.0, 2100.0), p("colchonA", "Ancho del colchón", 1000.0, 800.0, 1200.0),
                p("alto", "Altura de la cama de arriba", 450.0, 380.0, 600.0), motion("Sacar cama de abajo")),
            listOf("El colchón de abajo debe ser 5–8 cm más delgado para que quepa.", "Rodajas con freno en la cama de abajo para que no se corra.")) { b ->
            val s = b.s
            val l = b.v("colchonL") + 2 * s
            val w = b.v("colchonA") + 2 * s
            val h = b.v("alto")
            b.legs(0.0, 0.0, l, w, 0.0, h - s)
            b.ring(0.0, 0.0, l, w, h - s, "Cama arriba")
            for (i in 1..4) b.bar("Travesaño ${i}", Axis.Y, s + (l - 3 * s) * i / 5, s, h - s, w - 2 * s)
            b.panel("Colchón de arriba", "Tela", s, s, h, l - 2 * s, w - 2 * s, 180.0)
            val out = b.open01() * (w - s)
            val lt = l - 2 * s - 20
            val wt = w - 2 * s - 20
            val ox = s + 10; val oy = s + 10 - out
            b.ring(ox, oy, lt, wt, WHEEL_H, "Cama abajo")
            b.wheels(ox, oy, lt, wt)
            b.panel("Colchón de abajo", "Tela", ox + s, oy + s, WHEEL_H + s, lt - 2 * s, wt - 2 * s, 120.0)
        },
        FurnitureTemplate("base_cama_cajones", "Base de cama con cajones", CAM, "Base tipo plataforma con dos cajones grandes a un lado.", "ptr_1_14",
            listOf(p("colchonL", "Largo del colchón", 1900.0, 1800.0, 2100.0), p("colchonA", "Ancho del colchón", 1350.0, 900.0, 2000.0),
                p("alto", "Altura de la base", 400.0, 300.0, 550.0), motion("Abrir cajones")),
            drawerTips) { b ->
            val s = b.s
            val l = b.v("colchonL") + 2 * s
            val w = b.v("colchonA") + 2 * s
            val h = b.v("alto")
            b.legs(0.0, 0.0, l, w, 0.0, h - s)
            b.ring(0.0, 0.0, l, w, h - s, "Marco")
            val xm = (l - s) / 2
            b.bar("Pata central frente", Axis.Z, xm, 0.0, 0.0, h - s)
            b.bar("Pata central atrás", Axis.Z, xm, w - s, 0.0, h - s)
            b.bar("Viga central", Axis.Y, xm, s, h - s, w - 2 * s)
            b.panel("Triplay de apoyo", "Triplay", 0.0, 0.0, h, l, w, 15.0)
            val depth = min(w * 0.55, 700.0)
            val out = b.open01() * depth * 0.8
            b.drawer("Cajón izq.", s, xm, 0.0, depth, 30.0, h - s - 60, out)
            b.drawer("Cajón der.", xm + s, l - s, 0.0, depth, 30.0, h - s - 60, out)
        },
        FurnitureTemplate("banca_cajon", "Banca con cajón", CAM, "Banca de entrada o pie de cama con un cajón bajo el asiento.", "tc_1_16",
            listOf(p("largo", "Largo", 1100.0, 600.0, 1800.0), p("ancho", "Fondo", 400.0, 300.0, 550.0),
                p("alto", "Alto", 460.0, 380.0, 550.0), motion("Abrir cajón")), drawerTips) { b ->
            val s = b.s
            val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
            b.legs(0.0, 0.0, l, w, 0.0, h - 30)
            b.ringBetweenLegs(0.0, 0.0, l, w, h - 30 - s, "Marco asiento")
            b.ringBetweenLegs(0.0, 0.0, l, w, 60.0, "Marco bajo")
            b.panel("Asiento", "Madera", 0.0, 0.0, h - 30, l, w, 30.0)
            b.drawer("Cajón", s, l - s, 0.0, w - 2 * s, 60.0 + s, h - 30 - s - 60 - s, b.open01() * (w - 2 * s) * 0.8)
        },
        FurnitureTemplate("baul_tapa", "Baúl con tapa y pistones", CAM, "Baúl de marco con tableros y tapa que se sostiene sola con pistones.", "tc_1_16",
            listOf(p("largo", "Largo", 900.0, 500.0, 1600.0), p("ancho", "Fondo", 450.0, 300.0, 700.0),
                p("alto", "Alto", 480.0, 300.0, 700.0), openSwitch("Tapa abierta", false)),
            listOf("Los pistones de tapa evitan que se cierre de golpe en los dedos: muy recomendable si hay niños.")) { b ->
            val s = b.s
            val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
            val open = b.on("abierto")
            b.legs(0.0, 0.0, l, w, 0.0, h - s)
            b.ringBetweenLegs(0.0, 0.0, l, w, h - 2 * s, "Marco boca")
            b.ringBetweenLegs(0.0, 0.0, l, w, 40.0, "Marco piso")
            b.lidRing("Tapa", 0.0, 0.0, l, w, h - s, open)
            b.panel("Piso", "Triplay", s, s, 40.0 + s, l - 2 * s, w - 2 * s, 12.0)
            b.panel("Frente", "Madera", s, -12.0, 40.0, l - 2 * s, 12.0, h - 2 * s - 40)
            b.panel("Atrás", "Madera", s, w, 40.0, l - 2 * s, 12.0, h - 2 * s - 40)
            if (open) b.panel("Tablero de tapa", "Madera", 0.0, w, h - s, l, 15.0, w)
            else b.panel("Tablero de tapa", "Madera", 0.0, 0.0, h, l, w, 15.0)
            b.hw(HardwareType.PISTON, "Pistón izq.", s + 5, w - 200, h - 250, 25.0, 25.0, 220.0)
            b.hw(HardwareType.PISTON, "Pistón der.", l - s - 30, w - 200, h - 250, 25.0, 25.0, 220.0)
            b.hw(HardwareType.BISAGRA, "Bisagra 1", l * 0.25, w - 8, h - 20, 60.0, 16.0, 30.0)
            b.hw(HardwareType.BISAGRA, "Bisagra 2", l * 0.75 - 60, w - 8, h - 20, 60.0, 16.0, 30.0)
        },
        FurnitureTemplate("cama_canape", "Cama con canapé abatible", CAM, "Base de cama que se levanta con pistones para guardar cosas debajo.", "ptr_1_14",
            listOf(p("colchonL", "Largo del colchón", 1900.0, 1800.0, 2100.0), p("colchonA", "Ancho del colchón", 1350.0, 900.0, 2000.0),
                p("alto", "Altura", 350.0, 280.0, 450.0), openSwitch("Plataforma levantada", false)),
            listOf("Elige pistones según el peso de colchón + plataforma (suelen venir de 800–1500 N).", "Pon un seguro para que no se abra al sentarte en la orilla.")) { b ->
            val s = b.s
            val l = b.v("colchonA") + 2 * s   // a lo largo del eje X va el ancho de la cama
            val w = b.v("colchonL") + 2 * s
            val h = b.v("alto")
            val open = b.on("abierto")
            b.legs(0.0, 0.0, l, w, 0.0, h - 2 * s)
            b.ringBetweenLegs(0.0, 0.0, l, w, h - 3 * s, "Caja")
            b.ringBetweenLegs(0.0, 0.0, l, w, 30.0, "Piso de la caja")
            b.lidRing("Plataforma", 0.0, 0.0, l, w, h - 2 * s, open)
            b.panel("Piso de guardado", "Triplay", s, s, 30.0 + s, l - 2 * s, w - 2 * s, 12.0)
            if (open) b.panel("Tabla de plataforma", "Triplay", 0.0, w, h - 2 * s, l, 15.0, w)
            else b.panel("Tabla de plataforma", "Triplay", 0.0, 0.0, h - s, l, w, 15.0)
            b.hw(HardwareType.PISTON, "Pistón izq.", s + 5, w - 500, h - 260, 25.0, 25.0, 230.0)
            b.hw(HardwareType.PISTON, "Pistón der.", l - s - 30, w - 500, h - 260, 25.0, 25.0, 230.0)
            b.hw(HardwareType.PASADOR, "Seguro", l / 2 - 20, -20.0, h - 3 * s, 40.0, 20.0, 20.0)
        },

        // ---------------- Giratorios ----------------
        FurnitureTemplate("mesa_giratoria", "Mesa con centro giratorio", GIR, "Mesa de comedor con charola giratoria al centro para compartir.", "ptr_112_14",
            tableParams(1200.0, 1200.0, 760.0, 30.0, 40.0, false, 150.0, false),
            listOf("Una charola giratoria de 60 cm va bien en mesas de 1.20 m.", "Elige un rodamiento lazy susan de bolas de 30 cm o más.")) { b ->
            tableLike(b, "Madera", "Cubierta")
            val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
            b.hw(HardwareType.GIRATORIO, "Base giratoria", l / 2 - 150, w / 2 - 150, h, 300.0, 300.0, 12.0)
            b.panel("Charola giratoria", "Madera", l / 2 - 300, w / 2 - 300, h + 12, 600.0, 600.0, 18.0)
        },
        FurnitureTemplate("banco_giratorio", "Banco giratorio", GIR, "Banco alto con asiento que gira sobre un rodamiento.", "tc_1_16",
            tableParams(380.0, 380.0, 650.0, 0.0, 0.0, true, 250.0, false), listOf("Usa un rodamiento giratorio de 15–20 cm con balines para que gire suave.")) { b ->
            tableLike(b, "Madera", "Asiento")
            val l = b.v("largo"); val w = b.v("ancho"); val h = b.v("alto")
            b.panel("Placa base", "Placa de acero", 0.0, 0.0, h, l, w, 4.0)
            b.hw(HardwareType.GIRATORIO, "Base giratoria", l / 2 - 90, w / 2 - 90, h + 4, 180.0, 180.0, 12.0)
            b.panel("Asiento giratorio", "Madera", -10.0, -10.0, h + 16, l + 20, w + 20, 30.0)
        },
        FurnitureTemplate("exhibidor_giratorio", "Exhibidor giratorio", GIR, "Torre de repisas que gira sobre una base en cruz, para tienda o casa.", "tc_34_18",
            listOf(p("lado", "Lado de la torre", 350.0, 250.0, 600.0), p("alto", "Alto", 1500.0, 800.0, 2000.0),
                n("niveles", "Niveles", 5, 2, 8), p("base", "Ancho de la base", 550.0, 400.0, 800.0)),
            listOf("La base en cruz debe ser al menos 1.5 veces el lado de la torre para que no se voltee.")) { b ->
            val s = b.s
            val a = b.v("lado"); val h = b.v("alto"); val base = b.v("base")
            val c = (base - s) / 2
            b.bar("Base larga", Axis.X, 0.0, c, 0.0, base)
            b.bar("Base corta frente", Axis.Y, c, 0.0, 0.0, c)
            b.bar("Base corta atrás", Axis.Y, c, c + s, 0.0, base - c - s)
            b.hw(HardwareType.GIRATORIO, "Base giratoria", base / 2 - 150, base / 2 - 150, s, 300.0, 300.0, 12.0)
            val ox = base / 2 - a / 2
            val zt = s + 12
            b.legs(ox, ox, a, a, zt, h - zt, "Poste")
            val nl = b.v("niveles").roundToInt().coerceAtLeast(2)
            for (i in 0 until nl) {
                val z = zt + (h - zt - s) * i / (nl - 1)
                b.ringBetweenLegs(ox, ox, a, a, z, "Nivel ${i + 1}")
                b.panel("Repisa ${i + 1}", "Madera", ox + s, ox, z + s, a - 2 * s, a, 12.0)
            }
        },
    )
}
