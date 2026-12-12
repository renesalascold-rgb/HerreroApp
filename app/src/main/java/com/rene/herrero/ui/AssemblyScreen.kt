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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.AssemblyPlanner
import com.rene.herrero.model.AssemblyStep
import com.rene.herrero.model.Design
import com.rene.herrero.model.StepKind
import com.rene.herrero.model.newId
import com.rene.herrero.model.weldJoints

/** Botones de volumen para avanzar de paso en modo taller (los registra la pantalla activa). */
object VolumeKeys {
    /** Recibe +1 (subir volumen) o -1 (bajar); regresa true si lo usó. */
    var handler: ((Int) -> Boolean)? = null
}

@Composable
fun AssemblyTab(store: AppStore, design: Design, update: (Design) -> Unit) {
    val profileOf = { id: String -> store.profile(id) }
    val workshop = store.settings.value.workshop
    val steps = remember(design) { AssemblyPlanner.stepsFor(design, profileOf) }
    if (steps.isEmpty()) {
        Text("Agrega piezas en el plano para generar el paso a paso.", Modifier.padding(24.dp))
        return
    }
    var index by remember(design.id) { mutableIntStateOf(steps.indexOfFirst { it.id !in design.stepsDone }.let { if (it < 0) 0 else it }) }
    if (index >= steps.size) index = steps.size - 1
    var editing by remember { mutableStateOf(false) }
    val step = steps[index]
    val joints = remember(design) { weldJoints(design, profileOf) }

    fun go(d: Int) { index = (index + d).coerceIn(0, steps.size - 1) }
    val goState by rememberUpdatedState(::go)
    DisposableEffect(workshop) {
        VolumeKeys.handler = if (workshop) { d -> goState(d); true } else null
        onDispose { VolumeKeys.handler = null }
    }
    fun saveSteps(list: List<AssemblyStep>) = update(design.copy(customSteps = list))

    if (editing) {
        StepsEditor(steps, onSave = { saveSteps(it) }, onReset = { update(design.copy(customSteps = null)) }, onClose = { editing = false })
        return
    }

    val done = steps.count { it.id in design.stepsDone }
    Column(Modifier.fillMaxSize()) {
        // 3D del paso: solo lo que ya está armado, lo del paso resaltado
        val focus = when {
            step.focus.isNotEmpty() -> step.focus.toSet()
            step.show.isEmpty() -> setOf("·")              // cortar / preparar: todo transparente
            else -> null
        }
        InteractivePlan(
            design = design,
            profileOf = profileOf,
            view = PlanView.ISO,
            selectedId = null,
            onSelect = {},
            modifier = Modifier.fillMaxWidth().height(if (workshop) 240.dp else 260.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            resetKey = step.id,
            options = RenderOptions(
                visible = if (step.show.isEmpty()) null else step.show.toSet(),
                focus = focus,
                welds = if (step.welds) joints.filter { j -> step.focus.isEmpty() || (j.a in step.focus || j.b in step.focus) } else null,
            ),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$done de ${steps.size} pasos hechos", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            FilterChip(selected = workshop, onClick = { store.updateSettings { it.copy(workshop = !workshop) } }, label = { Text("Modo taller") })
        }
        LinearProgressIndicator(progress = { done / steps.size.toFloat() }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(16.dp).fillMaxWidth()) {
                    Text("Paso ${index + 1} de ${steps.size} · ${step.kind.label}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("${step.kind.emoji} ${step.title}", style = if (workshop) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(step.detail, style = if (workshop) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
                    if (step.notes.isNotBlank()) {
                        Text("📝 ${step.notes}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                    if (step.welds) {
                        Text("Los puntos amarillos son las uniones a soldar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).clickable {
                            update(design.copy(stepsDone = if (step.id in design.stepsDone) design.stepsDone - step.id else design.stepsDone + step.id))
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = step.id in design.stepsDone, onCheckedChange = null)
                        Text("Paso terminado", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val h = if (workshop) 72.dp else 52.dp
                OutlinedButton(onClick = { go(-1) }, enabled = index > 0, modifier = Modifier.weight(1f).heightIn(min = h)) { Text("◀ Anterior") }
                Button(onClick = {
                    if (step.id !in design.stepsDone) update(design.copy(stepsDone = design.stepsDone + step.id))
                    go(1)
                }, enabled = index < steps.size - 1 || step.id !in design.stepsDone, modifier = Modifier.weight(1f).heightIn(min = h)) {
                    Text(if (index < steps.size - 1) "Hecho, siguiente ▶" else "Terminar")
                }
            }
            if (workshop) {
                Text("También puedes avanzar con los botones de volumen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text("Todos los pasos", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            steps.forEachIndexed { i, st ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (i == index) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                        .clickable { index = i }.padding(horizontal = 10.dp, vertical = if (workshop) 14.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (st.id in design.stepsDone) "✓" else "${i + 1}", fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                    Text("${st.kind.emoji} ${st.title}", modifier = Modifier.weight(1f))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                FilledTonalButton(onClick = { editing = true }) { Text("Editar pasos") }
                if (design.stepsDone.isNotEmpty()) TextButton(onClick = { update(design.copy(stepsDone = emptySet())); index = 0 }) { Text("Reiniciar avance") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Reordenar, editar, borrar y agregar pasos y notas. */
@Composable
private fun StepsEditor(steps: List<AssemblyStep>, onSave: (List<AssemblyStep>) -> Unit, onReset: () -> Unit, onClose: () -> Unit) {
    var list by remember { mutableStateOf(steps) }
    fun commit(l: List<AssemblyStep>) { list = l; onSave(l) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Editar pasos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Button(onClick = onClose) { Text("Listo") }
            }
            Text("Los cambios se guardan solos. Las piezas que se muestran en cada paso se conservan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        itemsIndexed(list, key = { _, st -> st.id }) { i, st ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}. ${st.kind.emoji}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { if (i > 0) commit(list.toMutableList().apply { add(i - 1, removeAt(i)) }) }, enabled = i > 0) { Text("▲") }
                        TextButton(onClick = { if (i < list.size - 1) commit(list.toMutableList().apply { add(i + 1, removeAt(i)) }) }, enabled = i < list.size - 1) { Text("▼") }
                        TextButton(onClick = { commit(list.filterIndexed { j, _ -> j != i }) }) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
                    }
                    OutlinedTextField(st.title, { v -> commit(list.map { if (it.id == st.id) it.copy(title = v) else it }) }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(st.detail, { v -> commit(list.map { if (it.id == st.id) it.copy(detail = v) else it }) }, label = { Text("Qué hacer") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(st.notes, { v -> commit(list.map { if (it.id == st.id) it.copy(notes = v) else it }) }, label = { Text("Notas") }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    val last = list.lastOrNull()
                    commit(list + AssemblyStep(newId("s"), StepKind.OTRO, "Paso nuevo", "Describe qué hacer.", show = last?.show ?: emptyList()))
                }) { Text("+ Agregar paso") }
                TextButton(onClick = { onReset(); onClose() }) { Text("Volver a los pasos automáticos") }
            }
        }
    }
}

@Suppress("unused")
@Composable
private fun Dot() = Box(Modifier.size(1.dp))
