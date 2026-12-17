package com.rene.herrero.ui

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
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
import com.rene.herrero.model.fmt
import com.rene.herrero.model.hasGrain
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

/**
 * Pestaña "Cortes": la lista para ir tachando en el taller, cómo salen los tableros de la hoja,
 * los herrajes que faltan y el PDF para la herrería.
 */
@Composable
fun CutsTab(store: AppStore, design: Design, onPrices: () -> Unit, onSavePdf: () -> Unit, onToggleCut: (String) -> Unit) {
    val settings = store.settings.value
    val context = LocalContext.current
    val profileOf = { id: String -> store.profile(id) }
    val report = remember(design, settings) {
        CutListCalculator.compute(design, profileOf, { settings.barPrices[it] ?: 0.0 }, settings.panelPrices, settings.stock, settings.kerf)
    }
    val order = remember(report, settings) { OrderBuilder.build(design, report, profileOf, settings.densities) }
    val sheets = remember(design, settings) {
        SheetPacker.plan(design, settings.sheetLength, settings.sheetWidth, settings.saw, settings.grain)
    }
    if (design.members.isEmpty() && design.panels.isEmpty()) {
        EmptyState("Todavía no hay nada que cortar", "Agrega barras o tableros en Plano y aquí sale la lista de cortes.")
        return
    }
    val done = order.rows.count { it.key in design.cutDone }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Edge, end = Edge, top = 4.dp, bottom = 32.dp)) {
        item(key = "cuts_hdr") {
            Column(Modifier.padding(bottom = 6.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$done de ${order.rows.size}", style = MaterialTheme.typography.displaySmall)
                    Text(
                        if (done == order.rows.size) "cortes hechos. ¡Listo para armar!" else "cortes hechos",
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp, bottom = 5.dp),
                    )
                }
                Progress(done, order.rows.size, Modifier.padding(top = 8.dp, bottom = 10.dp))
                Text("Toca una pieza para tacharla cuando la cortes.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        order.rows.forEach { r ->
            item(key = "row_" + r.key) { OrderRowView(r, done = r.key in design.cutDone) { onToggleCut(r.key) } }
        }

        item(key = "pdf") {
            Panel(Modifier.padding(top = 20.dp)) {
                Text("Para la herrería", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Un PDF con el plano, los cortes y la tabla de pedido.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp),
                )
                MetricRow(
                    listOf(
                        "${report.barsToBuy}" to (if (report.barsToBuy == 1) "tubo" else "tubos"),
                        sheets.sumOf { it.sheets.size }.let { "$it" to if (it == 1) "hoja de tablero" else "hojas de tablero" },
                        "${report.joints}" to if (report.joints == 1) "unión a soldar" else "uniones a soldar",
                    ),
                )
                Spacer(Modifier.height(10.dp))
                Stat("Acero", kg(order.steelKg))
                if (order.wood.isNotEmpty()) Stat("Tableros", kg(order.woodKg))
                Stat("Peso total", kg(order.totalKg), strong = true)
                if (report.hasPrices) Stat("Costo estimado del material", money(report.totalCost), strong = true)
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MainButton("Compartir PDF", { sharePlanPdf(context, design, store) }, Modifier.weight(1f), icon = HIcons.Share)
                    SoftButton("Guardar", onSavePdf)
                }
                if (!report.hasPrices) {
                    LinkButton("Poner precios para ver el costo", onPrices, Modifier.padding(top = 6.dp))
                }
            }
        }

        if (sheets.isNotEmpty()) {
            item(key = "sheets_hdr") { SheetSettings(store) }
            sheets.forEach { g ->
                item(key = "sg_${g.material}_${g.thickness}") { SheetGroupView(g, order.tagOfPanel, settings.grain && hasGrain(g.material)) }
            }
        }

        if (report.hardware.isNotEmpty()) {
            item(key = "hw") {
                Column(Modifier.padding(top = 18.dp)) {
                    SectionLabel("Herrajes para comprar")
                    report.hardware.forEach { hl ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(hl.label { Units.len(it) }, style = MaterialTheme.typography.titleSmall)
                                Text(hl.type.tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(hl.buyText, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
        item(key = "foot") {
            LinkButton("Cambiar precios, tamaño de hoja o disco", onPrices, Modifier.padding(top = 10.dp))
        }
    }
}

/** Hoja estándar, grosor de sierra y veta, editables aquí mismo. */
@Composable
private fun SheetSettings(store: AppStore) {
    val s = store.settings.value
    var open by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 22.dp)) {
        SectionLabel("Cómo salen los tableros") { LinkButton(if (open) "Cerrar" else "Ajustar", { open = !open }, icon = if (open) HIcons.Up else HIcons.Down) }
        Text(
            "Hoja de ${Units.num(s.sheetLength)} × ${Units.len(s.sheetWidth)}. La sierra se come ${fmt(s.saw)} mm. " +
                if (s.grain) "En madera y triplay se respeta la veta." else "Las piezas se pueden girar.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (open) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Largo de hoja", s.sheetLength, { v -> if (v > 200) store.updateSettings { it.copy(sheetLength = v) } }, Modifier.weight(1f))
                NumberField("Ancho de hoja", s.sheetWidth, { v -> if (v > 200) store.updateSettings { it.copy(sheetWidth = v) } }, Modifier.weight(1f))
            }
            GruesoDeCorte("Lo que se come la sierra", s.saw, { v -> store.updateSettings { it.copy(saw = v) } }, Modifier.padding(top = 4.dp))
            ToggleRow("Respetar la veta", s.grain, { on -> store.updateSettings { it.copy(grain = on) } }, help = "En madera y triplay, el largo de la pieza va con el de la hoja.")
        }
    }
}

