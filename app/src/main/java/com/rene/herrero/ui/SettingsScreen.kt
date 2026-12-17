package com.rene.herrero.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.data.Updater
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data object UpToDate : UpdateState()
    data object Offline : UpdateState()
    class Available(val release: Updater.Release) : UpdateState()
    class Downloading(val release: Updater.Release, val progress: Float) : UpdateState()
    class Ready(val release: Updater.Release, val apk: File) : UpdateState()
    class Failed(val message: String) : UpdateState()
}

@Composable
fun SettingsScreen(store: AppStore, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentCode = remember { Updater.currentVersionCode(context) }
    val currentName = remember { Updater.currentVersionName(context) }
    var state by remember {
        val known = store.update.value
        mutableStateOf<UpdateState>(if (known != null && known.versionCode > currentCode) UpdateState.Available(known) else UpdateState.Idle)
    }

    fun check() {
        state = UpdateState.Checking
        scope.launch {
            val r = Updater.latest()
            store.updateChecked = true
            state = when {
                r == null -> UpdateState.Offline
                r.versionCode > currentCode -> { store.update.value = r; UpdateState.Available(r) }
                else -> { store.update.value = null; UpdateState.UpToDate }
            }
        }
    }

    fun download(r: Updater.Release) {
        state = UpdateState.Downloading(r, 0f)
        scope.launch {
            runCatching { Updater.download(context, r) { p -> state = UpdateState.Downloading(r, p) } }
                .onSuccess { apk -> state = UpdateState.Ready(r, apk) }
                .onFailure { state = UpdateState.Failed(it.message ?: "No se pudo descargar") }
        }
    }

    fun install(apk: File) {
        if (!Updater.canInstall(context)) {
            Toast.makeText(context, "Activa «Permitir de esta fuente» para HerreroApp y regresa a instalar.", Toast.LENGTH_LONG).show()
            Updater.askInstallPermission(context)
        } else {
            runCatching { Updater.install(context, apk) }
                .onFailure { Toast.makeText(context, "No se pudo abrir el instalador: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }

    // Respaldo
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(store.exportAll().toString(2).toByteArray()) }
                    ?: error("No se pudo abrir el archivo")
            }.onSuccess { Toast.makeText(context, "Respaldo guardado (${store.designs.size} proyectos)", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "No se pudo guardar: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() } ?: error("No se pudo leer")
                store.importAll(JSONObject(text))
            }.onSuccess { n -> Toast.makeText(context, "Se importaron $n proyectos", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "No se pudo importar: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }

    Column(Modifier.fillMaxSize()) {
        BackBar("Ajustes", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Panel {
                Text("Apariencia", style = MaterialTheme.typography.titleLarge)
                Help("La clara se lee mejor bajo el sol o en el patio.")
                Switcher(
                    ThemeMode.values().toList(), ThemeMode.from(store.settings.value.theme), { it.label },
                    { m -> store.updateSettings { it.copy(theme = m.name) } }, Modifier.fillMaxWidth(), fill = true,
                )
            }
            Panel {
                Text("Unidades", style = MaterialTheme.typography.titleLarge)
                Help("Así se ven y se escriben todas las medidas. Por ejemplo: ${Units.len(455.0)}.")
                Switcher(
                    LengthUnit.values().toList(), Units.unit, { it.label },
                    { u -> store.updateSettings { it.copy(unit = u.name) } }, Modifier.fillMaxWidth(), fill = true,
                )
            }
            Panel {
                Text("Actualizaciones", style = MaterialTheme.typography.titleLarge)
                Help("Tienes la versión $currentName.")
                when (val st = state) {
                    UpdateState.Idle -> SoftButton("Buscar versión nueva", { check() }, Modifier.fillMaxWidth())
                    UpdateState.Checking -> {
                        Text("Buscando…")
                        Bar(null)
                    }
                    UpdateState.UpToDate -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(HIcons.Check, contentDescription = null, tint = MaterialTheme.taller.ok, modifier = Modifier.size(22.dp))
                            Text("Es la más nueva.", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 10.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        SoftButton("Volver a buscar", { check() }, Modifier.fillMaxWidth())
                    }
                    UpdateState.Offline -> {
                        Text("No se pudo revisar. Conéctate a internet e intenta otra vez.")
                        Spacer(Modifier.height(10.dp))
                        SoftButton("Intentar otra vez", { check() }, Modifier.fillMaxWidth())
                    }
                    is UpdateState.Available -> {
                        ReleaseInfo(st.release)
                        MainButton("Descargar (${mb(st.release.sizeBytes)})", { download(st.release) }, Modifier.fillMaxWidth(), icon = HIcons.Save)
                    }
                    is UpdateState.Downloading -> {
                        Text("Descargando ${st.release.versionName}: ${(st.progress * 100).toInt()} %")
                        Bar(st.progress)
                    }
                    is UpdateState.Ready -> {
                        Text("La versión ${st.release.versionName} está lista.", style = MaterialTheme.typography.titleSmall)
                        Help("Android te va a pedir que confirmes. Tus proyectos se conservan.")
                        MainButton("Instalar", { install(st.apk) }, Modifier.fillMaxWidth())
                    }
                    is UpdateState.Failed -> {
                        Text("No se pudo descargar: ${st.message}", color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(10.dp))
                        SoftButton("Intentar otra vez", { check() }, Modifier.fillMaxWidth())
                    }
                }
            }
            Panel {
                Text("Respaldo", style = MaterialTheme.typography.titleLarge)
                Help("Guarda tus proyectos, precios y perfiles en un archivo, para pasarlos a otro celular o no perderlos.")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton("Guardar copia", {
                        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        exportLauncher.launch("HerreroApp respaldo $stamp.json")
                    }, Modifier.weight(1f))
                    SoftButton("Abrir copia", { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, Modifier.weight(1f))
                }
            }
            Text(
                "HerreroApp funciona sin internet, sin anuncios y sin cuentas. Solo se conecta para buscar versiones nuevas en github.com/${Updater.REPO}.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 28.dp),
            )
        }
    }
}

@Composable
private fun Help(text: String) = Text(
    text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
)

/** Avance de la descarga; null = todavía no se sabe cuánto falta. */
@Composable
private fun Bar(progress: Float?) {
    val m = Modifier.fillMaxWidth().padding(top = 10.dp).height(6.dp)
    val off = MaterialTheme.colorScheme.outlineVariant
    if (progress == null) LinearProgressIndicator(m, color = MaterialTheme.taller.tape, trackColor = off)
    else LinearProgressIndicator(progress = { progress }, modifier = m, color = MaterialTheme.taller.tape, trackColor = off, drawStopIndicator = {})
}

@Composable
private fun ReleaseInfo(r: Updater.Release) {
    Text("Versión ${r.versionName}", style = MaterialTheme.typography.titleSmall)
    if (r.notes.isNotBlank()) {
        Text(
            r.notes.lines().filterNot { it.startsWith("Co-Authored-By") || it.startsWith("Claude-Session") }.joinToString("\n").trim(),
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
    }
}

private fun mb(bytes: Long): String = if (bytes <= 0) "?" else String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
