package com.rene.herrero.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.rene.herrero.data.AppStore
import com.rene.herrero.model.CutListCalculator
import com.rene.herrero.model.CutReport
import com.rene.herrero.model.Design
import com.rene.herrero.model.OrderBuilder
import com.rene.herrero.model.OrderTable
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileReport
import com.rene.herrero.model.SheetGroup
import com.rene.herrero.model.SheetLayout
import com.rene.herrero.model.SheetPacker
import com.rene.herrero.model.fmt
import com.rene.herrero.model.hasGrain
import com.rene.herrero.ui.Camera
import com.rene.herrero.ui.PlanRenderer
import com.rene.herrero.ui.PlanStyle
import com.rene.herrero.ui.PlanView
import com.rene.herrero.ui.RenderOptions
import com.rene.herrero.ui.TubeColors
import com.rene.herrero.ui.TubeRenderer
import com.rene.herrero.ui.TubeStyle
import com.rene.herrero.ui.Units
import com.rene.herrero.ui.count
import com.rene.herrero.ui.drawSheet
import com.rene.herrero.ui.kg
import com.rene.herrero.ui.meters
import com.rene.herrero.ui.money
import com.rene.herrero.ui.profileDesc
import com.rene.herrero.ui.sheetColors
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** De dónde salen las hojas: el PDF de verdad o, en las pruebas, imágenes para revisarlas. */
interface Paper {
    /** Termina la hoja anterior y da el lienzo de una nueva, de [PdfExporter.W] × [PdfExporter.H] puntos. */
    fun next(): Canvas
    fun done()
}

/**
 * Exporta el plano a PDF tamaño carta horizontal: vista general, vistas con medidas, cortes de tubo
 * con su casilla para marcar, cómo salen los tableros de la hoja y la tabla de pedido.
 * Cada hoja lleva arriba una cinta de flexómetro a escala real.
 */
object PdfExporter {
    const val W = 792f   // 11 in × 72
    const val H = 612f   // 8.5 in × 72
    private const val M = 36f
    private const val TOP = 108f
    private const val BOTTOM = H - M

    private const val INK = 0xFF16191C.toInt()
    private const val GREY = 0xFF545E66.toInt()
    private const val RULE = 0xFFC4CBD0.toInt()
    private const val TAPE = 0xFFFFC629.toInt()

