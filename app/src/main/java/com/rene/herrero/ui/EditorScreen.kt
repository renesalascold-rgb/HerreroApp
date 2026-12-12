@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rene.herrero.data.AppStore
import com.rene.herrero.export.PdfExporter
import com.rene.herrero.model.Axis
import com.rene.herrero.model.Box as Box3
import com.rene.herrero.model.CutListCalculator
import com.rene.herrero.model.Design
import com.rene.herrero.model.FurnitureTemplate
import com.rene.herrero.model.Hardware
import com.rene.herrero.model.HardwareType
import com.rene.herrero.model.Member
import com.rene.herrero.model.Panel
import com.rene.herrero.model.Profile
import com.rene.herrero.model.Templates
import com.rene.herrero.model.Snapping
import com.rene.herrero.model.Vec3
import com.rene.herrero.model.fmt
import com.rene.herrero.model.newId
import com.rene.herrero.model.weightKg
import com.rene.herrero.model.edgeMask
import com.rene.herrero.model.edgeText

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
    ghost: Box3? = null,
    snaps: List<Vec3>? = null,
    activeSnap: Int = -1,
    onSnapTap: ((Int) -> Unit)? = null,
    onDoubleTap: (() -> Unit)? = null,
    options: RenderOptions = RenderOptions(),
) {
    val density = LocalDensity.current.density
    val hits = remember { arrayOf<List<Hit>>(emptyList()) }
    val snapScreen = remember { mutableListOf<FloatArray>() }
    var camera by remember(view, resetKey) { mutableStateOf(Camera()) }
    val select by rememberUpdatedState(onSelect)
    val snapTap by rememberUpdatedState(onSnapTap)
    val dbl by rememberUpdatedState(onDoubleTap)
    val placing = onSnapTap != null

    // Animaciones de la pieza fantasma: parpadeo suave y deslizamiento al cambiar de imán
    val alpha = if (ghost != null) {
        val pulse = rememberInfiniteTransition(label = "fantasma")
        pulse.animateFloat(
            initialValue = 0.3f, targetValue = 0.75f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "alpha",
        ).value
    } else 0.6f
    val gx by animateFloatAsState((ghost?.x0 ?: 0.0).toFloat(), tween(220), label = "gx")
    val gy by animateFloatAsState((ghost?.y0 ?: 0.0).toFloat(), tween(220), label = "gy")
    val gz by animateFloatAsState((ghost?.z0 ?: 0.0).toFloat(), tween(220), label = "gz")

    Canvas(
        modifier
            .clip(RoundedCornerShape(16.dp))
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
            .pointerInput(placing) {
                if (placing) {
                    detectTapGestures(
                        onDoubleTap = { dbl?.invoke() },
                        onTap = { o ->
                            var best = -1
                            var bestD = (44f * density) * (44f * density)
                            snapScreen.forEachIndexed { i, p ->
                                val dx = p[0] - o.x; val dy = p[1] - o.y
                                val d2 = dx * dx + dy * dy
                                if (d2 < bestD) { bestD = d2; best = i }
                            }
                            if (best >= 0) snapTap?.invoke(best)
                        },
                    )
                } else {
                    detectTapGestures { o -> select(hits[0].pick(o.x, o.y)) }
                }
            },
    ) {
        val g = ghost?.let { Box3(gx.toDouble(), gy.toDouble(), gz.toDouble(), gx + it.sx, gy + it.sy, gz + it.sz) }
        val overlay = if (g != null || snaps != null) {
            Overlay(ghost = g, ghostAlpha = alpha, snaps = snaps, activeSnap = activeSnap, snapOut = snapScreen)
        } else null
        drawIntoCanvas { c ->
            hits[0] = PlanRenderer.draw(
                c.nativeCanvas, 0f, 0f, size.width, size.height, design, profileOf,
                view, camera, selectedId, PlanStyle.screen(density), memberColors = memberColors, overlay = overlay,
                options = options,
            )
        }
    }
}

