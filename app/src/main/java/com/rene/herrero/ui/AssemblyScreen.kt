package com.rene.herrero.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.AssemblyPlanner
import com.rene.herrero.model.AssemblyStep
import com.rene.herrero.model.Design
import com.rene.herrero.model.StepKind
import com.rene.herrero.model.newId
import com.rene.herrero.model.weldJoints

/** Pestaña "Armado": un paso a la vez, con lo que ya va armado en el dibujo. */
@Composable
fun AssemblyTab(store: AppStore, design: Design, update: (Design) -> Unit) {
    val profileOf = { id: String -> store.profile(id) }
    val steps = remember(design) { AssemblyPlanner.stepsFor(design, profileOf) }
    if (steps.isEmpty()) {
        EmptyState("Todavía no hay qué armar", "Agrega piezas en Plano y aquí sale el paso a paso para soldarlas.")
        return
    }
    // Abre en el primer paso que falta; si ya no falta ninguno, en el último
    var index by remember(design.id) { mutableIntStateOf(steps.indexOfFirst { it.id !in design.stepsDone }.let { if (it < 0) steps.size - 1 else it }) }
    if (index >= steps.size) index = steps.size - 1
    var editing by remember { mutableStateOf(false) }
    val step = steps[index]
    val joints = remember(design) { weldJoints(design, profileOf) }

    fun go(d: Int) { index = (index + d).coerceIn(0, steps.size - 1) }

    OnBack(editing) { editing = false }
    if (editing) {
        StepsEditor(
            steps, onSave = { update(design.copy(customSteps = it)) }, onReset = { update(design.copy(customSteps = null)) }, onClose = { editing = false },
        )
        return
    }

    val done = steps.count { it.id in design.stepsDone }
    val finished = step.id in design.stepsDone
    val last = index == steps.size - 1
    val photo = Fotos.paso(step.kind)
    val scroll = rememberScrollState()
    LaunchedEffect(step.id) { scroll.scrollTo(0) }

    Column(Modifier.fillMaxSize()) {
        // Cortar y preparar se explican con una foto; lo demás, con lo que ya va armado en 3D
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.4f)) {
            if (step.show.isEmpty() && photo != null) {
                Photo(photo, Modifier.fillMaxSize(), description = step.title)
            } else {
                InteractivePlan(
                    design = design,
                    profileOf = profileOf,
                    view = PlanView.ISO,
                    selectedId = null,
                    onSelect = {},
                    modifier = Modifier.fillMaxSize(),
                    resetKey = step.id,
                    options = RenderOptions(
                        visible = if (step.show.isEmpty()) null else step.show.toSet(),
                        focus = step.focus.takeIf { it.isNotEmpty() }?.toSet(),
                        welds = if (step.welds) joints.filter { j -> step.focus.isEmpty() || (j.a in step.focus || j.b in step.focus) } else null,
                    ),
                )
            }
        }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = Edge)) {
            Progress(done, steps.size, Modifier.padding(top = 14.dp))
            Row(Modifier.padding(top = 14.dp)) {
                Text("${index + 1}", style = MaterialTheme.typography.displayLarge, modifier = Modifier.padding(end = 14.dp))
                Column(Modifier.weight(1f).padding(top = 5.dp)) {
                    Text(step.title, style = MaterialTheme.typography.headlineSmall)
                    Text("de ${steps.size} pasos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (finished) Icon(HIcons.Check, contentDescription = "Paso terminado", tint = MaterialTheme.taller.ok, modifier = Modifier.padding(top = 8.dp).size(28.dp))
            }
            Text(step.detail, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 6.dp))
            if (step.welds) {
                Text(
                    "Los puntos naranjas del dibujo son las uniones que se sueldan.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (step.notes.isNotBlank()) Note(step.notes, Modifier.padding(top = 10.dp))
            if (step.show.isNotEmpty() && photo != null) {
                Photo(photo, Modifier.padding(top = 14.dp).fillMaxWidth().aspectRatio(2f).clip(MaterialTheme.shapes.medium), description = step.kind.label)
            }

            SectionLabel("Todos los pasos", Modifier.padding(top = 18.dp))
            steps.forEachIndexed { i, st ->
                val ok = st.id in design.stepsDone
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClickLabel = "Ir a este paso") { index = i }.heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(34.dp)) {
                        if (ok) Icon(HIcons.Check, contentDescription = "Terminado", tint = MaterialTheme.taller.ok, modifier = Modifier.size(20.dp))
                        else Text("${i + 1}", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        st.title, modifier = Modifier.weight(1f), style = if (i == index) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        color = if (ok && i != index) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Row(Modifier.padding(top = 8.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton("Editar pasos", { editing = true }, icon = HIcons.Pencil)
                if (design.stepsDone.isNotEmpty()) TextButton(onClick = { update(design.copy(stepsDone = emptySet())); index = 0 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Empezar de cero") }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftButton("Anterior", { go(-1) }, enabled = index > 0)
            if (finished && last) {
                val missing = steps.indexOfFirst { it.id !in design.stepsDone }
                if (missing < 0) {
                    Row(
                        Modifier.weight(1f).height(52.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.taller.okSoft).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(HIcons.Check, contentDescription = null, tint = MaterialTheme.taller.ok, modifier = Modifier.size(20.dp))
                        Text("Mueble terminado", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.taller.ok, modifier = Modifier.padding(start = 8.dp))
                    }
                } else {
                    MainButton("Ir al paso ${missing + 1}, que falta", { index = missing }, Modifier.weight(1f))
                }
            } else {
                MainButton(
                    if (finished) "Siguiente paso" else if (last) "Terminar mueble" else "Hecho, siguiente",
                    onClick = {
                        if (!finished) update(design.copy(stepsDone = design.stepsDone + step.id))
                        go(1)
                    },
                    modifier = Modifier.weight(1f), icon = if (finished) null else HIcons.Check,
                )
            }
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
        contentPadding = PaddingValues(start = Edge, end = Edge, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Editar pasos", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                MainButton("Listo", onClose)
            }
            Text("Los cambios se guardan solos.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        itemsIndexed(list, key = { _, st -> st.id }) { i, st ->
            Panel(padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { commit(list.toMutableList().apply { add(i - 1, removeAt(i)) }) }, enabled = i > 0) { Icon(HIcons.ArrowUp, "Subir paso", Modifier.size(20.dp)) }
                    IconButton(onClick = { commit(list.toMutableList().apply { add(i + 1, removeAt(i)) }) }, enabled = i < list.size - 1) { Icon(HIcons.ArrowDown, "Bajar paso", Modifier.size(20.dp)) }
                    IconButton(onClick = { commit(list.filterIndexed { j, _ -> j != i }) }) { Icon(HIcons.Trash, "Borrar paso", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error) }
                }
                TextInput("Título", st.title, { v -> commit(list.map { if (it.id == st.id) it.copy(title = v) else it }) })
                Spacer(Modifier.height(6.dp))
                TextInput("Qué hacer", st.detail, { v -> commit(list.map { if (it.id == st.id) it.copy(detail = v) else it }) }, singleLine = false)
                Spacer(Modifier.height(6.dp))
                TextInput("Notas", st.notes, { v -> commit(list.map { if (it.id == st.id) it.copy(notes = v) else it }) }, singleLine = false)
            }
        }
        item {
            SoftButton(
                "Agregar paso",
                {
                    val last = list.lastOrNull()
                    commit(list + AssemblyStep(newId("s"), StepKind.OTRO, "Paso nuevo", "Describe qué hacer.", show = last?.show ?: emptyList()))
                },
                Modifier.fillMaxWidth(), icon = HIcons.Plus,
            )
            LinkButton("Volver a los pasos automáticos", { onReset(); onClose() }, icon = null)
        }
    }
}
