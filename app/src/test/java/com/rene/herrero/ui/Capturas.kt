package com.rene.herrero.ui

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
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.Design
import com.rene.herrero.model.ProfileCatalog
import com.rene.herrero.model.Templates
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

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
        val root = File(System.getProperty("java.io.tmpdir"), "herrero-capturas-${System.nanoTime()}")
        store = AppStore(root)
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
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry, LocalViewModelStoreOwner provides vm) { content() }
    }

    private fun shot(name: String, content: @Composable () -> Unit) =
        paparazzi.snapshot(name) { Host { HerreroTheme { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() } } } }

    @Test fun inicio() = paparazzi.snapshot("01_inicio") { Host { HerreroRoot(store) } }
    @Test fun plantillas() = shot("02_plantillas") { TemplatesScreen(store) {} }
    @Test fun configurar() = shot("03_configurar") { TemplateConfigScreen(store, "carro_herramientas", {}, {}) }
    @Test fun editorPlano() = shot("04_editor_plano") { EditorScreen(store, "d1", {}, {}) }
    @Test fun editorTubos() = shot("05_editor_tubos") { EditorScreen(store, "d0", {}, {}, initialTab = 1) }
    @Test fun editorCortes() = shot("06_editor_cortes") { EditorScreen(store, "d0", {}, {}, initialTab = 2) }
    @Test fun editorArmado() = shot("07_editor_armado") { EditorScreen(store, "d1", {}, {}, initialTab = 3) }
    @Test fun guia() = shot("08_guia") { GuideScreen({}, {}) }
    @Test fun ajustes() = shot("09_ajustes") { SettingsScreen(store) {} }
    @Test fun materiales() = shot("10_materiales") { MaterialsScreen(store) }

    /** Todos los diseños en isométrico, de 6 en 6, para revisar ruedas y geometría. */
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
                                    Text(t.name, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
