package com.rene.herrero.model

/** Densidades por material en kg/m³ (editables en Materiales). */
object Densities {
    val defaults: Map<String, Double> = linkedMapOf(
        "Madera" to 500.0,          // pino
        "Triplay" to 550.0,
        "MDF" to 750.0,
        "Vidrio" to 2500.0,
        "Placa de acero" to 7850.0,
        "Lámina" to 7850.0,
        "Piedra" to 2700.0,
        "Tela" to 35.0,             // colchón / espuma
    )

    fun of(material: String, custom: Map<String, Double> = emptyMap()): Double =
        custom[material] ?: defaults[material] ?: 600.0
}

/** Peso de una barra (kg). */
fun Member.weightKg(p: Profile): Double = length / 1000.0 * p.kgPerM

/** Solo la madera y el triplay tienen veta que respetar al cortar. */
fun hasGrain(material: String): Boolean = material == "Madera" || material == "Triplay"

/** Peso de un tablero (kg). */
fun Panel.weightKg(densities: Map<String, Double> = emptyMap()): Double =
    sx * sy * sz / 1e9 * Densities.of(material, densities)

/**
 * Orillas con cubrecanto de un tablero. Bits: 1 = largo 1, 2 = largo 2, 4 = ancho 1, 8 = ancho 2.
 * -1 = automático (MDF y triplay llevan las cuatro, lo demás ninguna).
 */
fun Panel.edgeMask(): Int = if (edges >= 0) edges else when (material) {
    "MDF", "Triplay" -> 15
    else -> 0
}

fun edgeText(mask: Int): String = when (mask) {
    0 -> "—"
    15 -> "4 lados"
    else -> buildList {
        val l = (if (mask and 1 != 0) 1 else 0) + (if (mask and 2 != 0) 1 else 0)
        val w = (if (mask and 4 != 0) 1 else 0) + (if (mask and 8 != 0) 1 else 0)
        if (l > 0) add("$l largo${if (l > 1) "s" else ""}")
        if (w > 0) add("$w ancho${if (w > 1) "s" else ""}")
    }.joinToString(" + ")
}

/** Pieza de tablero para acomodar en hojas: [length] ≥ [width]; la veta va a lo largo. */
data class SheetPiece(val id: String, val name: String, val material: String, val length: Double, val width: Double, val thickness: Double)

data class Placed(val piece: SheetPiece, val x: Double, val y: Double, val w: Double, val h: Double, val rotated: Boolean)

data class SheetLayout(val width: Double, val height: Double, val placed: List<Placed>) {
    val usedArea: Double get() = placed.sumOf { it.piece.length * it.piece.width }
    val wastePct: Double get() = 100.0 * (1 - usedArea / (width * height))
}

/** Hojas necesarias para un material y grosor. */
data class SheetGroup(
    val material: String,
    val thickness: Double,
    val sheets: List<SheetLayout>,
    val oversize: List<SheetPiece>,
) {
    val wastePct: Double
        get() = if (sheets.isEmpty()) 0.0 else 100.0 * (1 - sheets.sumOf { it.usedArea } / sheets.sumOf { it.width * it.height })
}

/**
 * Acomodo de tableros en hojas estándar con cortes de guillotina (cada corte atraviesa el pedazo
 * completo, como en una sierra de banco o seccionadora).
 *
 * Método: piezas de mayor a menor; cada una va al rectángulo libre donde sobra menos área y el
 * sobrante se divide por el eje más corto. [kerf] es lo que se come la sierra entre piezas.
 * Con [grain] la pieza no se gira: su largo queda paralelo al largo de la hoja (la veta).
 */
object SheetPacker {
    private data class Free(val x: Double, val y: Double, val w: Double, val h: Double)

    private class Work(val w: Double, val h: Double, kerf: Double) {
        val free = mutableListOf(Free(0.0, 0.0, w + kerf, h + kerf))
        val placed = mutableListOf<Placed>()
    }

