package com.rene.herrero.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.rene.herrero.model.BarLayout
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileType
import com.rene.herrero.model.USEFUL_LEFTOVER
import com.rene.herrero.model.fmt
import kotlin.math.max
import kotlin.math.min

/** Colores de los grupos de corte (A, B, C…). Sin amarillo: ese es para la pieza seleccionada. */
object TubeColors {
    private val palette = intArrayOf(
        0xFF7DBCCB.toInt(), 0xFFEFA766.toInt(), 0xFF93BF83.toInt(), 0xFFC6A0D4.toInt(),
        0xFFE59089.toInt(), 0xFF8FAAE3.toInt(), 0xFFC3B08F.toInt(), 0xFF62BFA4.toInt(),
        0xFFDB94B8.toInt(), 0xFFAEB96A.toInt(), 0xFFA3AEB8.toInt(), 0xFFD3A0A0.toInt(),
    )
    fun of(index: Int): Int = palette[((index % palette.size) + palette.size) % palette.size]
}

/** Zona tocable de una pieza dentro del dibujo de un tubo. */
class TubeSeg(val id: String, val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
    fun contains(x: Float, y: Float) = x in x0..x1 && y in y0..y1
}

/** Colores del dibujo de tubos para pantalla o para papel. [inside] = lo que se ve a través del hueco de una punta. */
class TubeStyle(
    val steel: Int,
    val edge: Int,
    val hole: Int,
    val text: Int,
    val dimText: Int,
    val selected: Int,
    val unit: Float,
    val inside: Int = hole,
) {
    companion object {
        fun screen(unit: Float, dark: Boolean = false) = if (dark) TubeStyle(
            steel = 0xFF8B959E.toInt(), edge = 0xFF0F1214.toInt(), hole = 0xFF0C0E10.toInt(),
            text = 0xFF101214.toInt(), dimText = 0xFFC3CCD3.toInt(), selected = 0xFFFFC629.toInt(), unit = unit, inside = 0xFF1B1F22.toInt(),
        ) else TubeStyle(
            steel = 0xFFAEB7BD.toInt(), edge = 0xFF1C2226.toInt(), hole = 0xFF23292D.toInt(),
            text = 0xFF16191C.toInt(), dimText = 0xFF545E66.toInt(), selected = 0xFFFFC629.toInt(), unit = unit, inside = 0xFFFFFFFF.toInt(),
        )
        fun print(unit: Float) = TubeStyle(
            steel = 0xFFB9C0C7.toInt(), edge = 0xFF222222.toInt(), hole = 0xFF444444.toInt(),
            text = 0xFF111111.toInt(), dimText = 0xFF444444.toInt(), selected = 0xFFE8650A.toInt(), unit = unit, inside = 0xFFFFFFFF.toInt(),
        )
    }
}

