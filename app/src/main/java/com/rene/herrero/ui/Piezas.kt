package com.rene.herrero.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rene.herrero.model.Axis
import com.rene.herrero.model.Hardware
import com.rene.herrero.model.HardwareType
import com.rene.herrero.model.Member
import com.rene.herrero.model.Panel
import com.rene.herrero.model.Profile
import com.rene.herrero.model.edgeMask
import com.rene.herrero.model.newId
import com.rene.herrero.model.weightKg

private val directions = listOf(
    Triple(Axis.Z, "Vertical", HIcons.ArrowUp),
    Triple(Axis.X, "A lo largo", HIcons.ArrowRight),
    Triple(Axis.Y, "Al fondo", HIcons.ArrowDeep),
)

/** Encabezado de la pieza que se está editando. */
@Composable
private fun EditorHeader(title: String, detail: String, onClose: () -> Unit, badge: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        badge()
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onClose) { Icon(HIcons.Close, contentDescription = "Dejar de editar") }
    }
}

@Composable
private fun GroupLabel(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))

/** Flechas para mover una pieza en los tres sentidos, con el paso elegido. */
@Composable
private fun MovePad(step: Double, onStep: (Double) -> Unit, onMove: (Double, Double, Double) -> Unit) {
    GroupLabel("Mover")
    Switcher(listOf(1.0, 10.0, 50.0, 100.0), step, { Units.len(it) }, onStep, Modifier.fillMaxWidth(), fill = true)
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MovePair("De lado", HIcons.Back, "Mover a la izquierda", { onMove(-step, 0.0, 0.0) }, HIcons.ArrowRight, "Mover a la derecha", { onMove(step, 0.0, 0.0) }, Modifier.weight(1f))
        MovePair("Altura", HIcons.ArrowDown, "Bajar", { onMove(0.0, 0.0, -step) }, HIcons.ArrowUp, "Subir", { onMove(0.0, 0.0, step) }, Modifier.weight(1f))
        MovePair("Fondo", HIcons.ArrowFront, "Traer al frente", { onMove(0.0, -step, 0.0) }, HIcons.ArrowDeep, "Llevar al fondo", { onMove(0.0, step, 0.0) }, Modifier.weight(1f))
    }
}

@Composable
private fun MovePair(label: String, a: ImageVector, aLabel: String, onA: () -> Unit, b: ImageVector, bLabel: String, onB: () -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(Triple(a, aLabel, onA), Triple(b, bLabel, onB)).forEach { (icon, desc, go) ->
                Box(
                    Modifier.weight(1f).height(52.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable(onClick = go),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, contentDescription = desc, modifier = Modifier.size(22.dp)) }
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Duplicar, reflejar y eliminar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PieceActions(onDuplicate: () -> Unit, onDelete: () -> Unit, onMirror: ((Axis) -> Unit)? = null) {
    FlowRow(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SoftButton("Duplicar", onDuplicate, icon = HIcons.Copy)
        if (onMirror != null) {
            SoftButton("Espejo de lado", { onMirror(Axis.X) }, icon = HIcons.Mirror)
            SoftButton("Espejo al fondo", { onMirror(Axis.Y) }, icon = HIcons.Mirror)
        }
        TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(HIcons.Trash, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Eliminar pieza", color = MaterialTheme.colorScheme.error)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemberEditor(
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
    Column {
        EditorHeader(m.name, "${profile.name}, pesa ${kg(m.weightKg(profile))}", onClose) { LetterBadge(letter, Color(color)) }
        Flexometro("Largo de corte", m.length, 20.0, 6000.0, { onChange(m.copy(length = it)) })
        MovePad(step, { step = it }) { dx, dy, dz -> onChange(m.copy(x = m.x + dx, y = m.y + dy, z = m.z + dz)) }
        GroupLabel("Dirección")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            directions.forEach { (a, label, icon) -> Chip(label, m.axis == a, { onChange(m.copy(axis = a)) }, icon = icon) }
        }
        GroupLabel("Corte de las puntas")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CutChoice("Punta A", m.cutA, Modifier.weight(1f)) { onChange(m.copy(cutA = it)) }
            CutChoice("Punta B", m.cutB, Modifier.weight(1f)) { onChange(m.copy(cutB = it)) }
        }
        ProfilePicker("Perfil", profiles, profile, { onChange(m.copy(profileId = it.id)) }, Modifier.fillMaxWidth().padding(top = 16.dp))
        if (profile.sectionW != profile.sectionH) ToggleRow("Girar el perfil 90°", m.rotated, { onChange(m.copy(rotated = it)) })
        TextInput("Nombre", m.name, { onChange(m.copy(name = it)) }, Modifier.padding(top = 10.dp))
        ToggleRow("Escribir posición exacta", exact, { exact = it }, help = "Desde la esquina izquierda, al frente y en el piso")
        if (exact) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("De lado", m.x, { onChange(m.copy(x = it)) }, Modifier.weight(1f))
                NumberField("Al fondo", m.y, { onChange(m.copy(y = it)) }, Modifier.weight(1f))
                NumberField("Altura", m.z, { onChange(m.copy(z = it)) }, Modifier.weight(1f))
            }
        }
        PieceActions(onDuplicate, onDelete, onMirror)
    }
}

