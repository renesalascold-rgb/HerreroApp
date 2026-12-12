@file:OptIn(ExperimentalMaterial3Api::class)

package com.rene.herrero.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.FilterChip
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.rene.herrero.R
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CardDefaults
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
fun ProjectsScreen(
    store: AppStore,
    onOpen: (String) -> Unit,
    onTemplates: () -> Unit,
    onTemplate: (String) -> Unit,
    onGuide: () -> Unit,
    onSettings: () -> Unit,
) {
    var askNew by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Design?>(null) }
    val profileOf = { id: String -> store.profile(id) }
    val quick = remember {
        listOf("mesa_comedor", "escritorio", "librero", "carrito_servicio", "banco_alto", "base_cama").mapNotNull { id ->
            Templates.byId(id)?.let { t ->
                val g = t.generate(t.defaults(), store.profile(t.defaultProfileId))
                t to Design("q_" + t.id, t.name, g.members, emptyList())
            }
        }
    }
    fun newBlank() {
        val d = Design(newId("d"), "Proyecto en blanco")
        store.save(d); onOpen(d.id)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "hero") {
                Box(Modifier.fillMaxWidth().height(210.dp)) {
                    Illustration(R.drawable.ill_hero, Modifier.fillMaxSize(), fadeBottom = true, fadeLeft = true)
                    IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                        Icon(Icons.Filled.Settings, contentDescription = "Ajustes y actualizaciones")
                    }
                    Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 18.dp, end = 120.dp)) {
                        Text("HerreroApp", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                        Text(
                            "Diseña, corta y suelda tus propios muebles",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "${store.designs.size} proyecto${if (store.designs.size == 1) "" else "s"} · ${Templates.all.size} plantillas",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            store.update.value?.let { r ->
                item(key = "update_banner") {
                    Card(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onSettings),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Hay una versión nueva: ${r.versionName}", fontWeight = FontWeight.Bold)
                                Text("Toca para descargarla e instalarla", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            item(key = "quick_title") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Empieza con una plantilla", Modifier.weight(1f))
                    TextButton(onClick = onTemplates) { Text("Ver todas") }
                }
            }
            item(key = "quick") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(quick, key = { it.first.id }) { (t, d) ->
                        Column(
                            Modifier.width(140.dp).clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                                .clickable { onTemplate(t.id) },
                        ) {
                            Box(Modifier.fillMaxWidth().height(104.dp).background(cardGradient())) {
                                DesignThumb(d, profileOf, Modifier.fillMaxSize().padding(8.dp))
                            }
                            Text(
                                t.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
            if (store.designs.isEmpty()) {
                item(key = "empty") {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Illustration(R.drawable.ill_empty, Modifier.fillMaxWidth().height(170.dp))
                        Column(Modifier.padding(16.dp)) {
                            Text("Todavía no tienes proyectos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Elige una plantilla y ajusta las medidas, o arma tu estructura barra por barra. " +
                                    "La app te dice cuántos tubos comprar y cómo cortarlos.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = onTemplates, modifier = Modifier.fillMaxWidth()) { Text("Elegir plantilla") }
                            OutlinedButton(onClick = { newBlank() }, modifier = Modifier.fillMaxWidth()) { Text("Empezar en blanco") }
                        }
                    }
                }
            } else {
                item(key = "list_title") {
                    SectionLabel("Tus proyectos", Modifier.padding(horizontal = 16.dp))
                }
                items(store.designs, key = { it.id }) { d ->
                    ProjectCard(
                        d, profileOf,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        onClick = { onOpen(d.id) },
                        onDuplicate = { store.save(d.copy(id = newId("d"), name = d.name + " (copia)")) },
                        onDelete = { toDelete = d },
                    )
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
            dismissButton = { TextButton(onClick = { askNew = false; newBlank() }) { Text("En blanco") } },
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

/** Fondo de las miniaturas: carbón con un brillo naranja tenue. */
@Composable
fun cardGradient(): Brush = Brush.radialGradient(
    0f to Color(0xFF262B31),
    1f to MaterialTheme.colorScheme.surfaceContainerLowest,
)

@Composable
private fun ProjectCard(
    d: Design,
    profileOf: (String) -> com.rene.herrero.model.Profile,
    modifier: Modifier,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val b = d.bounds(profileOf)
    androidx.compose.material3.Surface(
        modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 112.dp, height = 96.dp).background(cardGradient())) {
                DesignThumb(d, profileOf, Modifier.fillMaxSize().padding(6.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(d.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (b != null) {
                    Text(Units.dims(b.sx, b.sy, b.sz), style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    "${d.members.size} barras · ${SimpleDateFormat("d MMM", Locale("es", "MX")).format(Date(d.updatedAt))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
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
            val d = Design("preview_${t.id}", t.name, g.members, g.panels, hardware = g.hardware)
            Triple(t, d, d.bounds { store.profile(it) })
        }
    }
    val categories = remember { listOf("Todas") + Templates.all.map { it.category }.distinct() }
    var category by remember { mutableStateOf("Todas") }
    val profileOf = { id: String -> store.profile(id) }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Plantillas") }, windowInsets = WindowInsets(0.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(categories) { c ->
                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(previews.filter { category == "Todas" || it.first.category == category }, key = { it.first.id }) { (t, d, b) ->
                androidx.compose.material3.Surface(
                    Modifier.fillMaxWidth().clickable { onPick(t.id) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) { Column {
                    Box(Modifier.fillMaxWidth().aspectRatio(1.2f).background(cardGradient())) {
                        DesignThumb(d, profileOf, Modifier.fillMaxSize().padding(10.dp))
                        val badge = when {
                            t.params.any { it.motion } -> "Con mecanismo"
                            d.hardware.any { it.type.name.startsWith("RODAJA") } -> "Con ruedas"
                            else -> null
                        }
                        if (badge != null) Tag(badge, Modifier.align(Alignment.TopStart).padding(8.dp), MaterialTheme.colorScheme.secondaryContainer)
                    }
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(t.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (b != null) {
                            Text(
                                Units.dims(b.sx, b.sy, b.sz),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } }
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
    val preview = Design("preview", name, g.members, g.panels, hardware = g.hardware)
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
                    ParamSlider(
                        p.label, values[p.key] ?: p.default, p.min, p.max, { values[p.key] = it },
                        Modifier.fillMaxWidth(), unit = p.unit, integer = p.integer, help = p.help,
                    )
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
                        hardware = g.hardware,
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
