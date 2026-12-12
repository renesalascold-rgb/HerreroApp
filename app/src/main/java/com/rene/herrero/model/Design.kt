package com.rene.herrero.model

import kotlin.math.max
import kotlin.math.min

/**
 * Sistema de coordenadas (mm):
 *  X = largo (de izquierda a derecha, visto de frente)
 *  Y = fondo (de frente hacia atrás)
 *  Z = alto (del piso hacia arriba)
 */
enum class Axis(val label: String) { X("Largo (X)"), Y("Fondo (Y)"), Z("Alto (Z)") }

data class Box(
    val x0: Double, val y0: Double, val z0: Double,
    val x1: Double, val y1: Double, val z1: Double,
) {
    val sx: Double get() = x1 - x0
    val sy: Double get() = y1 - y0
    val sz: Double get() = z1 - z0

    fun union(o: Box) = Box(min(x0, o.x0), min(y0, o.y0), min(z0, o.z0), max(x1, o.x1), max(y1, o.y1), max(z1, o.z1))

    /** true si las cajas se tocan o se enciman (con tolerancia en mm). */
    fun touches(o: Box, tol: Double = 0.6): Boolean =
        x0 <= o.x1 + tol && o.x0 <= x1 + tol &&
            y0 <= o.y1 + tol && o.y0 <= y1 + tol &&
            z0 <= o.z1 + tol && o.z0 <= z1 + tol

    /** true si las cajas se enciman (una atraviesa a la otra) más de [tol] mm en los tres ejes. */
    fun overlapsVolume(o: Box, tol: Double = 1.0): Boolean =
        min(x1, o.x1) - max(x0, o.x0) > tol &&
            min(y1, o.y1) - max(y0, o.y0) > tol &&
            min(z1, o.z1) - max(z0, o.z0) > tol

    /**
     * true si las cajas se tocan cara con cara (no solo por una arista o esquina):
     * se tocan en los tres ejes y se enciman más de 1 mm en al menos dos.
     */
    fun facesTouch(o: Box, tol: Double = 0.6): Boolean {
        if (!touches(o, tol)) return false
        val ox = min(x1, o.x1) - max(x0, o.x0)
        val oy = min(y1, o.y1) - max(y0, o.y0)
        val oz = min(z1, o.z1) - max(z0, o.z0)
        return listOf(ox, oy, oz).count { it > 1.0 } >= 2
    }
}

/**
 * Una barra de perfil alineada a un eje. (x, y, z) es la esquina mínima de la barra.
 * La sección ocupa los dos ejes perpendiculares en este orden:
 *  eje X → (Y, Z),  eje Y → (X, Z),  eje Z → (X, Y).
 * Si [rotated] es true se intercambian ancho y alto de la sección.
 * [cutA] y [cutB] son los ángulos de corte de cada punta (90 = recto, 45 = inglete).
 */
data class Member(
    val id: String,
    val name: String,
    val profileId: String,
    val axis: Axis,
    val x: Double,
    val y: Double,
    val z: Double,
    val length: Double,
    val rotated: Boolean = false,
    val cutA: Int = 90,
    val cutB: Int = 90,
) {
    fun box(p: Profile): Box {
        val w = if (rotated) p.sectionH else p.sectionW
        val h = if (rotated) p.sectionW else p.sectionH
        return when (axis) {
            Axis.X -> Box(x, y, z, x + length, y + w, z + h)
            Axis.Y -> Box(x, y, z, x + w, y + length, z + h)
            Axis.Z -> Box(x, y, z, x + w, y + h, z + length)
        }
    }
}

/** Tablero o cubierta (madera, vidrio, MDF, lámina…). Caja con esquina mínima y tamaños. */
data class Panel(
    val id: String,
    val name: String,
    val material: String,
    val x: Double,
    val y: Double,
    val z: Double,
    val sx: Double,
    val sy: Double,
    val sz: Double,
) {
    val box: Box get() = Box(x, y, z, x + sx, y + sy, z + sz)
}

data class Design(
    val id: String,
    val name: String,
    val members: List<Member> = emptyList(),
    val panels: List<Panel> = emptyList(),
    val templateId: String? = null,
    val templateProfileId: String? = null,
    val params: Map<String, Double> = emptyMap(),
    val notes: String = "",
    val updatedAt: Long = 0L,
) {
    fun bounds(profileOf: (String) -> Profile): Box? {
        var b: Box? = null
        for (m in members) {
            val mb = m.box(profileOf(m.profileId))
            b = b?.union(mb) ?: mb
        }
        for (p in panels) b = b?.union(p.box) ?: p.box
        return b
    }
}

private var idCounter = 0L

/** Id corto y único dentro de la sesión (suficiente para piezas de un diseño). */
fun newId(prefix: String): String {
    idCounter++
    return prefix + java.lang.Long.toString(System.nanoTime() % 1_000_000_000L, 36) + idCounter.toString(36)
}