    fun pack(pieces: List<SheetPiece>, sheetLength: Double, sheetWidth: Double, kerf: Double, grain: Boolean): Pair<List<SheetLayout>, List<SheetPiece>> {
        val sheets = mutableListOf<Work>()
        val oversize = mutableListOf<SheetPiece>()
        val sorted = pieces.sortedWith(compareByDescending<SheetPiece> { it.length * it.width }.thenByDescending { it.length })
        for (p in sorted) {
            // Orientaciones posibles (ancho en X = largo de la hoja, alto en Y)
            val options = buildList {
                add(Triple(p.length, p.width, false))
                if (!grain && p.length != p.width) add(Triple(p.width, p.length, true))
            }
            val fitsAtAll = options.any { (pw, ph, _) -> pw <= sheetLength + 1e-6 && ph <= sheetWidth + 1e-6 }
            if (!fitsAtAll) { oversize += p; continue }
            var placed = false
            for (sheet in sheets) {
                if (place(sheet, p, options, kerf)) { placed = true; break }
            }
            if (!placed) {
                val s = Work(sheetLength, sheetWidth, kerf)
                sheets += s
                place(s, p, options, kerf)
            }
        }
        return sheets.map { SheetLayout(it.w, it.h, it.placed.toList()) } to oversize
    }

    private fun place(s: Work, p: SheetPiece, options: List<Triple<Double, Double, Boolean>>, kerf: Double): Boolean {
        var best: Pair<Int, Triple<Double, Double, Boolean>>? = null
        var bestScore = Double.MAX_VALUE
        for ((i, fr) in s.free.withIndex()) {
            for (o in options) {
                val pw = o.first + kerf; val ph = o.second + kerf
                if (pw <= fr.w + 1e-6 && ph <= fr.h + 1e-6) {
                    val score = fr.w * fr.h - pw * ph
                    if (score < bestScore) { bestScore = score; best = i to o }
                }
            }
        }
        val (idx, o) = best ?: return false
        val fr = s.free.removeAt(idx)
        val pw = o.first + kerf; val ph = o.second + kerf
        s.placed += Placed(p, fr.x, fr.y, o.first, o.second, o.third)
        val rw = fr.w - pw; val rh = fr.h - ph
        // Corte de guillotina por el eje más corto del sobrante
        if (rw < rh) {
            if (rw > kerf) s.free += Free(fr.x + pw, fr.y, rw, ph)
            if (rh > kerf) s.free += Free(fr.x, fr.y + ph, fr.w, rh)
        } else {
            if (rw > kerf) s.free += Free(fr.x + pw, fr.y, rw, fr.h)
            if (rh > kerf) s.free += Free(fr.x, fr.y + ph, pw, rh)
        }
        return true
    }

    /** Agrupa los tableros del diseño por material y grosor y los acomoda en hojas. */
    fun plan(design: Design, sheetLength: Double, sheetWidth: Double, kerf: Double, grain: Boolean, skip: Set<String> = setOf("Tela", "Vidrio", "Piedra")): List<SheetGroup> =
        design.panels
            .filter { it.material !in skip }
            .map { pl ->
                val d = listOf(pl.sx, pl.sy, pl.sz).sortedDescending()
                SheetPiece(pl.id, pl.name, pl.material, d[0], d[1], d[2])
            }
            .groupBy { it.material to Math.round(it.thickness * 10) / 10.0 }
            .map { (k, ps) ->
                val (sheets, over) = pack(ps, sheetLength, sheetWidth, kerf, grain && hasGrain(k.first))
                SheetGroup(k.first, k.second, sheets, over)
            }
            .sortedWith(compareBy({ it.material }, { it.thickness }))
}

// ------------------------------------------------------------------------------------------
// Uniones de soldadura
// ------------------------------------------------------------------------------------------

/** Unión entre dos barras: punto central del contacto (mm). */
data class WeldJoint(val a: String, val b: String, val x: Double, val y: Double, val z: Double)

fun weldJoints(design: Design, profileOf: (String) -> Profile): List<WeldJoint> {
    val boxes = design.members.map { it.id to it.box(profileOf(it.profileId)) }
    val out = ArrayList<WeldJoint>()
    for (i in boxes.indices) for (j in i + 1 until boxes.size) {
        val (ia, a) = boxes[i]; val (ib, b) = boxes[j]
        if (a.overlapsVolume(b) || !a.facesTouch(b)) continue
        val x0 = maxOf(a.x0, b.x0); val x1 = minOf(a.x1, b.x1)
        val y0 = maxOf(a.y0, b.y0); val y1 = minOf(a.y1, b.y1)
        val z0 = maxOf(a.z0, b.z0); val z1 = minOf(a.z1, b.z1)
        out += WeldJoint(ia, ib, (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)
    }
    return out
}