object TubeRenderer {
    /** Misma letra que las cotas del plano. */
    var typeface: android.graphics.Typeface? = null
        set(value) { field = value; text.typeface = value }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFakeBoldText = true }

    fun lighten(c: Int, k: Float): Int = mix(c, 0xFFFFFFFF.toInt(), k)
    fun darken(c: Int, k: Float): Int = mix(c, 0xFF000000.toInt(), k)

    private fun mix(a: Int, b: Int, k: Float): Int {
        fun ch(x: Int, s: Int) = (x shr s) and 0xFF
        val r = (ch(a, 16) + (ch(b, 16) - ch(a, 16)) * k).toInt()
        val g = (ch(a, 8) + (ch(b, 8) - ch(a, 8)) * k).toInt()
        val bl = (ch(a, 0) + (ch(b, 0) - ch(a, 0)) * k).toInt()
        return (a and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or bl
    }

    private fun isRound(p: Profile) = p.type == ProfileType.TUBO_REDONDO || p.type == ProfileType.REDONDO_SOLIDO
    private fun isHollow(p: Profile) = p.type == ProfileType.PTR_CUADRADO || p.type == ProfileType.PTR_RECTANGULAR ||
        p.type == ProfileType.TUBO_REDONDO

    /** Dibuja la sección del perfil (como se ve la punta del tubo) centrada en (cx, cy), dentro de un cuadro de lado s. */
    fun drawSection(c: Canvas, cx: Float, cy: Float, s: Float, p: Profile, st: TubeStyle) {
        val big = max(p.sectionW, p.sectionH).coerceAtLeast(1.0)
        val k = (s / big).toFloat()
        val w = (p.sectionW * k).toFloat()
        val h = (p.sectionH * k).toFloat().coerceAtLeast(s * 0.12f)
        val t = (p.t * k).toFloat().coerceAtLeast(s * 0.08f)
        fill.shader = null
        fill.color = st.steel
        stroke.color = st.edge
        stroke.strokeWidth = max(1f, s * 0.04f)
        val l = cx - w / 2; val tp = cy - h / 2; val r = cx + w / 2; val b = cy + h / 2
        when (p.type) {
            ProfileType.TUBO_REDONDO, ProfileType.REDONDO_SOLIDO -> {
                c.drawCircle(cx, cy, w / 2, fill)
                c.drawCircle(cx, cy, w / 2, stroke)
                if (p.type == ProfileType.TUBO_REDONDO) {
                    fill.color = st.inside
                    c.drawCircle(cx, cy, (w / 2 - t).coerceAtLeast(1f), fill)
                }
            }
            ProfileType.ANGULO -> {
                val path = Path().apply {
                    moveTo(l, tp); lineTo(l + t, tp); lineTo(l + t, b - t); lineTo(r, b - t); lineTo(r, b); lineTo(l, b); close()
                }
                c.drawPath(path, fill); c.drawPath(path, stroke)
            }
            ProfileType.CANAL -> {
                val path = Path().apply {
                    moveTo(l, tp); lineTo(l + t, tp); lineTo(l + t, b - t); lineTo(r - t, b - t); lineTo(r - t, tp)
                    lineTo(r, tp); lineTo(r, b); lineTo(l, b); close()
                }
                c.drawPath(path, fill); c.drawPath(path, stroke)
            }
            else -> {
                c.drawRect(l, tp, r, b, fill)
                c.drawRect(l, tp, r, b, stroke)
                if (isHollow(p)) {
                    fill.color = st.inside
                    c.drawRect(l + t, tp + t, r - t, b - t, fill)
                }
            }
        }
    }

    /**
     * Dibuja un tramo comercial como tubo en perspectiva con cada pieza pintada encima.
     * Regresa las zonas tocables de cada pieza.
     */
    fun drawTube(
        c: Canvas,
        left: Float, top: Float, width: Float, height: Float,
        p: Profile,
        bar: BarLayout,
        colorOf: (String) -> Int,
        labelOf: (String) -> String,
        cutsOf: (String) -> Pair<Int, Int>,
        selectedId: String?,
        st: TubeStyle,
    ): List<TubeSeg> {
        val u = st.unit
        val round = isRound(p)
        // Grosor visual proporcional al perfil (una solera se ve delgada, un PTR de 2" grueso)
        val f = (p.sectionH / 50.8).toFloat().coerceIn(0.38f, 1f)
        val fh = height * 0.68f * f
        val d = if (round) fh * 0.28f else fh * 0.42f
        val topY = top + (height - fh - d) / 2
        val faceTop = topY + d
        val faceBot = faceTop + fh
        val length = width - d - 2 * u
        val k = (length / bar.stock).toFloat()
        val x0 = left
        val xEnd = left + length

        fun gradient(color: Int): Shader = LinearGradient(
            0f, faceTop, 0f, faceBot,
            intArrayOf(darken(color, 0.25f), lighten(color, 0.4f), color, darken(color, 0.4f)),
            floatArrayOf(0f, 0.28f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )

        // Tubo completo en acero
        if (round) {
            fill.shader = gradient(st.steel)
            c.drawRect(x0, faceTop, xEnd, faceBot, fill)
            fill.shader = null
        } else {
            fill.shader = null
            fill.color = lighten(st.steel, 0.25f)
            c.drawPath(topFace(x0, xEnd, faceTop, topY, d), fill)
            fill.color = st.steel
            c.drawRect(x0, faceTop, xEnd, faceBot, fill)
        }

        // Piezas
        val segs = ArrayList<TubeSeg>()
        text.textAlign = Paint.Align.CENTER
        text.textSize = min(14f * u, fh * 0.7f)
        var x = x0
        stroke.strokeWidth = 0.8f * u
        var selectedPath: Path? = null
        for (i in bar.pieces.indices) {
            val len = bar.pieces[i]
            val id = bar.ids.getOrNull(i) ?: ""
            val pw = (len * k).toFloat()
            val (ca, cb) = cutsOf(id)
            val sA = if (ca == 45) min(fh * 0.55f, pw * 0.3f) else 0f
            val sB = if (cb == 45) min(fh * 0.55f, pw * 0.3f) else 0f
            val color = colorOf(id)
            val front = Path().apply {
                moveTo(x + sA, faceTop); lineTo(x + pw - sB, faceTop); lineTo(x + pw, faceBot); lineTo(x, faceBot); close()
            }
            if (!round) {
                fill.shader = null
                fill.color = lighten(color, 0.35f)
                val tf = topFace(x + sA, x + pw - sB, faceTop, topY, d)
                c.drawPath(tf, fill)
                stroke.color = st.edge
                c.drawPath(tf, stroke)
                fill.color = color
                c.drawPath(front, fill)
            } else {
                fill.shader = gradient(color)
                c.drawPath(front, fill)
                fill.shader = null
            }
            stroke.color = st.edge
            c.drawPath(front, stroke)
            if (id.isNotEmpty() && id == selectedId) selectedPath = front

            val letter = labelOf(id)
            val full = "$letter ${Units.num(len)}"
            val label = when {
                text.measureText(full) < pw - 6 * u -> full
                text.measureText(letter) < pw - 3 * u -> letter
                else -> ""
            }
            if (label.isNotEmpty()) {
                text.color = st.text
                c.drawText(label, x + pw / 2, (faceTop + faceBot) / 2 + text.textSize * 0.36f, text)
            }
            segs += TubeSeg(id, x, topY, x + pw, faceBot)
            x += pw
            // Lo que se come el disco
            val kw = max((bar.kerf * k).toFloat(), 1.2f * u)
            if (x < xEnd) {
                fill.color = st.hole
                c.drawRect(x, faceTop, min(x + kw, xEnd), faceBot, fill)
            }
            x += (bar.kerf * k).toFloat()
        }

        // Sobrante rayado
        if (xEnd - x > 1f) {
            c.save()
            c.clipRect(RectF(x, topY, xEnd, faceBot))
            stroke.color = darken(st.steel, 0.35f)
            stroke.strokeWidth = 1f * u
            var hx = x - fh
            while (hx < xEnd + fh) {
                c.drawLine(hx, faceBot, hx + fh, faceTop, stroke)
                hx += 6f * u
            }
            c.restore()
            val left2 = bar.leftover
            val msg = if (left2 >= USEFUL_LEFTOVER) "sobra ${Units.len(left2)}" else "desperdicio"
            text.textSize = min(13f * u, fh * 0.66f)
            if (text.measureText(msg) < xEnd - x - 6 * u) {
                text.color = st.text
                c.drawText(msg, (x + xEnd) / 2, (faceTop + faceBot) / 2 + text.textSize * 0.36f, text)
            }
        }

        // Punta del tubo (se ve la sección)
        if (round) {
            val cy = (faceTop + faceBot) / 2
            val oval = RectF(xEnd - d * 0.55f, faceTop, xEnd + d * 0.55f, faceBot)
            fill.shader = null
            fill.color = darken(st.steel, 0.15f)
            c.drawOval(oval, fill)
            stroke.color = st.edge
            c.drawOval(oval, stroke)
            if (isHollow(p)) {
                val hw = d * 0.55f * 0.62f; val hh = fh / 2 * 0.62f
                fill.color = st.hole
                c.drawOval(RectF(xEnd - hw, cy - hh, xEnd + hw, cy + hh), fill)
            }
        } else {
            val cap = Path().apply {
                moveTo(xEnd, faceTop); lineTo(xEnd + d, topY); lineTo(xEnd + d, topY + fh); lineTo(xEnd, faceBot); close()
            }
            fill.shader = null
            fill.color = darken(st.steel, 0.3f)
            c.drawPath(cap, fill)
            stroke.color = st.edge
            c.drawPath(cap, stroke)
            if (isHollow(p)) {
                // Hueco: misma forma reducida hacia el centro de la tapa
                val cx = xEnd + d / 2; val cy = (faceTop + topY + fh) / 2
                val s = 0.58f
                fun px(v: Float) = cx + (v - cx) * s
                fun py(v: Float) = cy + (v - cy) * s
                val hole = Path().apply {
                    moveTo(px(xEnd), py(faceTop)); lineTo(px(xEnd + d), py(topY))
                    lineTo(px(xEnd + d), py(topY + fh)); lineTo(px(xEnd), py(faceBot)); close()
                }
                fill.color = st.hole
                c.drawPath(hole, fill)
            }
        }
        // Contorno general
        stroke.color = st.edge
        stroke.strokeWidth = 1f * u
        c.drawRect(x0, faceTop, xEnd, faceBot, stroke)

        selectedPath?.let {
            stroke.color = st.selected
            stroke.strokeWidth = 3f * u
            c.drawPath(it, stroke)
        }
        text.textAlign = Paint.Align.LEFT
        return segs
    }

    private fun topFace(xa: Float, xb: Float, faceTop: Float, topY: Float, d: Float): Path = Path().apply {
        moveTo(xa, faceTop); lineTo(xa + d, topY); lineTo(xb + d, topY); lineTo(xb, faceTop); close()
    }
}
