package com.rene.herrero.ui

import androidx.compose.runtime.mutableStateOf
import com.rene.herrero.model.fmt
import java.util.Locale

/** Unidad para mostrar y escribir medidas. Internamente todo se guarda en milímetros. */
enum class LengthUnit(val label: String, val suffix: String, val mmPer: Double, val decimals: Int) {
    CM("Centímetros", "cm", 10.0, 1),
    MM("Milímetros", "mm", 1.0, 0),
    IN("Pulgadas", "in", 25.4, 2);

    companion object {
        fun from(id: String?): LengthUnit = values().firstOrNull { it.name == id } ?: CM
    }
}

/**
 * Conversión y formato de medidas en la unidad elegida en Ajustes (cm por defecto).
 * Ejemplo con cm: 455 mm → "45.5 cm".
 */
object Units {
    val state = mutableStateOf(LengthUnit.CM)
    val unit: LengthUnit get() = state.value

    fun toUnit(mm: Double, u: LengthUnit = unit): Double = mm / u.mmPer
    fun toMm(v: Double, u: LengthUnit = unit): Double = v * u.mmPer

    /** Solo el número, en la unidad actual y sin ceros de más: "160", "144.4". */
    fun num(mm: Double, u: LengthUnit = unit): String {
        val v = toUnit(mm, u)
        if (u.decimals == 0) return Math.round(v).toString()
        return String.format(Locale.US, "%.${u.decimals}f", v).trimEnd('0').trimEnd('.').let { if (it == "-0") "0" else it }
    }

    /** Número con unidad: "45.5 cm". */
    fun len(mm: Double, u: LengthUnit = unit): String = "${num(mm, u)} ${u.suffix}"

    /** Tres medidas: "160 × 90 × 76 cm". */
    fun dims(a: Double, b: Double, c: Double, u: LengthUnit = unit): String =
        "${num(a, u)} × ${num(b, u)} × ${num(c, u)} ${u.suffix}"

    /** Grueso de un tablero o lámina. Lo de menos de 1 cm va en mm, como se vende: "1.5 mm", "1.8 cm". */
    fun thick(mm: Double, u: LengthUnit = unit): String =
        if (u == LengthUnit.CM && mm < 10) "${fmt(mm)} mm" else len(mm, u)

    /** Tablero: "160 × 90 × 3 cm"; si es muy delgado, "63.2 × 11.4 cm, 1.5 mm". */
    fun board(l: Double, w: Double, t: Double, u: LengthUnit = unit): String =
        if (u == LengthUnit.CM && t < 10) "${num(l, u)} × ${len(w, u)}, ${thick(t, u)}" else dims(l, w, t, u)

    /** Texto editable para un campo (sin ceros de más). */
    fun editText(mm: Double, u: LengthUnit = unit): String {
        val v = toUnit(mm, u)
        val r = Math.round(v * 1000.0) / 1000.0
        return if (r == Math.floor(r)) r.toLong().toString() else r.toString()
    }
}
