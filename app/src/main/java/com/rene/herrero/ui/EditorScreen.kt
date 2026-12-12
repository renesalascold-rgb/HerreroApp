@file:OptIn(ExperimentalMaterial3Api::class)

package com.rene.herrero.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.export.PdfExporter
import com.rene.herrero.model.Axis
import com.rene.herrero.model.Design
import com.rene.herrero.model.Member
import com.rene.herrero.model.Panel
import com.rene.herrero.model.Profile
import com.rene.herrero.model.Templates
import com.rene.herrero.model.fmt
import com.rene.herrero.model.newId

/**
 * Lienzo con el plano: en 3D se gira arrastrando, en 2D se desplaza; pellizcar hace zoom y tocar selecciona.
 * [resetKey] reinicia la cámara cuando cambia.
 */
@Composable
fun InteractivePlan(
    design: Design,
    profileOf: (String) -> Profile,
    view: PlanView,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Any = 0,
    memberColors: Map<String, Int>? = null,
) {
    val density = LocalDensity.current.density
    val hits = remember { arrayOf<List<Hit>>(emptyList()) }
    var camera by remember(view, resetKey) { mutableStateOf(Camera()) }
    val select by rememberUpdatedState(onSelect)
    Canvas(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .pointerInput(view, resetKey) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val c = camera
                    camera = if (view == PlanView.ISO) {
                        c.copy(
                            yaw = c.yaw + pan.x * 0.008f,
                            pitch = (c.pitch + pan.y * 0.008f).coerceIn(-0.15f, 1.5707f),
                            zoom = (c.zoom * zoom).coerceIn(0.3f, 8f),
                        )
                    } else {
                        c.copy(panX = c.panX + pan.x, panY = c.panY + pan.y, zoom = (c.zoom * zoom).coerceIn(0.3f, 10f))
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { o -> select(hits[0].pick(o.x, o.y)) }
            },
    ) {
        drawIntoCanvas { c ->
            hits[0] = PlanRenderer.draw(
                c.nativeCanvas, 0f, 0f, size.width, size.height, design, profileOf,
                view, camera, selectedId, PlanStyle.screen(density), memberColors = memberColors,
            )
        }
    }
}