@Composable
private fun CutChoice(label: String, angle: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        Switcher(listOf(90, 45), angle, { if (it == 90) "Recto" else "45°" }, onChange, Modifier.fillMaxWidth(), fill = true)
    }
}

private val panelMaterials = listOf("Madera", "Triplay", "MDF", "Vidrio", "Lámina", "Placa de acero")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PanelEditor(p: Panel, onChange: (Panel) -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    var step by remember { mutableStateOf(10.0) }
    Column {
        EditorHeader(p.name, "${p.material}, pesa ${kg(p.weightKg())}", onClose) {
            LetterBadge("", Color(PlanRenderer.materialColor(p.material) ?: 0xFFD3A76D.toInt()).copy(alpha = 1f), icon = HIcons.Layers)
        }
        Flexometro("Largo", p.sx, 20.0, 3000.0, { onChange(p.copy(sx = it)) })
        Flexometro("Fondo", p.sy, 20.0, 3000.0, { onChange(p.copy(sy = it)) })
        Flexometro("Grosor", p.sz, 1.0, 100.0, { onChange(p.copy(sz = it)) })
        MovePad(step, { step = it }) { dx, dy, dz -> onChange(p.copy(x = p.x + dx, y = p.y + dy, z = p.z + dz)) }
        GroupLabel("Material")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            panelMaterials.forEach { mat -> Chip(mat, p.material == mat, { onChange(p.copy(material = mat)) }) }
        }
        GroupLabel("Cantos con cubrecanto")
        val mask = p.edgeMask()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1 to "Largo 1", 2 to "Largo 2", 4 to "Ancho 1", 8 to "Ancho 2").forEach { (bit, label) ->
                Chip(label, mask and bit != 0, { onChange(p.copy(edges = mask xor bit)) })
            }
        }
        TextInput("Nombre", p.name, { onChange(p.copy(name = it)) }, Modifier.padding(top = 16.dp))
        PieceActions(onDuplicate, onDelete)
    }
}

