package com.rene.herrero.data

import com.rene.herrero.data.FakePhone.Companion.DOCUMENTS
import com.rene.herrero.model.Design
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileCatalog
import com.rene.herrero.model.ProfileType
import com.rene.herrero.model.Templates
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Si se borra la app no se pierde nada: queda copiado en la carpeta y se recupera al reinstalar. */
class RespaldoTest {
    private fun carro(id: String, name: String = "Carro $id"): Design {
        val t = Templates.byId("carro_herramientas")!!
        val g = t.generate(t.defaults(), ProfileCatalog.base.first { it.id == t.defaultProfileId })
        return Design(id, name, g.members, g.panels, hardware = g.hardware, templateId = t.id, params = t.defaults())
    }

    private fun AppStore.pick(folder: String = DOCUMENTS, move: Boolean = false) = runBlocking { openFolder(folder, move) }.also { backup.flush() }
    private fun AppStore.ids() = designs.map { it.id }.toSet()

    @Test
    fun alBorrarLaAppYReinstalarVuelveTodo() {
        val phone = FakePhone()
        val before = phone.install()
        assertFalse(before.backup.state.value.leftBehind)
        before.save(carro("a").copy(notes = "Pintar de negro", cutDone = setOf("M:A"), stepsDone = setOf("cortar")))
        before.save(carro("b"))
        val propio = Profile("mio", ProfileType.PTR_CUADRADO, "Mi perfil", 30.0, 30.0, 2.0, custom = true)
        before.updateSettings { it.copy(unit = "IN", kerf = 1.5, theme = "DARK", barPrices = mapOf("ptr_1_14" to 320.0), customProfiles = listOf(propio)) }
        before.backup.flush()
        assertEquals(DOCUMENTS, before.backup.state.value.place)
        assertTrue(before.backup.state.value.at > 0)

        // Se borra la app: los archivos internos ya no existen, los de Documentos sí
        val after = phone.install()
        assertTrue("debe ofrecer recuperarlos", after.backup.state.value.leftBehind)
        assertTrue(after.designs.isEmpty())
        val r = after.pick()
        assertEquals(2, r.arrived)
        assertTrue(r.ok)
        assertEquals(before.designs.toList(), after.designs.toList())
        assertEquals(before.settings.value, after.settings.value)
        assertFalse(after.backup.state.value.leftBehind)
        // Y quedaron guardados dentro de la app y en una copia nueva
        assertEquals(2, phone.docs.size)
        assertEquals(2, JSONObject(phone.docs.values.last().text).getJSONArray("designs").length())
    }

    @Test
    fun loQueSeBorroNoRegresaEnLaSiguienteReinstalacion() {
        val phone = FakePhone()
        phone.install().apply { save(carro("a")); save(carro("b")); backup.flush() }
        val second = phone.install()
        second.pick()
        second.delete("a")
        second.backup.flush()
        val third = phone.install()
        assertEquals(1, third.pick().arrived)
        assertEquals(setOf("b"), third.ids())
    }

    @Test
    fun siEmpezoDeCeroLoDeAntesSeJuntaConLoNuevo() {
        val phone = FakePhone()
        phone.install().apply { save(carro("a")); backup.flush() }
        val second = phone.install()
        second.backup.ignoreLeftBehind()
        second.save(carro("b"))
        second.backup.flush()
        assertEquals("no debe encimarse en la copia de antes", 2, phone.docs.size)
        // Sin recuperar, se vuelve a borrar la app: están las dos cosas
        val third = phone.install()
        assertEquals(2, third.pick().arrived)
        assertEquals(setOf("a", "b"), third.ids())
        assertEquals("ya tiene todo", 0, third.pick().arrived)
    }

    @Test
    fun deCadaProyectoSeQuedaElMasNuevo() {
        val phone = FakePhone()
        phone.install().apply { save(carro("a", "Viejo")); backup.flush() }
        val now = phone.install()
        now.pick()
        Thread.sleep(5)
        now.save(now.design("a")!!.copy(name = "Nuevo"))
        assertEquals(0, now.pick().arrived)
        assertEquals("Nuevo", now.design("a")!!.name)
    }

