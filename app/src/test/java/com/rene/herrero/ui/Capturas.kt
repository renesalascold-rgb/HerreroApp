package com.rene.herrero.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.rene.herrero.data.AppStore
import com.rene.herrero.data.FakePhone
import com.rene.herrero.export.Paper
import com.rene.herrero.export.PdfExporter
import com.rene.herrero.model.Design
import com.rene.herrero.model.ProfileCatalog
import com.rene.herrero.model.Templates
import com.rene.herrero.model.weightKg
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Capturas de pantalla para revisar la interfaz sin emulador.
 * Solo corren con CAPTURAS=1 (las genera el job "capturas" de GitHub Actions).
 */
class Capturas {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, theme = "android:Theme.Material.NoActionBar", maxPercentDifference = 100.0, useDeviceResolution = true)

    private lateinit var store: AppStore

    @Before
    fun setUp() {
        assumeTrue(System.getenv("CAPTURAS") == "1")
        store = FakePhone().install()
        listOf("mesa_comedor", "carro_herramientas", "escritorio_l", "librero").forEachIndexed { i, id -> store.save(fromTemplate(id, "d$i")) }
    }

    private fun fromTemplate(id: String, did: String): Design {
        val t = Templates.byId(id)!!
        val p = ProfileCatalog.base.first { it.id == t.defaultProfileId }
        val g = t.generate(t.defaults(), p)
        return Design(did, t.name, g.members, g.panels, hardware = g.hardware, templateId = t.id, templateProfileId = p.id, params = t.defaults())
    }

    /** Lo que da la Activity en la app real (selectores de archivos, NavHost). */
    @Composable
    private fun Host(content: @Composable () -> Unit) {
        val registry = remember {
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {}
                }
            }
        }
        val vm = remember { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry, LocalViewModelStoreOwner provides vm, LocalInspectionMode provides true) { content() }
    }

    private fun shot(name: String, mode: ThemeMode = ThemeMode.LIGHT, content: @Composable () -> Unit) =
        paparazzi.snapshot(name) { Host { HerreroTheme(mode) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() } } } }

    /** Pantalla larguísima para ver de una vez todo lo que normalmente se desplaza. */
    private fun tall(h: Int = 5200) = paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = h))
    /** Celular chico (360 × 640 dp). */
    private fun small() = paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 945, screenHeight = 1680))
    private fun bigText() = paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(fontScale = 1.3f))

    /** Teléfono acostado. */
    private fun wide() = paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 2400, screenHeight = 1080, orientation = ScreenOrientation.LANDSCAPE))

    private fun working(): Design {
        val d = store.design("d0")!!
        val steps = com.rene.herrero.model.AssemblyPlanner.stepsFor(d) { store.profile(it) }
        val w = d.copy(id = "d9", cutDone = setOf("M:A", "M:B"), stepsDone = steps.take(4).map { it.id }.toSet())
        store.save(w)
        return w
    }

    @Test fun bienvenida() = paparazzi.snapshot("00_bienvenida") { Host { HerreroRoot(FakePhone().install()) } }

    /** La app se borró y se volvió a instalar. */
    private fun reinstalled(): AppStore {
        val phone = FakePhone()
        phone.install().apply { save(fromTemplate("librero", "x")); backup.flush() }
        return phone.install()
    }
    @Test fun bienvenidaDeRegreso() { val s = reinstalled(); paparazzi.snapshot("00_bienvenida_de_regreso") { Host { HerreroRoot(s) } } }
    @Test fun inicioConCopiasDeAntes() { val s = reinstalled().apply { save(fromTemplate("mesa_comedor", "d0")) }; paparazzi.snapshot("01_inicio_copias_de_antes") { Host { HerreroRoot(s) } } }
    @Test fun inicioSinCarpeta() { val s = FakePhone(android = 28).install().apply { save(fromTemplate("mesa_comedor", "d0")); backup.flush() }; paparazzi.snapshot("01_inicio_sin_carpeta") { Host { HerreroRoot(s) } } }
    @Test fun inicio() { working(); paparazzi.snapshot("01_inicio") { Host { HerreroRoot(store) } } }
    @Test fun inicioOscuro() { working(); store.updateSettings { it.copy(theme = "DARK") }; paparazzi.snapshot("01_inicio_oscuro") { Host { HerreroRoot(store) } } }
    @Test fun inicioLetraGrande() { working(); bigText(); paparazzi.snapshot("01_inicio_letra_grande") { Host { HerreroRoot(store) } } }
    @Test fun catalogo() = shot("02_catalogo") { TemplatesScreen(store) {} }
    @Test fun catalogoPlano() = shot("02_catalogo_plano") { TemplatesScreen(store, startWithPhotos = false) {} }
    @Test fun catalogoOscuro() = shot("02_catalogo_oscuro", ThemeMode.DARK) { TemplatesScreen(store) {} }
    @Test fun catalogoMitad() { tall(7200); shot("02_catalogo_mitad") { TemplatesScreen(store) {} } }
    @Test fun configurarFoto() = shot("03_configurar_foto") { TemplateConfigScreen(store, "mesa_c", {}, {}) }
    @Test fun configurar() = shot("03_configurar_medidas") { TemplateConfigScreen(store, "carro_herramientas", {}, {}, startWithPhoto = false) }
    @Test fun configurarTodo() { tall(); shot("03_configurar_todo") { TemplateConfigScreen(store, "carro_herramientas", {}, {}) } }
    @Test fun configurarChico() { small(); shot("03_configurar_chico") { TemplateConfigScreen(store, "mesa_comedor", {}, {}, startWithPhoto = false) } }
    @Test fun editorPlano() = shot("04_editor_plano") { EditorScreen(store, "d1", {}, {}) }
    @Test fun editorPlanoOscuro() = shot("04_editor_plano_oscuro", ThemeMode.DARK) { EditorScreen(store, "d0", {}, {}) }
    @Test fun editorChico() { small(); shot("04_editor_chico") { EditorScreen(store, "d0", {}, {}) } }
    @Test fun editorAcostado() { wide(); shot("04_editor_acostado") { EditorScreen(store, "d1", {}, {}) } }
    @Test fun configurarAcostado() { wide(); shot("03_configurar_acostado") { TemplateConfigScreen(store, "mesa_c", {}, {}) } }
    @Test fun editorPieza() { tall(4200); shot("04_editor_pieza") { EditorScreen(store, "d0", {}, {}, initialPiece = "m1") } }
    @Test fun editorPiezas() = shot("04_editor_piezas") { EditorScreen(store, "d1", {}, {}, initialParts = true) }
    @Test fun editorVacio() { store.save(Design("vacio", "Proyecto en blanco")); shot("04_editor_vacio") { EditorScreen(store, "vacio", {}, {}) } }
    @Test fun editorTubos() = shot("05_editor_tubos") { EditorScreen(store, "d0", {}, {}, initialTab = 1) }
    @Test fun editorTubosOscuro() = shot("05_editor_tubos_oscuro", ThemeMode.DARK) { EditorScreen(store, "d0", {}, {}, initialTab = 1) }
    @Test fun editorCortes() { working(); shot("06_editor_cortes") { EditorScreen(store, "d9", {}, {}, initialTab = 2) } }
    @Test fun editorCortesTodo() { working(); tall(); shot("06_editor_cortes_todo") { EditorScreen(store, "d9", {}, {}, initialTab = 2) } }
    @Test fun editorArmado() { working(); shot("07_editor_armado") { EditorScreen(store, "d9", {}, {}, initialTab = 3) } }
    @Test fun editorArmadoInicio() = shot("07_editor_armado_inicio") { EditorScreen(store, "d1", {}, {}, initialTab = 3) }
    @Test fun editorPasoSoldar() {
        val d = store.design("d0")!!
        val steps = com.rene.herrero.model.AssemblyPlanner.stepsFor(d) { store.profile(it) }
        val k = steps.indexOfFirst { it.kind == com.rene.herrero.model.StepKind.SOLDAR }
        store.save(d.copy(id = "d8", stepsDone = steps.take(k).map { it.id }.toSet()))
        shot("07_editor_armado_soldar") { EditorScreen(store, "d8", {}, {}, initialTab = 3) }
    }
    @Test fun editorNotas() = shot("07_editor_notas") { EditorScreen(store, "d0", {}, {}, initialTab = 4) }
    @Test fun editorTerminado() {
        val d = store.design("d0")!!
        val steps = com.rene.herrero.model.AssemblyPlanner.stepsFor(d) { store.profile(it) }
        store.save(d.copy(id = "d7", stepsDone = steps.map { it.id }.toSet()))
        shot("07_editor_armado_fin") { EditorScreen(store, "d7", {}, {}, initialTab = 3) }
    }
    @Test fun guia() = shot("08_guia") { GuideScreen({}, {}) }
    @Test fun guiaTema() { tall(7000); shot("08_guia_tema") { GuideDetailScreen("procesos") {} } }
    @Test fun guiaAsistente() { tall(3600); shot("08_guia_asistente") { AssistantScreen {} } }
    @Test fun ajustes() { store.backup.flush(); tall(2900); shot("09_ajustes") { SettingsScreen(store) {} } }
    @Test fun ajustesOscuro() { store.backup.flush(); shot("09_ajustes_oscuro", ThemeMode.DARK) { SettingsScreen(store) {} } }
    @Test fun ajustesSinCarpeta() { val s = FakePhone(android = 28).install().apply { save(fromTemplate("mesa_comedor", "d0")); backup.flush() }; shot("09_ajustes_sin_carpeta") { SettingsScreen(s) {} } }
    @Test fun ajustesSinEspacio() { val s = FakePhone().apply { full = true }.install().apply { save(fromTemplate("mesa_comedor", "d0")); backup.flush() }; shot("09_ajustes_sin_espacio") { SettingsScreen(s) {} } }
    @Test fun materiales() = shot("10_materiales") { MaterialsScreen(store) }
    @Test fun materialesTableros() = shot("10_materiales_tableros") { MaterialsScreen(store, initialTab = 1) }
    @Test fun materialesCorte() = shot("10_materiales_corte") { MaterialsScreen(store, initialTab = 2) }

    /** Las hojas del PDF, dibujadas en imágenes. */
    private fun sheets(d: Design): List<Bitmap> {
        val out = mutableListOf<Bitmap>()
        PdfExporter.draw(
            object : Paper {
                override fun next(): AndroidCanvas {
                    val b = Bitmap.createBitmap((PdfExporter.W * 2).toInt(), (PdfExporter.H * 2).toInt(), Bitmap.Config.ARGB_8888)
                    out += b
                    return AndroidCanvas(b).apply { drawColor(0xFFFFFFFF.toInt()); scale(2f, 2f) }
                }
                override fun done() {}
            },
            d, store,
        )
        return out
    }

    private fun pdf(name: String, d: Design) {
        // El tema carga las letras del PDF: se dibuja una vez antes de pedir las hojas
        var pages = emptyList<Bitmap>()
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1600, screenHeight = 3720, density = Density.XHIGH))
        shot("pdf_calentar") { pages = sheets(d) }
        pages.chunked(3).forEachIndexed { i, three ->
            shot("40_pdf_${name}_${i + 1}") {
                Column(Modifier.fillMaxSize().background(Color(0xFF777777))) {
                    three.forEach { Image(it.asImageBitmap(), null, Modifier.padding(4.dp)) }
                }
            }
        }
    }

    @Test fun pdfMesa() = pdf("mesa", working().copy(notes = "Pintar de negro mate. Entregar el sábado en la colonia Roma.\nFalta confirmar el color de la madera."))
    @Test fun pdfCarro() = pdf("carro", store.design("d1")!!)

    /** Todos los diseños en isométrico, de 6 en 6, para revisar ruedas, geometría y peso. */
    @Test fun disenos() {
        val all = Templates.all
        all.chunked(6).forEachIndexed { page, chunk ->
            shot("20_disenos_${page + 1}") {
                Column(Modifier.padding(6.dp)) {
                    chunk.chunked(2).forEach { row ->
                        Row {
                            row.forEach { t ->
                                val d = fromTemplate(t.id, t.id)
                                Column(Modifier.width(200.dp)) {
                                    InteractivePlan(d, { store.profile(it) }, PlanView.ISO, null, {}, Modifier.width(200.dp).height(230.dp))
                                    val kilos = d.members.sumOf { it.weightKg(store.profile(it.profileId)) } + d.panels.sumOf { it.weightKg() }
                                    Text("${t.name}, ${kg(kilos)}", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
