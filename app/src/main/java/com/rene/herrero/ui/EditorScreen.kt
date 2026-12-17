package com.rene.herrero.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.export.PdfExporter
import com.rene.herrero.model.Axis
import com.rene.herrero.model.Box as Box3
import com.rene.herrero.model.CutListCalculator
import com.rene.herrero.model.Design
import com.rene.herrero.model.FurnitureTemplate
import com.rene.herrero.model.Hardware
import com.rene.herrero.model.Member
import com.rene.herrero.model.Panel
import com.rene.herrero.model.Snapping
import com.rene.herrero.model.Templates
import com.rene.herrero.model.newId
import com.rene.herrero.model.weldJoints
import kotlinx.coroutines.delay

/** Las etapas de un proyecto, en el orden en que se hacen. */
private enum class EditorTab(val label: String, val icon: ImageVector) {
    PLAN("Plano", HIcons.Square), TUBES("Tubos", HIcons.Tube), CUTS("Cortes", HIcons.Blade), BUILD("Armado", HIcons.Steps), NOTES("Notas", HIcons.Pencil)
}

private fun pdfName(d: Design) = d.name.replace(Regex("[^A-Za-z0-9áéíóúñÁÉÍÓÚÑ _-]"), "") + " - plano.pdf"

@Composable
fun EditorScreen(store: AppStore, designId: String, onBack: () -> Unit, onPrices: () -> Unit, onRealistic: (String) -> Unit = {}, initialTab: Int = 0, initialPiece: String? = null, initialParts: Boolean = false) {
    val initial = remember(designId) { store.design(designId) }
    if (initial == null) {
        Column(Modifier.fillMaxSize()) {
            BackBar("Proyecto", onBack)
            EmptyState("No se encontró este proyecto", "Puede que lo hayas eliminado. Regresa para ver los demás.")
        }
        return
    }
    var design by remember(designId) { mutableStateOf(initial) }
    // Historial para deshacer / rehacer
    val undo = remember(designId) { ArrayDeque<Design>() }
    val redo = remember(designId) { ArrayDeque<Design>() }
    var historyTick by remember { mutableIntStateOf(0) }
    val lastRecord = remember { longArrayOf(0L) }

    fun update(d: Design, record: Boolean = true) {
        val now = System.currentTimeMillis()
        // Cambios seguidos (deslizar, escribir) cuentan como un solo paso para deshacer
        if (record && now - lastRecord[0] > 700) {
            undo.addLast(design)
            if (undo.size > 80) undo.removeFirst()
            redo.clear()
        }
        if (record) lastRecord[0] = now
        design = d
        store.save(d)
        historyTick++
    }
    fun doUndo() {
        val prev = undo.removeLastOrNull() ?: return
        redo.addLast(design)
        design = prev; store.save(prev); historyTick++; lastRecord[0] = 0L
    }
    fun doRedo() {
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(design)
        design = next; store.save(next); historyTick++; lastRecord[0] = 0L
    }

    var tab by remember { mutableStateOf(EditorTab.values()[initialTab]) }
    var showRename by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            runCatching { PdfExporter.export(context, uri, design, store) }
                .onSuccess { Toast.makeText(context, "Plano guardado en PDF", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "No se pudo guardar el PDF: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }

    Column(Modifier.fillMaxSize()) {
        val canUndo = historyTick >= 0 && undo.isNotEmpty()
        val canRedo = historyTick >= 0 && redo.isNotEmpty()
        BackBar(design.name, onBack, onTitle = { showRename = true }) {
            IconButton(onClick = { doUndo() }, enabled = canUndo) { Icon(HIcons.Undo, contentDescription = "Deshacer") }
            IconButton(onClick = { doRedo() }, enabled = canRedo) { Icon(HIcons.Redo, contentDescription = "Rehacer") }
            Box {
                IconButton(onClick = { menu = true }) { Icon(HIcons.More, contentDescription = "Más opciones") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    MenuItem("Ver realista en 3D", HIcons.Cube) { menu = false; onRealistic(design.id) }
                    MenuItem("Compartir plano en PDF", HIcons.Share) { menu = false; sharePlanPdf(context, design, store) }
                    MenuItem("Guardar PDF", HIcons.Save) { menu = false; pdfLauncher.launch(pdfName(design)) }
                    MenuItem("Cambiar nombre", HIcons.Pencil) { menu = false; showRename = true }
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                EditorTab.PLAN -> PlanTab(store, design, { d, record -> update(d, record) }, { d -> design = d }, onRealistic = { onRealistic(design.id) }, initialPiece = initialPiece, initialParts = initialParts)
                EditorTab.TUBES -> TubesTab(store, design, onPrices)
                EditorTab.CUTS -> CutsTab(
                    store, design, onPrices,
                    onSavePdf = { pdfLauncher.launch(pdfName(design)) },
                    onToggleCut = { key -> update(design.copy(cutDone = if (key in design.cutDone) design.cutDone - key else design.cutDone + key)) },
                )
                EditorTab.BUILD -> AssemblyTab(store, design) { d -> update(d) }
                EditorTab.NOTES -> NotesTab(design) { update(design.copy(notes = it)) }
            }
        }
        // Con el teclado abierto la barra estorba
        if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) {
            BottomBar(EditorTab.values().map { t -> BarItem(t.label, t.icon, tab == t) { tab = t } })
        }
    }

    if (showRename) {
        var name by remember { mutableStateOf(design.name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Nombre del proyecto", style = MaterialTheme.typography.headlineSmall) },
            text = { TextInput("Nombre", name, { name = it }) },
            confirmButton = {
                TextButton(onClick = { update(design.copy(name = name.trim())); showRename = false }, enabled = name.isNotBlank()) { Text("Guardar nombre") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
internal fun MenuItem(label: String, icon: ImageVector, onClick: () -> Unit) =
    DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) }, onClick = onClick)

private enum class PlanPanel { SIZE, PARTS }

@Composable
private fun PlanTab(store: AppStore, design: Design, update: (Design, Boolean) -> Unit, preview: (Design) -> Unit, onRealistic: () -> Unit, initialPiece: String?, initialParts: Boolean) {
    var view by remember { mutableStateOf(PlanView.ISO) }
    var resetKey by remember { mutableIntStateOf(0) }
    var moved by remember(view, resetKey) { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf(initialPiece) }
    var big by remember { mutableStateOf(false) }
    var colored by remember { mutableStateOf(false) }
    var explode by remember { mutableStateOf(0f) }
    var showDims3d by remember { mutableStateOf(true) }
    var showWelds by remember { mutableStateOf(false) }
    var showExplode by remember { mutableStateOf(false) }
    var seeThrough by remember { mutableStateOf(false) }
    var layersMenu by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var showAddHw by remember { mutableStateOf(false) }
    var ghost by remember { mutableStateOf<Member?>(null) }
    var activeSnap by remember { mutableIntStateOf(-1) }
    var placeIndex by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val profileOf = { id: String -> store.profile(id) }
    val template = Templates.byId(design.templateId)
    var panel by remember { mutableStateOf(if (template != null && !initialParts) PlanPanel.SIZE else PlanPanel.PARTS) }
    val settings = store.settings.value
    val report = remember(design, settings) {
        CutListCalculator.compute(design, profileOf, { 0.0 }, emptyMap(), settings.stock, settings.kerf)
    }
    val colors = remember(report) {
        design.members.associate { m -> m.id to TubeColors.of(report.groupOf[m.id]?.colorIndex ?: 0) }
    }
    fun edit(d: Design) = update(d, true)

    val placing = ghost != null
    val empty = design.members.isEmpty() && design.panels.isEmpty() && design.hardware.isEmpty()
    val snapPoints = remember(design, placing) { if (placing) Snapping.points(design, profileOf) else emptyList() }
    fun snapTo(i: Int, cycle: Boolean) {
        val gm = ghost ?: return
        if (i !in snapPoints.indices) return
        val size = gm.copy(x = 0.0, y = 0.0, z = 0.0).box(store.profile(gm.profileId))
        val options = Snapping.placements(snapPoints[i], size.sx, size.sy, size.sz, Snapping.boxes(design, profileOf))
        if (options.isEmpty()) {
            Toast.makeText(context, "Ahí no cabe sin atravesar otra pieza. Prueba otro punto.", Toast.LENGTH_SHORT).show()
            return
        }
        val idx = if (cycle && i == activeSnap) placeIndex + 1 else if (i == activeSnap) placeIndex else 0
        activeSnap = i
        placeIndex = idx
        ghost = Snapping.place(gm, options[idx % options.size])
    }
    fun commitGhost() {
        val gm = ghost ?: return
        edit(design.copy(members = design.members + gm))
        selectedId = gm.id
        ghost = null
        activeSnap = -1
        Toast.makeText(context, "${gm.name} colocada", Toast.LENGTH_SHORT).show()
    }
    fun changeGhost(m: Member) {
        ghost = m
        if (activeSnap >= 0) snapTo(activeSnap, cycle = false)
    }
    fun addPanel() {
        val b = design.bounds(profileOf)
        val p = if (b != null) {
            Panel(newId("p"), "Tablero ${design.panels.size + 1}", "Madera", b.x0, b.y0, b.z1, b.sx, b.sy, 25.0)
        } else {
            Panel(newId("p"), "Tablero ${design.panels.size + 1}", "Madera", 0.0, 0.0, 0.0, 600.0, 400.0, 25.0)
        }
        edit(design.copy(panels = design.panels + p))
        selectedId = p.id
    }

    val selMember = design.members.firstOrNull { it.id == selectedId }
    val selPanel = design.panels.firstOrNull { it.id == selectedId }
    val selHw = design.hardware.firstOrNull { it.id == selectedId }
    val editing = selMember != null || selPanel != null || selHw != null
    val joints = remember(design, showWelds) { if (showWelds) weldJoints(design, profileOf) else null }
    OnBack(placing || editing || big) {
        if (placing) { ghost = null; activeSnap = -1 } else if (editing) selectedId = null else big = false
    }

    Column(Modifier.fillMaxSize()) {
        // ---- Dibujo con sus controles encima
        Box(Modifier.fillMaxWidth().fillMaxHeight(if (big) 0.72f else 0.47f)) {
            InteractivePlan(
                design = design,
                profileOf = profileOf,
                view = view,
                selectedId = selectedId,
                onSelect = { selectedId = it },
                modifier = Modifier.fillMaxSize(),
                resetKey = resetKey,
                memberColors = if (colored) colors else null,
                ghost = ghost?.let { it.box(store.profile(it.profileId)) },
                snaps = if (placing) snapPoints else null,
                activeSnap = activeSnap,
                onSnapTap = if (placing) ({ i -> snapTo(i, cycle = true) }) else null,
                onDoubleTap = if (placing) ({ commitGhost() }) else null,
                options = RenderOptions(
                    explode = if (placing) 0f else explode,
                    focus = if (!placing && selectedId != null) setOf(selectedId!!) else null,
                    welds = joints,
                    dims3d = showDims3d && view == PlanView.ISO && !placing,
                    seeThrough = seeThrough,
                ),
                inset = if (empty && !placing) PaddingValues() else PaddingValues(start = 4.dp, top = 44.dp, end = 54.dp),
                onMoved = { moved = true },
            )
            if (!empty || placing) Switcher(PlanView.values().toList(), view, { if (it == PlanView.ISO) "3D" else it.label }, { view = it }, Modifier.align(Alignment.TopStart).padding(12.dp))
            if (!empty || placing) Column(Modifier.align(Alignment.TopEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box {
                    CanvasButton(HIcons.Layers, "Qué se ve en el dibujo") { layersMenu = true }
                    DropdownMenu(expanded = layersMenu, onDismissRequest = { layersMenu = false }) {
                        MenuToggle("Medidas generales", showDims3d) { showDims3d = !showDims3d }
                        MenuToggle("Tableros transparentes", seeThrough) { seeThrough = !seeThrough }
                        MenuToggle("Colores por corte", colored) { colored = !colored }
                        MenuToggle("Puntos de soldadura", showWelds) { showWelds = !showWelds }
                        MenuToggle("Separar piezas", showExplode) { showExplode = !showExplode; if (!showExplode) explode = 0f else explode = 0.5f }
                    }
                }
                CanvasButton(if (big) HIcons.Collapse else HIcons.Expand, if (big) "Achicar el dibujo" else "Agrandar el dibujo") { big = !big }
                if (!placing) CanvasButton(HIcons.Cube, "Ver realista en 3D", onRealistic)
                // Solo hace falta cuando ya lo giraste o lo acercaste
                if (moved) CanvasButton(HIcons.Center, "Regresar el dibujo a su lugar") { resetKey++ }
            }
        }
        if (!placing && showExplode) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Edge), verticalAlignment = Alignment.CenterVertically) {
                Text("Separar piezas", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 14.dp))
                PlainSlider(explode, { explode = it }, modifier = Modifier.weight(1f))
            }
        }

        // ---- Panel de abajo: colocar, editar una pieza, medidas o lista de piezas
        if (!placing && !editing && !empty) {
            Row(Modifier.fillMaxWidth().padding(start = Edge, end = Edge, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (template != null) {
                    val parts = design.members.size + design.panels.size + design.hardware.size
                    Switcher(PlanPanel.values().toList(), panel, { if (it == PlanPanel.SIZE) "Medidas" else "Piezas ($parts)" }, { panel = it })
                } else {
                    Text("Piezas", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.weight(1f))
                Box {
                    SoftButton("Agregar", { addMenu = true }, Modifier.height(46.dp), icon = HIcons.Plus)
                    DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                        MenuItem("Barra de acero", HIcons.Tube) { addMenu = false; showAdd = true }
                        MenuItem("Tablero o cubierta", HIcons.Layers) { addMenu = false; addPanel() }
                        MenuItem("Herraje", HIcons.Wheel) { addMenu = false; showAddHw = true }
                    }
                }
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = Edge, end = Edge, top = 6.dp, bottom = 28.dp),
        ) {
            val gm = ghost
            when {
                gm != null -> item(key = "placing") {
                    PlacementPanel(
                        m = gm, profiles = store.allProfiles, profile = store.profile(gm.profileId), snapped = activeSnap >= 0,
                        onChange = { changeGhost(it) }, onMove = { ghost = it }, onPlace = { commitGhost() }, onCancel = { ghost = null; activeSnap = -1 },
                    )
                }
                selMember != null -> item(key = "edit_" + selMember.id) {
                    MemberEditor(
                        m = selMember,
                        letter = report.groupOf[selMember.id]?.label ?: "",
                        color = colors[selMember.id] ?: 0xFFA3AEB8.toInt(),
                        profiles = store.allProfiles,
                        profile = store.profile(selMember.profileId),
                        onChange = { nm -> edit(design.copy(members = design.members.map { if (it.id == nm.id) nm else it })) },
                        onDuplicate = {
                            val copy = selMember.copy(
                                id = newId("m"), name = selMember.name + " (copia)",
                                x = if (selMember.axis != Axis.X) selMember.x + 100 else selMember.x,
                                y = if (selMember.axis == Axis.X) selMember.y + 100 else selMember.y,
                            )
                            edit(design.copy(members = design.members + copy)); selectedId = copy.id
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
                                edit(design.copy(members = design.members + copy)); selectedId = copy.id
                            }
                        },
                        onDelete = { edit(design.copy(members = design.members.filterNot { it.id == selMember.id })); selectedId = null },
                        onClose = { selectedId = null },
                    )
                }
                selPanel != null -> item(key = "edit_" + selPanel.id) {
                    PanelEditor(
                        p = selPanel,
                        onChange = { np -> edit(design.copy(panels = design.panels.map { if (it.id == np.id) np else it })) },
                        onDuplicate = {
                            val copy = selPanel.copy(id = newId("p"), name = selPanel.name + " (copia)", z = selPanel.z + selPanel.sz + 200)
                            edit(design.copy(panels = design.panels + copy)); selectedId = copy.id
                        },
                        onDelete = { edit(design.copy(panels = design.panels.filterNot { it.id == selPanel.id })); selectedId = null },
                        onClose = { selectedId = null },
                    )
                }
                selHw != null -> item(key = "edit_" + selHw.id) {
                    HardwareEditor(
                        h = selHw,
                        onChange = { nh -> edit(design.copy(hardware = design.hardware.map { if (it.id == nh.id) nh else it })) },
                        onDuplicate = {
                            val copy = selHw.copy(id = newId("h"), name = selHw.name + " (copia)", x = selHw.x + selHw.sx + 50)
                            edit(design.copy(hardware = design.hardware + copy)); selectedId = copy.id
                        },
                        onDelete = { edit(design.copy(hardware = design.hardware.filterNot { it.id == selHw.id })); selectedId = null },
                        onClose = { selectedId = null },
                    )
                }
                empty -> item(key = "empty") { FirstPiece(onBar = { showAdd = true }, onBoard = { addPanel() }) }
                else -> {
                    if (!settings.tipsSeen) {
                        item(key = "tips") { FirstSteps { store.updateSettings { it.copy(tipsSeen = true) } } }
                    }
                    if (panel == PlanPanel.SIZE && template != null) {
                        item(key = "measures") {
                            Measures(template, design, store, onPreview = preview, onApply = { d -> update(d, true) })
                        }
                    } else {
                        items(design.members, key = { it.id }) { m ->
                            PieceRow(
                                badge = { LetterBadge(report.groupOf[m.id]?.label ?: "", Color(colors[m.id] ?: 0xFFA3AEB8.toInt())) },
                                title = m.name, subtitle = "${store.profile(m.profileId).name}, ${axisWord(m.axis)}", value = Units.len(m.length),
                                onClick = { selectedId = m.id },
                            )
                        }
                        items(design.panels, key = { it.id }) { p ->
                            PieceRow(
                                badge = { LetterBadge("", Color(PlanRenderer.materialColor(p.material) ?: 0xFFD3A76D.toInt()).copy(alpha = 1f), icon = HIcons.Layers) },
                                title = p.name, subtitle = "${p.material}, ${Units.board(p.sx, p.sy, p.sz)}", value = "", onClick = { selectedId = p.id },
                            )
                        }
                        items(design.hardware, key = { it.id }) { h ->
                            PieceRow(
                                badge = { LetterBadge("", MaterialTheme.colorScheme.surfaceContainerHighest, icon = HIcons.Wheel) },
                                title = h.name, subtitle = h.type.label, value = "", onClick = { selectedId = h.id },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddHw) {
        AddHardwareDialog(onDismiss = { showAddHw = false }) { type ->
            val (sx, sy, sz) = type.defaultSize
            val h = Hardware(newId("h"), type.label, type, 0.0, 0.0, design.bounds(profileOf)?.z1 ?: 0.0, sx, sy, sz)
            edit(design.copy(hardware = design.hardware + h))
            selectedId = h.id
            showAddHw = false
        }
    }
    if (showAdd) {
        val defaultPid = design.members.groupingBy { it.profileId }.eachCount().maxByOrNull { it.value }?.key
            ?: design.templateProfileId ?: "ptr_1_14"
        AddBarDialog(
            profiles = store.allProfiles,
            defaultProfile = store.profile(defaultPid),
            countOf = { axis -> design.members.count { it.axis == axis } },
            onDismiss = { showAdd = false },
            onAdd = { m ->
                selectedId = null
                activeSnap = -1
                placeIndex = 0
                showAdd = false
                // En un proyecto vacío no hay puntas donde pegarla: se pone directo en la esquina
                if (design.members.isEmpty() && design.panels.isEmpty()) { edit(design.copy(members = listOf(m))); selectedId = m.id } else ghost = m
            },
        )
    }
}

private fun axisWord(a: Axis) = when (a) {
    Axis.X -> "a lo largo"
    Axis.Y -> "al fondo"
    Axis.Z -> "vertical"
}

@Composable
private fun MenuToggle(label: String, on: Boolean, flip: () -> Unit) = DropdownMenuItem(
    text = { Text(label) }, onClick = flip, leadingIcon = { Checkbox(checked = on, onCheckedChange = null) },
)

/** Botón sobre el dibujo. */
@Composable
private fun CanvasButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp)) }
    }
}

/** Proyecto en blanco: por dónde empezar. */
@Composable
private fun FirstPiece(onBar: () -> Unit, onBoard: () -> Unit) {
    Column(Modifier.padding(top = 18.dp)) {
        Text("Empieza con una barra", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Di hacia dónde va y cuánto mide. Las demás se pegan en sus puntas.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp),
        )
        MainButton("Agregar la primera barra", onBar, Modifier.fillMaxWidth(), icon = HIcons.Plus)
        Spacer(Modifier.height(10.dp))
        SoftButton("Empezar por la cubierta", onBoard, Modifier.fillMaxWidth())
    }
}

/** Cómo usar el dibujo; se quita y no vuelve a salir. */
@Composable
private fun FirstSteps(onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Arrastra el dibujo para girarlo. Toca una pieza para editarla.",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 10.dp),
        )
        IconButton(onClick = onDismiss) { Icon(HIcons.Close, contentDescription = "Quitar este aviso", modifier = Modifier.size(18.dp)) }
    }
}

