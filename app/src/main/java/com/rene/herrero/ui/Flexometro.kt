package com.rene.herrero.ui

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rene.herrero.model.fmt
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Cómo se ve y se mueve la cinta según la unidad y el rango de la medida. */
private class TapeScale(
    /** dp por milímetro. */
    val dpPerMm: Float,
    /** Raya más chica, raya mediana y número, en mm. */
    val minor: Double,
    val middle: Double,
    val label: Double,
    /** Cada cuánto va un número en rojo (decenas o pies). */
    val red: Double,
    /** Paso al arrastrar y paso de los botones − y +. */
    val step: Double,
    val fine: Double,
)

private fun tapeScale(min: Double, max: Double, u: LengthUnit): TapeScale {
    val range = max - min
    val dp = when {
        range > 900 -> 1.35f
        range > 250 -> 2.5f
        range > 60 -> 5f
        else -> 8f
    }
    if (u == LengthUnit.IN) {
        val i = 25.4
        return TapeScale(
            dp, minor = if (dp < 2f) i / 4 else if (dp < 5f) i / 8 else i / 16, middle = i / 2, label = i, red = i * 12,
            step = if (range > 600) i / 4 else i / 8, fine = i / 16,
        )
    }
    return TapeScale(
        dp, minor = if (dp < 2f) 10.0 else if (dp < 5f) 5.0 else 1.0, middle = if (dp < 5f) 10.0 else 5.0,
        label = if (dp < 2f) 50.0 else if (dp < 5f && u == LengthUnit.MM) 20.0 else 10.0, red = 100.0,
        step = if (range > 600) 5.0 else 1.0, fine = 1.0,
    )
}

/** Redondea a pasos de [step] sin salirse del rango. */
internal fun snapStep(v: Double, step: Double, min: Double, max: Double): Double =
    (Math.round(v / step) * step).coerceIn(min, max)

/**
 * Medida con flexómetro: la cinta corre debajo de una marca fija. Se arrastra para cambiar la medida,
 * los botones − y + la afinan, y al tocar el número se escribe. Todo en mm por dentro.
 */
@Composable
fun Flexometro(
    label: String,
    value: Double,
    min: Double,
    max: Double,
    onValue: (Double) -> Unit,
    modifier: Modifier = Modifier,
    help: String = "",
) {
    val unit = Units.unit
    val scale = remember(min, max, unit) { tapeScale(min, max, unit) }
    var typing by remember { mutableStateOf(false) }

    Column(modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Row(
                Modifier.clip(MaterialTheme.shapes.extraSmall).clickable(onClickLabel = "Escribir $label", role = Role.Button) { typing = true }
                    .heightIn(min = 44.dp).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(Units.len(value, unit), style = MaterialTheme.typography.headlineSmall)
                Icon(
                    HIcons.Pencil, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp).size(16.dp),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TapeButton(HIcons.Minus, "Menos, $label", value > min + 1e-6) { onValue((value - scale.fine).coerceIn(min, max)) }
            Tape(label, value, min, max, scale, unit, onValue, Modifier.weight(1f))
            TapeButton(HIcons.Plus, "Más, $label", value < max - 1e-6) { onValue((value + scale.fine).coerceIn(min, max)) }
        }
        if (help.isNotEmpty()) {
            Text(
                help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }

    if (typing) WriteLengthDialog(label, value, min, max, unit, onDismiss = { typing = false }) { onValue(it); typing = false }
}

@Composable
private fun TapeButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.width(46.dp).height(52.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, contentDescription = label, modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.3f),
        )
    }
}

