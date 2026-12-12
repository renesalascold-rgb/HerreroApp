package com.rene.herrero.guide

enum class Process(val label: String) {
    ELECTRODO("Electrodo (SMAW)"),
    FLUX("Microalambre sin gas"),
    MIG("MIG con gas"),
}

class Thickness(val id: String, val label: String, val mm: Double)

class WeldAdvice(
    val lines: List<Pair<String, String>>,
    val tips: List<String>,
    val warning: String? = null,
)

/**
 * Asistente de ajuste: punto de partida según proceso y grosor del material.
 * Son valores de referencia; cada máquina y marca de consumible trae su propia tabla.
 */
object WeldSettings {
    val thicknesses = listOf(
        Thickness("c18", "Cal 18 (1.2 mm) · tubular delgado", 1.21),
        Thickness("c16", "Cal 16 (1.5 mm)", 1.52),
        Thickness("c14", "Cal 14 (1.9 mm) · PTR común", 1.90),
        Thickness("c11", "Cal 11 (3.0 mm) · PTR grueso", 3.04),
        Thickness("p18", "1/8\" (3.2 mm) · solera, ángulo", 3.18),
        Thickness("p316", "3/16\" (4.8 mm)", 4.76),
        Thickness("p14", "1/4\" (6.4 mm) · placa", 6.35),
    )

    fun advice(process: Process, t: Thickness): WeldAdvice = when (process) {
        Process.ELECTRODO -> electrode(t)
        Process.FLUX -> wire(t, gas = false)
        Process.MIG -> wire(t, gas = true)
    }

    private fun electrode(t: Thickness): WeldAdvice {
        val mm = t.mm
        val (electrode, amps) = when {
            mm < 1.4 -> "E6013 de 3/32\" (2.4 mm)" to "40–55 A"
            mm < 1.7 -> "E6013 de 3/32\" (2.4 mm)" to "50–65 A"
            mm < 2.5 -> "E6013 de 3/32\" (2.4 mm)" to "60–80 A"
            mm < 3.5 -> "E6013 de 1/8\" (3.2 mm)" to "90–115 A"
            mm < 5.5 -> "E6013 o E7018 de 1/8\" (3.2 mm)" to "110–135 A"
            else -> "E7018 de 1/8\" (3.2 mm)" to "120–150 A"
        }
        val tips = mutableListOf(
            "Largo de arco ≈ diámetro del electrodo. Inclínalo 10–15° arrastrando.",
            "Prueba primero en un sobrante del mismo perfil.",
        )
        if (mm < 2.0) {
            tips += "En lámina delgada suelda en puntos o cordones cortos y deja enfriar entre uno y otro."
            tips += "Apunta el arco hacia la pieza más gruesa o hacia la esquina con más metal."
        }
        if (mm > 5.5) tips += "En uniones a tope de placa gruesa, bisela las orillas y haz varias pasadas."
        return WeldAdvice(
            lines = listOf(
                "Electrodo" to electrode,
                "Amperaje inicial" to amps,
                "Corriente" to "CD electrodo positivo (DCEP) o CA si tu máquina solo tiene CA",
                "Careta" to "Sombra 10–11",
            ),
            tips = tips,
            warning = if (mm < 1.4) "Con electrodo, el cal 18 se perfora fácil. Si puedes, usa microalambre para tubular delgado." else null,
        )
    }

    private fun wire(t: Thickness, gas: Boolean): WeldAdvice {
        val mm = t.mm
        // Regla práctica de MIG: ~1 A por cada milésima de pulgada de espesor.
        val ampsRef = Math.round(mm / 0.0254 / 5.0) * 5
        val (voltage, speed) = when {
            mm < 1.4 -> "Mínimo (posición 1 o MIN)" to "2–3 de 10"
            mm < 2.0 -> "Bajo–medio (posición 2)" to "3–5 de 10"
            mm < 3.5 -> "Medio–alto (posición 3)" to "5–6 de 10"
            mm < 5.5 -> "Alto (posición 3–4)" to "6–8 de 10"
            else -> "Máximo" to "7–9 de 10"
        }
        val lines = mutableListOf(
            "Alambre" to (if (gas) "Sólido ER70S-6 de 0.030\" (0.8 mm)" else "Tubular con fundente E71T-GS / E71T-11 de 0.030\"–0.035\""),
            "Polaridad" to (if (gas) "Antorcha en POSITIVO (DCEP)" else "Antorcha en NEGATIVO (DCEN)"),
            "Voltaje / perilla" to voltage,
            "Velocidad de alambre" to speed,
            "Referencia de amperaje" to "≈ $ampsRef A",
            "Técnica" to (if (gas) "Empujar (antorcha inclinada hacia adelante)" else "Arrastrar (antorcha inclinada hacia atrás)"),
        )
        if (gas) lines += ("Gas" to "CO₂ 100 % o mezcla 75 % argón / 25 % CO₂, 15–20 L/min")
        val tips = mutableListOf(
            "Las posiciones de voltaje y velocidad cambian de máquina a máquina: usa la tabla de la tapa de tu soldadora y estos valores como punto de partida.",
            "Deja salir 10–15 mm de alambre de la boquilla.",
            "Si el alambre golpea la pieza: más voltaje o menos velocidad. Si se quema hacia la boquilla: menos voltaje o más velocidad.",
        )
        if (!gas) tips += "Quita la escoria fina con cepillo de alambre antes de la siguiente pasada."
        if (gas) tips += "Protege del viento: una corriente de aire se lleva el gas y deja el cordón poroso."
        val warning = when {
            mm > 5.5 -> "Las máquinas chicas de 120 V se quedan cortas en 1/4\": haz varias pasadas, precalienta un poco o usa electrodo."
            mm < 1.4 -> "En cal 18 avanza rápido con cordones cortos; si perforas, baja una posición de voltaje."
            else -> null
        }
        return WeldAdvice(lines, tips, warning)
    }
}