    @Test
    fun unArchivoPorDiaYSeConservanSiete() {
        val phone = FakePhone()
        var clock = 1_766_000_000_000L
        val day = 24 * 3600 * 1000L
        val backup = Backup(File(phone.folder(), "backup.json"), phone.folders(), now = { clock }, pause = 0)
        repeat(10) { d ->
            repeat(3) { n -> backup.changed(listOf(carro("a", "Día $d cambio $n")), Settings()); backup.flush(); clock += 5_000 }
            clock += day
        }
        assertEquals(Backup.KEEP, phone.docs.size)
        assertEquals(phone.names.sorted(), phone.names)
        assertEquals(phone.names.toSet().size, phone.names.size)
        assertTrue(phone.names.toString(), phone.names.all { Regex("HerreroApp \\d{4}-\\d{2}-\\d{2} \\d{2}\\.\\d{2}\\.\\d{2}\\.json").matches(it) })
        assertEquals("uno por día", Backup.KEEP, phone.names.map { it.substring(11, 21) }.toSet().size)
        assertEquals("Día 9 cambio 2", Backup.join(phone.docs.values.map { it.text })!!.designs.single().name)
    }

    @Test
    fun unaAppNuevaNoDejaCopiasVacias() {
        val phone = FakePhone()
        val store = phone.install()
        store.updateSettings { it.copy(theme = "DARK", tipsSeen = true) }
        store.backup.flush()
        assertTrue(phone.docs.isEmpty())
        assertEquals(0L, store.backup.state.value.at)
        assertFalse(store.backup.state.value.failed)
    }

    @Test
    fun conMuchosCambiosSeguidosSeCopiaUnaVez() {
        val phone = FakePhone()
        val store = phone.install()
        val d = carro("a")
        repeat(300) { store.save(d.copy(name = "Carro $it")) }
        store.backup.flush()
        assertEquals(1, phone.writes)
        assertEquals("Carro 299", Backup.join(phone.docs.values.map { it.text })!!.designs.single().name)
    }

    @Test
    fun alVolverAAbrirSinCambiosNoEscribe() {
        val phone = FakePhone()
        val root = phone.folder()
        val folders = phone.folders()
        AppStore(root, folders).apply { save(carro("a")); flush(); backup.flush() }
        AppStore(root, folders).backup.flush()
        assertEquals(1, phone.writes)
        // Pero si alguien borró la carpeta, la copia se vuelve a hacer
        phone.docs.clear()
        AppStore(root, folders).backup.flush()
        assertEquals(1, phone.docs.size)
    }

    @Test
    fun losProyectosQueYaExistianSeCopianAlActualizar() {
        val phone = FakePhone()
        val root = phone.folder()
        AppStore(root).apply { save(carro("a")); flush() } // versión anterior, sin carpeta
        AppStore(root, phone.folders()).backup.flush()
        assertEquals(setOf("a"), phone.install().apply { pick() }.ids())
    }

    @Test
    fun siNoHayEspacioAvisaYLuegoSePoneAlDia() {
        val phone = FakePhone()
        val store = phone.install()
        store.save(carro("a")); store.backup.flush()
        phone.full = true
        store.save(carro("b")); store.backup.flush()
        assertTrue(store.backup.state.value.failed)
        assertEquals("la copia anterior no se toca hasta que la nueva está completa", setOf("a"), phone.install().apply { pick() }.ids())
        phone.full = false
        store.save(carro("c")); store.backup.flush()
        assertFalse(store.backup.state.value.failed)
        assertEquals(setOf("a", "b", "c"), phone.install().apply { pick() }.ids())
    }

    @Test
    fun siLaUltimaCopiaQuedoDanadaSeUsaLaAnterior() {
        val phone = FakePhone()
        var clock = 1_766_000_000_000L
        val backup = Backup(File(phone.folder(), "backup.json"), phone.folders(), now = { clock }, pause = 0)
        backup.changed(listOf(carro("a")), Settings()); backup.flush()
        clock += 24 * 3600 * 1000L
        backup.changed(listOf(carro("a"), carro("b")), Settings()); backup.flush()
        phone.docs.values.last().let { it.text = it.text.take(it.text.length / 2) }
        assertEquals(setOf("a"), phone.install().apply { pick() }.ids())
    }