@Composable
private fun SheetGroupView(g: SheetGroup, tagOf: Map<String, String>, grain: Boolean) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${g.material} de ${Units.thick(g.thickness)}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(count(g.sheets.size, "hoja"), style = MaterialTheme.typography.titleLarge)
        }
        g.sheets.forEachIndexed { i, sh ->
            Text(
                (if (g.sheets.size > 1) "Hoja ${i + 1}: " else "") + "sobra ${Math.round(sh.wastePct)} %",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = if (i == 0) 0.dp else 12.dp, bottom = 8.dp),
            )
            SheetDrawing(sh, tagOf, grain)
        }
        if (g.oversize.isNotEmpty()) {
            Note(
                "No caben en una hoja: ${g.oversize.joinToString { it.name + " (" + Units.board(it.length, it.width, it.thickness) + ")" }}. Pídelas a la medida o hazlas en dos partes.",
                Modifier.padding(top = 8.dp), NoteKind.WARNING,
            )
        }
    }
}

/** Dibujo a escala de una hoja con sus piezas numeradas y sus medidas. */
@Composable
fun SheetDrawing(sh: SheetLayout, tagOf: Map<String, String>, grain: Boolean, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    val dark = MaterialTheme.taller.dark
    Canvas(modifier.fillMaxWidth().aspectRatio((sh.width / sh.height).toFloat())) {
        drawIntoCanvas { cv -> drawSheet(cv.nativeCanvas, 0f, 0f, size.width, size.height, sh, tagOf, grain, density, dark = dark) }
    }
}

/** Dibuja la hoja (en pantalla o en PDF). */
fun drawSheet(c: android.graphics.Canvas, left: Float, top: Float, w: Float, h: Float, sh: SheetLayout, tagOf: Map<String, String>, grain: Boolean, unit: Float, dark: Boolean) {
    val k = minOf(w / sh.width.toFloat(), h / sh.height.toFloat())
    val sw = sh.width.toFloat() * k
    val shh = sh.height.toFloat() * k
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * unit }
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt(); textAlign = Paint.Align.CENTER; typeface = PlanRenderer.typeface }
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
        text.textSize = minOf(17f * unit, ph * 0.38f, pw * 0.3f).coerceAtLeast(6f * unit)
        val dims = "${Units.num(p.piece.length)}×${Units.num(p.piece.width)}"
        val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2
        if (text.measureText(dims) * 0.8f < pw - 4 * unit && ph > text.textSize * 2.4f) {
            c.drawText(tag, cx, cy - text.textSize * 0.2f, text)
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

/** Un renglón de la lista de cortes; al tocarlo se tacha. */
@Composable
private fun OrderRowView(r: OrderRow, done: Boolean, onClick: () -> Unit) {
    val deco = if (done) TextDecoration.LineThrough else TextDecoration.None
    val tagColor = if (r.isMetal) Color(TubeColors.of(r.colorIndex)) else Color(sheetColors[(r.tag.toIntOrNull() ?: 0) % sheetColors.size])
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp).clip(MaterialTheme.shapes.small)
            .toggleable(done, role = Role.Checkbox, onValueChange = { onClick() }).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LetterBadge(r.tag, if (done) MaterialTheme.taller.okSoft else tagColor, Modifier.size(42.dp), icon = if (done) HIcons.Check else null)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp).alpha(if (done) 0.6f else 1f)) {
            Text(
                if (r.isMetal) "${r.qty} de ${Units.len(r.length)}" else "${r.qty} de ${Units.board(r.length, r.width, r.thickness)}",
                style = MaterialTheme.typography.titleLarge, textDecoration = deco,
            )
            Text(
                buildString {
                    append(r.material)
                    if (r.isMetal) append(", corte ${r.angles}") else if (r.edges != "—") append(", cubrecanto: ${r.edges}")
                },
                style = MaterialTheme.typography.bodyMedium, textDecoration = deco, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                r.names.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
