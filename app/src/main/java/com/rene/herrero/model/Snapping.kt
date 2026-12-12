package com.rene.herrero.model

data class Vec3(val x: Double, val y: Double, val z: Double)

/**
 * Imanes para colocar piezas: los puntos son las esquinas de las barras y tableros.
 * Una pieza nueva se pega con una de sus esquinas en el punto, del lado donde no atraviese nada.
 */
object Snapping {

    private fun r(v: Double) = Math.round(v * 10.0) / 10.0

    fun boxes(design: Design, profileOf: (String) -> Profile): List<Box> =
        design.members.map { it.box(profileOf(it.profileId)) } + design.panels.map { it.box } + design.hardware.map { it.box }

    /** Puntos imán sin repetir. Si no hay piezas, solo el origen. */
    fun points(design: Design, profileOf: (String) -> Profile): List<Vec3> {
        val set = LinkedHashSet<Vec3>()
        for (b in boxes(design, profileOf)) {
            for (i in 0 until 8) {
                set += Vec3(
                    r(if (i and 1 == 0) b.x0 else b.x1),
                    r(if (i and 2 == 0) b.y0 else b.y1),
                    r(if (i and 4 == 0) b.z0 else b.z1),
                )
            }
        }
        if (set.isEmpty()) set += Vec3(0.0, 0.0, 0.0)
        return set.toList()
    }

    /**
     * Las formas de poner una caja de [sx]×[sy]×[sz] con una esquina en [p], sin atravesar
     * otras piezas ni quedar bajo el piso. Primero las que quedan pegadas cara con cara a más piezas (el piso cuenta).
     */
    fun placements(p: Vec3, sx: Double, sy: Double, sz: Double, others: List<Box>): List<Box> {
        val out = ArrayList<Pair<Box, Int>>()
        for (i in 0 until 8) {
            val x0 = if (i and 1 == 0) p.x else p.x - sx
            val y0 = if (i and 2 == 0) p.y else p.y - sy
            val z0 = if (i and 4 == 0) p.z else p.z - sz
            if (z0 < -0.5) continue
            val b = Box(x0, y0, z0, x0 + sx, y0 + sy, z0 + sz)
            if (others.any { it.overlapsVolume(b) }) continue
            // Apoyarse en el piso cuenta como tocar otra pieza
            out += b to (others.count { it.facesTouch(b) } + if (z0 < 0.6) 1 else 0)
        }
        return out.sortedByDescending { it.second }.map { it.first }
    }

    /** Pieza nueva colocada en la caja elegida (la caja es la de la propia barra). */
    fun place(m: Member, b: Box): Member = m.copy(x = b.x0, y = b.y0, z = b.z0)
}