    @Test
    fun seCambiaDeCarpetaYSiDesapareceVuelveADocumentos() {
        val phone = FakePhone()
        val store = phone.install()
        store.save(carro("a"))
        assertTrue(store.pick("Tarjeta SD/HerreroApp", move = true).ok)
        assertEquals("Tarjeta SD/HerreroApp", store.backup.state.value.place)
        assertTrue(phone.docs.values.any { it.folder == "Tarjeta SD/HerreroApp" })
        phone.gone += "Tarjeta SD/HerreroApp"
        store.save(carro("b")); store.backup.flush()
        assertEquals(DOCUMENTS, store.backup.state.value.place)
        assertFalse(store.backup.state.value.failed)
        assertEquals(setOf("a", "b"), phone.install().apply { pick() }.ids())
        assertFalse("una carpeta que no se puede usar", store.pick("Tarjeta SD/HerreroApp", move = true).ok)
    }

    @Test
    fun enAndroidOchoYNueveSeEligeLaCarpeta() {
        val phone = FakePhone(android = 28)
        val store = phone.install()
        store.save(carro("a")); store.backup.flush()
        assertNull("falta elegir", store.backup.state.value.place)
        assertTrue(phone.docs.isEmpty())
        store.pick(move = true)
        assertEquals(DOCUMENTS, store.backup.state.value.place)
        store.save(carro("b")); store.backup.flush()
        // Al reinstalar, la carpeta de la que se recupera queda como la de las copias
        val after = phone.install()
        assertEquals(2, after.pick().arrived)
        assertEquals(DOCUMENTS, after.backup.state.value.place)
        after.save(carro("c")); after.backup.flush()
        assertEquals(setOf("a", "b", "c"), phone.install().apply { pick() }.ids())
    }

    @Test
    fun enUnaCarpetaSinCopiasNoPasaNada() {
        val phone = FakePhone()
        val store = phone.install()
        assertNull(store.pick("Descargas/Otra").arrived)
        phone.docs["x"] = FakePhone.Doc("Descargas/Otra", "receta.json", """{"designs":[],"app":"Otra"}""", 0)
        phone.docs["y"] = FakePhone.Doc("Descargas/Otra", "roto.json", "no es json", 0)
        assertNull(store.pick("Descargas/Otra").arrived)
        assertEquals(DOCUMENTS, store.backup.state.value.place)
    }

    @Test
    fun lasCopiasDeLaVersionAnteriorTambienSirven() {
        // Así las guardaba «Guardar respaldo» antes de que existiera la carpeta
        fun old(id: String, at: Long) = JSONObject().put("app", "HerreroApp").put("format", 1).put("exportedAt", at)
            .put("settings", JSONObject("""{"stock":6000,"kerf":3,"barPrices":{"ptr_1_14":300}}"""))
            .put("designs", org.json.JSONArray().put(AppStore.writeDesign(carro(id).copy(updatedAt = at)))).toString()
        val phone = FakePhone()
        phone.docs["1"] = FakePhone.Doc(DOCUMENTS, "HerreroApp respaldo 2026-12-12.json", old("a", 100), 0)
        phone.docs["2"] = FakePhone.Doc(DOCUMENTS, "HerreroApp respaldo 2026-12-17.json", old("b", 200), 0)
        val store = phone.install()
        assertEquals(2, store.pick().arrived)
        assertEquals(listOf("b", "a"), store.designs.map { it.id })
        assertEquals(100L, store.design("a")!!.updatedAt)
        assertEquals(300.0, store.settings.value.barPrices["ptr_1_14"]!!, 1e-9)
    }

    @Test
    fun loQueYaSeAjustoEnLaAppManda() {
        val current = Settings(unit = "MM", barPrices = mapOf("x" to 1.0))
        val from = Settings(unit = "IN", kerf = 1.2, barPrices = mapOf("x" to 9.0, "y" to 2.0))
        val s = AppStore.fill(current, from)
        assertEquals("MM", s.unit)
        assertEquals(1.2, s.kerf, 1e-9)
        assertEquals(mapOf("x" to 1.0, "y" to 2.0), s.barPrices)
    }

    @Test
    fun guardarCopiaYAbrirlaEnOtroCelular() {
        val one = FakePhone().install().apply { save(carro("a")); save(carro("b")) }
        val other = FakePhone().install().apply { save(carro("c")) }
        assertEquals(2, other.importAll(one.exportAll().toString(2)))
        assertEquals(setOf("a", "b", "c"), other.ids())
        assertEquals("conserva la fecha de cada proyecto", one.design("a")!!.updatedAt, other.design("a")!!.updatedAt)
        assertTrue(runCatching { other.importAll("{}") }.isFailure)
    }
}