@Composable
private fun Tape(
    label: String,
    value: Double,
    min: Double,
    max: Double,
    scale: TapeScale,
    unit: LengthUnit,
    onValue: (Double) -> Unit,
    modifier: Modifier,
) {
    val taller = MaterialTheme.taller
    val off = MaterialTheme.colorScheme.surfaceContainerHighest
    val pos = remember { Animatable(value.toFloat()) }
    var moving by remember { mutableStateOf(false) }
    val sent = remember { doubleArrayOf(value) }
    val emit by rememberUpdatedState(onValue)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val still = LocalInspectionMode.current

    LaunchedEffect(value) {
        sent[0] = value
        if (!moving && abs(pos.value - value) > 0.01) {
            if (still) pos.snapTo(value.toFloat()) else pos.animateTo(value.toFloat(), tween(160))
        }
    }
    LaunchedEffect(min, max) { pos.updateBounds(min.toFloat(), max.toFloat()) }

    fun report(mm: Float) {
        val s = snapStep(mm.toDouble(), scale.step, min, max)
        if (abs(s - sent[0]) > 1e-6) {
            sent[0] = s
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            emit(s)
        }
    }

    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val pxPerMm = scale.dpPerMm * density
    val drag = rememberDraggableState { dx ->
        scope.launch {
            pos.snapTo((pos.value - dx / pxPerMm).coerceIn(min.toFloat(), max.toFloat()))
            report(pos.value)
        }
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    Canvas(
        modifier.height(52.dp).clipToBounds()
            .draggable(
                drag, Orientation.Horizontal,
                onDragStarted = { moving = true; pos.stop() },
                onDragStopped = { v ->
                    pos.animateDecay(-v / pxPerMm, exponentialDecay(frictionMultiplier = 2.4f)) { report(this.value) }
                    pos.animateTo(sent[0].toFloat(), tween(120))
                    moving = false
                },
            )
            .semantics {
                contentDescription = label
                stateDescription = Units.len(value, unit)
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), min.toFloat()..max.toFloat())
                setProgress { v -> onValue(snapStep(v.toDouble(), scale.fine, min, max)); true }
            },
    ) {
        val w = size.width
        val h = size.height
        val u = density
        val mid = w / 2
        fun x(mm: Double) = mid + ((mm - pos.value) * pxPerMm).toFloat()
        val from = pos.value - mid / pxPerMm
        val to = pos.value + mid / pxPerMm

        // Cinta: amarilla, un poco curvada
        drawRect(
            Brush.verticalGradient(
                0f to lerp(taller.tape, taller.tapeEdge, 0.55f), 0.16f to taller.tape,
                0.42f to lerp(taller.tape, Color.White, 0.28f), 0.75f to taller.tape, 1f to taller.tapeEdge,
            ),
        )
        // Rayas y números
        val first = floor(from / scale.minor).toInt().coerceAtLeast(0)
        val last = ceil(to / scale.minor).toInt()
        paint.typeface = PlanRenderer.typeface
        paint.textAlign = Paint.Align.CENTER
        fun every(mm: Double, n: Double): Boolean { val k = mm / n; return abs(k - Math.round(k)) < 1e-4 }
        for (i in first..last) {
            val mm = i * scale.minor
            val px = x(mm)
            val numbered = every(mm, scale.label)
            val len = if (numbered) 17f * u else if (every(mm, scale.middle)) 12f * u else 7f * u
            drawRect(taller.onTape, Offset(px - 0.6f * u, 0f), Size(1.2f * u, len))
            if (numbered && i > 0) {
                val red = every(mm, scale.red)
                val txt = when (unit) {
                    LengthUnit.IN -> (mm / 25.4).roundToInt().toString()
                    LengthUnit.MM -> mm.roundToInt().toString()
                    LengthUnit.CM -> (mm / 10).roundToInt().toString()
                }
                paint.color = (if (red) taller.tapeRed else taller.onTape).toArgb()
                paint.textSize = (if (red) 21f else 17f) * u
                drawIntoCanvas { it.nativeCanvas.drawText(txt, px, 38f * u, paint) }
            }
        }
        // Fuera del rango no hay cinta
        val x0 = x(min); val x1 = x(max)
        if (x0 > 0f) drawRect(off.copy(alpha = 0.82f), Offset.Zero, Size(x0, h))
        if (x1 < w) drawRect(off.copy(alpha = 0.82f), Offset(x1, 0f), Size(w - x1, h))
        // Gancho de la punta
        val zero = x(0.0)
        if (zero > 0f) {
            drawRect(off, Offset.Zero, Size(zero, h))
            drawRect(Color(0xFF8A949B), Offset(zero - 5f * u, 0f), Size(5f * u, h))
            drawCircle(Color(0xFF8A949B), 2.2f * u, Offset(zero + 8f * u, h * 0.82f))
            drawCircle(Color(0xFF8A949B), 2.2f * u, Offset(zero + 18f * u, h * 0.82f))
        }
        // Marca fija: arriba sobre las rayas y abajo, para no tapar el número que se está leyendo
        drawRect(taller.onTape, Offset(mid - 1.25f * u, 0f), Size(2.5f * u, 20f * u))
        drawPath(
            Path().apply { moveTo(mid - 8f * u, 0f); lineTo(mid + 8f * u, 0f); lineTo(mid, 10f * u); close() },
            taller.onTape,
        )
        drawPath(
            Path().apply { moveTo(mid - 6f * u, h); lineTo(mid + 6f * u, h); lineTo(mid, h - 7f * u); close() },
            taller.onTape,
        )
    }
}