@Composable
fun EditorScreen(store: AppStore, designId: String, onBack: () -> Unit, onPrices: () -> Unit) {
    val initial = remember(designId) { store.design(designId) }
    if (initial == null) {
        Column(Modifier.padding(24.dp)) {
            Text("No se encontró el proyecto.")
            TextButton(onClick = onBack) { Text("Regresar") }
        }
        return
    }
    var design by remember(designId) { mutableStateOf(initial) }
    fun update(d: Design) {
        design = d
        store.save(d)
    }

    var tab by remember { mutableIntStateOf(0) }
    var showRename by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            runCatching { PdfExporter.export(context, uri, design, store) }
                .onSuccess { Toast.makeText(context, "Plano guardado en PDF", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "No se pudo guardar: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    design.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { showRename = true },
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás") }
            },
            actions = {
                IconButton(onClick = { showRename = true }) { Icon(Icons.Filled.Edit, contentDescription = "Renombrar") }
                IconButton(onClick = { pdfLauncher.launch(design.name.replace(Regex("[^A-Za-z0-9áéíóúñÁÉÍÓÚÑ _-]"), "") + " - plano.pdf") }) {
                    Icon(Icons.Filled.Share, contentDescription = "Exportar PDF")
                }
            },
            windowInsets = WindowInsets(0.dp),
        )
        TabRow(selectedTabIndex = tab) {
            listOf("Plano", "Tubos", "Cortes", "Notas").forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }
        when (tab) {
            0 -> PlanTab(store, design, ::update)
            1 -> TubesTab(store, design, onPrices)
            2 -> CutsTab(store, design, onPrices)
            else -> NotesTab(design) { update(design.copy(notes = it)) }
        }
    }

    if (showRename) {
        var name by remember { mutableStateOf(design.name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Nombre del proyecto") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) update(design.copy(name = name.trim()))
                    showRename = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun PlanTab(store: AppStore, design: Design, update: (Design) -> Unit) {
    var view by remember { mutableStateOf(PlanView.ISO) }
    var resetKey by remember { mutableIntStateOf(0) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var big by remember { mutableStateOf(false) }
    var showParams by remember { mutableStateOf(false) }
    val profileOf = { id: String -> store.profile(id) }
    val template = Templates.byId(design.templateId)

    val selMember = design.members.firstOrNull { it.id == selectedId }
    val selPanel = design.panels.firstOrNull { it.id == selectedId }

    fun defaultProfileId(): String =
        design.members.groupingBy { it.profileId }.eachCount().maxByOrNull { it.value }?.key
            ?: design.templateProfileId ?: "ptr_1_14"

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlanView.values().forEach { v ->
                FilterChip(selected = view == v, onClick = { view = v }, label = { Text(v.label) })
            }
        }
        InteractivePlan(
            design = design,
            profileOf = profileOf,
            view = view,
            selectedId = selectedId,
            onSelect = { selectedId = it },
            modifier = Modifier.fillMaxWidth().height(if (big) 460.dp else 290.dp).padding(horizontal = 12.dp),
            resetKey = resetKey,
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (view == PlanView.ISO) "Arrastra para girar · pellizca para zoom · toca una pieza"
                else "Arrastra para mover · pellizca para zoom · toca una pieza",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { resetKey++ }) { Icon(Icons.Filled.Refresh, contentDescription = "Centrar vista") }
            TextButton(onClick = { big = !big }) { Text(if (big) "Reducir" else "Ampliar") }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (template != null) {
                        Button(onClick = { showParams = true }) { Text("Medidas") }
                    }
                    FilledTonalButton(onClick = {
                        val m = Member(newId("m"), "Barra ${design.members.size + 1}", defaultProfileId(), Axis.X, 0.0, 0.0, 0.0, 500.0)
                        update(design.copy(members = design.members + m))
                        selectedId = m.id
                    }) { Text("+ Barra") }
                    FilledTonalButton(onClick = {
                        val b = design.bounds(profileOf)
                        val p = if (b != null) {
                            Panel(newId("p"), "Tablero ${design.panels.size + 1}", "Madera", b.x0, b.y0, b.z1, b.sx, b.sy, 25.0)
                        } else {
                            Panel(newId("p"), "Tablero ${design.panels.size + 1}", "Madera", 0.0, 0.0, 0.0, 600.0, 400.0, 25.0)
                        }
                        update(design.copy(panels = design.panels + p))
                        selectedId = p.id
                    }) { Text("+ Tablero") }
                }
            }
            if (selMember != null) {
                item(key = "edit_" + selMember.id) {
                    MemberEditor(
                        m = selMember,
                        profiles = store.allProfiles,
                        profile = store.profile(selMember.profileId),
                        onChange = { nm -> update(design.copy(members = design.members.map { if (it.id == nm.id) nm else it })) },
                        onDuplicate = {
                            val copy = selMember.copy(
                                id = newId("m"), name = selMember.name + " (copia)",
                                x = if (selMember.axis != Axis.X) selMember.x + 100 else selMember.x,
                                y = if (selMember.axis == Axis.X) selMember.y + 100 else selMember.y,
                            )
                            update(design.copy(members = design.members + copy)); selectedId = copy.id
                        },
                        onMirror = { axis ->
                            val b = design.bounds(profileOf)
                            if (b != null) {
                                val box = selMember.box(store.profile(selMember.profileId))
                                val copy = if (axis == Axis.X) {
                                    selMember.copy(id = newId("m"), name = selMember.name + " (espejo)", x = b.x0 + b.x1 - box.x1)
                                } else {
                                    selMember.copy(id = newId("m"), name = selMember.name + " (espejo)", y = b.y0 + b.y1 - box.y1)
                                }
                                update(design.copy(members = design.members + copy)); selectedId = copy.id
                            }
                        },
                        onDelete = {
                            update(design.copy(members = design.members.filterNot { it.id == selMember.id })); selectedId = null
                        },
                        onClose = { selectedId = null },
                    )
                }
            }
            if (selPanel != null) {
                item(key = "edit_" + selPanel.id) {
                    PanelEditor(
                        p = selPanel,
                        onChange = { np -> update(design.copy(panels = design.panels.map { if (it.id == np.id) np else it })) },
                        onDuplicate = {
                            val copy = selPanel.copy(id = newId("p"), name = selPanel.name + " (copia)", z = selPanel.z + selPanel.sz + 200)
                            update(design.copy(panels = design.panels + copy)); selectedId = copy.id
                        },
                        onDelete = {
                            update(design.copy(panels = design.panels.filterNot { it.id == selPanel.id })); selectedId = null
                        },
                        onClose = { selectedId = null },
                    )
                }
            }
            item { SectionTitle("Piezas (${design.members.size + design.panels.size})") }
            items(design.members, key = { it.id }) { m ->
                PieceRow(
                    title = m.name,
                    subtitle = "${store.profile(m.profileId).name} · ${m.axis.label}",
                    value = "${fmt(m.length)} mm",
                    selected = m.id == selectedId,
                    onClick = { selectedId = if (selectedId == m.id) null else m.id },
                )
            }
            items(design.panels, key = { it.id }) { p ->
                PieceRow(
                    title = p.name,
                    subtitle = "${p.material} · tablero",
                    value = "${fmt(p.sx)}×${fmt(p.sy)}×${fmt(p.sz)}",
                    selected = p.id == selectedId,
                    onClick = { selectedId = if (selectedId == p.id) null else p.id },
                )
            }
        }
    }

    if (showParams && template != null) {
        val values = remember { mutableStateMapOf<String, Double>().apply { putAll(template.defaults()); putAll(design.params) } }
        var pid by remember { mutableStateOf(design.templateProfileId ?: template.defaultProfileId) }
        AlertDialog(
            onDismissRequest = { showParams = false },
            title = { Text("Medidas de ${template.name}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Picker("Perfil", store.allProfiles.filter { it.squareLike }, store.profile(pid), { it.name }, { pid = it.id }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    template.params.forEach { p ->
                        if (p.toggle) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(p.label, Modifier.weight(1f))
                                Switch(checked = (values[p.key] ?: 0.0) >= 0.5, onCheckedChange = { values[p.key] = if (it) 1.0 else 0.0 })
                            }
                        } else {
                            NumberField(p.label, values[p.key] ?: p.default, { values[p.key] = it }, Modifier.fillMaxWidth().padding(vertical = 2.dp), p.unit)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Al aplicar se vuelven a generar todas las piezas. Los cambios que hiciste a mano en barras sueltas se pierden.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val g = template.generate(values.toMap(), store.profile(pid))
                    update(design.copy(members = g.members, panels = g.panels, params = values.toMap(), templateProfileId = pid))
                    selectedId = null
                    showParams = false
                }) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { showParams = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun PieceRow(title: String, subtitle: String, value: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EditorCard(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Cerrar") }
            }
            content()
        }
    }
}

