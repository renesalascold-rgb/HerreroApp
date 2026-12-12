@file:OptIn(ExperimentalMaterial3Api::class)

package com.rene.herrero.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rene.herrero.guide.Block
import com.rene.herrero.guide.GuideContent
import com.rene.herrero.guide.Process
import com.rene.herrero.guide.WeldSettings

@Composable
fun GuideScreen(onSection: (String) -> Unit, onAssistant: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Guía de soldadura") }, windowInsets = WindowInsets(0.dp))
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(
                    Modifier.fillMaxWidth().clickable(onClick = onAssistant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🎛️", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Asistente de ajuste", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Electrodo, amperaje o voltaje según tu máquina y el grosor del perfil.")
                        }
                    }
                }
            }
            items(GuideContent.sections, key = { it.id }) { s ->
                Card(Modifier.fillMaxWidth().clickable { onSection(s.id) }) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(s.emoji, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(s.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás") } },
        windowInsets = WindowInsets(0.dp),
    )
}

@Composable
fun GuideDetailScreen(id: String, onBack: () -> Unit) {
    val s = GuideContent.byId(id)
    Column(Modifier.fillMaxSize()) {
        BackBar(s?.title ?: "Guía", onBack)
        if (s == null) {
            Text("Sección no encontrada", Modifier.padding(16.dp)); return@Column
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            s.blocks.forEach { BlockView(it) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun BlockView(b: Block) {
    when (b) {
        is Block.Heading -> SectionTitle(b.text)
        is Block.Para -> Text(b.text, Modifier.padding(vertical = 4.dp))
        is Block.Bullets -> Column(Modifier.padding(vertical = 4.dp)) {
            b.items.forEach { item ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(16.dp))
                    Text(item)
                }
            }
        }
        is Block.Steps -> Column(Modifier.padding(vertical = 4.dp)) {
            b.items.forEachIndexed { i, item ->
                Row(Modifier.padding(vertical = 4.dp)) {
                    Text(
                        "${i + 1}",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 8.dp, vertical = 1.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(item)
                }
            }
        }
        is Block.Table -> Column(
            Modifier.fillMaxWidth().padding(vertical = 6.dp).horizontalScroll(rememberScrollState()),
        ) {
            val colW = if (b.headers.size <= 2) 170.dp else 140.dp
            Row(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                b.headers.forEach { h ->
                    Text(h, Modifier.width(colW).padding(8.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                }
            }
            b.rows.forEachIndexed { i, row ->
                Row(Modifier.background(if (i % 2 == 0) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow)) {
                    row.forEachIndexed { j, cell ->
                        Text(
                            cell,
                            Modifier.width(colW).padding(8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (j == 0) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
        is Block.Tip -> Callout("💡", b.text, MaterialTheme.colorScheme.secondaryContainer)
        is Block.Warning -> Callout("⚠️", b.text, Color(0xFF4A1F1F))
    }
}

@Composable
private fun Callout(icon: String, text: String, color: Color) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(10.dp)).background(color).padding(12.dp),
    ) {
        Text(icon)
        Spacer(Modifier.width(10.dp))
        Text(text)
    }
}

@Composable
fun AssistantScreen(onBack: () -> Unit) {
    var process by remember { mutableStateOf(Process.FLUX) }
    var thickness by remember { mutableStateOf(WeldSettings.thicknesses[2]) }
    val advice = WeldSettings.advice(process, thickness)
    Column(Modifier.fillMaxSize()) {
        BackBar("Asistente de ajuste", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionTitle("¿Con qué sueldas?")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Process.values().forEach { p ->
                    FilterChip(selected = process == p, onClick = { process = p }, label = { Text(p.label) })
                }
            }
            SectionTitle("Grosor del material")
            Picker("Espesor de pared o placa", WeldSettings.thicknesses, thickness, { it.label }, { thickness = it }, Modifier.fillMaxWidth())
            SectionTitle("Punto de partida")
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(14.dp).fillMaxWidth()) {
                    advice.lines.forEach { (k, v) ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Text(k, Modifier.widthIn(min = 120.dp, max = 140.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            Text(v, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            advice.warning?.let { Callout("⚠️", it, Color(0xFF4A1F1F)) }
            SectionTitle("Consejos")
            advice.tips.forEach { tip ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(16.dp))
                    Text(tip)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Son valores de referencia. Cada soldadora y cada marca de electrodo o alambre trae su tabla: úsala primero y prueba siempre en un sobrante del mismo perfil.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
