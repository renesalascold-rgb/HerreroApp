package com.rene.herrero.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.rene.herrero.data.PhoneFolders
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** El botón del selector de carpetas de Android, que cambia de nombre según la versión. */
val pickerButton: String = when {
    Build.VERSION.SDK_INT >= 30 -> "«Usar esta carpeta»"
    Build.VERSION.SDK_INT == 29 -> "«Permitir el acceso»"
    else -> "«Seleccionar»"
}

/** Abrir el selector de carpetas, y si todavía se están trayendo los proyectos. */
class FolderPick(val busy: Boolean, val open: () -> Unit)

private object PickFolder : ActivityResultContracts.OpenDocumentTree() {
    // Sin esto, Android 8 y 9 esconden la memoria del teléfono
    override fun createIntent(context: Context, input: Uri?): Intent =
        super.createIntent(context, input).putExtra("android.content.extra.SHOW_ADVANCED", true)
}

/**
 * La persona señala una carpeta y se traen los proyectos que haya ahí. Con [move], desde entonces las copias van a esa carpeta.
 * Va en algo que no desaparezca de la pantalla al llegar los proyectos.
 */
@Composable
fun rememberFolderPick(store: AppStore, move: Boolean): FolderPick {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    val launcher = rememberLauncherForActivityResult(PickFolder) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val r = runCatching { store.openFolder(uri.toString(), move) }.getOrNull()
                busy = false
                val n = r?.arrived ?: 0
                say(
                    when {
                        r == null || !r.ok -> "No se pudo usar esa carpeta. Elige otra."
                        n > 0 -> if (n == 1) "Se recuperó 1 proyecto" else "Se recuperaron $n proyectos"
                        move -> "Las copias se guardan en ${store.backup.state.value.place}"
                        r.arrived == null -> "Ahí no hay proyectos. Busca la carpeta HerreroApp, dentro de Documentos."
                        else -> "Ya tienes todo lo que hay en esa carpeta"
                    },
                )
            }
        }
    }
    return FolderPick(busy) {
        runCatching { launcher.launch(PhoneFolders.start()) }.onFailure { say("Este teléfono no tiene con qué elegir carpetas") }
    }
}

/** "hoy, 1:52 p. m.", "ayer, 18:30", "12 de diciembre" */
private fun moment(context: Context, at: Long): String {
    val time = DateFormat.getTimeFormat(context).format(Date(at))
    fun day(t: Long) = Calendar.getInstance().run { timeInMillis = t; get(Calendar.YEAR) * 1000 + get(Calendar.DAY_OF_YEAR) }
    val yesterday = Calendar.getInstance().run { add(Calendar.DAY_OF_YEAR, -1); timeInMillis }
    return when (day(at)) {
        day(System.currentTimeMillis()) -> "hoy, $time"
        day(yesterday) -> "ayer, $time"
        else -> SimpleDateFormat("d 'de' MMMM", Locale("es", "MX")).format(Date(at))
    }
}

/** Ajustes: dónde se copian solos los proyectos y cómo pasarlos a otro celular. */
@Composable
fun BackupPanel(store: AppStore) {
    val context = LocalContext.current
    val backup = store.backup.state.value
    val recover = rememberFolderPick(store, move = false)
    val move = rememberFolderPick(store, move = true)
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(store.exportAll().toString(2).toByteArray()) } ?: error("no se pudo abrir el archivo")
            }.onSuccess { say("Copia guardada con ${count(store.designs.size, "proyecto")}") }
                .onFailure { say("No se pudo guardar: ${it.message}") }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                store.importAll(context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() } ?: error("no se pudo leer"))
            }.onSuccess { n -> say("La copia traía ${count(n, "proyecto")}") }
                .onFailure { say("Ese archivo no es una copia de HerreroApp") }
        }
    }

    Panel {
        Text("Respaldo", style = MaterialTheme.typography.titleLarge)
        if (backup.place == null) {
            Help("Elige una carpeta y ahí se copian solos tus proyectos, precios y perfiles. Si borras la app, se quedan. Cuando la encuentres, toca $pickerButton.")
            MainButton("Elegir carpeta", move.open, Modifier.fillMaxWidth(), icon = HIcons.Folder, enabled = !move.busy)
        } else {
            Help("Tus proyectos, precios y perfiles se copian solos a la carpeta ${backup.place}. Si borras la app, ahí se quedan.")
            if (backup.failed) {
                Note("No se pudo hacer la última copia. Revisa que haya espacio en el teléfono o cambia de carpeta.", Modifier.padding(bottom = 12.dp), NoteKind.WARNING)
            } else if (backup.at > 0) {
                Row(Modifier.padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(HIcons.Check, contentDescription = null, tint = MaterialTheme.taller.ok, modifier = Modifier.size(20.dp))
                    Text("Última copia: ${moment(context, backup.at)}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 8.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton(if (recover.busy) "Buscando…" else "Recuperar", recover.open, Modifier.weight(1f), enabled = !recover.busy)
                SoftButton("Cambiar carpeta", move.open, Modifier.weight(1f), enabled = !move.busy)
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Pasar todo a otro celular", style = MaterialTheme.typography.titleMedium)
        Help("Guarda un archivo aquí, mándalo y ábrelo en el otro.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftButton("Guardar copia", {
                save.launch("HerreroApp respaldo ${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())}.json")
            }, Modifier.weight(1f))
            SoftButton("Abrir copia", { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, Modifier.weight(1f))
        }
    }
}
