package com.rene.herrero.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.rene.herrero.model.Axis
import com.rene.herrero.model.Box
import com.rene.herrero.model.DepthSort
import com.rene.herrero.model.HardwareShapes
import com.rene.herrero.model.Design
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileType
import com.rene.herrero.model.Vec3
import com.rene.herrero.model.WeldJoint
import com.rene.herrero.model.fmt
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class PlanView(val label: String) { ISO("Isométrica"), FRONT("Frente"), SIDE("Lado"), TOP("Arriba") }

/**
 * Colores y escala de un dibujo. [unit] = pixeles por dp (en PDF, puntos por "dp").
 * [label] y [labelText] son el fondo y la letra de las etiquetas de medida.
 */
class PlanStyle(
    val member: Int,
    val memberEdge: Int,
    val panel: Int,
    val panelEdge: Int,
    val selected: Int,
    val dim: Int,
    val text: Int,
    val ground: Int,
    val unit: Float,
    val label: Int = 0xFFFFFFFF.toInt(),
    val labelText: Int = 0xFF16191C.toInt(),
    val ghost: Int = 0xFF1976B8.toInt(),
) {
    companion object {
        /** Sobre fondo claro: acero pintado de negro, madera clara y cotas en tinta. */
        fun light(unit: Float) = PlanStyle(
            member = 0xFF3A4046.toInt(),
            memberEdge = 0xFF0C0E10.toInt(),
            panel = 0xFFD3A76D.toInt(),
            panelEdge = 0xFF70502F.toInt(),
            selected = 0xFFFFC629.toInt(),
            dim = 0xFF2B3238.toInt(),
            text = 0xFF16191C.toInt(),
            ground = 0x30101820,
            unit = unit,
        )

        /** Sobre fondo oscuro: el acero se aclara para que no se pierda. */
        fun dark(unit: Float) = PlanStyle(
            member = 0xFF97A2AC.toInt(),
            memberEdge = 0xFF14181B.toInt(),
            panel = 0xFFC79A60.toInt(),
            panelEdge = 0xFF4E3820.toInt(),
            selected = 0xFFFFC629.toInt(),
            dim = 0xFFC3CCD3.toInt(),
            text = 0xFFF1F3F4.toInt(),
            ground = 0x66000000,
            unit = unit,
            label = 0xFF0F1214.toInt(),
            labelText = 0xFFF1F3F4.toInt(),
            ghost = 0xFF5CB3EE.toInt(),
        )

        fun screen(unit: Float, dark: Boolean = false) = if (dark) dark(unit) else light(unit)

        fun print(unit: Float) = PlanStyle(
            member = 0xFFC9CED4.toInt(),
            memberEdge = 0xFF1A1A1A.toInt(),
            panel = 0xFFE7CBA4.toInt(),
            panelEdge = 0xFF6B4A2B.toInt(),
            selected = 0xFFE8650A.toInt(),
            dim = 0xFF333333.toInt(),
            text = 0xFF111111.toInt(),
            ground = 0x18000000,
            unit = unit,
        )
    }
}

/** Cámara del dibujo: giro (yaw), inclinación (pitch), zoom y desplazamiento en pixeles. */
data class Camera(
    val yaw: Float = -0.65f,
    val pitch: Float = 0.5f,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
)

/** Zona tocable de una pieza dibujada (polígono en pixeles). */
class Hit(val id: String, val poly: FloatArray) {
    fun contains(px: Float, py: Float): Boolean {
        var inside = false
        val n = poly.size / 2
        var j = n - 1
        for (i in 0 until n) {
            val xi = poly[2 * i]; val yi = poly[2 * i + 1]
            val xj = poly[2 * j]; val yj = poly[2 * j + 1]
            if ((yi > py) != (yj > py) && px < (xj - xi) * (py - yi) / (yj - yi + 1e-9f) + xi) inside = !inside
            j = i
        }
        return inside
    }
}

fun List<Hit>.pick(x: Float, y: Float): String? = asReversed().firstOrNull { it.contains(x, y) }?.id

/** Lo que se dibuja encima del mueble al colocar una pieza: la pieza fantasma y los imanes. */
class Overlay(
    val ghost: Box?,
    val ghostAlpha: Float = 0.6f,
    val snaps: List<Vec3>? = null,
    val activeSnap: Int = -1,
    /** Se llena con la posición en pantalla de cada imán, en el mismo orden. */
    val snapOut: MutableList<FloatArray>? = null,
)

private class Item(
    val id: String, val box: Box, val isPanel: Boolean, val axis: Axis?, val length: Double, val color: Int? = null,
    val dimmed: Boolean = false, val focused: Boolean = false,
    /** Si no es nulo, se dibuja como cilindro con este eje que llena la caja (ruedas, pernos). */
    val cyl: Axis? = null,
    /** Tablero con veta de madera. */
    val wood: Boolean = false,
)

/**
 * Opciones de dibujo: vista explosionada (0–1), piezas resaltadas (las demás se ven transparentes),
 * piezas visibles (paso a paso), uniones de soldadura, cotas generales en 3D y tableros
 * transparentes para ver la estructura ([seeThrough]).
 */
