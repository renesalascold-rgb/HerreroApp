package com.rene.herrero.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.BarLayout
import com.rene.herrero.model.CutListCalculator
import com.rene.herrero.model.CutReport
import com.rene.herrero.model.Design
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileReport
import com.rene.herrero.model.USEFUL_LEFTOVER

/**
 * Pestaña "Tubos": los tramos que vas a comprar, dibujados con cada pieza encima,
 * y el mueble en 3D pintado con los mismos colores para ver qué sale de dónde.
 */
@Composable
fun TubesTab(store: AppStore, design: Design, onPrices: () -> Unit) {
    val settings = store.settings.value
    val report = remember(design, settings) {
        CutListCalculator.compute(
            design,
            profileOf = { store.profile(it) },
            pricePerBar = { settings.barPrices[it] ?: 0.0 },
            panelPrices = settings.panelPrices,
            stock = settings.stock,
            kerf = settings.kerf,
        )
    }
    if (design.members.isEmpty()) {
        EmptyState("Todavía no hay barras", "Agrega barras en Plano y aquí verás cuántos tubos comprar y cómo repartir los cortes.")
        return
    }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val colors = remember(report) {
        design.members.associate { m -> m.id to TubeColors.of(report.groupOf[m.id]?.colorIndex ?: 0) }
    }
    val steelOnly = remember(design) { design.copy(panels = emptyList()) }
    val profileOf = { id: String -> store.profile(id) }

    Column(Modifier.fillMaxSize()) {
        // Mueble en 3D con los colores de las piezas (fijo arriba)
        InteractivePlan(
            design = steelOnly,
            profileOf = profileOf,
            view = PlanView.ISO,
            selectedId = selectedId,
            onSelect = { selectedId = it },
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.3f),
            memberColors = colors,
        )
        SelectionLine(report, design, selectedId) { selectedId = null }

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 32.dp)) {
            item(key = "summary") {
                val useful = report.profiles.sumOf { p -> p.leftovers.count { it >= USEFUL_LEFTOVER } }
                MetricRow(
                    listOf(
                        "${report.barsToBuy}" to (if (report.barsToBuy == 1) "tubo de ${meters(settings.stock)}" else "tubos de ${meters(settings.stock)}"),
                        "${Math.round(report.usage * 100)} %" to "del acero se usa",
                        "$useful" to (if (useful == 1) "retazo útil" else "retazos útiles"),
                    ),
                    Modifier.padding(top = 8.dp, bottom = 6.dp),
                )
            }
            for (pr in report.profiles) {
                item(key = "hdr_" + pr.profile.id) { ProfileHeader(pr) }
                pr.bars.forEachIndexed { i, bar ->
                    item(key = "bar_" + pr.profile.id + "_" + i) {
                        TubeRow(
                            index = i, bar = bar, profile = pr.profile, report = report, colors = colors, design = design, selectedId = selectedId,
                            onSelect = { id -> selectedId = if (selectedId == id) null else id },
                        )
                    }
                }
                if (pr.oversize.isNotEmpty()) {
                    item(key = "over_" + pr.profile.id) {
                        Note(
                            "${count(pr.oversize.size, "pieza mide", "piezas miden")} más que un tubo de ${Units.len(pr.stock)} " +
                                "(${pr.oversize.joinToString { Units.len(it) }}). Tienes que empalmar dos tramos con soldadura.",
                            Modifier.padding(vertical = 8.dp), NoteKind.WARNING,
                        )
                    }
                }
                item(key = "left_" + pr.profile.id) { Leftovers(pr) }
            }
            item(key = "legend") { Legend(report) { id -> selectedId = id } }
            item(key = "foot") {
                TextButton(onClick = onPrices, modifier = Modifier.padding(top = 8.dp)) { Text("Cambiar largo del tubo o grosor del disco") }
            }
        }
    }
}

@Composable
private fun SelectionLine(report: CutReport, design: Design, selectedId: String?, onClear: () -> Unit) {
    val m = design.members.firstOrNull { it.id == selectedId }
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = Edge, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (m == null) {
            Text("Toca una pieza y mira de qué tubo sale.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val g = report.groupOf[m.id]
            val tube = report.profiles.firstNotNullOfOrNull { p -> p.bars.indexOfFirst { m.id in it.ids }.takeIf { it >= 0 } }
            LetterBadge(g?.label ?: "", MaterialTheme.taller.tape)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(m.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    Units.len(m.length) + if (tube != null) ", sale del tubo ${tube + 1}" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onClear) { Text("Soltar") }
        }
    }
}

/** Encabezado del perfil: su punta, cuántos tubos y cuánto pesa. */
@Composable
private fun ProfileHeader(pr: ProfileReport) {
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionIcon(pr.profile, size = 42.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(pr.profile.name, style = MaterialTheme.typography.titleLarge)
            Text(
                "${profileDesc(pr.profile)}. ${count(pr.pieceCount, "pieza")}, ${kg(pr.weightKg)}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(count(pr.barsToBuy, "tubo"), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun TubeRow(
    index: Int,
    bar: BarLayout,
    profile: Profile,
    report: CutReport,
    colors: Map<String, Int>,
    design: Design,
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    val density = LocalDensity.current.density
    val dark = MaterialTheme.taller.dark
    val segs = remember { arrayOf<List<TubeSeg>>(emptyList()) }
    val select by rememberUpdatedState(onSelect)
    val cuts = remember(design) { design.members.associate { it.id to (it.cutA to it.cutB) } }
    val leftover = bar.leftover
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tubo ${index + 1}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
                when {
                    leftover < 1 -> "No sobra nada"
                    leftover >= USEFUL_LEFTOVER -> "Sobran ${Units.len(leftover)}"
                    else -> "Se desperdician ${Units.len(leftover)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (leftover >= USEFUL_LEFTOVER) MaterialTheme.taller.ok else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Canvas(
            Modifier.fillMaxWidth().height(62.dp).pointerInput(Unit) {
                detectTapGestures { o ->
                    segs[0].firstOrNull { it.contains(o.x, o.y) && it.id.isNotEmpty() }?.let { select(it.id) }
                }
            },
        ) {
            drawIntoCanvas { c ->
                segs[0] = TubeRenderer.drawTube(
                    c.nativeCanvas, 0f, 0f, size.width, size.height, profile, bar,
                    colorOf = { id -> colors[id] ?: 0xFFA3AEB8.toInt() },
                    labelOf = { id -> report.groupOf[id]?.label ?: "" },
                    cutsOf = { id -> cuts[id] ?: (90 to 90) },
                    selectedId = selectedId,
                    st = TubeStyle.screen(density, dark),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Leftovers(pr: ProfileReport) {
    val (useful, waste) = pr.leftovers.sortedDescending().partition { it >= USEFUL_LEFTOVER }
    if (useful.isEmpty() && waste.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        if (useful.isNotEmpty()) {
            Text("Retazos que sirven para otro mueble", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                useful.forEach { l ->
                    Text(
                        Units.len(l), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.taller.ok,
                        modifier = Modifier.clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.taller.okSoft).padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
        if (waste.isNotEmpty()) {
            Text(
                "Desperdicio: ${waste.joinToString { Units.len(it) }}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun Legend(report: CutReport, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        SectionLabel("Qué es cada letra")
        for (pr in report.profiles) for (g in pr.groups) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                LetterBadge(g.label, Color(TubeColors.of(g.colorIndex)))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("${g.qty} de ${Units.len(g.length)}, corte ${g.anglesLabel}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        g.names.distinct().joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                g.memberIds.firstOrNull()?.let { id -> TextButton(onClick = { onPick(id) }) { Text("Ver") } }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
