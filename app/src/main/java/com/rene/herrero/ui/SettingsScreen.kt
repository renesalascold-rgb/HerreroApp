@file:OptIn(ExperimentalMaterial3Api::class)

package com.rene.herrero.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
        TopAppBar(
            title = { Text("Ajustes y actualizaciones") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás") } },
            windowInsets = WindowInsets(0.dp),
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Modo taller", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Letras y botones grandes (para usar con guantes), alto contraste, pantalla siempre encendida y avanzar pasos con el volumen.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = store.settings.value.workshop,
                        onCheckedChange = { on -> store.updateSettings { it.copy(workshop = on) } },
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(16.dp).fillMaxWidth()) {
                    Text("Unidades", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Así se muestran y se escriben todas las medidas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LengthUnit.values().forEach { lu ->
                            androidx.compose.material3.FilterChip(
                                selected = Units.unit == lu,
                                onClick = { store.updateSettings { it.copy(unit = lu.name) } },
                                label = { Text(lu.label) },
                            )
                        }
                    }
                    Text(
                        "Ejemplo: ${Units.len(455.0)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(16.dp).fillMaxWidth()) {
                    Text("Actualizaciones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Versión instalada: $currentName", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    when (val st = state) {
                        UpdateState.Idle -> Button(onClick = { check() }, modifier = Modifier.fillMaxWidth()) { Text("Buscar actualización") }
                        UpdateState.Checking -> {
                            Text("Buscando…")
                            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
                        }
                        UpdateState.UpToDate -> {
                            Text("✓ Tienes la versión más nueva.", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            OutlinedButton(onClick = { check() }) { Text("Volver a buscar") }
                        }
                        UpdateState.Offline -> {
                            Text("No se pudo revisar. Revisa tu conexión a internet e intenta de nuevo.")
                            OutlinedButton(onClick = { check() }) { Text("Intentar de nuevo") }
                        }
                        is UpdateState.Available -> {
                            ReleaseInfo(st.release)
                            Button(onClick = { download(st.release) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Descargar ${st.release.versionName} (${mb(st.release.sizeBytes)})")
                            }
                        }
                        is UpdateState.Downloading -> {
                            Text("Descargando ${st.release.versionName}… ${(st.progress * 100).toInt()} %")
                            LinearProgressIndicator(progress = { st.progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                        }
                        is UpdateState.Ready -> {
                            Text("Listo para instalar la versión ${st.release.versionName}.", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Android te va a pedir confirmar. Tus proyectos se conservan al actualizar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(6.dp))
                            Button(onClick = { install(st.apk) }, modifier = Modifier.fillMaxWidth()) { Text("Instalar ahora") }
                        }
                        is UpdateState.Failed -> {
                            Text("Algo falló: ${st.message}", color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = { check() }) { Text("Intentar de nuevo") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "La app solo usa internet para esto: revisa las versiones publicadas en GitHub y descarga la nueva. Todo lo demás funciona sin conexión.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(16.dp).fillMaxWidth()) {
                    Text("Respaldo de proyectos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Guarda todos tus proyectos, precios y perfiles en un archivo para pasarlos a otro celular o no perderlos si desinstalas la app.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exportLauncher.launch("HerreroApp respaldo $stamp.json")
                        }, modifier = Modifier.weight(1f)) { Text("Guardar respaldo") }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, modifier = Modifier.weight(1f)) {
                            Text("Importar")
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(16.dp).fillMaxWidth()) {
                    Text("Acerca de", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("HerreroApp · diseña, corta y suelda tus propios muebles.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Sin anuncios y sin cuentas. Código en github.com/${Updater.REPO}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ReleaseInfo(r: Updater.Release) {
    Text("Nueva versión ${r.versionName}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    if (r.notes.isNotBlank()) {
        Text(
            r.notes.lines().filterNot { it.startsWith("Co-Authored-By") || it.startsWith("Claude-Session") }.joinToString("\n").trim(),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 6.dp),
        )
    }
}

private fun mb(bytes: Long): String = if (bytes <= 0) "?" else String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
