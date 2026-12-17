package com.rene.herrero.model

import kotlin.math.abs

/**
 * Orden de dibujo de cajas alineadas a los ejes: de la más lejana a la más cercana.
 *
 * Ordenar por la distancia al centro falla con piezas largas: un larguero que va debajo de la
 * cubierta puede quedar "más cerca" que ella y pintarse encima. Aquí se compara cada par: si un
 * plano las separa, la que está del lado del observador se dibuja después.
 */
object DepthSort {
    /** Piezas que se enciman menos que esto (mm) cuentan como separadas. */
    private const val TOL = 0.75

    private fun lo(b: Box, k: Int) = when (k) { 0 -> b.x0; 1 -> b.y0; else -> b.z0 }
    private fun hi(b: Box, k: Int) = when (k) { 0 -> b.x1; 1 -> b.y1; else -> b.z1 }
    private fun depth(b: Box, d: DoubleArray) =
        (b.x0 + b.x1) / 2 * d[0] + (b.y0 + b.y1) / 2 * d[1] + (b.z0 + b.z1) / 2 * d[2]

    /**
     * 1 si [a] se dibuja antes (está detrás), -1 si va antes [b], 0 si da igual.
     * [d] es la dirección en la que se aleja la vista.
     */
    fun compare(a: Box, b: Box, d: DoubleArray): Int {
        var r = 0
        for (k in 0..2) {
            val aLow = hi(a, k) <= lo(b, k) + TOL
            val bLow = hi(b, k) <= lo(a, k) + TOL
            if (aLow == bLow) continue
            // Separadas por un plano paralelo a la vista: en pantalla no se enciman
            if (abs(d[k]) < 1e-6) return 0
            val s = if ((d[k] > 0) == aLow) -1 else 1
            if (r == 0) r = s else if (r != s) return 0
        }
        if (r != 0) return r
        // Una dentro de otra (tubo telescópico, herraje): decide el centro
        val diff = depth(a, d) - depth(b, d)
        return if (diff > 0.5) 1 else if (diff < -0.5) -1 else 0
    }

    private fun apart(a: FloatArray, b: FloatArray) = a[2] <= b[0] || b[2] <= a[0] || a[3] <= b[1] || b[3] <= a[1]

    /**
     * Índices de [boxes] en orden de dibujo. [rects] es el rectángulo (x0, y0, x1, y1) que ocupa
     * cada caja en pantalla: las que no se enciman ahí no necesitan orden entre sí.
     */
    fun order(boxes: List<Box>, d: DoubleArray, rects: List<FloatArray>): IntArray {
        val n = boxes.size
        val before = Array(n) { BooleanArray(n) }
        val waiting = IntArray(n)
        for (i in 0 until n) for (j in i + 1 until n) {
            if (apart(rects[i], rects[j])) continue
            when (compare(boxes[i], boxes[j], d)) {
                1 -> { before[i][j] = true; waiting[j]++ }
                -1 -> { before[j][i] = true; waiting[i]++ }
            }
        }
        val depths = DoubleArray(n) { depth(boxes[it], d) }
        val done = BooleanArray(n)
        val out = IntArray(n)
        for (step in 0 until n) {
            var best = -1
            var loose = -1
            for (i in 0 until n) {
                if (done[i]) continue
                if (loose < 0 || depths[i] > depths[loose]) loose = i
                if (waiting[i] == 0 && (best < 0 || depths[i] > depths[best])) best = i
            }
            // Si hay un ciclo (raro), sale primero la más lejana
            val pick = if (best >= 0) best else loose
            done[pick] = true
            out[step] = pick
            for (j in 0 until n) if (before[pick][j]) waiting[j]--
        }
        return out
    }
}
