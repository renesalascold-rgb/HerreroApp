package com.rene.herrero.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.Box as Box3
import com.rene.herrero.model.CutListCalculator
import com.rene.herrero.model.Design
import com.rene.herrero.model.FurnitureTemplate
import com.rene.herrero.model.OrderBuilder
import com.rene.herrero.model.Profile
import com.rene.herrero.model.Templates
import com.rene.herrero.model.newId
import java.text.Normalizer

private const val ALL = "Todos"

private fun plain(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/** Muebles que tienen todas las palabras buscadas en su nombre, tipo o descripción. */
internal fun searchTemplates(query: String, list: List<FurnitureTemplate> = Templates.all): List<FurnitureTemplate> {
    val words = plain(query).split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return list
    return list.filter { t -> plain("${t.name} ${t.category} ${t.description}").let { hay -> words.all { it in hay } } }
        .sortedByDescending { t -> plain(t.name).let { n -> words.count { it in n } } }
}

private class Preview(val t: FurnitureTemplate, val design: Design, val size: Box3?)

@Composable
fun TemplatesScreen(store: AppStore, startWithPhotos: Boolean = true, onPick: (String) -> Unit) {
    val profileOf = { id: String -> store.profile(id) }
    // Cada mueble se arma la primera vez que se asoma, no los 60 al entrar
    val previews = remember { HashMap<String, Preview>() }
    fun preview(t: FurnitureTemplate) = previews.getOrPut(t.id) {
        val g = t.generate(t.defaults(), store.profile(t.defaultProfileId))
        val d = Design("preview_${t.id}", t.name, g.members, g.panels, hardware = g.hardware)
        Preview(t, d, d.bounds(profileOf))
    }
    val categories = remember { listOf(ALL) + Templates.all.groupBy { it.category }.entries.sortedByDescending { it.value.size }.map { it.key } }
    var category by rememberSaveable { mutableStateOf(ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var photos by rememberSaveable { mutableStateOf(startWithPhotos) }
    val found = remember(query, category) { searchTemplates(query).filter { category == ALL || it.category == category } }
    val grid = rememberLazyGridState()
    OnBack(query.isNotEmpty()) { query = "" }
    LaunchedEffect(category) { if (grid.firstVisibleItemIndex > 2) grid.scrollToItem(0) }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Catálogo") {
            Switcher(listOf(true, false), photos, { if (it) "Foto" else "Plano" }, { photos = it }, Modifier.padding(end = Edge - 8.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(152.dp),
            state = grid,
            contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Buscar: mesa, cama, con ruedas…") },
                    leadingIcon = { Icon(HIcons.Search, contentDescription = null, modifier = Modifier.size(22.dp)) },
                    trailingIcon = if (query.isNotEmpty()) ({ IconButton(onClick = { query = "" }) { Icon(HIcons.Close, contentDescription = "Borrar búsqueda", modifier = Modifier.size(20.dp)) } }) else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    shape = MaterialTheme.shapes.small, colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.bleed().horizontalScroll(rememberScrollState()).padding(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { c -> Chip(c, category == c, { category = c }) }
                }
            }
            if (found.isEmpty()) {
                item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(vertical = 24.dp)) {
                        Text("No hay muebles con «$query»", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            if (category == ALL) "Prueba con otra palabra, por ejemplo mesa o repisa." else "Puede estar en otro tipo de mueble.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                        )
                        SoftButton(if (category == ALL) "Borrar búsqueda" else "Buscar en todos", { if (category == ALL) query = "" else category = ALL })
                    }
                }
            }
            items(found, key = { it.id }) { t -> CatalogTile(preview(t), photos, profileOf) { onPick(t.id) } }
        }
    }
}

@Composable
private fun CatalogTile(p: Preview, photos: Boolean, profileOf: (String) -> Profile, onClick: () -> Unit) {
    Column(Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.taller.tile)) {
            val photo = Fotos.mueble(p.t.id)
            Crossfade(photos && photo != null, animationSpec = tween(350), label = "foto o plano") { show ->
                if (show) Photo(photo!!, Modifier.fillMaxSize())
                else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { DesignThumb(p.design, profileOf, Modifier.fillMaxSize(PHOTO_FRAME), onTile = true) }
            }
            val moves = p.t.params.any { it.motion }
            val wheels = p.design.hardware.any { it.type.name.startsWith("RODAJA") }
            if (moves) Tag("Se mueve", Modifier.align(Alignment.BottomStart).padding(8.dp), HIcons.Motion)
            else if (wheels) Tag("Con ruedas", Modifier.align(Alignment.BottomStart).padding(8.dp), HIcons.Wheel)
        }
        Text(p.t.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp, end = 4.dp))
        if (p.size != null) {
            Text(Units.dims(p.size.sx, p.size.sy, p.size.sz), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val MeasuresSaver = Saver<SnapshotStateMap<String, Double>, HashMap<String, Double>>(
    save = { HashMap(it) }, restore = { saved -> mutableStateMapOf<String, Double>().apply { putAll(saved) } },
)

/** Ponerle tus medidas a un mueble: la foto se vuelve plano en cuanto cambias algo, y abajo se ve cuánto material pide. */
@Composable
fun TemplateConfigScreen(store: AppStore, templateId: String, onBack: () -> Unit, onCreated: (String) -> Unit, startWithPhoto: Boolean = true) {
    val t = Templates.byId(templateId)
    if (t == null) {
        Column(Modifier.fillMaxSize()) {
            BackBar("Catálogo", onBack)
            EmptyState("Este mueble ya no está en el catálogo", "Regresa y elige otro parecido.")
        }
        return
    }
    // Se conservan al girar el teléfono
    val values = rememberSaveable(saver = MeasuresSaver) { mutableStateMapOf<String, Double>().apply { putAll(t.defaults()) } }
    var profileId by rememberSaveable { mutableStateOf(t.defaultProfileId) }
    var name by rememberSaveable { mutableStateOf(t.name) }
    val photo = Fotos.mueble(t.id)
    var showPhoto by rememberSaveable { mutableStateOf(startWithPhoto && photo != null) }
    val profile = store.profile(profileId)
    val profileOf = { id: String -> store.profile(id) }
    val current = values.toMap()
    val preview = remember(current, profileId) {
        val g = t.generate(current, profile)
        Design("preview", t.name, g.members, g.panels, hardware = g.hardware)
    }
    val settings = store.settings.value
    val (tubes, kilos) = remember(preview, settings) {
        val report = CutListCalculator.compute(preview, profileOf, { 0.0 }, emptyMap(), settings.stock, settings.kerf)
        report.barsToBuy to OrderBuilder.build(preview, report, profileOf, settings.densities).totalKg
    }
    val size = preview.bounds(profileOf)
    fun change(key: String, v: Double) { values[key] = v; showPhoto = false }

    Column(Modifier.fillMaxSize()) {
        BackBar("", onBack) {
            if (photo != null) {
                Switcher(listOf(true, false), showPhoto, { if (it) "Foto" else "Tu medida" }, { showPhoto = it }, Modifier.padding(end = Edge - 4.dp))
            }
        }
        Panes(0.41f, Modifier.weight(1f), picture = { PhotoPlan(photo, preview, profileOf, showPhoto, Modifier.fillMaxSize(), description = t.name) }) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Edge)) {
                Text(t.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 16.dp).semantics { heading() })
                if (size != null) Text(Units.dims(size.sx, size.sy, size.sz), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 2.dp))
                Text(t.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))

                SectionTitle("Tus medidas")
                t.params.forEach { p ->
                    if (p.toggle) {
                        ToggleRow(p.label, (values[p.key] ?: 0.0) >= 0.5, { change(p.key, if (it) 1.0 else 0.0) })
                    } else {
                        ParamSlider(
                            p.label, values[p.key] ?: p.default, p.min, p.max, { change(p.key, it) },
                            Modifier.fillMaxWidth(), unit = p.unit, integer = p.integer, help = p.help,
                        )
                    }
                }
                SectionTitle("Perfil de acero")
                ProfilePicker("", store.allProfiles.filter { it.squareLike }, profile, { profileId = it.id; showPhoto = false }, Modifier.fillMaxWidth())
                if (t.tips.isNotEmpty()) {
                    SectionTitle("Antes de empezar")
                    t.tips.forEach { Note(it, Modifier.padding(bottom = 8.dp)) }
                }
                TextInput("Nombre del proyecto", name, { name = it }, Modifier.padding(top = 20.dp))
                Spacer(Modifier.height(24.dp))
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = Edge, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${count(tubes, "tubo")} de ${meters(settings.stock)}", style = MaterialTheme.typography.titleLarge)
                        Text("${kg(kilos)} en total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    MainButton(
                        "Crear proyecto",
                        onClick = {
                            val d = Design(
                                id = newId("d"),
                                name = name.ifBlank { t.name },
                                members = preview.members,
                                panels = preview.panels,
                                hardware = preview.hardware,
                                templateId = t.id,
                                templateProfileId = profileId,
                                params = current,
                            )
                            store.save(d)
                            onCreated(d.id)
                        },
                    )
                }
            }
        }
    }
}
