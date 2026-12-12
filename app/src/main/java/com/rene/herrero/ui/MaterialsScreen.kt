@file:OptIn(ExperimentalMaterial3Api::class)

package com.rene.herrero.ui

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileType
import com.rene.herrero.model.newId

private val defaultPanelMaterials = listOf("Madera", "Triplay", "MDF", "Vidrio", "Lámina", "Placa de acero")

@Composable
fun MaterialsScreen(store: AppStore) {
    val settings = store.settings.value
    var showAdd by remember { mutableStateOf(false) }
    val materials = (defaultPanelMaterials + store.designs.flatMap { d -> d.panels.map { it.material } }).distinct()

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Materiales") }, windowInsets = WindowInsets(0.dp))
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                SectionTitle("Corte")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        "Largo del tramo", settings.stock,
                        { v -> if (v >= 500) store.updateSettings { it.copy(stock = v) } },
                        Modifier.weight(1f),
                    )
                    NumberField(
                        "Grosor del disco", settings.kerf,
                        { v -> if (v in 0.0..10.0) store.updateSettings { it.copy(kerf = v) } },
                        Modifier.weight(1f),
                    )
                }
                Text(
                    "Los tramos comerciales suelen medir 6 m (6000 mm). Un disco de corte delgado se come 1–3 mm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                SectionTitle("Perfiles y precio por tramo")
                Text(
                    "Captura lo que te cobran en tu acero o herrería por tramo completo. Así la lista de cortes calcula el costo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(store.allProfiles, key = { it.id }) { p ->
                ProfileRow(
                    p,
                    price = settings.barPrices[p.id] ?: 0.0,
                    onPrice = { v -> store.updateSettings { it.copy(barPrices = it.barPrices + (p.id to v)) } },
                    onDelete = if (p.custom) {
                        { store.updateSettings { s -> s.copy(customProfiles = s.customProfiles.filterNot { it.id == p.id }) } }
                    } else null,
                )
            }
            item {
                OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Agregar perfil propio")
                }
            }
            item {
                SectionTitle("Densidad de tableros (para el peso)")
                Text(
                    "kg por metro cúbico. Pino ~500, triplay ~550, MDF ~750. El acero se calcula a 7850 kg/m³ (7.85 g/cm³).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(com.rene.herrero.model.Densities.defaults.keys.toList(), key = { "dens_$it" }) { mat ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(mat, Modifier.weight(1f))
                    NumberField(
                        "kg/m³", com.rene.herrero.model.Densities.of(mat, settings.densities),
                        { v -> if (v > 0) store.updateSettings { it.copy(densities = it.densities + (mat to v)) } },
                        Modifier.width(160.dp), suffix = "kg/m³",
                    )
                }
            }
            item {
                SectionTitle("Tableros: precio por m²")
            }
            items(materials, key = { "mat_$it" }) { mat ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(mat, Modifier.weight(1f))
                    NumberField(
                        "Precio m²", settings.panelPrices[mat] ?: 0.0,
                        { v -> store.updateSettings { it.copy(panelPrices = it.panelPrices + (mat to v)) } },
                        Modifier.width(160.dp), suffix = "$",
                    )
                }
            }
        }
    }

    if (showAdd) AddProfileDialog(onDismiss = { showAdd = false }) { p ->
        store.updateSettings { it.copy(customProfiles = it.customProfiles + p) }
        showAdd = false
    }
}

@Composable
private fun ProfileRow(p: Profile, price: Double, onPrice: (Double) -> Unit, onDelete: (() -> Unit)?) {
    Card {
        Row(Modifier.padding(10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.name, fontWeight = FontWeight.Medium)
                Text(
                    "${profileDesc(p)} · ${String.format(java.util.Locale.US, "%.2f", p.kgPerM)} kg/m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NumberField("Tramo", price, { if (it >= 0) onPrice(it) }, Modifier.width(120.dp), suffix = "$")
            if (onDelete != null) {
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Eliminar perfil") }
            }
        }
    }
}

@Composable
private fun AddProfileDialog(onDismiss: () -> Unit, onAdd: (Profile) -> Unit) {
    var type by remember { mutableStateOf(ProfileType.PTR_CUADRADO) }
    var name by remember { mutableStateOf("") }
    var a by remember { mutableStateOf(25.4) }
    var b by remember { mutableStateOf(25.4) }
    var t by remember { mutableStateOf(1.9) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Perfil propio") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Picker("Tipo", ProfileType.values().toList(), type, { it.label }, { type = it }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text("Nombre (ej. PTR 1\" cal 16)") }, modifier = Modifier.fillMaxWidth(),
                )
                NumberField(if (type == ProfileType.TUBO_REDONDO || type == ProfileType.REDONDO_SOLIDO) "Diámetro" else "Ancho", a, { a = it }, Modifier.fillMaxWidth())
                if (type.usesB) NumberField("Alto", b, { b = it }, Modifier.fillMaxWidth())
                if (type != ProfileType.CUADRADO_SOLIDO && type != ProfileType.REDONDO_SOLIDO) {
                    NumberField(if (type == ProfileType.SOLERA) "Espesor" else "Pared", t, { t = it }, Modifier.fillMaxWidth())
                }
                Text(
                    "1\" = 25.4 mm · cal 18 = 1.2 mm · cal 16 = 1.5 mm · cal 14 = 1.9 mm · cal 11 = 3.0 mm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (a > 0) {
                    onAdd(
                        Profile(
                            id = newId("c"),
                            type = type,
                            name = name.ifBlank { type.label },
                            a = a,
                            b = if (type.usesB) b else a,
                            t = if (type == ProfileType.CUADRADO_SOLIDO || type == ProfileType.REDONDO_SOLIDO) 0.0 else t,
                            custom = true,
                        )
                    )
                }
            }) { Text("Agregar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
