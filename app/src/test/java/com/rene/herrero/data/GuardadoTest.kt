package com.rene.herrero.data

import com.rene.herrero.model.Design
import com.rene.herrero.model.ProfileCatalog
import com.rene.herrero.model.Templates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Lo que se guarda en el teléfono vuelve igual al abrir la app. */
class GuardadoTest {
    private fun folder(): File = Files.createTempDirectory("herrero").toFile()

    private fun mesa(id: String): Design {
        val t = Templates.byId("carro_herramientas")!!
        val g = t.generate(t.defaults(), ProfileCatalog.base.first { it.id == t.defaultProfileId })
        return Design(id, t.name, g.members, g.panels, hardware = g.hardware, templateId = t.id, params = t.defaults())
    }

    @Test
    fun conMuchosCambiosSeguidosQuedaElUltimo() {
        val root = folder()
        val store = AppStore(root)
        val d = mesa("a")
        repeat(300) { store.save(d.copy(name = "Carro $it")) }
        store.save(mesa("b"))
        store.flush()
        val again = AppStore(root)
        assertEquals(2, again.designs.size)
        val back = again.design("a")!!
        assertEquals("Carro 299", back.name)
        assertEquals(d.members, back.members)
        assertEquals(d.panels, back.panels)
        assertEquals(d.hardware, back.hardware)
        assertEquals(d.params, back.params)
        assertTrue("no deben quedar archivos a medias", File(root, "designs").list()!!.none { it.endsWith(".tmp") })
    }

    @Test
    fun loBorradoNoRegresa() {
        val root = folder()
        val store = AppStore(root)
        store.save(mesa("a"))
        store.delete("a")
        store.save(mesa("b"))
        store.flush()
        val again = AppStore(root)
        assertNull(again.design("a"))
        assertNotNull(again.design("b"))
    }

    @Test
    fun losAjustesSeGuardanYLosViejosSiguenSirviendo() {
        val root = folder()
        AppStore(root).updateSettings { it.copy(theme = "DARK", kerf = 1.5, barPrices = mapOf("ptr_1_14" to 320.0)) }
        val s = AppStore(root).settings.value
        assertEquals("DARK", s.theme)
        assertEquals(1.5, s.kerf, 1e-9)
        assertEquals(320.0, s.barPrices["ptr_1_14"]!!, 1e-9)
        // Un archivo de una versión anterior no trae la apariencia
        File(root, "settings.json").writeText("""{"stock":6000,"kerf":3,"unit":"CM","tipsSeen":true}""")
        val old = AppStore(root).settings.value
        assertEquals("LIGHT", old.theme)
        assertTrue(old.tipsSeen)
    }
}
