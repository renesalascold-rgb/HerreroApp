package com.rene.herrero.model

import kotlin.math.max
import kotlin.math.min

/**
 * Una parte visible de un herraje: una caja o un cilindro que llena la caja
 * (con su eje en [cylAxis]). Solo sirve para dibujar; las medidas de compra
 * siguen saliendo de la caja completa del herraje.
 */
class HwShape(val box: Box, val color: Long, val cylAxis: Axis? = null, val metal: Boolean = true)

object HardwareShapes {
    const val STEEL = 0xFFB9C1C8
    const val ZINC = 0xFFD9DEE2
    const val RUBBER = 0xFF2A2A2C
    const val RED = 0xFFD32F2F

    fun of(h: Hardware): List<HwShape> {
        val b = h.box
        return when (h.type) {
            HardwareType.RODAJA -> caster(b, brake = false)
            HardwareType.RODAJA_FRENO -> caster(b, brake = true)
            HardwareType.RUEDA_RIEL -> railWheel(b)
            HardwareType.GIRATORIO -> listOf(
                HwShape(Box(b.x0, b.y0, b.z0, b.x1, b.y1, b.z0 + b.sz * 0.45), STEEL, Axis.Z),
                HwShape(Box(b.x0 + b.sx * 0.06, b.y0 + b.sy * 0.06, b.z0 + b.sz * 0.45, b.x1 - b.sx * 0.06, b.y1 - b.sy * 0.06, b.z1), ZINC, Axis.Z),
            )
            HardwareType.NIVELADOR -> leveler(b)
            HardwareType.PERNO, HardwareType.PERILLA -> listOf(HwShape(b, h.type.color, longest(b)))
            HardwareType.PISTON -> piston(b)
            else -> listOf(HwShape(b, h.type.color))
        }
    }

    private fun longest(b: Box): Axis = when {
        b.sx >= b.sy && b.sx >= b.sz -> Axis.X
        b.sy >= b.sz -> Axis.Y
        else -> Axis.Z
    }

    /** Rodaja: placa, horquilla, rueda de hule con su maza y (si tiene) palanca de freno. */
    private fun caster(b: Box, brake: Boolean): List<HwShape> {
        val cx = (b.x0 + b.x1) / 2
        val cy = (b.y0 + b.y1) / 2
        val plateT = min(6.0, b.sz * 0.08)
        val r = min(b.sz * 0.36, min(b.sy, b.sx) * 0.5)
        val w = min(b.sx * 0.4, max(18.0, r * 0.7))
        val zc = b.z0 + r
        val forkTop = b.z1 - plateT
        val out = ArrayList<HwShape>()
        out += HwShape(Box(b.x0, b.y0, forkTop, b.x1, b.y1, b.z1), STEEL)
        // giro (cuello) entre placa y horquilla
        val neckZ = forkTop - min(10.0, (forkTop - zc) * 0.3)
        out += HwShape(Box(cx - w / 2 - 4, cy - r * 0.55, neckZ, cx + w / 2 + 4, cy + r * 0.55, forkTop), STEEL, Axis.Z)
        // horquilla: dos placas a los lados de la rueda
        out += HwShape(Box(cx - w / 2 - 4, cy - r * 0.45, zc - 3, cx - w / 2 - 1, cy + r * 0.45, neckZ), STEEL)
        out += HwShape(Box(cx + w / 2 + 1, cy - r * 0.45, zc - 3, cx + w / 2 + 4, cy + r * 0.45, neckZ), STEEL)
        // rueda y maza (cilindros con eje X)
        out += HwShape(Box(cx - w / 2, cy - r, b.z0, cx + w / 2, cy + r, b.z0 + 2 * r), RUBBER, Axis.X, metal = false)
        out += HwShape(Box(cx - w / 2 - 5, cy - r * 0.32, zc - r * 0.32, cx + w / 2 + 5, cy + r * 0.32, zc + r * 0.32), ZINC, Axis.X)
        if (brake) {
            out += HwShape(Box(cx - w / 2, cy - r * 1.05, zc + r * 0.55, cx + w / 2, cy - r * 0.6, zc + r * 0.55 + 8), RED, metal = false)
        }
        return out
    }

    /** Rueda de riel: rueda con eje Y bajo su carro. */
    private fun railWheel(b: Box): List<HwShape> {
        val r = min(b.sx, b.sz) * 0.42
        val cx = (b.x0 + b.x1) / 2
        val zc = b.z1 - r
        return listOf(
            HwShape(Box(b.x0, b.y0, b.z0, b.x1, b.y1, b.z0 + b.sz * 0.35), STEEL),
            HwShape(Box(cx - r, b.y0 + b.sy * 0.15, zc - r, cx + r, b.y1 - b.sy * 0.15, zc + r), RUBBER, Axis.Y, metal = false),
            HwShape(Box(cx - r * 0.3, b.y0, zc - r * 0.3, cx + r * 0.3, b.y1, zc + r * 0.3), ZINC, Axis.Y),
        )
    }

    /** Nivelador: base redonda de hule y espárrago roscado. */
    private fun leveler(b: Box): List<HwShape> {
        val cx = (b.x0 + b.x1) / 2; val cy = (b.y0 + b.y1) / 2
        val rr = min(b.sx, b.sy) * 0.16
        return listOf(
            HwShape(Box(b.x0, b.y0, b.z0, b.x1, b.y1, b.z0 + b.sz * 0.3), RUBBER, Axis.Z, metal = false),
            HwShape(Box(cx - rr, cy - rr, b.z0 + b.sz * 0.3, cx + rr, cy + rr, b.z1), ZINC, Axis.Z),
        )
    }

    /** Pistón: cuerpo grueso y vástago delgado, a lo largo de su lado más largo. */
    private fun piston(b: Box): List<HwShape> {
        val ax = longest(b)
        fun cut(f0: Double, f1: Double, k: Double): Box {
            val sx = b.sx; val sy = b.sy; val sz = b.sz
            val cx = (b.x0 + b.x1) / 2; val cy = (b.y0 + b.y1) / 2; val cz = (b.z0 + b.z1) / 2
            return when (ax) {
                Axis.X -> Box(b.x0 + sx * f0, cy - sy * k / 2, cz - sz * k / 2, b.x0 + sx * f1, cy + sy * k / 2, cz + sz * k / 2)
                Axis.Y -> Box(cx - sx * k / 2, b.y0 + sy * f0, cz - sz * k / 2, cx + sx * k / 2, b.y0 + sy * f1, cz + sz * k / 2)
                Axis.Z -> Box(cx - sx * k / 2, cy - sy * k / 2, b.z0 + sz * f0, cx + sx * k / 2, cy + sy * k / 2, b.z0 + sz * f1)
            }
        }
        return listOf(
            HwShape(cut(0.0, 0.58, 1.0), 0xFF37474F, ax),
            HwShape(cut(0.58, 1.0, 0.4), ZINC, ax),
        )
    }
}
