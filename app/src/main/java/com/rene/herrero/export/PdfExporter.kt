package com.rene.herrero.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.CutListCalculator
import com.rene.herrero.model.OrderBuilder
import com.rene.herrero.model.SheetPacker
import com.rene.herrero.model.Design
import com.rene.herrero.model.fmt
import com.rene.herrero.ui.Camera
import com.rene.herrero.ui.PlanRenderer
import com.rene.herrero.ui.PlanStyle
import com.rene.herrero.ui.PlanView
import com.rene.herrero.ui.TubeColors
import com.rene.herrero.ui.TubeRenderer
import com.rene.herrero.ui.TubeStyle
import com.rene.herrero.ui.Units
import com.rene.herrero.ui.profileDesc
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exporta el plano a PDF tamaño carta horizontal:
 *  1) Vista 3D con medidas generales
 *  2) Frente, lateral y planta con cotas
 *  3+) Lista de cortes, acomodo en tramos, tableros y notas
 */
object PdfExporter {
    private const val W = 792f   // 11 in × 72
    private const val H = 612f   // 8.5 in × 72
    private const val M = 36f

    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f; isFakeBoldText = true; color = 0xFF111111.toInt() }
    private val h2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; isFakeBoldText = true; color = 0xFF111111.toInt() }
    private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9.5f; color = 0xFF222222.toInt() }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8f; color = 0xFF555555.toInt() }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = 0xFF333333.toInt() }
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    fun export(context: Context, uri: Uri, design: Design, store: AppStore) {
        context.contentResolver.openOutputStream(uri)?.use { write(it, design, store) }
            ?: error("No se pudo abrir el archivo para escribir")
    }

    /** Escribe el PDF completo: 3D, vistas con cotas, cortes de metal, hojas de tablero y tabla de pedido. */
    fun write(out: java.io.OutputStream, design: Design, store: AppStore) {
        val profileOf = { id: String -> store.profile(id) }
        val settings = store.settings.value
        val report = CutListCalculator.compute(
            design, profileOf, { settings.barPrices[it] ?: 0.0 }, settings.panelPrices, settings.stock, settings.kerf,
        )
        val style = PlanStyle.print(0.75f)
        val date = SimpleDateFormat("d 'de' MMMM yyyy", Locale("es", "MX")).format(Date())
        val doc = PdfDocument()
        var pageNo = 0
        fun newPage(): PdfDocument.Page {
            pageNo++
            return doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), pageNo).create())
        }
        fun header(c: Canvas, subtitle: String) {
            c.drawText(design.name, M, M + 6f, title)
            c.drawText(subtitle, M, M + 22f, body)
            val right = "HerreroApp · $date · hoja $pageNo · medidas en ${Units.unit.suffix}"
            c.drawText(right, W - M - small.measureText(right), M + 6f, small)
            c.drawLine(M, M + 30f, W - M, M + 30f, line)
        }

        try {
            // ---- Hoja 1: 3D
            run {
                val page = newPage()
                val c = page.canvas
                val b = design.bounds(profileOf)
                header(c, if (b != null) "Vista general · ${Units.dims(b.sx, b.sy, b.sz)} (largo × fondo × alto)" else "Vista general")
                PlanRenderer.draw(c, M, M + 40f, W - 2 * M, H - 2 * M - 40f, design, profileOf, PlanView.ISO, Camera(), null, style)
                doc.finishPage(page)
            }
            // ---- Hoja 2: vistas con cotas
            run {
                val page = newPage()
                val c = page.canvas
                header(c, "Vistas con cotas")
                val top = M + 44f
                val colW = (W - 2 * M - 20f) / 2
                val rowH = (H - top - M - 20f) / 2
                val views = listOf(
                    Triple(PlanView.FRONT, M, top),
                    Triple(PlanView.SIDE, M + colW + 20f, top),
                    Triple(PlanView.TOP, M, top + rowH + 20f),
                )
                for ((v, x, y) in views) {
                    c.drawText(v.label.uppercase(), x, y, h2)
                    c.drawRect(x, y + 6f, x + colW, y + rowH, line)
                    PlanRenderer.draw(c, x + 2f, y + 8f, colW - 4f, rowH - 10f, design, profileOf, v, Camera(), null, style)
                }
                // Isométrico pequeño en el cuarto cuadro
                val x = M + colW + 20f
                val y = top + rowH + 20f
                c.drawText("3D", x, y, h2)
                c.drawRect(x, y + 6f, x + colW, y + rowH, line)
                PlanRenderer.draw(c, x + 2f, y + 8f, colW - 4f, rowH - 10f, design, profileOf, PlanView.ISO, Camera(), null, style, showDims = false)
                doc.finishPage(page)
            }
            // ---- Hojas de cortes
            var page = newPage()
            var c = page.canvas
            header(c, "Lista de cortes · tramo de ${Units.len(settings.stock)} · disco de ${Units.len(settings.kerf)}")
            var y = M + 50f
            fun ensure(space: Float) {
                if (y + space > H - M) {
                    doc.finishPage(page)
                    page = newPage()
                    c = page.canvas
                    header(c, "Lista de cortes (continuación)")
                    y = M + 50f
                }
            }
            val totalBars = report.profiles.sumOf { it.barsToBuy }
            c.drawText(
                "Comprar: $totalBars tramos · acero ${String.format(Locale.US, "%.1f", report.totalWeightKg)} kg · " +
                    "${report.cuts} cortes · ${report.joints} uniones · cordón aprox. ${Units.len(report.weldLengthMm)}",
                M, y, body,
            )
            y += 14f
            if (report.hasPrices) {
                c.drawText("Costo estimado de material: $" + String.format(Locale.US, "%,.2f", report.totalCost), M, y, body)
                y += 14f
            }
            y += 6f
            for (pr in report.profiles) {
                ensure(60f)
                c.drawText("${pr.profile.name}  (${profileDesc(pr.profile)})", M, y, h2)
                y += 14f
                c.drawText(
                    "Comprar ${pr.barsToBuy} tramo(s) · ${pr.pieceCount} piezas · ${String.format(Locale.US, "%.2f", pr.totalLength / 1000)} m · " +
                        "${String.format(Locale.US, "%.1f", pr.weightKg)} kg",
                    M, y, body,
                )
                y += 14f
                c.drawText("CANT.", M + 22f, y, small); c.drawText("LARGO", M + 70f, y, small)
                c.drawText("CORTE", M + 135f, y, small); c.drawText("PIEZAS", M + 200f, y, small)
                y += 4f
                c.drawLine(M, y, W - M, y, line)
                y += 11f
                for (g in pr.groups) {
                    ensure(14f)
                    fillP.color = TubeColors.of(g.colorIndex)
                    c.drawRect(M, y - 9f, M + 16f, y + 3f, fillP)
                    c.drawText(g.label, M + 8f - h2.measureText(g.label) / 2 * 0.75f, y, body)
                    c.drawText("${g.qty} ×", M + 22f, y, body)
                    c.drawText(Units.len(g.length), M + 70f, y, body)
                    c.drawText(g.anglesLabel, M + 135f, y, body)
                    var names = g.names.distinct().joinToString(", ")
                    val maxW = W - M - (M + 200f)
                    while (names.length > 3 && body.measureText(names) > maxW) names = names.dropLast(4) + "…"
                    c.drawText(names, M + 200f, y, body)
                    y += 13f
                }
                y += 4f
                // Tubos dibujados con cada pieza
                val cuts = design.members.associate { it.id to (it.cutA to it.cutB) }
                val tst = TubeStyle.print(0.75f)
                pr.bars.forEachIndexed { i, bar ->
                    ensure(34f)
                    c.drawText("Tubo ${i + 1}", M, y + 16f, small)
                    TubeRenderer.drawTube(
                        c, M + 50f, y, W - 2 * M - 50f, 30f, pr.profile, bar,
                        colorOf = { id -> TubeColors.of(report.groupOf[id]?.colorIndex ?: 0) },
                        labelOf = { id -> report.groupOf[id]?.label ?: "" },
                        cutsOf = { id -> cuts[id] ?: (90 to 90) },
                        selectedId = null,
                        st = tst,
                    )
                    y += 34f
                }
                if (pr.oversize.isNotEmpty()) {
                    ensure(14f)
                    c.drawText("Piezas más largas que el tramo (empalmar): ${pr.oversize.joinToString { Units.len(it) }}", M, y, body)
                    y += 14f
                }
                y += 10f
            }
            if (report.panels.isNotEmpty()) {
                ensure(40f)
                c.drawText("Tableros", M, y, h2)
                y += 16f
                for (pl in report.panels) {
                    ensure(14f)
                    val d = pl.dims
                    c.drawText("${pl.panel.name} · ${pl.panel.material}", M, y, body)
                    c.drawText(Units.dims(d[0], d[1], d[2]), M + 260f, y, body)
                    c.drawText(String.format(Locale.US, "%.2f m²", pl.areaM2), M + 420f, y, body)
                    y += 13f
                }
                y += 10f
            }
            if (report.hardware.isNotEmpty()) {
                ensure(40f)
                c.drawText("Herrajes", M, y, h2)
                y += 16f
                for (hl in report.hardware) {
                    ensure(14f)
                    fillP.color = hl.type.color.toInt()
                    c.drawRect(M, y - 8f, M + 10f, y + 2f, fillP)
                    c.drawText(hl.label { Units.len(it) }, M + 16f, y, body)
                    c.drawText(hl.buyText, M + 260f, y, body)
                    y += 13f
                }
                y += 10f
            }
            if (design.notes.isNotBlank()) {
                ensure(40f)
                c.drawText("Notas", M, y, h2)
                y += 16f
                for (raw in design.notes.lines()) {
                    for (ln in wrap(raw, W - 2 * M)) {
                        ensure(13f)
                        c.drawText(ln, M, y, body)
                        y += 13f
                    }
                }
            }
            doc.finishPage(page)

            // ---- Hojas de tablero (2 por hoja de papel)
            val order = OrderBuilder.build(design, report, profileOf, settings.densities)
            val groups = SheetPacker.plan(design, settings.sheetLength, settings.sheetWidth, settings.saw, settings.grain)
            val layouts = groups.flatMap { g -> g.sheets.mapIndexed { i, sh -> Triple(g, i, sh) } }
            layouts.chunked(2).forEach { pair ->
                val pg = newPage()
                val cc = pg.canvas
                header(cc, "Plano de cortes de tableros · sierra ${Units.len(settings.saw)}" + if (settings.grain) " · respetando veta" else "")
                var yy = M + 50f
                for ((g, i, sh) in pair) {
                    cc.drawText("${g.material} ${Units.len(g.thickness)} · hoja ${i + 1} de ${g.sheets.size} · ${Units.num(sh.width)} × ${Units.len(sh.height)} · desperdicio ${Math.round(sh.wastePct)} %", M, yy, h2)
                    val boxH = (H - M - 60f) / 2 - 30f
                    com.rene.herrero.ui.drawSheet(cc, M, yy + 8f, W - 2 * M, boxH, sh, order.tagOfPanel, settings.grain, 0.75f, dark = false)
                    yy += boxH + 40f
                }
                doc.finishPage(pg)
            }

            // ---- Tabla de pedido
            var tp = newPage()
            var tc = tp.canvas
            header(tc, "Tabla de pedido · peso total ${String.format(Locale.US, "%.1f", order.totalKg)} kg")
            var ty = M + 50f
            val cols = floatArrayOf(M, M + 34f, M + 230f, M + 400f, M + 560f, M + 600f, M + 680f)
            fun tableHeader() {
                listOf("#", "PIEZA", "MATERIAL", "MEDIDAS (${Units.unit.suffix})", "CANT.", "CANTO / CORTE", "PESO").forEachIndexed { i, t -> tc.drawText(t, cols[i], ty, small) }
                ty += 4f
                tc.drawLine(M, ty, W - M, ty, line)
                ty += 12f
            }
            tableHeader()
            for (r in order.rows) {
                if (ty + 14f > H - M) {
                    doc.finishPage(tp)
                    tp = newPage(); tc = tp.canvas
                    header(tc, "Tabla de pedido (continuación)")
                    ty = M + 50f
                    tableHeader()
                }
                fillP.color = if (r.isMetal) TubeColors.of(r.colorIndex) else com.rene.herrero.ui.sheetColors[(r.tag.toIntOrNull() ?: 0) % com.rene.herrero.ui.sheetColors.size]
                tc.drawRect(cols[0], ty - 9f, cols[0] + 22f, ty + 3f, fillP)
                tc.drawText(r.tag, cols[0] + 4f, ty, body)
                var nm = r.names.joinToString(", ")
                while (nm.length > 3 && body.measureText(nm) > cols[2] - cols[1] - 6f) nm = nm.dropLast(4) + "…"
                tc.drawText(nm, cols[1], ty, body)
                var mat = r.material
                while (mat.length > 3 && body.measureText(mat) > cols[3] - cols[2] - 6f) mat = mat.dropLast(4) + "…"
                tc.drawText(mat, cols[2], ty, body)
                tc.drawText(if (r.isMetal) Units.num(r.length) else "${Units.num(r.length)} × ${Units.num(r.width)} × ${Units.num(r.thickness)}", cols[3], ty, body)
                tc.drawText("${r.qty}", cols[4], ty, body)
                tc.drawText(if (r.isMetal) r.angles else r.edges, cols[5], ty, body)
                tc.drawText(String.format(Locale.US, "%.1f kg", r.totalKg), cols[6], ty, body)
                ty += 14f
            }
            ty += 8f
            tc.drawText("Acero ${String.format(Locale.US, "%.1f", order.steelKg)} kg · tableros ${String.format(Locale.US, "%.1f", order.woodKg)} kg · total ${String.format(Locale.US, "%.1f", order.totalKg)} kg", M, ty, h2)
            doc.finishPage(tp)

            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun wrap(text: String, maxW: Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val out = mutableListOf<String>()
        var cur = ""
        for (word in text.split(' ')) {
            val test = if (cur.isEmpty()) word else "$cur $word"
            if (body.measureText(test) > maxW && cur.isNotEmpty()) {
                out += cur; cur = word
            } else cur = test
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }
}
