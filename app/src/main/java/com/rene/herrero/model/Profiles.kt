package com.rene.herrero.model

import kotlin.math.PI

/** Densidad del acero al carbón: 7850 kg/m³ → 0.00785 kg por mm² de sección y metro de largo. */
const val STEEL_KG_PER_MM2_M = 0.00785

enum class ProfileType(val label: String, val hollow: Boolean, val usesB: Boolean) {
    PTR_CUADRADO("PTR / tubular cuadrado", true, false),
    PTR_RECTANGULAR("PTR / tubular rectangular", true, true),
    TUBO_REDONDO("Tubo redondo", true, false),
    ANGULO("Ángulo", true, true),
    SOLERA("Solera", false, false),
    CANAL("Canal U", true, true),
    CUADRADO_SOLIDO("Cuadrado sólido", false, false),
    REDONDO_SOLIDO("Redondo sólido", false, false),
}

/**
 * Un perfil de acero. Todas las medidas en milímetros.
 * a = ancho (o diámetro), b = alto (solo rectangular, ángulo y canal), t = espesor de pared.
 * En la solera, a = ancho y t = espesor.
 */
data class Profile(
    val id: String,
    val type: ProfileType,
    val name: String,
    val a: Double,
    val b: Double,
    val t: Double,
    val custom: Boolean = false,
) {
    val bb: Double get() = if (type.usesB) b else a

    /** Área de la sección en mm² (sin radios de esquina: da un peso un poco mayor al real). */
    val areaMm2: Double
        get() = when (type) {
            ProfileType.PTR_CUADRADO, ProfileType.PTR_RECTANGULAR -> {
                val inner = (a - 2 * t).coerceAtLeast(0.0) * (bb - 2 * t).coerceAtLeast(0.0)
                a * bb - inner
            }
            ProfileType.TUBO_REDONDO -> {
                val d2 = (a - 2 * t).coerceAtLeast(0.0)
                PI / 4.0 * (a * a - d2 * d2)
            }
            ProfileType.ANGULO -> t * (a + bb - t)
            ProfileType.SOLERA -> a * t
            ProfileType.CANAL -> t * (a + 2 * bb - 2 * t)
            ProfileType.CUADRADO_SOLIDO -> a * a
            ProfileType.REDONDO_SOLIDO -> PI / 4.0 * a * a
        }

    val kgPerM: Double get() = areaMm2 * STEEL_KG_PER_MM2_M

    /** Medidas de la sección para dibujar: ancho y alto del rectángulo que la envuelve. */
    val sectionW: Double get() = a
    val sectionH: Double
        get() = when (type) {
            ProfileType.SOLERA -> t
            else -> bb
        }

    /** Perímetro exterior aproximado (para estimar cordón de soldadura alrededor). */
    val perimeter: Double
        get() = when (type) {
            ProfileType.TUBO_REDONDO, ProfileType.REDONDO_SOLIDO -> PI * a
            else -> 2 * (sectionW + sectionH)
        }

    /** Perfiles que se comportan como "cuadrados" y sirven para las plantillas. */
    val squareLike: Boolean
        get() = type == ProfileType.PTR_CUADRADO || type == ProfileType.CUADRADO_SOLIDO ||
            type == ProfileType.TUBO_REDONDO || type == ProfileType.REDONDO_SOLIDO

    val description: String
        get() = when (type) {
            ProfileType.SOLERA -> "${fmt(a)} × ${fmt(t)} mm"
            ProfileType.CUADRADO_SOLIDO, ProfileType.REDONDO_SOLIDO -> "${fmt(a)} mm"
            ProfileType.PTR_CUADRADO, ProfileType.TUBO_REDONDO -> "${fmt(a)} mm, pared ${fmt(t)} mm"
            else -> "${fmt(a)} × ${fmt(bb)} mm, pared ${fmt(t)} mm"
        }
}

/** Formatea milímetros sin decimales innecesarios. */
fun fmt(v: Double): String {
    val r = Math.round(v * 10.0) / 10.0
    return if (r == Math.floor(r)) r.toLong().toString() else r.toString()
}

/** Calibres de lámina comunes en México (mm). */
object Calibre {
    const val CAL18 = 1.21
    const val CAL16 = 1.52
    const val CAL14 = 1.90
    const val CAL12 = 2.66
    const val CAL11 = 3.04
}

private const val IN = 25.4

