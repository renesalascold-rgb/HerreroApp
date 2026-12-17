package com.rene.herrero.ui

import com.rene.herrero.model.Templates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cómo se escriben y se ajustan las medidas, y qué encuentra el buscador del catálogo. */
class MedidasTest {
    @Test
    fun sinCerosDeMas() {
        assertEquals("160 cm", Units.len(1600.0, LengthUnit.CM))
        assertEquals("144.4 cm", Units.len(1444.0, LengthUnit.CM))
        assertEquals("0 cm", Units.len(0.0, LengthUnit.CM))
        assertEquals("100 × 55 × 42.5 cm", Units.dims(1000.0, 550.0, 425.0, LengthUnit.CM))
        assertEquals("1600 mm", Units.len(1600.0, LengthUnit.MM))
        assertEquals("6.3 in", Units.len(160.02, LengthUnit.IN))
    }

    @Test
    fun loDelgadoVaEnMilimetros() {
        assertEquals("1.5 mm", Units.thick(1.5, LengthUnit.CM))
        assertEquals("1.8 cm", Units.thick(18.0, LengthUnit.CM))
        assertEquals("63.2 × 11.4 cm, 1.5 mm", Units.board(632.0, 114.0, 1.5, LengthUnit.CM))
        assertEquals("160 × 90 × 3 cm", Units.board(1600.0, 900.0, 30.0, LengthUnit.CM))
    }

    @Test
    fun laCintaCaeEnPasosYNoSeSale() {
        assertEquals(155.0, snapStep(153.2, 5.0, 100.0, 300.0), 1e-9)
        assertEquals(300.0, snapStep(999.0, 5.0, 100.0, 300.0), 1e-9)
        assertEquals(100.0, snapStep(-4.0, 5.0, 100.0, 300.0), 1e-9)
    }

    @Test
    fun elBuscadorIgnoraAcentosYMayusculas() {
        assertEquals(Templates.all.size, searchTemplates("  ").size)
        assertTrue(searchTemplates("BANO").any { it.id == "mueble_bano_puertas" })
        assertTrue(searchTemplates("mesa centro").isNotEmpty())
        // Primero los que lo llevan en el nombre
        assertTrue(searchTemplates("mesa").first().name.contains("mesa", ignoreCase = true))
        assertTrue(searchTemplates("xyz123").isEmpty())
    }
}
