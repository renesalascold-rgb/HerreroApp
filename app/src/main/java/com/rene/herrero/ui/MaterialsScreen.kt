package com.rene.herrero.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.data.Settings
import com.rene.herrero.model.Densities
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileType
import com.rene.herrero.model.newId

private val defaultPanelMaterials = listOf("Madera", "Triplay", "MDF", "Vidrio", "Lámina", "Placa de acero")

private enum class MaterialsTab(val label: String) { STEEL("Acero"), BOARDS("Tableros"), CUT("Corte") }

@Composable
fun MaterialsScreen(store: AppStore, initialTab: Int = 0) {
    val settings = store.settings.value
    var tab by rememberSaveable { mutableStateOf(MaterialsTab.values()[initialTab]) }
    var showAdd by remember { mutableStateOf(false) }
    fun update(f: (Settings) -> Settings) = store.updateSettings(f)

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Materiales")
        Switcher(MaterialsTab.values().toList(), tab, { it.label }, { tab = it }, Modifier.fillMaxWidth().padding(horizontal = Edge), fill = true)
        LazyColumn(contentPadding = PaddingValues(start = Edge, end = Edge, top = 14.dp, bottom = 32.dp)) {
            when (tab) {
                MaterialsTab.STEEL -> {
                    item(key = "steel_help") {
                        Text(
                            "Escribe lo que te cobran por un tubo completo de ${meters(settings.stock)} y cada proyecto te dirá cuánto cuesta.",
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val groups = store.allProfiles.groupBy { if (it.custom) null else it.type }
                    (listOf<ProfileType?>(null) + ProfileType.values()).forEach { type ->
                        val list = groups[type].orEmpty()
                        if (list.isNotEmpty()) {
                            item(key = "t_${type?.name ?: "propios"}") { SectionTitle(type?.label ?: "Tus perfiles") }
                            items(list, key = { it.id }) { p ->
                                ProfileRow(
                                    p, price = settings.barPrices[p.id] ?: 0.0,
                                    onPrice = { v -> update { it.copy(barPrices = it.barPrices + (p.id to v)) } },
                                    onDelete = if (p.custom) ({ update { s -> s.copy(customProfiles = s.customProfiles.filterNot { it.id == p.id }) } }) else null,
                                )
                            }
                        }
                    }
                    item(key = "add") { SoftButton("Agregar otro perfil", { showAdd = true }, Modifier.fillMaxWidth().padding(top = 18.dp), icon = HIcons.Plus) }
                }

                MaterialsTab.BOARDS -> {
                    item(key = "boards_help") {
                        Text(
                            "El precio por metro cuadrado sirve para el costo, y la densidad para saber cuánto pesa el mueble.",
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val materials = (defaultPanelMaterials + store.designs.flatMap { d -> d.panels.map { it.material } } + Densities.defaults.keys).distinct()
                    items(materials, key = { "mat_$it" }) { mat ->
                        Column(Modifier.padding(top = 18.dp)) {
                            Text(mat, style = MaterialTheme.typography.titleLarge)
                            Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NumberField(
                                    "Precio por m²", settings.panelPrices[mat] ?: 0.0, { v -> if (v >= 0) update { it.copy(panelPrices = it.panelPrices + (mat to v)) } },
                                    Modifier.weight(1f), suffix = "", prefix = "$", blankZero = true,
                                )
                                NumberField(
                                    "Densidad", Densities.of(mat, settings.densities), { v -> if (v > 0) update { it.copy(densities = it.densities + (mat to v)) } },
                                    Modifier.weight(1f), suffix = "kg/m³",
                                )
                            }
                        }
                    }
                }

                MaterialsTab.CUT -> {
                    item(key = "cut_bar") {
                        SectionLabel("Tubos")
                        Flexometro("Largo del tubo", settings.stock, 1000.0, 12000.0, { v -> update { it.copy(stock = v) } }, help = "En México casi siempre se venden de 6 m.")
                        Flexometro("Lo que se come el disco", settings.kerf, 0.0, 10.0, { v -> update { it.copy(kerf = v) } }, help = "Un disco de corte delgado se lleva de 1 a 3 mm en cada corte.")
                        SectionTitle("Hojas de tablero")
                        Flexometro("Largo de la hoja", settings.sheetLength, 500.0, 3700.0, { v -> update { it.copy(sheetLength = v) } })
                        Flexometro("Ancho de la hoja", settings.sheetWidth, 500.0, 2500.0, { v -> update { it.copy(sheetWidth = v) } }, help = "La hoja estándar mide 122 × 244 cm.")
                        Flexometro("Lo que se come la sierra", settings.saw, 0.0, 10.0, { v -> update { it.copy(saw = v) } })
                        ToggleRow("Respetar la veta", settings.grain, { on -> update { it.copy(grain = on) } }, help = "El largo de cada pieza va con el largo de la hoja.")
                    }
                }
            }
        }
    }

    if (showAdd) AddProfileDialog(onDismiss = { showAdd = false }) { p ->
        update { it.copy(customProfiles = it.customProfiles + p) }
        showAdd = false
    }
}

@Composable
private fun ProfileRow(p: Profile, price: Double, onPrice: (Double) -> Unit, onDelete: (() -> Unit)?) {
    Row(Modifier.padding(vertical = 5.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SectionIcon(p, size = 36.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(p.name, style = MaterialTheme.typography.titleSmall)
            Text(
                "${profileDesc(p)}, ${String.format(java.util.Locale.US, "%.2f", p.kgPerM)} kg por metro",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NumberField("", price, { if (it >= 0) onPrice(it) }, Modifier.width(116.dp), suffix = "", prefix = "$", blankZero = true, placeholder = "Precio")
        if (onDelete != null) IconButton(onClick = onDelete) { Icon(HIcons.Trash, contentDescription = "Eliminar ${p.name}", modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun AddProfileDialog(onDismiss: () -> Unit, onAdd: (Profile) -> Unit) {
    var type by remember { mutableStateOf(ProfileType.PTR_CUADRADO) }
    var name by remember { mutableStateOf("") }
    var a by remember { mutableStateOf(25.4) }
    var b by remember { mutableStateOf(25.4) }
    var t by remember { mutableStateOf(1.9) }
    val solid = type == ProfileType.CUADRADO_SOLIDO || type == ProfileType.REDONDO_SOLIDO
    val made = Profile(id = "nuevo", type = type, name = name.ifBlank { type.label }, a = a, b = if (type.usesB) b else a, t = if (solid) 0.0 else t, custom = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Otro perfil", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Picker("Tipo", ProfileType.values().toList(), type, { it.label }, { type = it }, Modifier.fillMaxWidth())
                TextInput("Nombre, por ejemplo PTR 1\" cal 16", name, { name = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    NumberField(if (type == ProfileType.TUBO_REDONDO || type == ProfileType.REDONDO_SOLIDO) "Diámetro" else "Ancho", a, { a = it }, Modifier.weight(1f))
                    if (type.usesB) NumberField("Alto", b, { b = it }, Modifier.weight(1f))
                    SectionIcon(made, size = 48.dp)
                }
                if (!solid) NumberField(if (type == ProfileType.SOLERA) "Espesor" else "Pared", t, { t = it }, Modifier.fillMaxWidth())
                Text(
                    "1\" son 25.4 mm. Cal 18 = 1.2 mm, cal 16 = 1.5 mm, cal 14 = 1.9 mm, cal 11 = 3.0 mm.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(made.copy(id = newId("c"))) }, enabled = a > 0 && (solid || t > 0)) { Text("Agregar perfil") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
