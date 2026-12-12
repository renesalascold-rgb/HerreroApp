package com.rene.herrero.model

import kotlin.math.ceil
import kotlin.math.roundToLong

/** Un grupo de cortes iguales (mismo perfil, largo y ángulos). [label] es su letra: A, B, C… */
data class CutGroup(
    val length: Double,
    val qty: Int,
    val cutA: Int,
    val cutB: Int,
    val names: List<String>,
    val memberIds: List<String> = emptyList(),
    val label: String = "",
    val colorIndex: Int = 0,
) {
    val anglesLabel: String
        get() = if (cutA == 90 && cutB == 90) "recto" else "${cutA}° / ${cutB}°"
}

/**
 * Cómo se cortan las piezas de un tramo comercial.
 * [ids] (opcional) dice a qué barra del diseño corresponde cada pieza, en el mismo orden.
 */
data class BarLayout(
    val pieces: List<Double>,
    val stock: Double,
    val kerf: Double,
    val ids: List<String> = emptyList(),
) {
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
    /** Retazos que quedan después de cortar (uno por tramo, si sobra algo). */
    val leftovers: List<Double> get() = bars.map { it.leftover }.filter { it >= 1.0 }
    /** Fracción del acero comprado que termina en piezas. */
    val usage: Double
        get() = if (barsToBuy == 0) 0.0 else totalLength / (barsToBuy * stock)
}

data class PanelLine(val panel: Panel) {
    /** Medidas del tablero ordenadas de mayor a menor: largo × ancho × grosor. */
    val dims: List<Double> get() = listOf(panel.sx, panel.sy, panel.sz).sortedDescending()
    val areaM2: Double get() = dims[0] * dims[1] / 1_000_000.0
}

/** Herrajes iguales agrupados para comprar. */
data class HardwareLine(val type: HardwareType, val size: Double, val qty: Int, val names: List<String>) {
    /** Nombre para la lista de compra; [len] da formato a las medidas en la unidad elegida. */
    fun label(len: (Double) -> String = { "${fmt(it)} mm" }): String = when (type) {
        HardwareType.CORREDERA, HardwareType.RIEL, HardwareType.PISTON -> "${type.label} de ${len(size)}"
        else -> type.label
    }
    val buyText: String
        get() = if (type == HardwareType.CORREDERA) "${qty / 2 + qty % 2} par${if (qty / 2 + qty % 2 == 1) "" else "es"}" else "$qty pza${if (qty == 1) "" else "s"}"
}

data class CutReport(
    val profiles: List<ProfileReport>,
    val panels: List<PanelLine>,
    val hardware: List<HardwareLine> = emptyList(),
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

    /** Grupo de corte de cada barra del diseño (por id de barra). */
    val groupOf: Map<String, CutGroup> by lazy {
        val m = HashMap<String, CutGroup>()
        for (p in profiles) for (g in p.groups) for (id in g.memberIds) m[id] = g
        m
    }
    val barsToBuy: Int get() = profiles.sumOf { it.barsToBuy }
    val usage: Double
        get() {
            val bought = profiles.sumOf { it.barsToBuy * it.stock }
            return if (bought <= 0) 0.0 else profiles.sumOf { it.totalLength } / bought
        }
}

const val DEFAULT_STOCK = 6000.0
const val DEFAULT_KERF = 3.0

/** Retazos de al menos este largo se consideran aprovechables (mm). */
const val USEFUL_LEFTOVER = 300.0

/** Letras para los grupos de corte: A…Z, luego AA, AB… */
fun groupLetter(i: Int): String =
    if (i < 26) ('A' + i).toString() else groupLetter(i / 26 - 1) + ('A' + i % 26)

object CutListCalculator {