    private fun ink(size: Float, color: Int = INK) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color }

    private val title = ink(24f)
    private val number = ink(22f)
    private val h2 = ink(16f)
    private val body = ink(10f)
    private val strong = ink(10f)
    private val small = ink(8.5f, GREY)
    private val tick = ink(6.5f)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.7f; color = RULE }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    /** Letras de la app. Las pone el tema al abrir; sin ellas se usan las del sistema. */
    fun useFonts(regular: Typeface?, semibold: Typeface?, condensed: Typeface?) {
        body.typeface = regular; small.typeface = regular
        strong.typeface = semibold ?: Typeface.DEFAULT_BOLD
        for (p in listOf(title, number, h2, tick)) p.typeface = condensed ?: Typeface.DEFAULT_BOLD
    }

    fun export(context: Context, uri: Uri, design: Design, store: AppStore) {
        context.contentResolver.openOutputStream(uri)?.use { write(it, design, store) }
            ?: error("No se pudo abrir el archivo para escribir")
    }

    fun write(out: OutputStream, design: Design, store: AppStore) {
        val doc = PdfDocument()
        try {
            val paper = object : Paper {
                private var page: PdfDocument.Page? = null
                private var n = 0
                override fun next(): Canvas {
                    done()
                    return doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), ++n).create()).also { page = it }.canvas
                }
                override fun done() { page?.let { doc.finishPage(it) }; page = null }
            }
            draw(paper, design, store)
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    /** Dibuja todas las hojas en [paper]. */
    fun draw(paper: Paper, design: Design, store: AppStore) {
        Book(paper, design, store).run {
            overview()
            views()
            cuts()
            boards()
            order()
        }
        paper.done()
    }

    private class Book(private val paper: Paper, private val design: Design, store: AppStore) {
        private val profileOf: (String) -> Profile = { store.profile(it) }
        private val settings = store.settings.value
        private val report: CutReport = CutListCalculator.compute(
            design, profileOf, { settings.barPrices[it] ?: 0.0 }, settings.panelPrices, settings.stock, settings.kerf,
        )
        private val table: OrderTable = OrderBuilder.build(design, report, profileOf, settings.densities)
        private val sheets = SheetPacker.plan(design, settings.sheetLength, settings.sheetWidth, settings.saw, settings.grain)
        private val style = PlanStyle.print(0.75f)
        private val date = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "MX")).format(Date())
        private var pages = 0
        private lateinit var c: Canvas
        private var y = TOP
        private var topic = ""

        // ---------------------------------------------------------------- Hoja

        private fun page(subtitle: String) {
            c = paper.next()
            pages++
            topic = subtitle
            c.drawText(design.name, M, 52f, title)
            c.drawText(subtitle, M, 68f, body)
            right("Hoja $pages", W - M, 52f, strong)
            right(date, W - M, 68f, small)
            tape(78f)
            y = TOP
        }

        /** Si ya no cabe [space], sigue en otra hoja con el mismo título. */
        private fun room(space: Float) {
            if (y + space > BOTTOM) page(if (topic.endsWith("(sigue)")) topic else "$topic (sigue)")
        }

        private fun right(text: String, x: Float, y: Float, p: Paint) = c.drawText(text, x - p.measureText(text), y, p)
        private fun center(text: String, x: Float, y: Float, p: Paint) = c.drawText(text, x - p.measureText(text) / 2, y, p)
        private fun rule(y: Float) = c.drawLine(M, y, W - M, y, line)

        private fun cut(text: String, max: Float, p: Paint = body): String {
            if (p.measureText(text) <= max) return text
            var t = text
            while (t.length > 2 && p.measureText("$t…") > max) t = t.dropLast(1)
            return t.trimEnd(' ', ',') + "…"
        }

        /** Cinta de flexómetro: mide centímetros reales cuando se imprime al 100 %. */
        private fun tape(top: Float) {
            val mm = 72f / 25.4f
            fill.color = TAPE
            c.drawRect(M, top, W - M, top + 13f, fill)
            fill.color = INK
            for (i in 0..254) {
                val x = M + i * mm
                c.drawRect(x - 0.25f, top, x + 0.25f, top + (if (i % 10 == 0) 6f else if (i % 5 == 0) 4.5f else 2.6f), fill)
                if (i % 10 == 0 && i in 10..250) center("${i / 10}", x, top + 11.8f, tick)
            }
        }

        /** Cuadrito del color de la pieza con su letra o número. */
        private fun badge(tag: String, color: Int, x: Float, base: Float) {
            fill.color = color
            c.drawRect(x, base - 10f, x + 20f, base + 4f, fill)
            center(tag, x + 10f, base, strong)
        }

        /** Casilla para marcar con pluma en el taller. */
        private fun box(x: Float, base: Float) {
            line.color = GREY
            c.drawRect(x, base - 8.5f, x + 10f, base + 1.5f, line)
            line.color = RULE
        }

        // ---------------------------------------------------------------- Contenido

        fun overview() {
            page("Vista general")
            PlanRenderer.draw(
                c, M, TOP - 4f, W - 2 * M, BOTTOM - TOP - 52f, design, profileOf, PlanView.ISO, Camera(), null, style,
                showDims = false, options = RenderOptions(dims3d = true),
            )
            val b = design.bounds(profileOf)
            val facts = buildList {
                if (b != null) add(Units.dims(b.sx, b.sy, b.sz) to "largo, fondo y alto")
                if (report.barsToBuy > 0) add("${report.barsToBuy}" to (if (report.barsToBuy == 1) "tubo" else "tubos") + " de ${meters(settings.stock)}")
                val n = sheets.sumOf { it.sheets.size }
                if (n > 0) add("$n" to if (n == 1) "hoja de tablero" else "hojas de tablero")
                if (report.joints > 0) add("${report.joints}" to "uniones a soldar")
                add(kg(table.totalKg) to "peso total")
                if (report.hasPrices) add(money(report.totalCost) to "costo del material")
            }
            rule(BOTTOM - 44f)
            var x = M
            for ((v, l) in facts) {
                c.drawText(v, x, BOTTOM - 18f, number)
                c.drawText(l, x, BOTTOM - 5f, small)
                x += maxOf(number.measureText(v), small.measureText(l)) + 30f
            }
            right("La cinta amarilla mide centímetros reales si imprimes al 100 %.", W - M, BOTTOM + 14f, small)
        }

        fun views() {
            page("Vistas con medidas")
            val gap = 18f
            val colW = (W - 2 * M - gap) / 2
            val rowH = (BOTTOM - TOP - gap) / 2
            val colors = design.members.associate { m -> m.id to TubeColors.of(report.groupOf[m.id]?.colorIndex ?: 0) }
            val steel = if (design.members.isEmpty()) design else design.copy(panels = emptyList(), hardware = emptyList())
            listOf("Frente" to PlanView.FRONT, "Lado" to PlanView.SIDE, "Arriba" to PlanView.TOP, "Cada color es un corte" to PlanView.ISO).forEachIndexed { i, (name, v) ->
                val x = M + (i % 2) * (colW + gap)
                val t = TOP + (i / 2) * (rowH + gap)
                c.drawText(name, x, t + 8f, h2)
                c.drawRect(x, t + 16f, x + colW, t + rowH, line)
                PlanRenderer.draw(
                    c, x + 4f, t + 20f, colW - 8f, rowH - 24f, if (v == PlanView.ISO) steel else design, profileOf, v, Camera(), null, style,
                    showDims = v != PlanView.ISO, memberColors = if (v == PlanView.ISO) colors else null,
                )
            }
        }

        fun cuts() {
            if (report.profiles.isNotEmpty() || report.hardware.isNotEmpty() || design.notes.isNotBlank()) {
                page("Cortes de tubo")
                for (pr in report.profiles) profile(pr)
                hardware()
                notes()
            }
        }

        private fun profile(pr: ProfileReport) {
            room(110f)
            TubeRenderer.drawSection(c, M + 14f, y + 8f, 26f, pr.profile, TubeStyle.print(0.75f))
            c.drawText(pr.profile.name, M + 38f, y + 7f, h2)
            c.drawText("${profileDesc(pr.profile)}. ${count(pr.pieceCount, "pieza")}, ${fmt(pr.totalLength / 1000)} m, ${kg(pr.weightKg)}", M + 38f, y + 20f, small)
            right("${count(pr.barsToBuy, "tubo")} de ${meters(pr.stock)}", W - M, y + 9f, h2)
            y += 40f

            val at = floatArrayOf(M, M + 34f, M + 92f, M + 168f, M + 250f)
            fun labels() {
                listOf("Letra", "Cantidad", "Largo", "Corte", "Piezas").forEachIndexed { i, t -> c.drawText(t, at[i], y, small) }
                right("Hecho", W - M, y, small)
                rule(y + 5f)
                y += 19f
            }
            labels()
            for (g in pr.groups) {
                if (y + 16f > BOTTOM) { room(16f); labels() }
                badge(g.label, TubeColors.of(g.colorIndex), at[0], y)
                c.drawText("${g.qty}", at[1], y, strong)
                c.drawText(Units.len(g.length), at[2], y, strong)
                c.drawText(g.anglesLabel, at[3], y, body)
                c.drawText(cut(g.names.distinct().joinToString(", "), W - M - 40f - at[4]), at[4], y, body)
                box(W - M - 18f, y)
                y += 17f
            }
            y += 2f

            val angles = design.members.associate { it.id to (it.cutA to it.cutB) }
            pr.bars.forEachIndexed { i, bar ->
                room(38f)
                c.drawText("Tubo ${i + 1}", M, y + 20f, body)
                TubeRenderer.drawTube(
                    c, M + 46f, y, W - 2 * M - 46f, 34f, pr.profile, bar,
                    colorOf = { id -> TubeColors.of(report.groupOf[id]?.colorIndex ?: 0) },
                    labelOf = { id -> report.groupOf[id]?.label ?: "" },
                    cutsOf = { id -> angles[id] ?: (90 to 90) },
                    selectedId = null, st = TubeStyle.print(0.75f),
                )
                y += 38f
            }
            if (pr.oversize.isNotEmpty()) {
                room(16f)
                c.drawText("Más largas que un tubo, hay que empalmar dos tramos: ${pr.oversize.joinToString { Units.len(it) }}", M, y + 8f, strong)
                y += 16f
            }
            y += 20f
        }

        private fun hardware() {
            if (report.hardware.isEmpty()) return
            room(56f)
            c.drawText("Herrajes para comprar", M, y + 4f, h2)
            rule(y + 11f)
            y += 26f
            for (h in report.hardware) {
                room(16f)
                fill.color = h.type.color.toInt()
                c.drawRect(M, y - 8f, M + 10f, y + 2f, fill)
                c.drawText(h.label { Units.len(it) }, M + 18f, y, body)
                c.drawText(h.buyText, M + 300f, y, strong)
                box(W - M - 18f, y)
                y += 16f
            }
            y += 18f
        }

        private fun notes() {
            if (design.notes.isBlank()) return
            room(56f)
            c.drawText("Notas", M, y + 4f, h2)
            rule(y + 11f)
            y += 26f
            for (raw in design.notes.lines()) for (ln in wrap(raw, W - 2 * M)) {
                room(14f)
                c.drawText(ln, M, y, body)
                y += 14f
            }
            y += 14f
        }

        /** Cómo salen los tableros de la hoja: dos dibujos por página, o uno grande si lleva muchas piezas. */
        fun boards() {
            val all = sheets.flatMap { g -> g.sheets.mapIndexed { i, sh -> Triple(g, i, sh) } }
            val pages = mutableListOf<List<Triple<SheetGroup, Int, SheetLayout>>>()
            var k = 0
            while (k < all.size) {
                val pair = k + 1 < all.size && all[k].third.placed.size <= 6 && all[k + 1].third.placed.size <= 6
                pages += all.subList(k, k + if (pair) 2 else 1)
                k += if (pair) 2 else 1
            }
            pages.forEach { two ->
                page("Cómo salen los tableros. La sierra se come ${fmt(settings.saw)} mm")
                val boxH = (BOTTOM - TOP) / two.size - 32f
                for ((g, i, sh) in two) {
                    c.drawText("${g.material} de ${Units.thick(g.thickness)}", M, y + 6f, h2)
                    right(
                        (if (g.sheets.size > 1) "Hoja ${i + 1} de ${g.sheets.size}, " else "") + "${Units.num(sh.width)} × ${Units.len(sh.height)}, sobra ${Math.round(sh.wastePct)} %",
                        W - M, y + 6f, body,
                    )
                    drawSheet(c, M, y + 15f, W - 2 * M, boxH, sh, table.tagOfPanel, settings.grain && hasGrain(g.material), 0.75f, dark = false)
                    y += boxH + 40f
                }
            }
        }

        fun order() {
            if (table.rows.isEmpty()) return
            page("Tabla de pedido")
            val at = floatArrayOf(M, M + 34f, M + 236f, M + 372f, M + 528f, M + 588f)
            fun labels() {
                listOf("Letra", "Pieza", "Material", "Medidas", "Cantidad", "Canto o corte").forEachIndexed { i, t -> c.drawText(t, at[i], y, small) }
                right("Peso", W - M, y, small)
                rule(y + 5f)
                y += 19f
            }
            labels()
            for (r in table.rows) {
                if (y + 16f > BOTTOM) { room(16f); labels() }
                badge(r.tag, if (r.isMetal) TubeColors.of(r.colorIndex) else sheetColors[(r.tag.toIntOrNull() ?: 0) % sheetColors.size], at[0], y)
                c.drawText(cut(r.names.joinToString(", "), at[2] - at[1] - 10f), at[1], y, body)
                c.drawText(cut(r.material, at[3] - at[2] - 10f), at[2], y, body)
                c.drawText(if (r.isMetal) Units.len(r.length) else Units.board(r.length, r.width, r.thickness), at[3], y, strong)
                c.drawText("${r.qty}", at[4], y, strong)
                c.drawText(if (r.isMetal) r.angles else if (r.edges == "—") "" else r.edges, at[5], y, body)
                right(kg(r.totalKg), W - M, y, body)
                y += 17f
            }
            room(24f)
            rule(y - 4f)
            val parts = listOfNotNull(
                "acero ${kg(table.steelKg)}".takeIf { table.steelKg > 0 }, "tableros ${kg(table.woodKg)}".takeIf { table.woodKg > 0 },
            )
            c.drawText("Peso total ${kg(table.totalKg)}", M, y + 16f, h2)
            if (parts.size > 1) right(parts.joinToString(" y ").replaceFirstChar { it.uppercase() }, W - M, y + 16f, body)
        }

        private fun wrap(text: String, maxW: Float): List<String> {
            if (text.isEmpty()) return listOf("")
            val out = mutableListOf<String>()
            var cur = ""
            for (word in text.split(' ')) {
                val test = if (cur.isEmpty()) word else "$cur $word"
                if (body.measureText(test) > maxW && cur.isNotEmpty()) { out += cur; cur = word } else cur = test
            }
            if (cur.isNotEmpty()) out += cur
            return out
        }
    }
}
