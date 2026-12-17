package com.rene.herrero.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rene.herrero.R
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.AssemblyPlanner
import com.rene.herrero.model.CutListCalculator
import com.rene.herrero.model.Design
import com.rene.herrero.model.FurnitureTemplate
import com.rene.herrero.model.OrderBuilder
import com.rene.herrero.model.Profile
import com.rene.herrero.model.Templates
import com.rene.herrero.model.newId
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Muebles que se sugieren en el inicio: de los más fáciles de hacer, uno por tipo. */
private val ideas = listOf("mesa_c", "banco_alto", "librero", "escritorio", "banca_marco", "buro_cajon", "carrito_bar", "mesa_comedor", "silla")

@Composable
fun ProjectsScreen(
    store: AppStore,
    onOpen: (String) -> Unit,
    onTemplates: () -> Unit,
    onTemplate: (String) -> Unit,
    onSettings: () -> Unit,
) {
    var toDelete by remember { mutableStateOf<Design?>(null) }
    val profileOf = { id: String -> store.profile(id) }
    fun newBlank() {
        val d = Design(newId("d"), "Proyecto en blanco")
        store.save(d); onOpen(d.id)
    }
    fun duplicate(d: Design) = store.save(d.copy(id = newId("d"), name = d.name + " (copia)"))
    val backup = store.backup.state.value
    val recover = rememberFolderPick(store, move = false)
    val choose = rememberFolderPick(store, move = true)

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp)) {
            item(key = "title") {
                ScreenTitle("HerreroApp") {
                    IconButton(onClick = onSettings) { Icon(HIcons.Sliders, contentDescription = "Ajustes y actualizaciones") }
                }
            }
            store.update.value?.let { r ->
                item(key = "update_banner") { Notice(HIcons.Save, "Hay una versión nueva: ${r.versionName}", onSettings) }
            }

            val last = store.designs.firstOrNull()
            if (last == null) {
                item(key = "welcome") {
                    if (backup.leftBehind) ComeBack(recover, onIgnore = { store.backup.ignoreLeftBehind() })
                    else Welcome(onTemplates, onBlank = { newBlank() }, recover)
                }
            } else {
                // Lo que falta para que nada se pierda si se borra la app
                when {
                    backup.leftBehind -> item(key = "left_behind") { Notice(HIcons.Folder, "Quedaron proyectos de antes en este teléfono. Recupéralos.", recover.open) }
                    backup.place == null -> item(key = "no_folder") { Notice(HIcons.Folder, "Elige una carpeta para que tus proyectos no se borren con la app", choose.open) }
                    backup.failed -> item(key = "copy_failed") { Notice(HIcons.Warning, "No se pudieron copiar tus proyectos a la carpeta", onSettings) }
                }
                item(key = "continue") {
                    ContinueCard(store, last, Modifier.padding(horizontal = Edge), onClick = { onOpen(last.id) }, onDuplicate = { duplicate(last) }, onDelete = { toDelete = last })
                }
            }

            item(key = "ideas_title") {
                SectionLabel(if (last == null) "Ideas para hacer" else "Empieza otro mueble", Modifier.padding(start = Edge, end = Edge, top = 22.dp)) {
                    LinkButton("Ver los ${Templates.all.size}", onTemplates)
                }
            }
            item(key = "ideas") {
                LazyRow(contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (last != null) item(key = "blank") { BlankTile { newBlank() } }
                    items(ideas.mapNotNull { Templates.byId(it) }, key = { it.id }) { t -> IdeaTile(t) { onTemplate(t.id) } }
                }
            }

            val rest = store.designs.drop(1)
            if (rest.isNotEmpty()) {
                item(key = "list_title") { SectionLabel("Tus otros proyectos", Modifier.padding(horizontal = Edge).padding(top = 22.dp, bottom = 4.dp)) }
                items(rest, key = { it.id }) { d ->
                    ProjectRow(d, profileOf, onClick = { onOpen(d.id) }, onDuplicate = { duplicate(d) }, onDelete = { toDelete = d })
                }
            }
        }
    }

    toDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Eliminar «${d.name}»?", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("Se borran su plano, sus cortes y sus notas. No se puede deshacer.") },
            confirmButton = { TextButton(onClick = { store.delete(d.id); toDelete = null }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Conservar") } },
        )
    }
}

/** Aviso de un renglón que lleva a resolverlo. */
@Composable
private fun Notice(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = Edge).padding(bottom = 12.dp).fillMaxWidth().clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        Icon(HIcons.Next, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

/** La app ya había estado en este teléfono: sus copias siguen en la carpeta. */
@Composable
private fun ComeBack(recover: FolderPick, onIgnore: () -> Unit) {
    Column {
        Photo(R.drawable.portada, Modifier.fillMaxWidth().aspectRatio(4f / 3f), description = "Mesa de acero y madera recién hecha en un taller")
        Column(Modifier.padding(horizontal = Edge)) {
            Text("Tus proyectos siguen aquí", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 20.dp))
            Text(
                "Se quedaron en la carpeta HerreroApp de este teléfono, con tus precios y tus perfiles. En la pantalla que sigue, toca $pickerButton.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
            )
            MainButton(if (recover.busy) "Recuperando…" else "Recuperar mis proyectos", recover.open, Modifier.fillMaxWidth(), icon = HIcons.Folder, enabled = !recover.busy)
            Spacer(Modifier.height(10.dp))
            SoftButton("Empezar de cero", onIgnore, Modifier.fillMaxWidth())
        }
    }
}

