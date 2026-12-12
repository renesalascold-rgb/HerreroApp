package com.rene.herrero.model

/** Renglón de la tabla de pedido (para la maderería o la herrería). */
data class OrderRow(
    /** Clave estable para marcar como cortado. */
    val key: String,
    /** Letra (metal) o número (tablero) que aparece en los dibujos. */
    val tag: String,
    val names: List<String>,
    val material: String,
    /** Largo, ancho y grosor en mm (en metal: largo y la sección). */
    val length: Double,
    val width: Double,
    val thickness: Double,
    val qty: Int,
    val edges: String,
    val unitKg: Double,
    val ids: List<String>,
    val isMetal: Boolean,
    val angles: String = "",
    val colorIndex: Int = 0,
) {
    val totalKg: Double get() = unitKg * qty
}

data class OrderTable(val metal: List<OrderRow>, val wood: List<OrderRow>) {
    val rows: List<OrderRow> get() = metal + wood
    val steelKg: Double get() = metal.sumOf { it.totalKg }
    val woodKg: Double get() = wood.sumOf { it.totalKg }
    val totalKg: Double get() = steelKg + woodKg
    /** Número de cada tablero en los dibujos de hojas. */
    val tagOfPanel: Map<String, String> by lazy { wood.flatMap { r -> r.ids.map { it to r.tag } }.toMap() }
}

object OrderBuilder {
    fun build(design: Design, report: CutReport, profileOf: (String) -> Profile, densities: Map<String, Double>): OrderTable {
        val metal = report.profiles.flatMap { pr ->
            pr.groups.map { g ->
                OrderRow(
                    key = "M:" + g.label,
                    tag = g.label,
                    names = g.names.distinct(),
                    material = pr.profile.name,
                    length = g.length,
                    width = pr.profile.sectionW,
                    thickness = pr.profile.sectionH,
                    qty = g.qty,
                    edges = "",
                    unitKg = g.length / 1000.0 * pr.profile.kgPerM,
                    ids = g.memberIds,
                    isMetal = true,
                    angles = g.anglesLabel,
                    colorIndex = g.colorIndex,
                )
            }
        }
        var n = 0
        val wood = design.panels
            .groupBy { p ->
                val d = listOf(p.sx, p.sy, p.sz).sortedDescending().map { Math.round(it) }
                listOf(p.material, d[0], d[1], d[2], p.edgeMask())
            }
            .map { (_, ps) ->
                val p0 = ps.first()
                val d = listOf(p0.sx, p0.sy, p0.sz).sortedDescending()
                n++
                OrderRow(
                    key = "T:" + p0.id,
                    tag = n.toString(),
                    names = ps.map { it.name }.distinct(),
                    material = p0.material,
                    length = d[0], width = d[1], thickness = d[2],
                    qty = ps.size,
                    edges = edgeText(p0.edgeMask()),
                    unitKg = p0.weightKg(densities),
                    ids = ps.map { it.id },
                    isMetal = false,
                )
            }
        return OrderTable(metal, wood)
    }
}
