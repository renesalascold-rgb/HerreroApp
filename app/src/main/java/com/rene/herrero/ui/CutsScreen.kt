@file:OptIn(ExperimentalMaterial3Api::class)

package com.rene.herrero.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.BarLayout
import com.rene.herrero.model.CutListCalculator
import com.rene.herrero.model.Design
import com.rene.herrero.model.ProfileReport
import com.rene.herrero.model.fmt

@Composable
fun CutsTab(store: AppStore, design: Design, onPrices: () -> Unit) {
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
    if (design.members.isEmpty() && design.panels.isEmpty()) {
        Text("Agrega barras en el plano para ver la lista de cortes.", Modifier.padding(24.dp))
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(14.dp).fillMaxWidth()) {
                    Text("Resumen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    val bars = report.profiles.sumOf { it.barsToBuy }
                    Stat("Tramos a comprar", "$bars de ${meters(settings.stock)}")
                    Stat("Acero en piezas", "${meters(report.profiles.sumOf { it.totalLength })} · ${kg(report.totalWeightKg)}")
                    Stat("Cortes", "${report.cuts} (disco de ${Units.len(settings.kerf)})")
                    Stat("Uniones a soldar", "${report.joints}")
                    Stat("Cordón aproximado", "${Units.len(report.weldLengthMm)} si soldaras todo el perímetro")
                    if (report.panels.isNotEmpty()) {
                        report.panelAreaByMaterial.forEach { (mat, area) ->
                            Stat(mat, String.format(java.util.Locale.US, "%.2f m²", area))
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    if (report.hasPrices) {
                        Stat("Costo estimado de material", money(report.totalCost), bold = true)
                        Text(
                            "Con los precios que capturaste en Materiales. No incluye consumibles ni pintura.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        Text(
                            "Captura el precio por tramo de tus perfiles para calcular el costo.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = onPrices) { Text("Precios, largo de tramo y disco") }
                }
            }
        }
        items(report.profiles, key = { it.profile.id }) { pr -> ProfileCard(pr) }
        if (report.panels.isNotEmpty()) {
            item {
                Card {
                    Column(Modifier.padding(14.dp).fillMaxWidth()) {
                        Text("Tableros", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        report.panels.forEach { pl ->
                            val d = pl.dims
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(pl.panel.name, fontWeight = FontWeight.Medium)
                                    Text(pl.panel.material, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(Units.dims(d[0], d[1], d[2]))
                            }
                        }
                    }
                }
            }
        }
        if (report.hardware.isNotEmpty()) {
            item {
                Card {
                    Column(Modifier.padding(14.dp).fillMaxWidth()) {
                        Text("Herrajes para comprar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        report.hardware.forEach { hl ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                                Box(Modifier.padding(top = 3.dp, end = 10.dp).size(14.dp).clip(RoundedCornerShape(4.dp)).background(Color(hl.type.color.toInt())))
                                Column(Modifier.weight(1f)) {
                                    Text(hl.label { Units.len(it) }, fontWeight = FontWeight.Medium)
                                    Text(hl.type.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(hl.buyText, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
        item {
            Text(
                "La lista usa el largo de cada barra tal como está en el plano. Revisa que las uniones a tope o a 45° " +
                    "coincidan con cómo vas a armar. El acomodo en tramos es una sugerencia para desperdiciar menos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold)
    }
}

@Composable
private fun ProfileCard(pr: ProfileReport) {
    Card {
        Column(Modifier.padding(14.dp).fillMaxWidth()) {
            Text(pr.profile.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "${profileDesc(pr.profile)} · ${String.format(java.util.Locale.US, "%.2f", pr.profile.kgPerM)} kg/m",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Comprar ${pr.barsToBuy} tramo${if (pr.barsToBuy == 1) "" else "s"} · ${pr.pieceCount} piezas · ${meters(pr.totalLength)} · ${kg(pr.weightKg)}",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
            if (pr.pricePerBar > 0) Text("≈ ${money(pr.cost)}", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("", Modifier.width(34.dp))
                Text("Cant.", Modifier.width(48.dp), style = MaterialTheme.typography.labelMedium)
                Text("Largo", Modifier.width(76.dp), style = MaterialTheme.typography.labelMedium)
                Text("Corte", Modifier.width(70.dp), style = MaterialTheme.typography.labelMedium)
                Text("Piezas", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            pr.groups.forEach { g ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.padding(end = 8.dp).size(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(TubeColors.of(g.colorIndex))),
                        contentAlignment = Alignment.Center,
                    ) { Text(g.label, color = Color(0xFF111111), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge) }
                    Text("${g.qty} ×", Modifier.width(48.dp), fontWeight = FontWeight.Bold)
                    Text(Units.len(g.length), Modifier.width(76.dp), fontWeight = FontWeight.SemiBold)
                    Text(g.anglesLabel, Modifier.width(70.dp))
                    Text(
                        g.names.distinct().joinToString(", "),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (pr.oversize.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "⚠ ${pr.oversize.size} pieza(s) miden más que un tramo (${pr.oversize.joinToString { Units.len(it) }}): " +
                        "habrá que empalmar con soldadura o conseguir tramo más largo.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Mira cómo cortar cada tubo, dibujado pieza por pieza, en la pestaña Tubos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

