@file:OptIn(ExperimentalMaterial3Api::class)

package com.rene.herrero.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.Design
import com.rene.herrero.model.Templates
import com.rene.herrero.model.fmt
import com.rene.herrero.model.newId
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsScreen(store: AppStore, onOpen: (String) -> Unit, onTemplates: () -> Unit) {
    var askNew by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Design?>(null) }
    val profileOf = { id: String -> store.profile(id) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text("HerreroApp", fontWeight = FontWeight.Bold) },
                windowInsets = WindowInsets(0.dp),
            )
            if (store.designs.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("🔥", style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.height(12.dp))
                    Text("Diseña tu primer mueble", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Empieza con una plantilla (mesa, banca, librero, base de cama…) y ajusta las medidas, o arma tu estructura barra por barra.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onTemplates, modifier = Modifier.fillMaxWidth()) { Text("Elegir plantilla") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        val d = Design(newId("d"), "Proyecto en blanco")
                        store.save(d); onOpen(d.id)
                    }, modifier = Modifier.fillMaxWidth()) { Text("Empezar en blanco") }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(store.designs, key = { it.id }) { d ->
                        ProjectCard(
                            d, profileOf,
                            onClick = { onOpen(d.id) },
                            onDuplicate = {
                                val copy = d.copy(id = newId("d"), name = d.name + " (copia)")
                                store.save(copy)
                            },
                            onDelete = { toDelete = d },
                        )
                    }
                }
            }
        }
        if (store.designs.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = { askNew = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Nuevo") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    if (askNew) {
        AlertDialog(
            onDismissRequest = { askNew = false },
            title = { Text("Nuevo proyecto") },
            text = { Text("¿Quieres partir de una plantilla con medidas editables o empezar con la estructura vacía?") },
            confirmButton = { TextButton(onClick = { askNew = false; onTemplates() }) { Text("Plantilla") } },
            dismissButton = {
                TextButton(onClick = {
                    askNew = false
                    val d = Design(newId("d"), "Proyecto en blanco")
                    store.save(d); onOpen(d.id)
                }) { Text("En blanco") }
            },
        )
    }
    toDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Eliminar \"${d.name}\"") },
            text = { Text("Se borra el proyecto con sus planos y notas. No se puede deshacer.") },
            confirmButton = { TextButton(onClick = { store.delete(d.id); toDelete = null }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ProjectCard(
    d: Design,
    profileOf: (String) -> com.rene.herrero.model.Profile,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val b = d.bounds(profileOf)
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(92.dp).background(MaterialTheme.colorScheme.surfaceContainerLowest, RoundedCornerShape(10.dp)),
            ) { DesignThumb(d, profileOf, Modifier.fillMaxSize().padding(4.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(d.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (b != null) {
                    Text(
                        "${fmt(b.sx)} × ${fmt(b.sy)} × ${fmt(b.sz)} mm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "${d.members.size} barras · ${d.panels.size} tableros · " +
                        SimpleDateFormat("d MMM yyyy", Locale("es", "MX")).format(Date(d.updatedAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Opciones") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Duplicar") }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Eliminar") }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

@Composable
fun TemplatesScreen(store: AppStore, onPick: (String) -> Unit) {
    val previews = remember {
        Templates.all.map { t ->
            val g = t.generate(t.defaults(), store.profile(t.defaultProfileId))
            t to Design("preview_${t.id}", t.name, g.members, g.panels)
        }
    }
    val profileOf = { id: String -> store.profile(id) }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Plantillas") }, windowInsets = WindowInsets(0.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(previews, key = { it.first.id }) { (t, d) ->
                Card(Modifier.fillMaxWidth().clickable { onPick(t.id) }) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1.25f)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                    ) { DesignThumb(d, profileOf, Modifier.fillMaxSize().padding(8.dp)) }
                    Column(Modifier.padding(10.dp)) {
                        Text(t.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(t.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun TemplateConfigScreen(store: AppStore, templateId: String, onBack: () -> Unit, onCreated: (String) -> Unit) {
    val t = Templates.byId(templateId)
    if (t == null) {
        Text("Plantilla no encontrada", Modifier.padding(24.dp))
        return
    }
    val values = remember { mutableStateMapOf<String, Double>().apply { putAll(t.defaults()) } }
    var profileId by remember { mutableStateOf(t.defaultProfileId) }
    var name by remember { mutableStateOf(t.name) }
    val profile = store.profile(profileId)
    val g = t.generate(values.toMap(), profile)
    val preview = Design("preview", name, g.members, g.panels)
    val profileOf = { id: String -> store.profile(id) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(t.name) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás") }
            },
            windowInsets = WindowInsets(0.dp),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            InteractivePlan(
                design = preview,
                profileOf = profileOf,
                view = PlanView.ISO,
                selectedId = null,
                onSelect = {},
                modifier = Modifier.fillMaxWidth().height(260.dp),
            )
            Text(t.description, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            SectionTitle("Perfil")
            Picker(
                "Perfil de la estructura",
                store.allProfiles.filter { it.squareLike },
                profile,
                { it.name },
                { profileId = it.id },
                Modifier.fillMaxWidth(),
            )
            SectionTitle("Medidas")
            t.params.forEach { p ->
                if (p.toggle) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.label, Modifier.weight(1f))
                        Switch(checked = (values[p.key] ?: 0.0) >= 0.5, onCheckedChange = { values[p.key] = if (it) 1.0 else 0.0 })
                    }
                } else {
                    NumberField(
                        p.label, values[p.key] ?: p.default, { values[p.key] = it },
                        Modifier.fillMaxWidth().padding(vertical = 3.dp), suffix = p.unit,
                    )
                    if (p.help.isNotEmpty()) {
                        Text(p.help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (t.tips.isNotEmpty()) {
                SectionTitle("Consejos")
                t.tips.forEach { tip -> Text("• $tip", Modifier.padding(vertical = 2.dp)) }
            }
            SectionTitle("Nombre del proyecto")
            androidx.compose.material3.OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val d = Design(
                        id = newId("d"),
                        name = name.ifBlank { t.name },
                        members = g.members,
                        panels = g.panels,
                        templateId = t.id,
                        templateProfileId = profileId,
                        params = values.toMap(),
                    )
                    store.save(d)
                    onCreated(d.id)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Crear proyecto") }
            Spacer(Modifier.height(24.dp))
        }
    }
}
