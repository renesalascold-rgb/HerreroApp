package com.rene.herrero.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rene.herrero.R
import com.rene.herrero.guide.Block
import com.rene.herrero.guide.GuideContent
import com.rene.herrero.guide.Process
import com.rene.herrero.guide.Thickness
import com.rene.herrero.guide.WeldSettings

@Composable
fun GuideScreen(onSection: (String) -> Unit, onAssistant: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Guía")
        LazyVerticalGrid(
            columns = GridCells.Adaptive(152.dp),
            contentPadding = PaddingValues(start = Edge, end = Edge, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "assistant", span = { GridItemSpan(maxLineSpan) }) {
                Surface(onClick = onAssistant, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column {
                        Photo(R.drawable.guia_ajuste, Modifier.fillMaxWidth().aspectRatio(2.1f), description = "Perillas de una soldadora")
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("¿A cuánto pongo la soldadora?", style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    "Dinos con qué sueldas y qué tan grueso es el material.",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(HIcons.Next, contentDescription = null, modifier = Modifier.padding(start = 12.dp).size(22.dp))
                        }
                    }
                }
            }
            items(GuideContent.sections, key = { it.id }) { s ->
                Column(Modifier.clip(MaterialTheme.shapes.medium).clickable { onSection(s.id) }) {
                    Photo(Fotos.guia(s.id), Modifier.fillMaxWidth().aspectRatio(1.35f).clip(MaterialTheme.shapes.medium))
                    Text(s.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
                    Text(s.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
                }
            }
        }
    }
}

@Composable
fun GuideDetailScreen(id: String, onBack: () -> Unit) {
    val s = GuideContent.byId(id)
    Column(Modifier.fillMaxSize()) {
        BackBar("Guía", onBack)
        if (s == null) {
            EmptyState("Este tema no existe", "Regresa a la guía y elige otro.")
            return@Column
        }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Photo(Fotos.guia(s.id), Modifier.fillMaxWidth().aspectRatio(1.6f))
            Column(Modifier.padding(horizontal = Edge)) {
                Text(s.title, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 18.dp))
                Text(s.summary, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
                s.blocks.forEach { BlockView(it) }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun BlockView(b: Block) {
    when (b) {
        is Block.Heading -> SectionTitle(b.text)
        is Block.Para -> Text(b.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 6.dp))
        is Block.Bullets -> Column(Modifier.padding(vertical = 4.dp)) { b.items.forEach { Bullet(it) } }
        is Block.Steps -> Column(Modifier.padding(vertical = 4.dp)) {
            b.items.forEachIndexed { i, item ->
                Row(Modifier.padding(vertical = 7.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(34.dp))
                    Text(item, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        is Block.Table -> if (b.headers.size == 2) Definitions(b) else GuideTable(b)
        is Block.Tip -> Note(b.text, Modifier.padding(vertical = 8.dp))
        is Block.Warning -> Note(b.text, Modifier.padding(vertical = 8.dp), NoteKind.WARNING)
    }
}

@Composable
private fun Bullet(text: String) {
    Row(Modifier.padding(vertical = 5.dp)) {
        Box(Modifier.padding(top = 9.dp).size(6.dp).background(MaterialTheme.colorScheme.onSurface))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 14.dp))
    }
}

/** Tabla de dos columnas: término y significado, uno debajo del otro. */
@Composable
private fun Definitions(b: Block.Table) {
    Column(Modifier.padding(vertical = 4.dp)) {
        b.rows.forEachIndexed { i, row ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Column(Modifier.padding(vertical = 12.dp)) {
                Text(row[0], style = MaterialTheme.typography.titleLarge)
                Text(row.getOrElse(1) { "" }, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** Tabla de tres o más columnas que cabe a lo ancho, sin desplazarla de lado. */
@Composable
private fun GuideTable(b: Block.Table) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainer)) {
        Row(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 6.dp)) {
            b.headers.forEach { h -> Text(h, Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge) }
        }
        b.rows.forEachIndexed { i, row ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Row(Modifier.padding(horizontal = 6.dp)) {
                row.forEachIndexed { j, cell ->
                    Text(
                        cell, Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 10.dp),
                        style = if (j == 0) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

/** Punto de partida para la soldadora, según el proceso y el grosor del material. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(onBack: () -> Unit) {
    var process by remember { mutableStateOf(Process.FLUX) }
    var thickness by remember { mutableStateOf(WeldSettings.thicknesses[2]) }
    val advice = WeldSettings.advice(process, thickness)
    Column(Modifier.fillMaxSize()) {
        BackBar("¿A cuánto pongo la soldadora?", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Edge)) {
            SectionLabel("¿Con qué sueldas?")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Process.values().forEach { p -> Chip(p.label, process == p, { process = p }) }
            }
            SectionTitle("¿Qué tan grueso es?")
            ThicknessPicker(thickness) { thickness = it }
            Text(thickness.label.replace(" · ", ", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))

            Panel(Modifier.padding(top = 20.dp), padding = 18.dp) {
                // Lo primero que se mueve en la máquina va en grande
                val main = advice.lines.firstOrNull { it.first == "Amperaje inicial" || it.first == "Voltaje / perilla" }
                if (main != null) {
                    Text(main.first, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(main.second, style = if (main.second.length < 12) MaterialTheme.typography.displayLarge else MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(8.dp))
                }
                advice.lines.filter { it != main }.forEach { (k, v) ->
                    Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                    Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                    Text(v, style = MaterialTheme.typography.titleMedium)
                }
            }
            advice.warning?.let { Note(it, Modifier.padding(top = 12.dp), NoteKind.WARNING) }
            SectionTitle("Para que salga bien")
            advice.tips.forEach { Bullet(it) }
            Text(
                "Son valores para empezar. Tu soldadora y tu caja de electrodos o alambre traen su propia tabla: úsala primero y prueba en un sobrante del mismo perfil.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 32.dp),
            )
        }
    }
}

/** Grosores dibujados a escala entre sí, para compararlos a ojo con tu material. */
@Composable
private fun ThicknessPicker(selected: Thickness, onSelect: (Thickness) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        WeldSettings.thicknesses.forEach { t ->
            val on = t.id == selected.id
            val short = if (t.label.startsWith("Cal")) t.label.substringBefore(" (").replace("Cal", "cal") else t.label.substringBefore(" ")
            Column(
                Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                    .background(if (on) MaterialTheme.taller.tape else MaterialTheme.colorScheme.surfaceContainer)
                    .selectable(on, role = Role.RadioButton) { onSelect(t) }.padding(vertical = 10.dp).semantics { contentDescription = t.label },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val ink = if (on) MaterialTheme.taller.onTape else MaterialTheme.colorScheme.onSurface
                Canvas(Modifier.width(30.dp).height(46.dp)) {
                    val h = (t.mm * 6).dp.toPx()
                    drawRect(ink, Offset(0f, size.height - h), Size(size.width, h))
                }
                Text(short, style = MaterialTheme.typography.labelSmall, color = ink, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