@Composable
internal fun HardwareEditor(h: Hardware, onChange: (Hardware) -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    var step by remember { mutableStateOf(10.0) }
    Column {
        EditorHeader(h.name, h.type.label, onClose) { LetterBadge("", MaterialTheme.colorScheme.surfaceContainerHighest, icon = HIcons.Wheel) }
        Note(h.type.tip)
        MovePad(step, { step = it }) { dx, dy, dz -> onChange(h.copy(x = h.x + dx, y = h.y + dy, z = h.z + dz)) }
        GroupLabel("Tamaño")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Largo", h.sx, { if (it > 0) onChange(h.copy(sx = it)) }, Modifier.weight(1f))
            NumberField("Fondo", h.sy, { if (it > 0) onChange(h.copy(sy = it)) }, Modifier.weight(1f))
            NumberField("Alto", h.sz, { if (it > 0) onChange(h.copy(sz = it)) }, Modifier.weight(1f))
        }
        Picker("Tipo", HardwareType.values().toList(), h.type, { it.label }, { onChange(h.copy(type = it)) }, Modifier.fillMaxWidth().padding(top = 16.dp))
        TextInput("Nombre", h.name, { onChange(h.copy(name = it)) }, Modifier.padding(top = 12.dp))
        PieceActions(onDuplicate, onDelete)
    }
}

@Composable
internal fun AddHardwareDialog(onDismiss: () -> Unit, onPick: (HardwareType) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar herraje", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Aparece arriba del mueble; luego lo acomodas con las flechas.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                HardwareType.values().forEach { t ->
                    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { onPick(t) }.padding(vertical = 10.dp)) {
                        Text(t.label, style = MaterialTheme.typography.titleSmall)
                        Text(t.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Mientras se coloca una barra: qué tocar y los ajustes de esa barra. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlacementPanel(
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
    Column {
        Text("Colocar ${m.name.lowercase()}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 10.dp))
        Text(
            if (!snapped) "Toca un punto azul del mueble y la barra se pega ahí."
            else "Toca el mismo punto otra vez para cambiarla de lado. Cuando quede bien, fíjala.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftButton("Cancelar", onCancel)
            MainButton("Fijar barra", onPlace, Modifier.weight(1f), icon = HIcons.Check)
        }
        Flexometro("Largo", m.length, 20.0, 6000.0, { onChange(m.copy(length = it)) }, Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            directions.forEach { (a, label, icon) -> Chip(label, m.axis == a, { onChange(m.copy(axis = a)) }, icon = icon) }
        }
        MovePad(step, { step = it }) { dx, dy, dz -> onMove(m.copy(x = m.x + dx, y = m.y + dy, z = m.z + dz)) }
        ProfilePicker("Perfil", profiles, profile, { onChange(m.copy(profileId = it.id)) }, Modifier.fillMaxWidth().padding(top = 16.dp))
    }
}

/** Barra nueva: hacia dónde va, de qué largo y de qué perfil. El lugar se elige después, sobre el dibujo. */
@Composable
internal fun AddBarDialog(profiles: List<Profile>, defaultProfile: Profile, countOf: (Axis) -> Int, onDismiss: () -> Unit, onAdd: (Member) -> Unit) {
    var axis by remember { mutableStateOf(Axis.Z) }
    var length by remember { mutableStateOf(700.0) }
    var profile by remember { mutableStateOf(defaultProfile) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Barra nueva", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                listOf(
                    Triple(Axis.Z, "Vertical", "Pata o poste"),
                    Triple(Axis.X, "A lo largo", "Larguero, de lado a lado"),
                    Triple(Axis.Y, "Al fondo", "Travesaño, del frente hacia atrás"),
                ).forEach { (a, title, detail) ->
                    val on = axis == a
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(MaterialTheme.shapes.small)
                            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                            .selectable(on, role = Role.RadioButton) { axis = a }.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val fg = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        Icon(directions.first { it.first == a }.third, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(title, style = MaterialTheme.typography.titleSmall, color = fg)
                            Text(detail, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.8f))
                        }
                    }
                }
                Flexometro("Largo", length, 50.0, 6000.0, { length = it })
                ProfilePicker("Perfil", profiles, profile, { profile = it }, Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val base = when (axis) {
                    Axis.Z -> "Pata"
                    Axis.X -> "Larguero"
                    Axis.Y -> "Travesaño"
                }
                onAdd(Member(newId("m"), "$base ${countOf(axis) + 1}", profile.id, axis, 0.0, 0.0, 0.0, length))
            }) { Text("Elegir su lugar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
