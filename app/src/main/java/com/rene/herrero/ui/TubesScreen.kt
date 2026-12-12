@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.rene.herrero.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.rene.herrero.model.fmt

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
        Text("Agrega barras en el plano para ver los tubos que necesitas.", Modifier.padding(24.dp))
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
            modifier = Modifier.fillMaxWidth().height(190.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            memberColors = colors,
        )
        SelectionLine(report, design, selectedId) { selectedId = null }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "summary") { Summary(report, settings.stock) }
            for (pr in report.profiles) {
                item(key = "hdr_" + pr.profile.id) { ProfileHeader(pr) }
                pr.bars.forEachIndexed { i, bar ->
                    item(key = "bar_" + pr.profile.id + "_" + i) {
                        TubeRow(
                            index = i,
                            bar = bar,
                            profile = pr.profile,
                            report = report,
                            colors = colors,
                            design = design,
                            selectedId = selectedId,
                            onSelect = { id -> selectedId = if (selectedId == id) null else id },
                        )
                    }
                }
                if (pr.oversize.isNotEmpty()) {
                    item(key = "over_" + pr.profile.id) {
                        Text(
                            "⚠ ${pr.oversize.size} pieza(s) miden más que un tubo de ${Units.len(pr.stock)} " +
                                "(${pr.oversize.joinToString { Units.len(it) }}). Necesitas empalmar dos tramos con soldadura.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                item(key = "left_" + pr.profile.id) { Leftovers(pr) }
            }
            item(key = "legend") { Legend(report) }
            item(key = "foot") {
                Column {
                    Text(
                        "Cada letra es un grupo de piezas iguales; el color es el mismo en el mueble y en los tubos. " +
                            "Toca una pieza en un tubo para verla en el mueble, o toca el mueble para encontrarla en los tubos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onPrices) { Text("Cambiar largo de tubo o grosor de disco") }
                }
            }
        }
    }
}

@Composable
private fun SelectionLine(report: CutReport, design: Design, selectedId: String?, onClear: () -> Unit) {
    val m = design.members.firstOrNull { it.id == selectedId }
    val text = if (m == null) {
        "Toca una pieza en el mueble o en un tubo"
    } else {
        val g = report.groupOf[m.id]
        var tube = 0
        for (p in report.profiles) {
            val i = p.bars.indexOfFirst { m.id in it.ids }
            if (i >= 0) { tube = i + 1; break }
        }
        "${g?.label ?: ""} · ${m.name} · ${Units.len(m.length)}" + if (tube > 0) " · tubo $tube" else ""
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (m != null) FontWeight.SemiBold else FontWeight.Normal,
            color = if (m != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (m != null) TextButton(onClick = onClear) { Text("Quitar") }
    }
}

@Composable
private fun Summary(report: CutReport, stock: Double) {
    val useful = report.profiles.sumOf { p -> p.leftovers.count { it >= USEFUL_LEFTOVER } }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BigStat("${report.barsToBuy}", if (report.barsToBuy == 1) "tubo de ${meters(stock)}" else "tubos de ${meters(stock)}", Modifier.weight(1f), highlight = true)
        BigStat("${report.profiles.sumOf { it.pieceCount }}", "piezas", Modifier.weight(1f))
        BigStat("${Math.round(report.usage * 100)} %", "aprovechado", Modifier.weight(1f))
        BigStat("$useful", "retazos útiles", Modifier.weight(1f))
    }
}

@Composable
private fun BigStat(value: String, label: String, modifier: Modifier, highlight: Boolean = false) {
    Card(
        modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

/** Encabezado del perfil: la punta de cada tubo dibujada, como un atado de tubos. */
@Composable
private fun ProfileHeader(pr: ProfileReport) {
    val density = LocalDensity.current.density
    val n = pr.barsToBuy
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(40.dp)) {
                drawIntoCanvas { c ->
                    TubeRenderer.drawSection(c.nativeCanvas, size.width / 2, size.height / 2, size.width * 0.8f, pr.profile, TubeStyle.screen(density))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(pr.profile.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "${profileDesc(pr.profile)} · ${pr.pieceCount} piezas · ${kg(pr.weightKg)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        // Atado: una punta por tubo a comprar
        val shown = n.coerceAtMost(16)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.height(30.dp).width((shown * 26).dp)) {
                val s = size.height * 0.82f
                for (i in 0 until shown) {
                    drawIntoCanvas { c ->
                        TubeRenderer.drawSection(c.nativeCanvas, s / 2 + i * size.width / shown.coerceAtLeast(1), size.height / 2, s, pr.profile, TubeStyle.screen(density))
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                (if (n > shown) "+${n - shown} · " else "") + "$n tubo${if (n == 1) "" else "s"}",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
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
    val segs = remember { arrayOf<List<TubeSeg>>(emptyList()) }
    val select by rememberUpdatedState(onSelect)
    val cuts = remember(design) { design.members.associate { it.id to (it.cutA to it.cutB) } }
    val leftover = bar.leftover
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tubo ${index + 1}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                "${bar.pieces.size} piezas · " + when {
                    leftover < 1 -> "sin sobrante"
                    leftover >= USEFUL_LEFTOVER -> "sobra ${Units.len(leftover)}"
                    else -> "desperdicio ${Units.len(leftover)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (leftover >= USEFUL_LEFTOVER) Color(0xFFAED581) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Canvas(
            Modifier.fillMaxWidth().height(58.dp).pointerInput(Unit) {
                detectTapGestures { o ->
                    segs[0].firstOrNull { it.contains(o.x, o.y) && it.id.isNotEmpty() }?.let { select(it.id) }
                }
            },
        ) {
            drawIntoCanvas { c ->
                segs[0] = TubeRenderer.drawTube(
                    c.nativeCanvas, 0f, 0f, size.width, size.height, profile, bar,
                    colorOf = { id -> colors[id] ?: 0xFF9AA4AE.toInt() },
                    labelOf = { id -> report.groupOf[id]?.label ?: "" },
                    cutsOf = { id -> cuts[id] ?: (90 to 90) },
                    selectedId = selectedId,
                    st = TubeStyle.screen(density),
                )
            }
        }
        // Regla: 0 a largo del tubo
        Row(Modifier.fillMaxWidth()) {
            Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(Units.len(bar.stock), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Leftovers(pr: ProfileReport) {
    val list = pr.leftovers.sortedDescending()
    if (list.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        Text("Retazos que te quedan", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            list.forEach { l ->
                val useful = l >= USEFUL_LEFTOVER
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (useful) Color(0xFF2E3D22) else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        Units.len(l) + if (useful) "" else " ✕",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (useful) Color(0xFFC5E1A5) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            "Verde = sirve para otro proyecto (${Units.len(USEFUL_LEFTOVER)} o más). ✕ = desperdicio.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Legend(report: CutReport) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text("Piezas por letra", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            for (pr in report.profiles) for (g in pr.groups) {
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(Color(TubeColors.of(g.colorIndex))),
                        contentAlignment = Alignment.Center,
                    ) { Text(g.label, color = Color(0xFF111111), fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${g.qty} × ${Units.len(g.length)} · ${g.anglesLabel}", fontWeight = FontWeight.Medium)
                        Text(
                            g.names.distinct().joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