    /**
     * Acomoda elementos en tramos comerciales con "primero el que quepa, de mayor a menor" (FFD).
     * Cada corte se come [kerf] mm (el grosor del disco). Los que miden más que el tramo se
     * regresan aparte.
     */
    fun <T> packItems(items: List<T>, length: (T) -> Double, stock: Double, kerf: Double): Pair<List<List<T>>, List<T>> {
        val bars = mutableListOf<MutableList<T>>()
        val remaining = mutableListOf<Double>()
        val oversize = mutableListOf<T>()
        for (item in items.sortedByDescending(length)) {
            val p = length(item)
            if (p > stock + 1e-6) { oversize += item; continue }
            var placed = false
            for (i in bars.indices) {
                // La última pieza de un tramo puede usar el sobrante exacto (sin corte final)
                if (p <= remaining[i] + 1e-6) {
                    bars[i] += item
                    remaining[i] -= p + kerf
                    placed = true
                    break
                }
            }
            if (!placed) {
                bars += mutableListOf(item)
                remaining += stock - p - kerf
            }
        }
        return bars to oversize
    }

    fun packBars(pieces: List<Double>, stock: Double, kerf: Double): Pair<List<BarLayout>, List<Double>> {
        val (bars, over) = packItems(pieces, { it }, stock, kerf)
        return bars.map { BarLayout(it, stock, kerf) } to over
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
        var letter = 0
        val reports = byProfile.map { (pid, members) ->
            val profile = profileOf(pid)
            val groups = members
                .groupBy { Triple(roundMm(it.length), minOf(it.cutA, it.cutB), maxOf(it.cutA, it.cutB)) }
                .map { (k, ms) -> CutGroup(k.first, ms.size, k.second, k.third, ms.map { it.name }, ms.map { it.id }) }
                .sortedByDescending { it.length }
            val (barMembers, overMembers) = packItems(members, { roundMm(it.length) }, stock, kerf)
            val bars = barMembers.map { list -> BarLayout(list.map { roundMm(it.length) }, stock, kerf, list.map { it.id }) }
            val total = members.sumOf { roundMm(it.length) }
            ProfileReport(
                profile = profile,
                groups = groups,
                bars = bars,
                oversize = overMembers.map { roundMm(it.length) },
                totalLength = total,
                weightKg = total / 1000.0 * profile.kgPerM,
                pricePerBar = pricePerBar(pid),
                stock = stock,
            )
        }.sortedBy { it.profile.name }.map { r ->
            r.copy(groups = r.groups.map { g -> g.copy(label = groupLetter(letter), colorIndex = letter++) })
        }

        // Uniones: cada par de barras que se tocan cara con cara. Cordón = perímetro de la sección más chica.
        var joints = 0
        var weld = 0.0
        val boxes = design.members.map { it to it.box(profileOf(it.profileId)) }
        for (i in boxes.indices) for (j in i + 1 until boxes.size) {
            // Un tubo dentro de otro (pata telescópica) se desliza: no se suelda
            if (boxes[i].second.overlapsVolume(boxes[j].second)) continue
            if (boxes[i].second.facesTouch(boxes[j].second)) {
                joints++
                val p1 = profileOf(boxes[i].first.profileId).perimeter
                val p2 = profileOf(boxes[j].first.profileId).perimeter
                weld += minOf(p1, p2)
            }
        }

        val hw = design.hardware
            .groupBy { h ->
                val size = when (h.type) {
                    HardwareType.CORREDERA, HardwareType.RIEL, HardwareType.PISTON -> maxOf(h.sx, h.sy, h.sz)
                    else -> 0.0
                }
                h.type to roundMm(size)
            }
            .map { (k, l) -> HardwareLine(k.first, k.second, l.size, l.map { it.name }) }
            .sortedBy { it.type.ordinal }

        return CutReport(
            profiles = reports,
            panels = design.panels.map { PanelLine(it) },
            hardware = hw,
            joints = joints,
            weldLengthMm = weld,
            cuts = design.members.size * 2,
            panelPrices = panelPrices,
        )
    }

    private fun roundMm(v: Double): Double = v.roundToLong().toDouble()
}