/** Catálogo base de perfiles que se consiguen en cualquier herrería o acero en México. */
object ProfileCatalog {
    val base: List<Profile> = listOf(
        Profile("tc_34_18", ProfileType.PTR_CUADRADO, "Tubular cuadrado 3/4\" cal 18", 0.75 * IN, 0.75 * IN, Calibre.CAL18),
        Profile("tc_1_18", ProfileType.PTR_CUADRADO, "Tubular cuadrado 1\" cal 18", IN, IN, Calibre.CAL18),
        Profile("tc_1_16", ProfileType.PTR_CUADRADO, "Tubular cuadrado 1\" cal 16", IN, IN, Calibre.CAL16),
        Profile("ptr_1_14", ProfileType.PTR_CUADRADO, "PTR 1\" cal 14", IN, IN, Calibre.CAL14),
        Profile("ptr_114_14", ProfileType.PTR_CUADRADO, "PTR 1¼\" cal 14", 1.25 * IN, 1.25 * IN, Calibre.CAL14),
        Profile("ptr_112_14", ProfileType.PTR_CUADRADO, "PTR 1½\" cal 14", 1.5 * IN, 1.5 * IN, Calibre.CAL14),
        Profile("ptr_2_14", ProfileType.PTR_CUADRADO, "PTR 2\" cal 14", 2 * IN, 2 * IN, Calibre.CAL14),
        Profile("ptr_2_11", ProfileType.PTR_CUADRADO, "PTR 2\" cal 11", 2 * IN, 2 * IN, Calibre.CAL11),
        Profile("ptr_2x1_14", ProfileType.PTR_RECTANGULAR, "PTR 2\"×1\" cal 14", 2 * IN, IN, Calibre.CAL14),
        Profile("ptr_3x1_14", ProfileType.PTR_RECTANGULAR, "PTR 3\"×1\" cal 14", 3 * IN, IN, Calibre.CAL14),
        Profile("ptr_3x112_14", ProfileType.PTR_RECTANGULAR, "PTR 3\"×1½\" cal 14", 3 * IN, 1.5 * IN, Calibre.CAL14),
        Profile("ptr_4x2_14", ProfileType.PTR_RECTANGULAR, "PTR 4\"×2\" cal 14", 4 * IN, 2 * IN, Calibre.CAL14),
        Profile("tr_1_18", ProfileType.TUBO_REDONDO, "Tubo redondo 1\" cal 18", IN, IN, Calibre.CAL18),
        Profile("tr_112_16", ProfileType.TUBO_REDONDO, "Tubo redondo 1½\" cal 16", 1.5 * IN, 1.5 * IN, Calibre.CAL16),
        Profile("ang_1_18", ProfileType.ANGULO, "Ángulo 1\"×1/8\"", IN, IN, IN / 8),
        Profile("ang_114_18", ProfileType.ANGULO, "Ángulo 1¼\"×1/8\"", 1.25 * IN, 1.25 * IN, IN / 8),
        Profile("ang_112_316", ProfileType.ANGULO, "Ángulo 1½\"×3/16\"", 1.5 * IN, 1.5 * IN, IN * 3 / 16),
        Profile("sol_1_18", ProfileType.SOLERA, "Solera 1\"×1/8\"", IN, IN / 8, IN / 8),
        Profile("sol_112_18", ProfileType.SOLERA, "Solera 1½\"×1/8\"", 1.5 * IN, IN / 8, IN / 8),
        Profile("sol_2_316", ProfileType.SOLERA, "Solera 2\"×3/16\"", 2 * IN, IN * 3 / 16, IN * 3 / 16),
        Profile("sol_2_14", ProfileType.SOLERA, "Solera 2\"×1/4\"", 2 * IN, IN / 4, IN / 4),
        Profile("can_3_18", ProfileType.CANAL, "Canal U 3\"", 3 * IN, 1.5 * IN, IN / 8),
        Profile("cs_12", ProfileType.CUADRADO_SOLIDO, "Cuadrado sólido 1/2\"", IN / 2, IN / 2, 0.0),
        Profile("rs_38", ProfileType.REDONDO_SOLIDO, "Redondo sólido 3/8\"", IN * 3 / 8, IN * 3 / 8, 0.0),
        Profile("rs_12", ProfileType.REDONDO_SOLIDO, "Redondo sólido 1/2\"", IN / 2, IN / 2, 0.0),
    )

    /**
     * El perfil más grande del catálogo que entra holgado dentro de [outer] (para patas telescópicas).
     * Si no hay ninguno regresa null.
     */
    fun innerOf(outer: Profile): Profile? {
        val round = outer.type == ProfileType.TUBO_REDONDO || outer.type == ProfileType.REDONDO_SOLIDO
        val room = outer.sectionW - 2 * outer.t - 1.0
        return base.filter { p ->
            val pr = p.type == ProfileType.TUBO_REDONDO || p.type == ProfileType.REDONDO_SOLIDO
            pr == round && p.squareLike && p.sectionW <= room
        }.maxByOrNull { it.sectionW }
    }

    /** Perfil de reserva cuando un diseño apunta a un perfil que ya no existe. */
    val fallback: Profile = base.first { it.id == "ptr_1_14" }
}