/** Escribir la medida exacta, con aviso si se sale del rango. */
@Composable
private fun WriteLengthDialog(label: String, value: Double, min: Double, max: Double, unit: LengthUnit, onDismiss: () -> Unit, onDone: (Double) -> Unit) {
    var text by remember { mutableStateOf(Units.editText(value, unit)) }
    val focus = remember { FocusRequester() }
    val mm = text.replace(',', '.').trim().toDoubleOrNull()?.let { Units.toMm(it, unit) }
    val ok = mm != null && mm >= min - 0.05 && mm <= max + 0.05
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                suffix = { Text(unit.suffix) },
                singleLine = true,
                isError = text.isNotBlank() && !ok,
                supportingText = { Text("De ${Units.num(min, unit)} a ${Units.len(max, unit)}") },
                textStyle = MaterialTheme.typography.headlineSmall,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (ok) onDone(mm!!.coerceIn(min, max)) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = { onDone(mm!!.coerceIn(min, max)) }, enabled = ok) { Text("Usar medida") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Cantidad entera: cajones, niveles, travesaños. */
@Composable
fun Contador(label: String, value: Int, min: Int, max: Int, onValue: (Int) -> Unit, modifier: Modifier = Modifier, help: String = "") =
    Escalon(label, "$value", value > min, value < max, { onValue(value - 1) }, { onValue(value + 1) }, modifier, help)

/** Lo que se come el disco o la sierra: de medio en medio milímetro. */
@Composable
fun GruesoDeCorte(label: String, mm: Double, onValue: (Double) -> Unit, modifier: Modifier = Modifier, help: String = "") {
    fun to(v: Double) = onValue(snapStep(v, 0.5, 0.0, 10.0))
    Escalon(label, "${fmt(mm)} mm", mm > 0.0, mm < 10.0, { to(mm - 0.5) }, { to(mm + 0.5) }, modifier, help)
}

/** Valor entre dos botones, − y +. */
@Composable
private fun Escalon(
    label: String, text: String, canLess: Boolean, canMore: Boolean, onLess: () -> Unit, onMore: () -> Unit,
    modifier: Modifier, help: String,
) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (help.isNotEmpty()) Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.clip(MaterialTheme.shapes.small), verticalAlignment = Alignment.CenterVertically) {
            TapeButton(HIcons.Minus, "Menos, $label", canLess, onLess)
            Box(
                Modifier.widthIn(min = 56.dp).height(52.dp).background(MaterialTheme.taller.tape).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(text, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.taller.onTape, maxLines = 1) }
            TapeButton(HIcons.Plus, "Más, $label", canMore, onMore)
        }
    }
}
