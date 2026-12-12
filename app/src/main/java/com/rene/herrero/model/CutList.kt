package com.rene.herrero.model

import kotlin.math.ceil
import kotlin.math.roundToLong

/** Un grupo de cortes iguales (mismo perfil, largo y ángulos). */
data class CutGroup(
    val length: Double,
    val qty: Int,
    val cutA: Int,
    val cutB: Int,
    val names: List<String>,
) {
    val anglesLabel: String
        get() = if (cutA == 90 && cutB == 90) "recto" else "${cutA}° / ${cutB}°"
}

/** Cómo se cortan las piezas de un tramo comercial. */
data class BarLayout(val pieces: List<Double>, val stock: Double, val kerf: Double) {
    val used: Double get() = pieces.sum() + kerf * pieces.size
    val leftover: Double get() = (stock - used).coerceAtLeast(0.0)
}

data class ProfileReport(
    val profile: Profile,
    val groups: List<CutGroup>,
    val bars: List<BarLayout>,
    /** Piezas más largas que un tramo: hay que empalmar o pedirlas a la medida. */
    val oversize: List<Double>,
    val totalLength: Double,
    val weightKg: Double,
    val pricePerBar: Double,
    val stock: Double,
) {
    val pieceCount: Int get() = groups.sumOf { it.qty }
    val barsToBuy: Int get() = bars.size + oversize.sumOf { ceil(it / stock).toInt() }
    val cost: Double get() = barsToBuy * pricePerBar
}

data class PanelLine(val panel: Panel) {
    /** Medidas del tablero ordenadas de mayor a menor: largo × ancho × grosor. */
    val dims: List<Double> get() = listOf(panel.sx, panel.sy, panel.sz).sortedDescending()
    val areaM2: Double get() = dims[0] * dims[1] / 1_000_000.0
}

data class CutReport(
    val profiles: List<ProfileReport>,
    val panels: List<PanelLine>,
    val joints: Int,
    val weldLengthMm: Double,
    val cuts: Int,
    val panelPrices: Map<String, Double>,
) {
    val totalWeightKg: Double get() = profiles.sumOf { it.weightKg }
    val steelCost: Double get() = profiles.sumOf { it.cost }
    val panelAreaByMaterial: Map<String, Double>
        get() = panels.groupBy { it.panel.material }.mapValues { (_, l) -> l.sumOf { it.areaM2 } }
    val panelCost: Double
        get() = panelAreaByMaterial.entries.sumOf { (mat, area) -> area * (panelPrices[mat] ?: 0.0) }
    val totalCost: Double get() = steelCost + panelCost
    val hasPrices: Boolean get() = profiles.any { it.pricePerBar > 0 } || panelPrices.values.any { it > 0 }
}

const val DEFAULT_STOCK = 6000.0
const val DEFAULT_KERF = 3.0

object CutListCalculator {

    /**
     * Acomoda piezas en tramos comerciales con "primero el que quepa, de mayor a menor" (FFD).
     * Cada corte se come [kerf] mm (el grosor del disco). Las piezas más largas que el tramo
     * se regresan aparte en `oversize`.
     */
    fun packBars(pieces: List<Double>, stock: Double, kerf: Double): Pair<List<BarLayout>, List<Double>> {
        val bars = mutableListOf<MutableList<Double>>()
        val remaining = mutableListOf<Double>()
        val oversize = mutableListOf<Double>()
        for (p in pieces.sortedDescending()) {
            if (p > stock + 1e-6) { oversize += p; continue }
            var placed = false
            for (i in bars.indices) {
                // La última pieza de un tramo puede usar el sobrante exacto (sin corte final)
                if (p <= remaining[i] + 1e-6) {
                    bars[i] += p
                    remaining[i] -= p + kerf
                    placed = true
                    break
                }
            }
            if (!placed) {
                bars += mutableListOf(p)
                remaining += stock - p - kerf
            }
        }
        return bars.map { BarLayout(it, stock, kerf) } to oversize
    }

    fun compute(
        design: Design,
        profileOf: (String) -> Profile,
        pricePerBar: (String) -> Double,
        panelPrices: Map<String, Double>,
        stock: Double = DEFAULT_STOCK,
        kerf: Double = DEFAULT_KERF,
    ): CutReport {
        val byProfile = design.members.groupBy { it.profileId }
        val reports = byProfile.map { (pid, members) ->
            val profile = profileOf(pid)
            val groups = members
                .groupBy { Triple(roundMm(it.length), minOf(it.cutA, it.cutB), maxOf(it.cutA, it.cutB)) }
                .map { (k, ms) -> CutGroup(k.first, ms.size, k.second, k.third, ms.map { it.name }) }
                .sortedByDescending { it.length }
            val pieces = members.map { roundMm(it.length) }
            val (bars, oversize) = packBars(pieces, stock, kerf)
            val total = pieces.sum()
            ProfileReport(
                profile = profile,
                groups = groups,
                bars = bars,
                oversize = oversize,
                totalLength = total,
                weightKg = total / 1000.0 * profile.kgPerM,
                pricePerBar = pricePerBar(pid),
                stock = stock,
            )
        }.sortedBy { it.profile.name }

        // Uniones: cada par de barras que se tocan. Cordón = perímetro de la sección más chica.
        var joints = 0
        var weld = 0.0
        val boxes = design.members.map { it to it.box(profileOf(it.profileId)) }
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            if (boxes[i].second.facesTouch(boxes[j].second)) {
                joints++
                val p1 = profileOf(boxes[i].first.profileId).perimeter
                val p2 = profileOf(boxes[j].first.profileId).perimeter
                weld += minOf(p1, p2)
            }
        }

        return CutReport(
            profiles = reports,
            panels = design.panels.map { PanelLine(it) },
            joints = joints,
            weldLengthMm = weld,
            cuts = design.members.size * 2,
            panelPrices = panelPrices,
        )
    }

    private fun roundMm(v: Double): Double = v.roundToLong().toDouble()
}