/** Medidas de la plantilla, con el mueble cambiando en vivo. */
@Composable
private fun Measures(template: FurnitureTemplate, design: Design, store: AppStore, onPreview: (Design) -> Unit, onApply: (Design) -> Unit) {
    val values = template.defaults() + design.params
    val pid = design.templateProfileId ?: template.defaultProfileId
    val profile = store.profile(pid)
    val handEdited = remember(design) {
        val g = template.generate(values, profile)
        g.members != design.members || g.panels != design.panels || g.hardware != design.hardware
    }
    fun apply(newValues: Map<String, Double>, newPid: String) {
        val g = template.generate(newValues, store.profile(newPid))
        onApply(design.copy(members = g.members, panels = g.panels, hardware = g.hardware, params = newValues, templateProfileId = newPid))
    }
    val moving = template.params.filter { it.motion }
    var playing by remember { mutableStateOf(false) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        val base = design
        fun frame(k: Double) {
            val vals = values + moving.associate { p -> p.key to if (p.toggle) (if (k >= 0.5) 1.0 else 0.0) else p.min + (p.max - p.min) * k }
            val g = template.generate(vals, profile)
            onPreview(base.copy(members = g.members, panels = g.panels, hardware = g.hardware, params = vals))
        }
        val steps = 30
        for (i in 0..steps) { frame(i / steps.toDouble()); delay(40) }
        delay(600)
        for (i in steps downTo 0) { frame(i / steps.toDouble()); delay(40) }
        delay(300)
        onPreview(base)
        playing = false
    }
    Column {
        if (handEdited) {
            Note("Cambiaste piezas a mano. Si mueves una medida, el mueble se vuelve a generar; con Deshacer lo recuperas.", Modifier.padding(vertical = 6.dp), NoteKind.INFO)
        }
        if (moving.isNotEmpty()) {
            SoftButton(if (playing) "Moviendo…" else "Probar mecanismo", { playing = true }, Modifier.fillMaxWidth().padding(vertical = 6.dp), icon = HIcons.Motion, enabled = !playing)
        }
        template.params.forEach { p ->
            if (p.toggle) {
                ToggleRow(p.label, (values[p.key] ?: 0.0) >= 0.5, { on -> apply(values + (p.key to if (on) 1.0 else 0.0), pid) })
            } else {
                ParamSlider(
                    p.label, values[p.key] ?: p.default, p.min, p.max, { v -> apply(values + (p.key to v), pid) },
                    Modifier.fillMaxWidth(), unit = p.unit, integer = p.integer, help = p.help,
                )
            }
        }
        ProfilePicker("Perfil de acero", store.allProfiles.filter { it.squareLike }, profile, { apply(values, it.id) }, Modifier.fillMaxWidth().padding(top = 8.dp))
        if (template.tips.isNotEmpty()) {
            SectionTitle("Consejos")
            template.tips.forEach { Note(it, Modifier.padding(bottom = 8.dp)) }
        }
    }
}

@Composable
private fun PieceRow(badge: @Composable () -> Unit, title: String, subtitle: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClickLabel = "Editar", onClick = onClick).heightIn(min = 60.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        badge()
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (value.isNotEmpty()) Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun NotesTab(design: Design, onNotes: (String) -> Unit) {
    var text by remember(design.id) { mutableStateOf(design.notes) }
    Column(Modifier.fillMaxSize().padding(horizontal = Edge, vertical = 8.dp)) {
        SectionLabel("Notas")
        OutlinedTextField(
            value = text, onValueChange = { text = it; onNotes(it) },
            placeholder = { Text("Medidas del lugar, color de pintura, quién lo pidió, cambios pendientes…") },
            shape = MaterialTheme.shapes.small, colors = fieldColors(), textStyle = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp, bottom = 8.dp),
        )
    }
}