@Composable
fun EditorScreen(store: AppStore, designId: String, onBack: () -> Unit, onPrices: () -> Unit, onRealistic: (String) -> Unit = {}, onAr: (String) -> Unit = {}, initialTab: Int = 0) {
    val initial = remember(designId) { store.design(designId) }
    if (initial == null) {
        Column(Modifier.padding(24.dp)) {
            Text("No se encontró el proyecto.")
            TextButton(onClick = onBack) { Text("Regresar") }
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

    var tab by remember { mutableIntStateOf(initialTab) }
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
        val canUndo = historyTick >= 0 && undo.isNotEmpty()
        val canRedo = historyTick >= 0 && redo.isNotEmpty()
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
                IconButton(onClick = { doUndo() }, enabled = canUndo) { Icon(HIcons.Undo, contentDescription = "Deshacer") }
                IconButton(onClick = { doRedo() }, enabled = canRedo) { Icon(HIcons.Redo, contentDescription = "Rehacer") }
                IconButton(onClick = { showRename = true }) { Icon(Icons.Filled.Edit, contentDescription = "Renombrar") }
                IconButton(onClick = { pdfLauncher.launch(design.name.replace(Regex("[^A-Za-z0-9áéíóúñÁÉÍÓÚÑ _-]"), "") + " - plano.pdf") }) {
                    Icon(Icons.Filled.Share, contentDescription = "Exportar PDF")
                }
            },
            windowInsets = WindowInsets(0.dp),
        )
        androidx.compose.material3.PrimaryTabRow(
            selectedTabIndex = tab,
            containerColor = MaterialTheme.colorScheme.background,
            divider = { androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
        ) {
            listOf("Plano", "Tubos", "Cortes", "Armado", "Notas").forEachIndexed { i, label ->
                Tab(
                    selected = tab == i, onClick = { tab = i },
                    text = { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1) },
                    selectedContentColor = MaterialTheme.colorScheme.onSurface,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when (tab) {
            0 -> PlanTab(store, design, { d, record -> update(d, record) }, { d -> design = d }, onRealistic = { onRealistic(design.id) }, onAr = { onAr(design.id) })
            1 -> TubesTab(store, design, onPrices)
            2 -> CutsTab(
                store, design, onPrices,
                onSavePdf = { pdfLauncher.launch(design.name.replace(Regex("[^A-Za-z0-9áéíóúñÁÉÍÓÚÑ _-]"), "") + " - plano.pdf") },
                onToggleCut = { key -> update(design.copy(cutDone = if (key in design.cutDone) design.cutDone - key else design.cutDone + key)) },
            )
            3 -> AssemblyTab(store, design) { d -> update(d) }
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
private fun PlanTab(store: AppStore, design: Design, update: (Design, Boolean) -> Unit, preview: (Design) -> Unit, onRealistic: () -> Unit = {}, onAr: () -> Unit = {}) {
    var view by remember { mutableStateOf(PlanView.ISO) }
    var resetKey by remember { mutableIntStateOf(0) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var big by remember { mutableStateOf(false) }
    var colored by remember { mutableStateOf(false) }
    var explode by remember { mutableStateOf(0f) }
    var showDims3d by remember { mutableStateOf(true) }
    var showWelds by remember { mutableStateOf(false) }
    var showExplode by remember { mutableStateOf(false) }
    var layersMenu by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var showAddHw by remember { mutableStateOf(false) }
    val arInfo = rememberArAvailability()
    var measuresOpen by remember { mutableStateOf(true) }
    var ghost by remember { mutableStateOf<Member?>(null) }
    var activeSnap by remember { mutableIntStateOf(-1) }
    var placeIndex by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val profileOf = { id: String -> store.profile(id) }
    val template = Templates.byId(design.templateId)
    val settings = store.settings.value
    val report = remember(design, settings) {
        CutListCalculator.compute(design, profileOf, { 0.0 }, emptyMap(), settings.stock, settings.kerf)
    }
    val colors = remember(report) {
        design.members.associate { m -> m.id to TubeColors.of(report.groupOf[m.id]?.colorIndex ?: 0) }
    }
    fun edit(d: Design) = update(d, true)

    val placing = ghost != null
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

    val selMember = design.members.firstOrNull { it.id == selectedId }
    val selPanel = design.panels.firstOrNull { it.id == selectedId }
    val selHw = design.hardware.firstOrNull { it.id == selectedId }

    Column(Modifier.fillMaxSize()) {
        // Vista (segmentos) + capas en un menú: menos botones a la vista
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                val views = PlanView.values()
                views.forEachIndexed { i, v ->
                    androidx.compose.material3.SegmentedButton(
                        selected = view == v,
                        onClick = { view = v },
                        shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, views.size),
                        icon = {},
                        colors = androidx.compose.material3.SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onSurface,
                            inactiveContainerColor = Color.Transparent,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            activeBorderColor = MaterialTheme.colorScheme.outline,
                            inactiveBorderColor = MaterialTheme.colorScheme.outline,
                        ),
                    ) { Text(if (v == PlanView.ISO) "3D" else v.label, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                }
            }
            Box {
                IconButton(onClick = { layersMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Capas del dibujo") }
                androidx.compose.material3.DropdownMenu(expanded = layersMenu, onDismissRequest = { layersMenu = false }) {
                    @Composable
                    fun toggle(label: String, on: Boolean, flip: () -> Unit) = androidx.compose.material3.DropdownMenuItem(
                        text = { Text(label) },
                        onClick = flip,
                        trailingIcon = { androidx.compose.material3.Checkbox(checked = on, onCheckedChange = null) },
                    )
                    toggle("Colores por corte", colored) { colored = !colored }
                    toggle("Cotas generales", showDims3d) { showDims3d = !showDims3d }
                    toggle("Puntos de soldadura", showWelds) { showWelds = !showWelds }
                    toggle("Vista explosionada", showExplode) { showExplode = !showExplode; if (!showExplode) explode = 0f }
                }
            }
        }
        val joints = remember(design, showWelds) { if (showWelds) com.rene.herrero.model.weldJoints(design, profileOf) else null }
        Box(Modifier.fillMaxWidth().height(if (big) 460.dp else 300.dp).padding(horizontal = 12.dp)) {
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
                ),
            )
            Row(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                SmallRoundButton(onClick = { resetKey++ }) { Icon(Icons.Filled.Refresh, contentDescription = "Centrar vista") }
                SmallRoundButton(onClick = { big = !big }) {
                    Icon(if (big) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = "Tamaño del dibujo")
                }
            }
        }
        Text(
            when {
                placing -> "Toca un punto naranja para pegar la pieza · doble toque para fijarla"
                view == PlanView.ISO -> "Un dedo gira · dos dedos acercan · toca una pieza para editarla"
                else -> "Arrastra para mover · dos dedos acercan · toca una pieza para editarla"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        if (!placing && showExplode) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Separar piezas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(104.dp))
                androidx.compose.material3.Slider(value = explode, onValueChange = { explode = it }, modifier = Modifier.weight(1f))
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!settings.tipsSeen) {
                item(key = "tips") { TipsCard { store.updateSettings { it.copy(tipsSeen = true) } } }
            }
            ghost?.let { gm ->
                item(key = "placing") {
                    PlacementCard(
                        m = gm,
                        profiles = store.allProfiles,
                        profile = store.profile(gm.profileId),
                        snapped = activeSnap >= 0,
                        onChange = { changeGhost(it) },
                        onMove = { ghost = it },
                        onPlace = { commitGhost() },
                        onCancel = { ghost = null; activeSnap = -1 },
                    )
                }
            }
            if (!placing) item(key = "real3d") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onRealistic, modifier = Modifier.weight(1f)) {
                        Icon(HIcons.Cube, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Vista realista")
                    }
                    if (arInfo.supported) {
                        OutlinedButton(onClick = onAr, modifier = Modifier.weight(1f)) { Text("Ver en mi cuarto") }
                    }
                }
                if (arInfo.checked && !arInfo.supported) {
                    Text(arInfo.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (!placing) item(key = "actions") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { showAdd = true }, modifier = Modifier.weight(1f)) { Text("+ Barra") }
                    FilledTonalButton(onClick = {
                        val b = design.bounds(profileOf)
                        val p = if (b != null) {
                            Panel(newId("p"), "Tablero ${design.panels.size + 1}", "Madera", b.x0, b.y0, b.z1, b.sx, b.sy, 25.0)
                        } else {
                            Panel(newId("p"), "Tablero ${design.panels.size + 1}", "Madera", 0.0, 0.0, 0.0, 600.0, 400.0, 25.0)
                        }
                        edit(design.copy(panels = design.panels + p))
                        selectedId = p.id
                    }, modifier = Modifier.weight(1f)) { Text("+ Tablero") }
                    FilledTonalButton(onClick = { showAddHw = true }, modifier = Modifier.weight(1f)) { Text("+ Herraje") }
                }
            }
            if (selMember != null) {
                item(key = "edit_" + selMember.id) {
                    MemberEditor(
                        m = selMember,
                        letter = report.groupOf[selMember.id]?.label ?: "",
                        color = colors[selMember.id] ?: 0xFF9AA4AE.toInt(),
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
                        onDelete = {
                            edit(design.copy(members = design.members.filterNot { it.id == selMember.id })); selectedId = null
                        },
                        onClose = { selectedId = null },
                    )
                }
            }
            if (selPanel != null) {
                item(key = "edit_" + selPanel.id) {
                    PanelEditor(
                        p = selPanel,
                        onChange = { np -> edit(design.copy(panels = design.panels.map { if (it.id == np.id) np else it })) },
                        onDuplicate = {
                            val copy = selPanel.copy(id = newId("p"), name = selPanel.name + " (copia)", z = selPanel.z + selPanel.sz + 200)
                            edit(design.copy(panels = design.panels + copy)); selectedId = copy.id
                        },
                        onDelete = {
                            edit(design.copy(panels = design.panels.filterNot { it.id == selPanel.id })); selectedId = null
                        },
                        onClose = { selectedId = null },
                    )
                }
            }
            if (selHw != null) {
                item(key = "edit_" + selHw.id) {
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
            }
            if (template != null) {
                item(key = "measures") {
                    MeasuresCard(
                        template = template,
                        design = design,
                        store = store,
                        open = measuresOpen,
                        onToggle = { measuresOpen = !measuresOpen },
                        onPreview = preview,
                        onApply = { d ->
                            update(d, true)
                            val sel = selectedId
                            if (sel != null && d.members.none { it.id == sel } && d.panels.none { it.id == sel } && d.hardware.none { it.id == sel }) selectedId = null
                        },
                    )
                }
            }
            item(key = "pieces_title") {
                SectionLabel("Barras (${design.members.size})")
            }
            items(design.members, key = { it.id }) { m ->
                val g = report.groupOf[m.id]
                PieceRow(
                    letter = g?.label ?: "",
                    color = colors[m.id] ?: 0xFF9AA4AE.toInt(),
                    title = m.name,
                    subtitle = "${store.profile(m.profileId).name} · ${axisWord(m.axis)}",
                    value = Units.len(m.length),
                    selected = m.id == selectedId,
                    onClick = { selectedId = if (selectedId == m.id) null else m.id },
                )
            }
            if (design.panels.isNotEmpty()) {
                item(key = "panels_title") {
                    SectionLabel("Tableros (${design.panels.size})")
                }
                items(design.panels, key = { it.id }) { p ->
                    PieceRow(
                        letter = "▭",
                        color = 0xFFB9844F.toInt(),
                        title = p.name,
                        subtitle = p.material,
                        value = Units.dims(p.sx, p.sy, p.sz),
                        selected = p.id == selectedId,
                        onClick = { selectedId = if (selectedId == p.id) null else p.id },
                    )
                }
            }
            if (design.hardware.isNotEmpty()) {
                item(key = "hw_title") {
                    Text(
                        "Herrajes (${design.hardware.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(design.hardware, key = { it.id }) { h ->
                    PieceRow(
                        letter = "⚙",
                        color = h.type.color.toInt(),
                        title = h.name,
                        subtitle = h.type.label,
                        value = "",
                        selected = h.id == selectedId,
                        onClick = { selectedId = if (selectedId == h.id) null else h.id },
                    )
                }
            }
        }
    }

    if (showAddHw) {
        AddHardwareDialog(onDismiss = { showAddHw = false }) { type ->
            val (sx, sy, sz) = type.defaultSize
            val b = when {
                selMember != null -> selMember.box(store.profile(selMember.profileId))
                selPanel != null -> selPanel.box
                else -> null
            }
            val h = Hardware(newId("h"), type.label, type, b?.x0 ?: 0.0, b?.y0 ?: 0.0, b?.z1 ?: 0.0, sx, sy, sz)
            edit(design.copy(hardware = design.hardware + h))
            selectedId = h.id
            showAddHw = false
        }
    }

    if (showAdd) {
        val defaultPid = design.members.groupingBy { it.profileId }.eachCount().maxByOrNull { it.value }?.key
            ?: design.templateProfileId ?: "ptr_1_14"
        val selBox: Pair<Box3, Axis?>? = when {
            selMember != null -> selMember.box(store.profile(selMember.profileId)) to selMember.axis
            selPanel != null -> selPanel.box to null
            else -> null
        }
        AddBarDialog(
            profiles = store.allProfiles,
            defaultProfile = store.profile(defaultPid),
            selectedBox = selBox,
            countOf = { axis -> design.members.count { it.axis == axis } },
            onDismiss = { showAdd = false },
            onAdd = { m ->
                selectedId = null
                activeSnap = -1
                placeIndex = 0
                ghost = m
                showAdd = false
            },
        )
    }
}

private fun axisWord(a: Axis) = when (a) {
    Axis.X -> "horizontal a lo largo"
    Axis.Y -> "horizontal al fondo"
    Axis.Z -> "vertical"
}

@Composable
private fun SmallRoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.padding(2.dp).size(36.dp).clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun TipsCard(onDismiss: () -> Unit) {
    Panel(padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Primeros pasos", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("Listo") }
        }
        listOf(
            "Toca una pieza para moverla o cambiar su largo.",
            "Cambia las medidas abajo y el mueble se ajusta solo.",
            "En Tubos ves cuántos tramos comprar; en Cortes, el plano para la herrería.",
        ).forEach {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

@Composable
private fun MeasuresCard(
    template: FurnitureTemplate,
    design: Design,
    store: AppStore,
    open: Boolean,
    onToggle: () -> Unit,
    onPreview: (Design) -> Unit,
    onApply: (Design) -> Unit,
) {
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
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Medidas · ${template.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Se actualiza en vivo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null)
            }
            if (moving.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                androidx.compose.material3.Button(
                    onClick = { playing = true },
                    enabled = !playing,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (playing) "Moviendo…" else "▶ Probar mecanismo") }
            }
            if (open) {
                if (handEdited) {
                    Text(
                        "Hiciste cambios a mano en las piezas. Si mueves una medida se vuelven a generar; puedes regresar con ↶.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Picker("Perfil", store.allProfiles.filter { it.squareLike }, profile, { it.name }, { apply(values, it.id) }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                template.params.forEach { p ->
                    if (p.toggle) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.label, Modifier.weight(1f))
                            Switch(
                                checked = (values[p.key] ?: 0.0) >= 0.5,
                                onCheckedChange = { on -> apply(values + (p.key to if (on) 1.0 else 0.0), pid) },
                            )
                        }
                    } else {
                        ParamSlider(
                            p.label, values[p.key] ?: p.default, p.min, p.max,
                            { v -> apply(values + (p.key to v), pid) },
                            Modifier.fillMaxWidth(), unit = p.unit, integer = p.integer, help = p.help,
                        )
                    }
                }
                if (template.tips.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    template.tips.forEach { tip ->
                        Text("💡 $tip", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PieceRow(letter: String, color: Int, title: String, subtitle: String, value: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Color(color)),
            contentAlignment = Alignment.Center,
        ) { Text(letter, color = Color(0xFF111111), fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EditorCard(title: String, onClose: () -> Unit, badge: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (badge != null) {
                    badge()
                    Spacer(Modifier.width(8.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Cerrar") }
            }
            content()
        }
    }
}

/** Botones para mover una pieza en los tres ejes con el paso elegido. */
@Composable
private fun NudgePad(step: Double, onStep: (Double) -> Unit, onMove: (Double, Double, Double) -> Unit) {
    Text("Mover", style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1.0, 10.0, 50.0, 100.0).forEach { st ->
            FilterChip(selected = step == st, onClick = { onStep(st) }, label = { Text(Units.len(st)) })
        }
    }
    // (etiqueta, botón negativo, botón positivo, eje: 0 = X, 1 = Y, 2 = Z)
    val rows = listOf(
        listOf("Izquierda / derecha", "◀", "▶", "0"),
        listOf("Bajar / subir", "▼", "▲", "2"),
        listOf("Al frente / atrás", "⬋", "⬈", "1"),
    )
    rows.forEach { r ->
        val axis = r[3].toInt()
        fun move(sign: Double) {
            val d = sign * step
            when (axis) {
                0 -> onMove(d, 0.0, 0.0)
                1 -> onMove(0.0, d, 0.0)
                else -> onMove(0.0, 0.0, d)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(r[0], Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { move(-1.0) }) { Text(r[1]) }
            Spacer(Modifier.width(6.dp))
            OutlinedButton(onClick = { move(1.0) }) { Text(r[2]) }
        }
    }
}

@Composable
private fun MemberEditor(
    m: Member,
    letter: String,
    color: Int,
    profiles: List<Profile>,
    profile: Profile,
    onChange: (Member) -> Unit,
    onDuplicate: () -> Unit,
    onMirror: (Axis) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    var step by remember { mutableStateOf(10.0) }
    var exact by remember { mutableStateOf(false) }
    EditorCard(
        "Editar barra", onClose,
        badge = {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Color(color)), contentAlignment = Alignment.Center) {
                Text(letter, color = Color(0xFF111111), fontWeight = FontWeight.Bold)
            }
        },
    ) {
        Text(
            "${profile.name} · ${profileDesc(profile)}\nLargo ${Units.len(m.length)} · corte ${m.cutA}° / ${m.cutB}° · ${kg(m.weightKg(profile))}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        OutlinedTextField(
            value = m.name, onValueChange = { onChange(m.copy(name = it)) },
            label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Picker("Perfil", profiles, profile, { it.name }, { onChange(m.copy(profileId = it.id)) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Text("Dirección", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(Axis.Z to "Vertical", Axis.X to "A lo largo", Axis.Y to "Al fondo").forEach { (a, label) ->
                FilterChip(selected = m.axis == a, onClick = { onChange(m.copy(axis = a)) }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Largo de corte", style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { if (m.length - step > 1) onChange(m.copy(length = m.length - step)) }) { Text("−") }
            NumberField("", m.length, { if (it > 0) onChange(m.copy(length = it)) }, Modifier.weight(1f).padding(horizontal = 6.dp))
            OutlinedButton(onClick = { onChange(m.copy(length = m.length + step)) }) { Text("+") }
        }
        Spacer(Modifier.height(6.dp))
        NudgePad(step, { step = it }) { dx, dy, dz -> onChange(m.copy(x = m.x + dx, y = m.y + dy, z = m.z + dz)) }
        TextButton(onClick = { exact = !exact }) { Text(if (exact) "Ocultar posición exacta" else "Escribir posición exacta") }
        if (exact) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NumberField("X", m.x, { onChange(m.copy(x = it)) }, Modifier.weight(1f))
                NumberField("Y", m.y, { onChange(m.copy(y = it)) }, Modifier.weight(1f))
                NumberField("Z", m.z, { onChange(m.copy(z = it)) }, Modifier.weight(1f))
            }
            Text(
                "X = desde la izquierda · Y = desde el frente · Z = desde el piso (esquina de la barra).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text("Corte de las puntas", style = MaterialTheme.typography.labelLarge)
        FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("A:", Modifier.padding(top = 14.dp))
            listOf(90 to "Recto", 45 to "45°").forEach { (a, l) -> FilterChip(selected = m.cutA == a, onClick = { onChange(m.copy(cutA = a)) }, label = { Text(l) }) }
            Spacer(Modifier.width(10.dp))
            Text("B:", Modifier.padding(top = 14.dp))
            listOf(90 to "Recto", 45 to "45°").forEach { (a, l) -> FilterChip(selected = m.cutB == a, onClick = { onChange(m.copy(cutB = a)) }, label = { Text(l) }) }
        }
        if (profile.sectionW != profile.sectionH) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Girar perfil 90°", Modifier.weight(1f))
                Switch(checked = m.rotated, onCheckedChange = { onChange(m.copy(rotated = it)) })
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
    var step by remember { mutableStateOf(10.0) }
    EditorCard("Editar tablero", onClose) {
        Text(
            "${p.material} · ${Units.dims(p.sx, p.sy, p.sz)} · ${kg(p.weightKg())} · canto: ${edgeText(p.edgeMask())}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        OutlinedTextField(
            value = p.name, onValueChange = { onChange(p.copy(name = it)) },
            label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text("Material", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            panelMaterials.forEach { mat ->
                FilterChip(selected = p.material == mat, onClick = { onChange(p.copy(material = mat)) }, label = { Text(mat) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField("Largo (X)", p.sx, { if (it > 0) onChange(p.copy(sx = it)) }, Modifier.weight(1f))
            NumberField("Fondo (Y)", p.sy, { if (it > 0) onChange(p.copy(sy = it)) }, Modifier.weight(1f))
        }
        NumberField("Grosor", p.sz, { if (it > 0) onChange(p.copy(sz = it)) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text("Cubrecanto", style = MaterialTheme.typography.labelLarge)
        val mask = p.edgeMask()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "Largo 1", 2 to "Largo 2", 4 to "Ancho 1", 8 to "Ancho 2").forEach { (bit, label) ->
                FilterChip(selected = mask and bit != 0, onClick = { onChange(p.copy(edges = mask xor bit)) }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(6.dp))
        NudgePad(step, { step = it }) { dx, dy, dz -> onChange(p.copy(x = p.x + dx, y = p.y + dy, z = p.z + dz)) }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onDuplicate) { Text("Duplicar arriba") }
            TextButton(onClick = onDelete) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun HardwareEditor(
    h: Hardware,
    onChange: (Hardware) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    var step by remember { mutableStateOf(10.0) }
    EditorCard(
        "Editar herraje", onClose,
        badge = {
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Color(h.type.color.toInt())), contentAlignment = Alignment.Center) {
                Text("⚙", color = Color.White)
            }
        },
    ) {
        OutlinedTextField(
            value = h.name, onValueChange = { onChange(h.copy(name = it)) },
            label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Picker("Tipo", HardwareType.values().toList(), h.type, { it.label }, { onChange(h.copy(type = it)) }, Modifier.fillMaxWidth())
        Text(h.type.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField("Largo X", h.sx, { if (it > 0) onChange(h.copy(sx = it)) }, Modifier.weight(1f))
            NumberField("Fondo Y", h.sy, { if (it > 0) onChange(h.copy(sy = it)) }, Modifier.weight(1f))
            NumberField("Alto Z", h.sz, { if (it > 0) onChange(h.copy(sz = it)) }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        NudgePad(step, { step = it }) { dx, dy, dz -> onChange(h.copy(x = h.x + dx, y = h.y + dy, z = h.z + dz)) }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onDuplicate) { Text("Duplicar") }
            TextButton(onClick = onDelete) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun AddHardwareDialog(onDismiss: () -> Unit, onPick: (HardwareType) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar herraje") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Se pone sobre la pieza seleccionada; luego lo acomodas con las flechas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                HardwareType.values().forEach { t ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { onPick(t) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)).background(Color(t.color.toInt())))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(t.label, fontWeight = FontWeight.Medium)
                            Text(t.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

/** Panel mientras se coloca una pieza fantasma. */
@Composable
private fun PlacementCard(
    m: Member,
    profiles: List<Profile>,
    profile: Profile,
    snapped: Boolean,
    onChange: (Member) -> Unit,
    onMove: (Member) -> Unit,
    onPlace: () -> Unit,
    onCancel: () -> Unit,
) {
    var step by remember { mutableStateOf(10.0) }
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF12313D))) {
        Column(Modifier.padding(14.dp)) {
            Text("Colocando: ${m.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF8FDCFF))
            Spacer(Modifier.height(4.dp))
            listOf(
                "1. Toca un punto naranja del mueble: la pieza se pega ahí.",
                "2. Toca el mismo punto otra vez para cambiarla de lado.",
                "3. Doble toque en el dibujo o «Colocar» para fijarla.",
            ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (!snapped) {
                Text(
                    "Tip: en la vista 3D es más fácil ver dónde queda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(Axis.Z to "Vertical", Axis.X to "A lo largo", Axis.Y to "Al fondo").forEach { (a, label) ->
                    FilterChip(selected = m.axis == a, onClick = { onChange(m.copy(axis = a)) }, label = { Text(label) })
                }
            }
            ParamSlider("Largo", m.length, 20.0, 3000.0, { onChange(m.copy(length = it)) }, Modifier.fillMaxWidth())
            Picker("Perfil", profiles, profile, { it.name }, { onChange(m.copy(profileId = it.id)) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            NudgePad(step, { step = it }) { dx, dy, dz -> onMove(m.copy(x = m.x + dx, y = m.y + dy, z = m.z + dz)) }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Button(onClick = onPlace, modifier = Modifier.weight(1f)) { Text("Colocar") }
                TextButton(onClick = onCancel) { Text("Cancelar") }
            }
        }
    }
}

/** Opción grande y tocable de los diálogos. */
@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick).padding(12.dp),
    ) { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) }
}

/** Asistente para agregar una barra: dirección, largo, perfil y dónde se pega. */
@Composable
private fun AddBarDialog(
    profiles: List<Profile>,
    defaultProfile: Profile,
    selectedBox: Pair<Box3, Axis?>?,
    countOf: (Axis) -> Int,
    onDismiss: () -> Unit,
    onAdd: (Member) -> Unit,
) {
    var axis by remember { mutableStateOf(Axis.Z) }
    var length by remember { mutableStateOf(700.0) }
    var profile by remember { mutableStateOf(defaultProfile) }
    var place by remember { mutableStateOf(if (selectedBox != null) "fin" else "origen") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva barra") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("¿Hacia dónde va?", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                ChoiceRow("▮  Vertical (pata o poste)", axis == Axis.Z) { axis = Axis.Z }
                ChoiceRow("▬  Horizontal a lo largo (larguero)", axis == Axis.X) { axis = Axis.X }
                ChoiceRow("◢  Horizontal hacia el fondo (travesaño)", axis == Axis.Y) { axis = Axis.Y }
                Spacer(Modifier.height(8.dp))
                ParamSlider("Largo", length, 50.0, 3000.0, { length = it }, Modifier.fillMaxWidth())
                Picker("Perfil", profiles, profile, { it.name }, { profile = it }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("¿Dónde la pongo?", style = MaterialTheme.typography.labelLarge)
                if (selectedBox != null) {
                    ChoiceRow("Pegada al final de la pieza seleccionada", place == "fin") { place = "fin" }
                    ChoiceRow("Encima de la pieza seleccionada", place == "encima") { place = "encima" }
                }
                ChoiceRow("En la esquina (izquierda, frente, piso)", place == "origen") { place = "origen" }
                Text(
                    "Después aparece como pieza fantasma: la pegas tocando los puntos naranjas y la fijas con doble toque.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                var x = 0.0
                var y = 0.0
                var z = 0.0
                val sb = selectedBox
                if (sb != null && place != "origen") {
                    val b = sb.first
                    x = b.x0; y = b.y0; z = b.z0
                    if (place == "encima") {
                        z = b.z1
                    } else {
                        when (sb.second ?: Axis.Z) {
                            Axis.X -> x = b.x1
                            Axis.Y -> y = b.y1
                            Axis.Z -> z = b.z1
                        }
                    }
                }
                val base = when (axis) {
                    Axis.Z -> "Pata"
                    Axis.X -> "Larguero"
                    Axis.Y -> "Travesaño"
                }
                onAdd(Member(newId("m"), "$base ${countOf(axis) + 1}", profile.id, axis, x, y, z, length))
            }) { Text("Elegir lugar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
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
