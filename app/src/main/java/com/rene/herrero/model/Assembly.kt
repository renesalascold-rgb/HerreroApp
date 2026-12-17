package com.rene.herrero.model

enum class StepKind(val label: String, val emoji: String) {
    CORTAR("Cortar", "🪚"),
    PREPARAR("Preparar", "🧽"),
    PUNTEAR("Puntear", "✳️"),
    ESCUADRAR("Escuadrar", "📐"),
    SOLDAR("Soldar", "🔥"),
    ESMERILAR("Esmerilar", "⚙️"),
    MONTAR("Montar madera y herrajes", "🪵"),
    ACABADO("Acabado", "🎨"),
    OTRO("Otro", "📝"),
}

/**
 * Un paso de armado. [show] son las piezas que ya se ven armadas al terminar el paso;
 * [focus] las que se trabajan en este paso (resaltadas en el 3D); [welds] si se marcan uniones.
 */
data class AssemblyStep(
    val id: String,
    val kind: StepKind,
    val title: String,
    val detail: String,
    val show: List<String> = emptyList(),
    val focus: List<String> = emptyList(),
    val welds: Boolean = false,
    val notes: String = "",
)

object AssemblyPlanner {

    /**
     * Genera la secuencia de armado a partir del diseño: cortar, preparar, puntear por capas
     * (marco de abajo, verticales, marcos de arriba), escuadrar, soldar, esmerilar, montar y acabado.
     */
    fun generate(design: Design, profileOf: (String) -> Profile): List<AssemblyStep> {
        val steps = mutableListOf<AssemblyStep>()
        val ms = design.members
        if (ms.isEmpty() && design.panels.isEmpty()) return steps
        val b = design.bounds(profileOf)
        val h = b?.sz ?: 1.0
        val z0 = b?.z0 ?: 0.0
        val miters = ms.count { it.cutA == 45 || it.cutB == 45 }

        steps += AssemblyStep(
            "cortar", StepKind.CORTAR, "Cortar todas las piezas",
            "Sigue la lista de cortes: " +
                listOfNotNull(many(ms.size, "barra"), many(design.panels.size, "tablero")).joinToString(" y ") +
                ". Marca cada pieza con su letra para no confundirlas." +
                (if (miters == 1) " Una pieza lleva corte a 45°." else if (miters > 1) " $miters piezas llevan corte a 45°." else ""),
        )
        steps += AssemblyStep(
            "preparar", StepKind.PREPARAR, "Preparar las piezas",
            "Quita rebaba de cada corte con lima o disco flap, limpia óxido y grasa en las zonas a soldar" +
                (if (miters > 0) " y revisa que los ingletes a 45° cierren bien." else "."),
        )

        val horizontal = ms.filter { it.axis != Axis.Z }
        val vertical = ms.filter { it.axis == Axis.Z }
        val lower = horizontal.filter { it.box(profileOf(it.profileId)).z0 - z0 < h * 0.35 }
        val upper = horizontal - lower.toSet()
        val shown = mutableListOf<String>()

        if (lower.isNotEmpty()) {
            shown += lower.map { it.id }
            steps += AssemblyStep(
                "puntear_base", StepKind.PUNTEAR, "Puntear el marco de abajo",
                "Sobre una superficie plana, acomoda las ${lower.size} barras de abajo con escuadras magnéticas y da un punto en cada unión.",
                show = shown.toList(), focus = lower.map { it.id }, welds = true,
            )
        }
        if (vertical.isNotEmpty()) {
            shown += vertical.map { it.id }
            steps += AssemblyStep(
                "puntear_verticales", StepKind.PUNTEAR, "Puntear patas y postes",
                "Para las ${vertical.size} piezas verticales, revisa con nivel o escuadra que queden a plomo y da un punto en cada una.",
                show = shown.toList(), focus = vertical.map { it.id }, welds = true,
            )
        }
        if (upper.isNotEmpty()) {
            shown += upper.map { it.id }
            steps += AssemblyStep(
                "puntear_arriba", StepKind.PUNTEAR, "Puntear marcos de arriba y travesaños",
                "Coloca las ${upper.size} barras restantes y puntea. Solo puntos: todavía no sueldes completo.",
                show = shown.toList(), focus = upper.map { it.id }, welds = true,
            )
        }
        val allMembers = ms.map { it.id }
        if (ms.isNotEmpty()) {
            steps += AssemblyStep(
                "escuadrar", StepKind.ESCUADRAR, "Escuadrar y nivelar",
                "Mide las diagonales de cada marco: si son iguales está a escuadra. Corrige con golpecitos o prensas y revisa que no cojee.",
                show = allMembers, focus = emptyList(),
            )
            val joints = weldJoints(design, profileOf).size
            steps += AssemblyStep(
                "soldar", StepKind.SOLDAR, "Soldar todas las uniones",
                "Suelda las $joints uniones marcadas alternando esquinas y lados para que el calor no jale el mueble. Revisa escuadra otra vez.",
                show = allMembers, focus = allMembers, welds = true,
            )
            steps += AssemblyStep(
                "esmerilar", StepKind.ESMERILAR, "Esmerilar y limpiar",
                "Quita escoria y salpicaduras; empareja los cordones visibles con disco de desbaste y luego flap 60 → 80 → 120.",
                show = allMembers,
            )
        }
        val extras = design.panels.map { it.id } + design.hardware.map { it.id }
        if (extras.isNotEmpty()) {
            steps += AssemblyStep(
                "montar", StepKind.MONTAR, "Montar madera y herrajes",
                "Coloca " + listOfNotNull(many(design.panels.size, "tablero"), many(design.hardware.size, "herraje")).joinToString(" y ") +
                    ". Atornilla la madera por abajo dejando barrenos ovalados para que pueda moverse.",
                show = allMembers + extras, focus = extras,
            )
        }
        steps += AssemblyStep(
            "acabado", StepKind.ACABADO, "Dar acabado",
            "Desengrasa, aplica primer anticorrosivo y pinta en capas delgadas. Tapa los tubos abiertos con tapones.",
            show = allMembers + extras,
        )
        return steps
    }

    /** "1 tablero", "3 tableros"; nada si no hay. */
    private fun many(n: Int, one: String): String? = if (n == 0) null else if (n == 1) "1 $one" else "$n ${one}s"

    /** Los pasos que valen para el diseño: los editados por el usuario o los generados. */
    fun stepsFor(design: Design, profileOf: (String) -> Profile): List<AssemblyStep> =
        design.customSteps ?: generate(design, profileOf)
}
