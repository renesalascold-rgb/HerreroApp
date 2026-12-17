package com.rene.herrero.model

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/** El dibujo 3D pinta de atrás hacia adelante: ninguna pieza tapada debe quedar encima. */
class DepthSortTest {
    private fun away(yaw: Double, pitch: Double) = doubleArrayOf(sin(yaw) * cos(pitch), cos(yaw) * cos(pitch), -sin(pitch))

    /** Rectángulo en pantalla de una caja, con la misma proyección que PlanRenderer. */
    private fun rect(b: Box, yaw: Double, pitch: Double): FloatArray {
        val r = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        for (x in listOf(b.x0, b.x1)) for (y in listOf(b.y0, b.y1)) for (z in listOf(b.z0, b.z1)) {
            val u = (x * cos(yaw) - y * sin(yaw)).toFloat()
            val v = (-(z * cos(pitch) + (x * sin(yaw) + y * cos(yaw)) * sin(pitch))).toFloat()
            r[0] = minOf(r[0], u); r[1] = minOf(r[1], v); r[2] = maxOf(r[2], u); r[3] = maxOf(r[3], v)
        }
        return r
    }

    private fun order(boxes: List<Box>, yaw: Double, pitch: Double) =
        DepthSort.order(boxes, away(yaw, pitch), boxes.map { rect(it, yaw, pitch) }).toList()

    @Test
    fun railUnderTopIsPaintedFirst() {
        val top = Box(0.0, 0.0, 730.0, 1600.0, 900.0, 760.0)
        // Larguero del frente: su centro queda más cerca del observador que el de la cubierta
        val rail = Box(40.0, 40.0, 692.0, 1560.0, 78.0, 730.0)
        for (o in listOf(listOf(top, rail), listOf(rail, top))) {
            val r = order(o, -0.65, 0.5)
            assertTrue("La cubierta debe ir al final", o[r.last()] === top)
        }
    }

    @Test
    fun everyCuratedDesignRespectsWhatIsInFront() {
        val bad = mutableListOf<String>()
        for (t in Templates.all) {
            val p = ProfileCatalog.base.first { it.id == t.defaultProfileId }
            val g = t.generate(t.defaults(), p)
            val boxes = g.members.map { m -> m.box(ProfileCatalog.base.first { it.id == m.profileId }) } + g.panels.map { it.box }
            val yaw = -0.65; val pitch = 0.5
            val d = away(yaw, pitch)
            val rects = boxes.map { rect(it, yaw, pitch) }
            val pos = IntArray(boxes.size)
            DepthSort.order(boxes, d, rects).forEachIndexed { i, b -> pos[b] = i }
            var wrong = 0
            for (i in boxes.indices) for (j in i + 1 until boxes.size) {
                val a = rects[i]; val b = rects[j]
                if (a[2] <= b[0] || b[2] <= a[0] || a[3] <= b[1] || b[3] <= a[1]) continue
                if (boxes[i].overlapsVolume(boxes[j])) continue
                val c = DepthSort.compare(boxes[i], boxes[j], d)
                if ((c == 1 && pos[i] > pos[j]) || (c == -1 && pos[j] > pos[i])) wrong++
            }
            if (wrong > 0) bad += "${t.id} ($wrong)"
        }
        assertTrue("Muebles con piezas mal encimadas: $bad", bad.isEmpty())
    }
}