@Composable
private fun MemberEditor(
    m: Member,
    profiles: List<Profile>,
    profile: Profile,
    onChange: (Member) -> Unit,
    onDuplicate: () -> Unit,
    onMirror: (Axis) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    EditorCard("Editar barra", onClose) {
        OutlinedTextField(
            value = m.name, onValueChange = { onChange(m.copy(name = it)) },
            label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Picker("Perfil", profiles, profile, { it.name }, { onChange(m.copy(profileId = it.id)) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text("Dirección", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Axis.values().forEach { a ->
                FilterChip(selected = m.axis == a, onClick = { onChange(m.copy(axis = a)) }, label = { Text(a.label) })
            }
        }
        NumberField("Largo de corte", m.length, { if (it > 0) onChange(m.copy(length = it)) }, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField("X", m.x, { onChange(m.copy(x = it)) }, Modifier.weight(1f))
            NumberField("Y", m.y, { onChange(m.copy(y = it)) }, Modifier.weight(1f))
            NumberField("Z", m.z, { onChange(m.copy(z = it)) }, Modifier.weight(1f))
        }
        Text(
            "X, Y, Z = esquina de la barra más cercana al origen (izquierda, frente, piso).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Punta A", Modifier.width(60.dp))
            listOf(90, 45).forEach { a -> FilterChip(selected = m.cutA == a, onClick = { onChange(m.copy(cutA = a)) }, label = { Text("$a°") }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Punta B", Modifier.width(60.dp))
            listOf(90, 45).forEach { a -> FilterChip(selected = m.cutB == a, onClick = { onChange(m.copy(cutB = a)) }, label = { Text("$a°") }) }
        }
        if (profile.sectionW != profile.sectionH) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Girar sección 90°", Modifier.weight(1f))
                Switch(checked = m.rotated, onCheckedChange = { onChange(m.copy(rotated = it)) })
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onDuplicate) { Text("Duplicar") }
            OutlinedButton(onClick = { onMirror(Axis.X) }) { Text("Espejo ↔") }
            OutlinedButton(onClick = { onMirror(Axis.Y) }) { Text("Espejo fondo") }
            TextButton(onClick = onDelete) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
        }
    }
}

private val panelMaterials = listOf("Madera", "Triplay", "MDF", "Vidrio", "Lámina", "Placa de acero")

@Composable
private fun PanelEditor(
    p: Panel,
    onChange: (Panel) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    EditorCard("Editar tablero", onClose) {
        OutlinedTextField(
            value = p.name, onValueChange = { onChange(p.copy(name = it)) },
            label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text("Material", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            panelMaterials.forEach { mat ->
                FilterChip(selected = p.material == mat, onClick = { onChange(p.copy(material = mat)) }, label = { Text(mat) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField("Largo (X)", p.sx, { if (it > 0) onChange(p.copy(sx = it)) }, Modifier.weight(1f))
            NumberField("Fondo (Y)", p.sy, { if (it > 0) onChange(p.copy(sy = it)) }, Modifier.weight(1f))
        }
        NumberField("Grosor (Z)", p.sz, { if (it > 0) onChange(p.copy(sz = it)) }, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField("X", p.x, { onChange(p.copy(x = it)) }, Modifier.weight(1f))
            NumberField("Y", p.y, { onChange(p.copy(y = it)) }, Modifier.weight(1f))
            NumberField("Z", p.z, { onChange(p.copy(z = it)) }, Modifier.weight(1f))
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onDuplicate) { Text("Duplicar arriba") }
            TextButton(onClick = onDelete) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun NotesTab(design: Design, onNotes: (String) -> Unit) {
    var text by remember(design.id) { mutableStateOf(design.notes) }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text(
            "Apunta lo que necesites: medidas del lugar, acabado, quién lo pidió, cambios…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; onNotes(it) },
            modifier = Modifier.fillMaxWidth().weight(1f),
            placeholder = { Text("Notas del proyecto") },
        )
    }
}
