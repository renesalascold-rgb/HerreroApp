@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.rene.herrero.ui

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.rene.herrero.data.AppStore
import com.rene.herrero.export.PdfExporter
import com.rene.herrero.model.CutListCalculator
import com.rene.herrero.model.Design
import com.rene.herrero.model.OrderBuilder
import com.rene.herrero.model.OrderRow
import com.rene.herrero.model.SheetGroup
import com.rene.herrero.model.SheetLayout
import com.rene.herrero.model.SheetPacker
import java.io.File

/** Colores suaves para distinguir tableros en las hojas. */
val sheetColors = listOf(
    0xFFE6C79C.toInt(), 0xFFCFE3B8.toInt(), 0xFFBFD7EA.toInt(), 0xFFF0C4C4.toInt(),
    0xFFE3D2F0.toInt(), 0xFFF2E3A6.toInt(), 0xFFC4E8E2.toInt(), 0xFFF4D0B5.toInt(),
)

/** Guarda el plano en PDF dentro del caché y abre el menú de compartir (WhatsApp, correo…). */
fun sharePlanPdf(context: Context, design: Design, store: AppStore) {
    runCatching {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val safe = design.name.replace(Regex("[^A-Za-z0-9áéíóúñÁÉÍÓÚÑ _-]"), "").ifBlank { "Plano" }
        val f = File(dir, "$safe - plano de cortes.pdf")
        f.outputStream().use { PdfExporter.write(it, design, store) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", f)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "Plano de cortes: ${design.name} (HerreroApp)")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Compartir plano").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { Toast.makeText(context, "No se pudo compartir: ${it.message}", Toast.LENGTH_LONG).show() }
}

@Composable
fun CutsTab(store: AppStore, design: Design, onPrices: () -> Unit, onSavePdf: () -> Unit, onToggleCut: (String) -> Unit) {
    val settings = store.settings.value
    val context = LocalContext.current
    val workshop = settings.workshop
    val profileOf = { id: String -> store.profile(id) }
    val report = remember(design, settings) {
        CutListCalculator.compute(design, profileOf, { settings.barPrices[it] ?: 0.0 }, settings.panelPrices, settings.stock, settings.kerf)
    }
    val order = remember(report, settings) { OrderBuilder.build(design, report, profileOf, settings.densities) }
    val sheets = remember(design, settings) {
        SheetPacker.plan(design, settings.sheetLength, settings.sheetWidth, settings.saw, settings.grain)
    }
    if (design.members.isEmpty() && design.panels.isEmpty()) {
        Text("Agrega barras o tableros en el plano para ver el plano de cortes.", Modifier.padding(24.dp))
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "summary") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(14.dp).fillMaxWidth()) {
                    Text("Plano de cortes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Stat("Peso total del mueble", kg(order.totalKg), bold = true)
                    Stat("Acero", kg(order.steelKg))
                    if (order.wood.isNotEmpty()) Stat("Tableros", kg(order.woodKg))
                    Stat("Tubos a comprar", "${report.barsToBuy} de ${Units.len(settings.stock)}")
                    sheets.forEach { g -> Stat("${g.material} ${Units.len(g.thickness)}", "${g.sheets.size} hoja${if (g.sheets.size == 1) "" else "s"}") }
                    Stat("Uniones a soldar", "${report.joints}")
                    if (report.hasPrices) Stat("Costo estimado de material", money(report.totalCost), bold = true)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { sharePlanPdf(context, design, store) }, modifier = Modifier.weight(1f)) { Text("Compartir") }
                        OutlinedButton(onClick = onSavePdf, modifier = Modifier.weight(1f)) { Text("Guardar PDF") }
                    }
                    Text(
                        "Compartir abre WhatsApp, correo o Drive con el PDF del plano y la tabla de pedido.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        if (sheets.isNotEmpty()) {
            item(key = "sheets_hdr") { SheetSettings(store) }
            sheets.forEach { g ->
                item(key = "sg_${g.material}_${g.thickness}") { SheetGroupCard(g, order.tagOfPanel, settings.grain) }
            }
        }

        if (report.profiles.isNotEmpty()) {
            item(key = "bars_hdr") {
                Text("Barras de metal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            }
            report.profiles.forEach { pr ->
                item(key = "bars_" + pr.profile.id) {
                    val density = LocalDensity.current.density
                    val cuts = remember(design) { design.members.associate { it.id to (it.cutA to it.cutB) } }
                    Card {
                        Column(Modifier.padding(12.dp).fillMaxWidth()) {
                            Text(pr.profile.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${pr.barsToBuy} tubo${if (pr.barsToBuy == 1) "" else "s"} de ${Units.len(pr.stock)} · ${kg(pr.weightKg)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            pr.bars.forEachIndexed { i, bar ->
                                Text("Tubo ${i + 1} · sobra ${Units.len(bar.leftover)}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                                Canvas(Modifier.fillMaxWidth().height(46.dp)) {
                                    drawIntoCanvas { c ->
                                        TubeRenderer.drawTube(
                                            c.nativeCanvas, 0f, 0f, size.width, size.height, pr.profile, bar,
                                            colorOf = { id -> TubeColors.of(report.groupOf[id]?.colorIndex ?: 0) },
                                            labelOf = { id -> report.groupOf[id]?.label ?: "" },
                                            cutsOf = { id -> cuts[id] ?: (90 to 90) },
                                            selectedId = null,
                                            st = TubeStyle.screen(density),
                                        )
                                    }
                                }
                            }
                            if (pr.oversize.isNotEmpty()) {
                                Text(
                                    "⚠ Piezas más largas que un tubo (${pr.oversize.joinToString { Units.len(it) }}): hay que empalmar.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "order_hdr") {
            Column(Modifier.padding(top = 6.dp)) {
                Text("Tabla de pedido", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (workshop) "Toca una pieza cuando ya esté cortada para tacharla."
                    else "Enséñala en la herrería o la maderería. Toca una pieza para tacharla cuando la cortes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        order.rows.forEach { r ->
            item(key = "row_" + r.key) {
                OrderRowView(r, done = r.key in design.cutDone, big = workshop) { onToggleCut(r.key) }
            }
        }
        item(key = "order_total") {
            Text(
                "Cortadas: ${order.rows.count { it.key in design.cutDone }} de ${order.rows.size} · Peso total ${kg(order.totalKg)}",
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }

        if (report.hardware.isNotEmpty()) {
            item(key = "hw") {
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
        item(key = "foot") {
            Column {
                OutlinedButton(onClick = onPrices) { Text("Precios, largo de tubo, disco y densidades") }
                Text(
                    "Las medidas del plano, del 3D y del PDF salen del mismo diseño. El acomodo en hojas y tubos es una sugerencia para desperdiciar menos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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

/** Hoja estándar, grosor de sierra y veta, editables aquí mismo. */
@Composable
private fun SheetSettings(store: AppStore) {
    val s = store.settings.value
    var open by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Hojas de tablero", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Hoja de ${Units.num(s.sheetLength)} × ${Units.len(s.sheetWidth)} · sierra ${Units.len(s.saw)} · " +
                        if (s.grain) "respetando veta" else "sin veta",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { open = !open }) { Text(if (open) "Listo" else "Ajustar") }
        }
        if (open) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NumberField("Largo de hoja", s.sheetLength, { v -> if (v > 200) store.updateSettings { it.copy(sheetLength = v) } }, Modifier.weight(1f))
                NumberField("Ancho de hoja", s.sheetWidth, { v -> if (v > 200) store.updateSettings { it.copy(sheetWidth = v) } }, Modifier.weight(1f))
            }
            NumberField("Grosor de sierra", s.saw, { v -> if (v in 0.0..10.0) store.updateSettings { it.copy(saw = v) } }, Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Respetar la veta")
                    Text("Las piezas no se giran: su largo va con el largo de la hoja.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = s.grain, onCheckedChange = { on -> store.updateSettings { it.copy(grain = on) } })
            }
        }
    }
}

@Composable
private fun SheetGroupCard(g: SheetGroup, tagOf: Map<String, String>, grain: Boolean) {
    Card {
        Column(Modifier.padding(12.dp).fillMaxWidth()) {
            Text("${g.material} de ${Units.len(g.thickness)}", fontWeight = FontWeight.SemiBold)
            Text(
                "${g.sheets.size} hoja${if (g.sheets.size == 1) "" else "s"} · desperdicio ${Math.round(g.wastePct)} %",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            g.sheets.forEachIndexed { i, sh ->
                Text("Hoja ${i + 1} · desperdicio ${Math.round(sh.wastePct)} %", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                SheetDrawing(sh, tagOf, grain)
            }
            if (g.oversize.isNotEmpty()) {
                Text(
                    "⚠ No caben en una hoja: ${g.oversize.joinToString { it.name + " (" + Units.dims(it.length, it.width, it.thickness) + ")" }}. Pídelas a la medida o en dos partes.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** Dibujo a escala de una hoja con sus piezas numeradas y sus medidas. */
@Composable
fun SheetDrawing(sh: SheetLayout, tagOf: Map<String, String>, grain: Boolean, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    Canvas(modifier.fillMaxWidth().aspectRatio((sh.width / sh.height).toFloat())) {
        drawIntoCanvas { cv -> drawSheet(cv.nativeCanvas, 0f, 0f, size.width, size.height, sh, tagOf, grain, density, dark = true) }
    }
}

/** Dibuja la hoja (en pantalla o en PDF). */
fun drawSheet(c: android.graphics.Canvas, left: Float, top: Float, w: Float, h: Float, sh: SheetLayout, tagOf: Map<String, String>, grain: Boolean, unit: Float, dark: Boolean) {
    val k = minOf(w / sh.width.toFloat(), h / sh.height.toFloat())
    val sw = sh.width.toFloat() * k
    val shh = sh.height.toFloat() * k
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * unit }
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt(); textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    fill.color = if (dark) 0xFF3A3A3A.toInt() else 0xFFEDEDED.toInt()
    c.drawRect(left, top, left + sw, top + shh, fill)
    // Lo que sobra se ve rayado
    c.save()
    c.clipRect(left, top, left + sw, top + shh)
    stroke.color = if (dark) 0xFF555555.toInt() else 0xFFBBBBBB.toInt()
    var hx = left - shh
    while (hx < left + sw) {
        c.drawLine(hx, top + shh, hx + shh, top, stroke)
        hx += 10f * unit
    }
    if (grain) {
        stroke.color = if (dark) 0x33FFFFFF else 0x22000000
        var gy = top + 6f * unit
        while (gy < top + shh) {
            c.drawLine(left, gy, left + sw, gy, stroke)
            gy += 7f * unit
        }
    }
    c.restore()
    sh.placed.forEachIndexed { i, p ->
        val x0 = left + p.x.toFloat() * k; val y0 = top + p.y.toFloat() * k
        val x1 = x0 + p.w.toFloat() * k; val y1 = y0 + p.h.toFloat() * k
        val tag = tagOf[p.piece.id] ?: "${i + 1}"
        fill.color = sheetColors[(tag.toIntOrNull() ?: i) % sheetColors.size]
        c.drawRect(x0, y0, x1, y1, fill)
        stroke.color = 0xFF222222.toInt()
        c.drawRect(x0, y0, x1, y1, stroke)
        val pw = x1 - x0; val ph = y1 - y0
        text.textSize = minOf(13f * unit, ph * 0.38f, pw * 0.3f).coerceAtLeast(6f * unit)
        text.isFakeBoldText = true
        val dims = "${Units.num(p.piece.length)}×${Units.num(p.piece.width)}"
        val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2
        if (text.measureText(dims) * 0.8f < pw - 4 * unit && ph > text.textSize * 2.4f) {
            c.drawText(tag, cx, cy - text.textSize * 0.2f, text)
            text.isFakeBoldText = false
            text.textSize *= 0.8f
            c.drawText(dims, cx, cy + text.textSize * 1.1f, text)
        } else {
            c.drawText(tag, cx, cy + text.textSize * 0.35f, text)
        }
    }
    stroke.color = if (dark) 0xFFBBBBBB.toInt() else 0xFF333333.toInt()
    stroke.strokeWidth = 1.5f * unit
    c.drawRect(left, top, left + sw, top + shh, stroke)
}

@Composable
private fun OrderRowView(r: OrderRow, done: Boolean, big: Boolean, onClick: () -> Unit) {
    val deco = if (done) TextDecoration.LineThrough else TextDecoration.None
    val alpha = if (done) 0.45f else 1f
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (big) 72.dp else 52.dp).clip(RoundedCornerShape(12.dp))
            .background(if (done) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tagColor = if (r.isMetal) Color(TubeColors.of(r.colorIndex)) else Color(sheetColors[(r.tag.toIntOrNull() ?: 0) % sheetColors.size])
        Box(
            Modifier.size(if (big) 44.dp else 32.dp).clip(RoundedCornerShape(8.dp)).background(tagColor.copy(alpha = alpha)),
            contentAlignment = Alignment.Center,
        ) { Text(if (done) "✓" else r.tag, color = Color(0xFF111111), fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (r.isMetal) "${r.qty} × ${Units.len(r.length)}" else "${r.qty} × ${Units.dims(r.length, r.width, r.thickness)}",
                fontWeight = FontWeight.SemiBold, textDecoration = deco,
                style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            )
            Text(
                buildString {
                    append(r.material)
                    if (r.isMetal) append(" · corte ${r.angles}") else if (r.edges != "—") append(" · canto: ${r.edges}")
                    append(" · ${kg(r.unitKg)} c/u")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = deco,
            )
            Text(
                r.names.joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