class RenderOptions(
    val explode: Float = 0f,
    val focus: Set<String>? = null,
    val visible: Set<String>? = null,
    val welds: List<WeldJoint>? = null,
    val dims3d: Boolean = false,
    val seeThrough: Boolean = false,
    /** Cotas 3D sin achicar el mueble (para que coincida con su foto). */
    val tight: Boolean = false,
)

object PlanRenderer {

    /** Letra de las cotas (la pone el tema de la app; si falta se usa la del sistema). */
    var typeface: Typeface? = null
        set(value) { field = value; textPaint.typeface = value }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var opts = RenderOptions()
    private var weldPts: List<Vec3> = emptyList()

    private fun withAlpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a shl 24)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun items(design: Design, profileOf: (String) -> Profile): List<Item> =
        design.members.map {
            val p = profileOf(it.profileId)
            val round = p.type == ProfileType.TUBO_REDONDO || p.type == ProfileType.REDONDO_SOLIDO
            Item(it.id, it.box(p), false, it.axis, it.length, cyl = if (round) it.axis else null)
        } +
            design.panels.map { Item(it.id, it.box, true, null, 0.0, materialColor(it.material), wood = isWood(it.material)) } +
            design.hardware.flatMap { h -> HardwareShapes.of(h).map { s -> Item(h.id, s.box, false, null, 0.0, s.color.toInt(), cyl = s.cylAxis) } }

    private fun isWood(material: String) = material == "Madera" || material == "Triplay"

    /** Color de tablero según el material; null = el color de madera del estilo. Solo el vidrio es transparente. */
    fun materialColor(material: String): Int? = when (material) {
        "Vidrio" -> 0x6686B4CC
        "MDF" -> 0xFFC4A07A.toInt()
        "Triplay" -> 0xFFE0BE8B.toInt()
        "Tela" -> 0xFFC5CEDA.toInt()
        "Piedra" -> 0xFFD6D6CF.toInt()
        "Placa de acero", "Lámina" -> 0xFF8E979F.toInt()
        else -> null
    }

    /**
     * Dibuja el diseño en el rectángulo (left, top, width, height) y regresa las zonas tocables.
     */
    fun draw(
        c: Canvas,
        left: Float, top: Float, width: Float, height: Float,
        design: Design,
        profileOf: (String) -> Profile,
        view: PlanView,
        camera: Camera,
        selectedId: String?,
        style: PlanStyle,
        showDims: Boolean = true,
        memberColors: Map<String, Int>? = null,
        overlay: Overlay? = null,
        options: RenderOptions = RenderOptions(),
    ): List<Hit> {
        var all = items(design, profileOf)
        options.visible?.let { vis -> all = all.filter { it.id in vis } }
        val shift = HashMap<String, DoubleArray>()
        if (options.explode > 0f && all.size > 1) {
            var bb = all[0].box
            for (it in all) bb = bb.union(it.box)
            val cx = (bb.x0 + bb.x1) / 2; val cy = (bb.y0 + bb.y1) / 2; val cz = (bb.z0 + bb.z1) / 2
            val k = options.explode * 0.9
            // Un herraje se dibuja con varias partes: todas se mueven juntas
            val groups = HashMap<String, Box>()
            for (it in all) groups[it.id] = groups[it.id]?.union(it.box) ?: it.box
            for ((id, gb) in groups) shift[id] = doubleArrayOf(
                ((gb.x0 + gb.x1) / 2 - cx) * k, ((gb.y0 + gb.y1) / 2 - cy) * k, ((gb.z0 + gb.z1) / 2 - cz) * k,
            )
            all = all.map { it ->
                val bx = it.box
                val (dx, dy, dz) = shift.getValue(it.id).let { v -> Triple(v[0], v[1], v[2]) }
                Item(it.id, Box(bx.x0 + dx, bx.y0 + dy, bx.z0 + dz, bx.x1 + dx, bx.y1 + dy, bx.z1 + dz), it.isPanel, it.axis, it.length, it.color, cyl = it.cyl, wood = it.wood)
            }
        }
        val focus = options.focus
        if (!focus.isNullOrEmpty()) {
            all = all.map { Item(it.id, it.box, it.isPanel, it.axis, it.length, it.color, dimmed = it.id !in focus, focused = it.id in focus, cyl = it.cyl, wood = it.wood) }
        }
        opts = options
        val vis = options.visible
        weldPts = options.welds?.filter { vis == null || (it.a in vis && it.b in vis) }?.map { j ->
            val a = shift[j.a]; val b = shift[j.b]
            val dx = ((a?.get(0) ?: 0.0) + (b?.get(0) ?: 0.0)) / 2
            val dy = ((a?.get(1) ?: 0.0) + (b?.get(1) ?: 0.0)) / 2
            val dz = ((a?.get(2) ?: 0.0) + (b?.get(2) ?: 0.0)) / 2
            Vec3(j.x + dx, j.y + dy, j.z + dz)
        } ?: emptyList()
        overlay?.snapOut?.clear()
        if (all.isEmpty() && overlay?.ghost == null) {
            textPaint.color = style.dim
            textPaint.textSize = 14 * style.unit
            textPaint.textAlign = Paint.Align.CENTER
            c.drawText("Aquí se va a ver tu mueble", left + width / 2, top + height / 2, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
            return emptyList()
        }
        var b = all.firstOrNull()?.box ?: overlay!!.ghost!!
        for (it in all) b = b.union(it.box)
        // Con un solo fantasma (diseño vacío) se encuadra con algo de aire alrededor
        if (all.isEmpty()) b = Box(b.x0 - 300, b.y0 - 300, 0.0, b.x1 + 300, b.y1 + 300, b.z1 + 300)
        return if (view == PlanView.ISO) drawIso(c, left, top, width, height, all, b, camera, selectedId, style, showDims && all.isNotEmpty(), memberColors, overlay)
        else drawOrtho(c, left, top, width, height, all, b, view, camera, selectedId, style, showDims && all.isNotEmpty(), memberColors, overlay)
    }

    // ------------------------------------------------------------------ 3D

    private val faces = arrayOf(
        intArrayOf(0, 2, 6, 4) to doubleArrayOf(-1.0, 0.0, 0.0),
        intArrayOf(1, 3, 7, 5) to doubleArrayOf(1.0, 0.0, 0.0),
        intArrayOf(0, 1, 5, 4) to doubleArrayOf(0.0, -1.0, 0.0),
        intArrayOf(2, 3, 7, 6) to doubleArrayOf(0.0, 1.0, 0.0),
        intArrayOf(0, 1, 3, 2) to doubleArrayOf(0.0, 0.0, -1.0),
        intArrayOf(4, 5, 7, 6) to doubleArrayOf(0.0, 0.0, 1.0),
    )

    /** [grain]: 0 sin veta, 1 a lo largo del lado p0→p1, 2 a lo largo de p0→p3. */
    private class Face(val id: String, val pts: FloatArray, val color: Int, val edge: Int, val grain: Int)

    /** Cámara de inicio: la misma de las fotos del catálogo. */
    private val HOME = Camera()

    private const val AMBIENT = 0.70
    private const val DIFFUSE = 0.38

    private fun darker(c: Int) = shade(withAlpha(c, 0xFF), 0.5)

    private val grainAt = floatArrayOf(0.13f, 0.29f, 0.41f, 0.6f, 0.74f, 0.89f)

    /** Veta: unas cuantas líneas tenues a lo largo de la tabla. */
    private fun drawGrain(c: Canvas, f: Face, style: PlanStyle) {
        val p = f.pts
        val ax = p[2] - p[0]; val ay = p[3] - p[1]
        val bx = p[6] - p[0]; val by = p[7] - p[1]
        val la = ax * ax + ay * ay; val lb = bx * bx + by * by
        val short = min(la, lb); val minSide = 16f * style.unit
        if (short < minSide * minSide) return
        stroke.color = withAlpha(shade(f.color, 0.72), 0x5A)
        stroke.strokeWidth = 0.7f * style.unit
        for (t in grainAt) {
            if (f.grain == 1) c.drawLine(p[0] + bx * t, p[1] + by * t, p[2] + bx * t, p[3] + by * t, stroke)
            else c.drawLine(p[0] + ax * t, p[1] + ay * t, p[6] + ax * t, p[7] + ay * t, stroke)
        }
    }

    private fun shade(color: Int, k: Double): Int {
        val a = (color ushr 24) and 0xFF
        val r = (((color shr 16) and 0xFF) * k).toInt().coerceIn(0, 255)
        val g = (((color shr 8) and 0xFF) * k).toInt().coerceIn(0, 255)
        val bl = ((color and 0xFF) * k).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or bl
    }

    private fun drawIso(
        c: Canvas, left: Float, top: Float, w: Float, h: Float,
        all: List<Item>, b: Box, cam: Camera, selectedId: String?, style: PlanStyle, showDims: Boolean,
        memberColors: Map<String, Int>?,
        overlay: Overlay?,
    ): List<Hit> {
        val cy = cos(cam.yaw.toDouble()); val sy = sin(cam.yaw.toDouble())
        val cp = cos(cam.pitch.toDouble()); val sp = sin(cam.pitch.toDouble())
        val mx = (b.x0 + b.x1) / 2; val my = (b.y0 + b.y1) / 2; val mz = (b.z0 + b.z1) / 2
        val diag = sqrt(b.sx * b.sx + b.sy * b.sy + b.sz * b.sz).coerceAtLeast(1.0)
        // Se encuadra con la cámara de inicio para que el mueble llene el dibujo y no "respire" al girarlo
        val c0 = cos(HOME.yaw.toDouble()); val s0 = -sin(HOME.yaw.toDouble())
        val projW = (b.sx * c0 + b.sy * s0).coerceAtLeast(1.0)
        val projH = (b.sz * cos(HOME.pitch.toDouble()) + (b.sx * s0 + b.sy * c0) * sin(HOME.pitch.toDouble())).coerceAtLeast(1.0)
        // Con cotas hace falta más aire a los lados (la altura) que arriba y abajo
        val dims = opts.dims3d && !opts.tight
        val fit = min(w * (1 - 2 * (if (dims) 0.15 else 0.09)) / projW, h * (1 - 2 * (if (dims) 0.115 else 0.09)) / projH)
        val scale = min(fit, min(w, h) * 1.25 / diag) * cam.zoom
        val ox = left + w / 2 + cam.panX
        val oy = top + h / 2 + cam.panY

        fun proj(x: Double, y: Double, z: Double, out: DoubleArray) {
            val px = x - mx; val py = y - my; val pz = z - mz
            val x1 = px * cy - py * sy
            val y1 = px * sy + py * cy
            out[0] = ox + x1 * scale
            out[1] = oy - (pz * cp + y1 * sp) * scale
            out[2] = y1 * cp - pz * sp
        }

        // Piso: sombra de orilla suave, un poco cargada al lado contrario de la luz
        run {
            val tmp = DoubleArray(3)
            val path = Path()
            val layers = 7
            fill.color = withAlpha(style.ground, ((style.ground ushr 24) / layers).coerceAtLeast(1))
            for (i in 0 until layers) {
                val pad = diag * (0.012 * i - 0.02)
                val off = diag * 0.02
                path.reset()
                val corners = arrayOf(
                    b.x0 - pad + off to b.y0 - pad + off, b.x1 + pad + off to b.y0 - pad + off,
                    b.x1 + pad + off to b.y1 + pad + off, b.x0 - pad + off to b.y1 + pad + off,
                )
                corners.forEachIndexed { j, (x, y) ->
                    proj(x, y, b.z0, tmp)
                    if (j == 0) path.moveTo(tmp[0].toFloat(), tmp[1].toFloat()) else path.lineTo(tmp[0].toFloat(), tmp[1].toFloat())
                }
                path.close()
                c.drawPath(path, fill)
            }
        }

        // Caras visibles de cada pieza; las piezas se pintan de la más lejana a la más cercana
        val byItem = ArrayList<ArrayList<Face>>(all.size)
        val rects = ArrayList<FloatArray>(all.size)
        val tmp = DoubleArray(3)
        val sx = DoubleArray(8); val syy = DoubleArray(8)
        // Luz: desde arriba a la izquierda y hacia el observador, como en las fotos: puertas y cajones quedan claros
        val lu = -0.45; val lv = 0.72; val ld = -0.53
        for (it in all) {
            val faceList = ArrayList<Face>(3)
            byItem += faceList
            val bx = it.box
            val rect = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
            for (i in 0 until 8) {
                proj(if (i and 1 == 0) bx.x0 else bx.x1, if (i and 2 == 0) bx.y0 else bx.y1, if (i and 4 == 0) bx.z0 else bx.z1, tmp)
                sx[i] = tmp[0]; syy[i] = tmp[1]
                rect[0] = min(rect[0], tmp[0].toFloat()); rect[1] = min(rect[1], tmp[1].toFloat())
                rect[2] = max(rect[2], tmp[0].toFloat()); rect[3] = max(rect[3], tmp[1].toFloat())
            }
            rects += rect
            val picked = it.id == selectedId || it.focused
            val base0 = when {
                picked -> style.selected
                it.color != null -> it.color
                it.isPanel -> style.panel
                else -> memberColors?.get(it.id) ?: style.member
            }
            val base = when {
                it.dimmed -> withAlpha(base0, 0x38)
                opts.seeThrough && it.isPanel && !picked -> withAlpha(base0, min(base0 ushr 24, 0x70))
                else -> base0
            }
            val edge0 = if (picked) style.memberEdge else if (it.isPanel) (if (it.color == null) style.panelEdge else darker(it.color)) else style.memberEdge
            val edge = if (it.dimmed) withAlpha(edge0, 0x48) else edge0
            val ax = it.cyl
            if (ax != null) {
                // Cilindro: N lados + dos tapas; se ilumina igual que las cajas
                val seg = 20
                val ca = doubleArrayOf((bx.x0 + bx.x1) / 2, (bx.y0 + bx.y1) / 2, (bx.z0 + bx.z1) / 2)
                val half = doubleArrayOf(bx.sx / 2, bx.sy / 2, bx.sz / 2)
                val ai = when (ax) { Axis.X -> 0; Axis.Y -> 1; Axis.Z -> 2 }
                val ui = (ai + 1) % 3; val vi = (ai + 2) % 3
                val ring = Array(2) { DoubleArray(seg * 2) }
                val p3 = DoubleArray(3)
                for (e in 0 until 2) for (q in 0 until seg) {
                    val t = 2 * Math.PI * q / seg
                    p3[ai] = ca[ai] + (if (e == 0) -half[ai] else half[ai])
                    p3[ui] = ca[ui] + cos(t) * half[ui]
                    p3[vi] = ca[vi] + sin(t) * half[vi]
                    proj(p3[0], p3[1], p3[2], tmp)
                    ring[e][q * 2] = tmp[0]; ring[e][q * 2 + 1] = tmp[1]
                }
                fun faceFor(nrm: DoubleArray, pts: FloatArray, outline: Boolean): Boolean {
                    val nx1 = nrm[0] * cy - nrm[1] * sy
                    val ny1 = nrm[0] * sy + nrm[1] * cy
                    val nd = ny1 * cp - nrm[2] * sp
                    if (nd >= -1e-6) return false
                    val nv = nrm[2] * cp + ny1 * sp
                    val light = (nx1 * lu + nv * lv + nd * ld).coerceAtLeast(0.0)
                    faceList += Face(it.id, pts, shade(base, AMBIENT + DIFFUSE * light), if (outline) edge else 0, 0)
                    return true
                }
                val seen = BooleanArray(seg)
                for (q in 0 until seg) {
                    val q2 = (q + 1) % seg
                    val tm = 2 * Math.PI * (q + 0.5) / seg
                    val nrm = DoubleArray(3); nrm[ui] = cos(tm); nrm[vi] = sin(tm)
                    seen[q] = faceFor(
                        nrm,
                        floatArrayOf(
                            ring[0][q * 2].toFloat(), ring[0][q * 2 + 1].toFloat(), ring[0][q2 * 2].toFloat(), ring[0][q2 * 2 + 1].toFloat(),
                            ring[1][q2 * 2].toFloat(), ring[1][q2 * 2 + 1].toFloat(), ring[1][q * 2].toFloat(), ring[1][q * 2 + 1].toFloat(),
                        ),
                        false,
                    )
                }
                // Contorno del tubo: donde termina el lado visible
                for (q in 0 until seg) {
                    val q2 = (q + 1) % seg
                    if (seen[q] != seen[q2]) faceList += Face(
                        it.id,
                        floatArrayOf(ring[0][q2 * 2].toFloat(), ring[0][q2 * 2 + 1].toFloat(), ring[1][q2 * 2].toFloat(), ring[1][q2 * 2 + 1].toFloat()),
                        0, edge, 0,
                    )
                }
                for (e in 0 until 2) {
                    val nrm = DoubleArray(3); nrm[ai] = if (e == 0) -1.0 else 1.0
                    faceFor(nrm, FloatArray(seg * 2) { i -> ring[e][i].toFloat() }, true)
                }
                continue
            }
            // La veta corre a lo largo de la tabla (bit del eje más largo: 1 = X, 2 = Y, 4 = Z)
            val longAxis = if (bx.sx >= bx.sy && bx.sx >= bx.sz) 1 else if (bx.sy >= bx.sz) 2 else 4
            val showGrain = it.wood && !picked && !it.dimmed && !opts.seeThrough
            for ((idx, n) in faces) {
                val nx1 = n[0] * cy - n[1] * sy
                val ny1 = n[0] * sy + n[1] * cy
                val nz = n[2]
                val nd = ny1 * cp - nz * sp
                if (nd >= -1e-6) continue
                val nv = nz * cp + ny1 * sp
                val light = (nx1 * lu + nv * lv + nd * ld).coerceAtLeast(0.0)
                val pts = FloatArray(8)
                for (j in 0 until 4) {
                    pts[2 * j] = sx[idx[j]].toFloat()
                    pts[2 * j + 1] = syy[idx[j]].toFloat()
                }
                val grain = if (!showGrain) 0 else if (longAxis == (idx[0] xor idx[1])) 1 else if (longAxis == (idx[0] xor idx[3])) 2 else 0
                faceList += Face(it.id, pts, shade(base, AMBIENT + DIFFUSE * light), edge, grain)
            }
        }
        // La profundidad crece hacia (sen·cos, cos·cos, -sen): mismo eje que usa proj()
        val order = DepthSort.order(all.map { it.box }, doubleArrayOf(sy * cp, cy * cp, -sp), rects)
        val hits = ArrayList<Hit>(all.size * 3)
        val path = Path()
        for (i in order) for (f in byItem[i]) {
            path.reset()
            path.moveTo(f.pts[0], f.pts[1])
            for (j in 1 until f.pts.size / 2) path.lineTo(f.pts[2 * j], f.pts[2 * j + 1])
            path.close()
            if (f.color != 0) {
                fill.color = f.color
                c.drawPath(path, fill)
            }
            if (f.grain != 0) drawGrain(c, f, style)
            if (f.edge != 0) {
                stroke.strokeWidth = 0.8f * style.unit
                stroke.color = f.edge
                c.drawPath(path, stroke)
            }
            hits += Hit(f.id, f.pts)
        }

        // Uniones de soldadura
        if (weldPts.isNotEmpty()) {
            val t3 = DoubleArray(3)
            for (pt in weldPts) {
                proj(pt.x, pt.y, pt.z, t3)
                drawWeld(c, t3[0].toFloat(), t3[1].toFloat(), style)
            }
        }
        // Cotas generales sobre las aristas del mueble
        if (opts.dims3d) {
            val pa = DoubleArray(3); val pb = DoubleArray(3)
            val off = maxOf(b.sx, b.sy, b.sz) * 0.06
            fun edge3(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double, label: String) {
                proj(x0, y0, z0, pa); proj(x1, y1, z1, pb)
                val ax = pa[0].toFloat(); val ay = pa[1].toFloat(); val bx = pb[0].toFloat(); val by = pb[1].toFloat()
                stroke.color = style.dim
                stroke.strokeWidth = 1.1f * style.unit
                c.drawLine(ax, ay, bx, by, stroke)
                // Remates a 45°, como en un plano
                val k = 4f * style.unit
                stroke.strokeWidth = 1.8f * style.unit
                c.drawLine(ax - k, ay + k, ax + k, ay - k, stroke)
                c.drawLine(bx - k, by + k, bx + k, by - k, stroke)
                tag(c, (ax + bx) / 2, (ay + by) / 2, label, style)
            }
            edge3(b.x0, b.y0 - off, b.z0, b.x1, b.y0 - off, b.z0, Units.len(b.sx))
            edge3(b.x1 + off, b.y0, b.z0, b.x1 + off, b.y1, b.z0, Units.len(b.sy))
            edge3(b.x0 - off, b.y0 - off, b.z0, b.x0 - off, b.y0 - off, b.z1, Units.len(b.sz))
        }

        if (overlay != null) {
            val tmp2 = DoubleArray(3)
            overlay.ghost?.let { g ->
                val gx = DoubleArray(8); val gy = DoubleArray(8)
                for (i in 0 until 8) {
                    proj(if (i and 1 == 0) g.x0 else g.x1, if (i and 2 == 0) g.y0 else g.y1, if (i and 4 == 0) g.z0 else g.z1, tmp2)
                    gx[i] = tmp2[0]; gy[i] = tmp2[1]
                }
                val a = (overlay.ghostAlpha * 255).toInt().coerceIn(0, 255)
                val path = Path()
                for ((idx, n) in faces) {
                    val nx1 = n[0] * cy - n[1] * sy
                    val ny1 = n[0] * sy + n[1] * cy
                    if (ny1 * cp - n[2] * sp >= -1e-6) continue
                    path.reset()
                    path.moveTo(gx[idx[0]].toFloat(), gy[idx[0]].toFloat())
                    for (j in 1 until 4) path.lineTo(gx[idx[j]].toFloat(), gy[idx[j]].toFloat())
                    path.close()
                    val k = if (n[2] > 0) 1.15 else if (nx1 > 0) 0.8 else 1.0
                    fill.color = (shade(style.ghost, k) and 0x00FFFFFF) or (a shl 24)
                    c.drawPath(path, fill)
                    stroke.color = shade(style.ghost, 0.5)
                    stroke.strokeWidth = 1.5f * style.unit
                    c.drawPath(path, stroke)
                }
            }
            overlay.snaps?.forEachIndexed { i, pt ->
                proj(pt.x, pt.y, pt.z, tmp2)
                val px = tmp2[0].toFloat(); val py = tmp2[1].toFloat()
                overlay.snapOut?.add(floatArrayOf(px, py))
                drawSnap(c, px, py, i == overlay.activeSnap, style)
            }
        }

        if (showDims) {
            textPaint.color = style.dim
            textPaint.textSize = 12 * style.unit
            textPaint.textAlign = Paint.Align.LEFT
            c.drawText(
                "${Units.dims(b.sx, b.sy, b.sz)}  (largo × fondo × alto)",
                left + 10 * style.unit, top + h - 10 * style.unit, textPaint,
            )
        }
        return hits
    }

    // ------------------------------------------------------------------ Vistas 2D

    private class Rect2(val u0: Double, val v0: Double, val u1: Double, val v1: Double, val depth: Double)

    private fun rectFor(b: Box, view: PlanView): Rect2 = when (view) {
        PlanView.FRONT -> Rect2(b.x0, b.z0, b.x1, b.z1, (b.y0 + b.y1) / 2)
        PlanView.SIDE -> Rect2(b.y0, b.z0, b.y1, b.z1, -(b.x0 + b.x1) / 2)
        else -> Rect2(b.x0, b.y0, b.x1, b.y1, -(b.z0 + b.z1) / 2)
    }

    /** Eje del modelo que va horizontal (u) y vertical (v) en cada vista. */
    private fun uAxis(view: PlanView) = if (view == PlanView.SIDE) Axis.Y else Axis.X
    private fun vAxis(view: PlanView) = if (view == PlanView.TOP) Axis.Y else Axis.Z

    private fun drawOrtho(
        c: Canvas, left: Float, top: Float, w: Float, h: Float,
        all: List<Item>, b: Box, view: PlanView, cam: Camera, selectedId: String?, style: PlanStyle, showDims: Boolean,
        memberColors: Map<String, Int>?,
        overlay: Overlay?,
    ): List<Hit> {
        val u = style.unit
        val br = rectFor(b, view)
        val du = (br.u1 - br.u0).coerceAtLeast(1.0)
        val dv = (br.v1 - br.v0).coerceAtLeast(1.0)
        val mL = if (showDims) 46 * u else 12 * u
        val mR = if (showDims) 58 * u else 12 * u
        val mT = 16 * u
        val mB = if (showDims) 42 * u else 12 * u
        val availW = (w - mL - mR).coerceAtLeast(10f)
        val availH = (h - mT - mB).coerceAtLeast(10f)
        val scale = min(availW / du, availH / dv) * cam.zoom
        val cx = left + mL + availW / 2 + cam.panX
        val cyy = top + mT + availH / 2 + cam.panY
        val uc = (br.u0 + br.u1) / 2; val vc = (br.v0 + br.v1) / 2
        fun su(v: Double) = (cx + (v - uc) * scale).toFloat()
        fun sv(v: Double) = (cyy - (v - vc) * scale).toFloat()

        // Línea de piso en frente y lateral
        if (view != PlanView.TOP) {
            stroke.color = style.dim
            stroke.strokeWidth = 1f * u
            c.drawLine(su(br.u0) - 14 * u, sv(br.v0), su(br.u1) + 14 * u, sv(br.v0), stroke)
        }

        val flat = all.map { rectFor(it.box, view) }
        val away = when (view) {
            PlanView.FRONT -> doubleArrayOf(0.0, 1.0, 0.0)
            PlanView.SIDE -> doubleArrayOf(-1.0, 0.0, 0.0)
            else -> doubleArrayOf(0.0, 0.0, -1.0)
        }
        val ordered = DepthSort.order(
            all.map { it.box }, away,
            flat.map { floatArrayOf(it.u0.toFloat(), it.v0.toFloat(), it.u1.toFloat(), it.v1.toFloat()) },
        ).map { all[it] to flat[it] }
        val hits = ArrayList<Hit>(ordered.size)
        stroke.strokeWidth = 1f * u
        for ((it, r) in ordered) {
            val x0 = su(r.u0); val x1 = su(r.u1)
            val y0 = sv(r.v1); val y1 = sv(r.v0)
            val base0 = when {
                it.id == selectedId || it.focused -> style.selected
                it.color != null -> it.color
                it.isPanel -> style.panel
                else -> memberColors?.get(it.id) ?: style.member
            }
            fill.color = if (it.dimmed) withAlpha(base0, 0x40) else base0
            val edge0 = if (it.isPanel) style.panelEdge else style.memberEdge
            stroke.color = if (it.dimmed) withAlpha(edge0, 0x50) else edge0
            val alongView = when (view) { PlanView.FRONT -> Axis.Y; PlanView.SIDE -> Axis.X; else -> Axis.Z }
            if (it.cyl != null && it.cyl == alongView) {
                // Se ve de frente: círculo (rueda vista de lado)
                c.drawOval(x0, y0, x1, y1, fill)
                c.drawOval(x0, y0, x1, y1, stroke)
            } else if (it.cyl != null) {
                val rr = min(x1 - x0, y1 - y0) / 2
                c.drawRoundRect(x0, y0, x1, y1, rr, rr, fill)
                c.drawRoundRect(x0, y0, x1, y1, rr, rr, stroke)
            } else {
                c.drawRect(x0, y0, x1, y1, fill)
                c.drawRect(x0, y0, x1, y1, stroke)
            }
            hits += Hit(it.id, floatArrayOf(x0, y0, x1, y0, x1, y1, x0, y1))
        }

        if (weldPts.isNotEmpty()) {
            for (pt in weldPts) {
                val (pu, pv) = when (view) {
                    PlanView.FRONT -> pt.x to pt.z
                    PlanView.SIDE -> pt.y to pt.z
                    else -> pt.x to pt.y
                }
                drawWeld(c, su(pu), sv(pv), style)
            }
        }

        if (overlay != null) {
            overlay.ghost?.let { g ->
                val r = rectFor(g, view)
                val a = (overlay.ghostAlpha * 255).toInt().coerceIn(0, 255)
                fill.color = (style.ghost and 0x00FFFFFF) or (a shl 24)
                c.drawRect(su(r.u0), sv(r.v1), su(r.u1), sv(r.v0), fill)
                stroke.color = shade(style.ghost, 0.5)
                stroke.strokeWidth = 1.5f * u
                c.drawRect(su(r.u0), sv(r.v1), su(r.u1), sv(r.v0), stroke)
            }
            overlay.snaps?.forEachIndexed { i, pt ->
                val (pu, pv) = when (view) {
                    PlanView.FRONT -> pt.x to pt.z
                    PlanView.SIDE -> pt.y to pt.z
                    else -> pt.x to pt.y
                }
                val px = su(pu); val py = sv(pv)
                overlay.snapOut?.add(floatArrayOf(px, py))
                drawSnap(c, px, py, i == overlay.activeSnap, style)
            }
        }

        if (showDims) {
            // Cota horizontal total (abajo)
            dimH(c, su(br.u0), su(br.u1), sv(br.v0) + 24 * u, Units.num(du), style, style.dim)
            // Cota vertical total (izquierda)
            dimV(c, sv(br.v0), sv(br.v1), su(br.u0) - 24 * u, Units.num(dv), style, style.dim)

            // Marcas de nivel a la derecha: inicio de cada pieza "horizontal" en esta vista
            val levels = sortedSetOf<Long>()
            for ((_, r) in ordered) {
                if (r.v1 - r.v0 < dv * 0.5) {
                    levels += Math.round(r.v0 - br.v0)
                    levels += Math.round(r.v1 - br.v0)
                }
            }
            levels += Math.round(dv)
            val xr = su(br.u1) + 10 * u
            textPaint.textSize = 10 * u
            textPaint.color = style.dim
            textPaint.textAlign = Paint.Align.LEFT
            stroke.color = style.dim
            stroke.strokeWidth = 0.8f * u
            var lastY = Float.MAX_VALUE
            for (lv in levels) {
                val y = sv(br.v0 + lv)
                if (abs(lastY - y) < 12 * u) continue
                c.drawLine(xr, y, xr + 8 * u, y, stroke)
                c.drawText(Units.num(lv.toDouble()), xr + 11 * u, y + 3.5f * u, textPaint)
                lastY = y
            }

            // Cota de la pieza seleccionada
            val sel = all.firstOrNull { it.id == selectedId }
            if (sel != null) {
                val r = rectFor(sel.box, view)
                if (r.u1 - r.u0 >= r.v1 - r.v0 || sel.isPanel) {
                    dimH(c, su(r.u0), su(r.u1), sv(r.v1) - 12 * u, Units.num(r.u1 - r.u0), style, style.selected)
                }
                if (r.v1 - r.v0 > r.u1 - r.u0 || sel.isPanel) {
                    dimV(c, sv(r.v0), sv(r.v1), su(r.u0) - 12 * u, Units.num(r.v1 - r.v0), style, style.selected)
                }
            }
        }
        return hits
    }

    /** Etiqueta de medida: letra sobre una pastilla del color del papel. */
    private fun tag(c: Canvas, x: Float, y: Float, label: String, style: PlanStyle) {
        val u = style.unit
        textPaint.textSize = 14 * u
        textPaint.textAlign = Paint.Align.CENTER
        val tw = textPaint.measureText(label)
        fill.color = style.label
        c.drawRoundRect(x - tw / 2 - 6 * u, y - 10 * u, x + tw / 2 + 6 * u, y + 10 * u, 3 * u, 3 * u, fill)
        textPaint.color = style.labelText
        c.drawText(label, x, y + 5 * u, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    /** Unión a soldar: punto al rojo vivo con aro oscuro. */
    private fun drawWeld(c: Canvas, x: Float, y: Float, style: PlanStyle) {
        val u = style.unit
        fill.color = 0xFFFF6A1F.toInt()
        c.drawCircle(x, y, 4f * u, fill)
        fill.color = 0xFFFFE3A3.toInt()
        c.drawCircle(x, y, 1.7f * u, fill)
        stroke.color = 0xFF5E1F00.toInt()
        stroke.strokeWidth = 1f * u
        c.drawCircle(x, y, 4f * u, stroke)
    }

    private fun drawSnap(c: Canvas, x: Float, y: Float, active: Boolean, style: PlanStyle) {
        val u = style.unit
        fill.color = if (active) style.ghost else 0xFFFFFFFF.toInt()
        c.drawCircle(x, y, if (active) 7f * u else 4.5f * u, fill)
        stroke.color = if (active) 0xFFFFFFFF.toInt() else style.ghost
        stroke.strokeWidth = 2f * u
        c.drawCircle(x, y, if (active) 7f * u else 4.5f * u, stroke)
    }

    /** Cota horizontal con flechas y texto centrado arriba de la línea. */
    fun dimH(c: Canvas, x0: Float, x1: Float, y: Float, label: String, style: PlanStyle, color: Int) {
        val u = style.unit
        stroke.color = color
        stroke.strokeWidth = 0.9f * u
        c.drawLine(x0, y, x1, y, stroke)
        c.drawLine(x0, y - 5 * u, x0, y + 5 * u, stroke)
        c.drawLine(x1, y - 5 * u, x1, y + 5 * u, stroke)
        val a = min(6 * u, abs(x1 - x0) / 3)
        c.drawLine(x0, y, x0 + a, y - a / 2, stroke); c.drawLine(x0, y, x0 + a, y + a / 2, stroke)
        c.drawLine(x1, y, x1 - a, y - a / 2, stroke); c.drawLine(x1, y, x1 - a, y + a / 2, stroke)
        textPaint.color = color
        textPaint.textSize = 11 * u
        textPaint.textAlign = Paint.Align.CENTER
        c.drawText(label, (x0 + x1) / 2, y - 4 * u, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    /** Cota vertical con texto girado. */
    fun dimV(c: Canvas, yBottom: Float, yTop: Float, x: Float, label: String, style: PlanStyle, color: Int) {
        val u = style.unit
        stroke.color = color
        stroke.strokeWidth = 0.9f * u
        c.drawLine(x, yBottom, x, yTop, stroke)
        c.drawLine(x - 5 * u, yBottom, x + 5 * u, yBottom, stroke)
        c.drawLine(x - 5 * u, yTop, x + 5 * u, yTop, stroke)
        val a = min(6 * u, abs(yBottom - yTop) / 3)
        c.drawLine(x, yTop, x - a / 2, yTop + a, stroke); c.drawLine(x, yTop, x + a / 2, yTop + a, stroke)
        c.drawLine(x, yBottom, x - a / 2, yBottom - a, stroke); c.drawLine(x, yBottom, x + a / 2, yBottom - a, stroke)
        textPaint.color = color
        textPaint.textSize = 11 * u
        textPaint.textAlign = Paint.Align.CENTER
        c.save()
        val my = (yBottom + yTop) / 2
        c.rotate(-90f, x - 4 * u, my)
        c.drawText(label, x - 4 * u, my, textPaint)
        c.restore()
        textPaint.textAlign = Paint.Align.LEFT
    }

    @Suppress("unused")
    private fun maxOf3(a: Double, b: Double, c: Double) = max(a, max(b, c))
}