/** Primera vez: qué hace la app y por dónde empezar. */
@Composable
private fun Welcome(onTemplates: () -> Unit, onBlank: () -> Unit, recover: FolderPick) {
    Column {
        Photo(R.drawable.portada, Modifier.fillMaxWidth().aspectRatio(4f / 3f), description = "Mesa de acero y madera recién hecha en un taller")
        Column(Modifier.padding(horizontal = Edge)) {
            Text("Haz tus propios muebles", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 20.dp))
            Text(
                "Elige un diseño y ponle tus medidas. La app te dice cuántos tubos comprar, cómo cortarlos y en qué orden soldarlos.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
            )
            MainButton("Ver el catálogo", onTemplates, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            SoftButton("Empezar en blanco", onBlank, Modifier.fillMaxWidth())
            LinkButton(if (recover.busy) "Recuperando…" else "Recuperar proyectos de antes", recover.open, Modifier.padding(top = 6.dp))
        }
    }
}

/** Empezar sin plantilla, junto a las fotos del catálogo. */
@Composable
private fun BlankTile(onClick: () -> Unit) {
    Column(Modifier.width(112.dp).clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().height(156.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.taller.tape),
            contentAlignment = Alignment.Center,
        ) { Icon(HIcons.Plus, contentDescription = null, tint = MaterialTheme.taller.onTape, modifier = Modifier.size(34.dp)) }
        Text("En blanco", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
    }
}

/** El último proyecto, en grande, con lo que falta por hacer. */
@Composable
private fun ContinueCard(store: AppStore, d: Design, modifier: Modifier, onClick: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    val profileOf = { id: String -> store.profile(id) }
    val settings = store.settings.value
    val b = d.bounds(profileOf)
    val (cuts, steps) = remember(d, settings) {
        val report = CutListCalculator.compute(d, profileOf, { 0.0 }, emptyMap(), settings.stock, settings.kerf)
        val rows = OrderBuilder.build(d, report, profileOf, settings.densities).rows
        val st = AssemblyPlanner.stepsFor(d, profileOf)
        (rows.count { it.key in d.cutDone } to rows.size) to (st.count { it.id in d.stepsDone } to st.size)
    }
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            Box(Modifier.fillMaxWidth().height(216.dp).background(MaterialTheme.taller.canvas)) {
                DesignThumb(d, profileOf, Modifier.fillMaxSize())
                ProjectMenu(Modifier.align(Alignment.TopEnd).padding(4.dp), onDuplicate, onDelete)
            }
            Column(Modifier.padding(16.dp)) {
                Text(d.name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (b != null) Units.dims(b.sx, b.sy, b.sz) else "Sin piezas todavía",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (cuts.second > 0) {
                    Progress(cuts.first + steps.first, cuts.second + steps.second, Modifier.padding(top = 14.dp, bottom = 8.dp))
                    Text(
                        when {
                            cuts.first == 0 && steps.first == 0 -> "Listo para comprar y cortar"
                            steps.first >= steps.second && steps.second > 0 -> "Terminado"
                            cuts.first < cuts.second -> "Cortes: ${cuts.first} de ${cuts.second}"
                            else -> "Armado: paso ${steps.first + 1} de ${steps.second}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectMenu(modifier: Modifier, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) { Icon(HIcons.More, contentDescription = "Opciones del proyecto") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Duplicar") }, leadingIcon = { Icon(HIcons.Copy, null, Modifier.size(20.dp)) }, onClick = { open = false; onDuplicate() })
            DropdownMenuItem(text = { Text("Eliminar") }, leadingIcon = { Icon(HIcons.Trash, null, Modifier.size(20.dp)) }, onClick = { open = false; onDelete() })
        }
    }
}

@Composable
private fun IdeaTile(t: FurnitureTemplate, onClick: () -> Unit) {
    Column(Modifier.width(156.dp).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.taller.tile)) {
            Fotos.mueble(t.id)?.let { Photo(it, Modifier.fillMaxSize()) }
        }
        Text(t.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, end = 4.dp))
    }
}

@Composable
private fun ProjectRow(d: Design, profileOf: (String) -> Profile, onClick: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    val b = d.bounds(profileOf)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = Edge, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(84.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.taller.canvas)) {
            DesignThumb(d, profileOf, Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(d.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                if (b != null) Units.dims(b.sx, b.sy, b.sz) else "Sin piezas todavía",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Editado el ${SimpleDateFormat("d 'de' MMMM", Locale("es", "MX")).format(Date(d.updatedAt))}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProjectMenu(Modifier, onDuplicate, onDelete)
    }
}
