package com.rene.herrero.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rene.herrero.model.Design
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileType
import com.rene.herrero.model.fmt
import kotlin.math.roundToInt

/** Margen lateral de todas las pantallas. */
val Edge = 20.dp

/** Para filas que se deslizan dentro de una lista con margen: las deja llegar a las orillas de la pantalla. */
fun Modifier.bleed(side: Dp = Edge) = layout { m, c ->
    val e = side.roundToPx()
    val w = c.maxWidth + 2 * e
    val p = m.measure(c.copy(minWidth = w, maxWidth = w))
    layout(c.maxWidth, p.height) { p.place(-e, 0) }
}

/**
 * Dibujo y controles: uno sobre otro con el teléfono parado ([fraction] es la altura del dibujo),
 * lado a lado si la pantalla es más ancha que alta.
 */
@Composable
fun Panes(fraction: Float, modifier: Modifier = Modifier, picture: @Composable BoxScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxWidth > 560.dp && maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(if (fraction > 0.6f) 2.2f else 1f).fillMaxHeight(), content = picture)
                Column(Modifier.weight(1f).fillMaxHeight(), content = content)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(fraction), content = picture)
                Column(Modifier.weight(1f).fillMaxWidth(), content = content)
            }
        }
    }
}

/** El botón de atrás del celular primero cierra lo que esté abierto en la pantalla. */
@Composable
fun OnBack(enabled: Boolean, action: () -> Unit) {
    if (!LocalInspectionMode.current) BackHandler(enabled, action)
}

// ------------------------------------------------------------------ Encabezados

/** Título grande de las pantallas principales. */
@Composable
fun ScreenTitle(title: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(start = Edge, end = 8.dp, top = 10.dp, bottom = 10.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f).semantics { heading() })
        actions()
    }
}

/** Barra con flecha de regreso para pantallas de detalle. Sin [title] el nombre va en el contenido. */
@Composable
fun BackBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, onTitle: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(HIcons.Back, contentDescription = "Regresar") }
        if (title.isEmpty()) {
            Spacer(Modifier.weight(1f))
        } else {
            Text(
                title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
                    .then(if (onTitle != null) Modifier.clip(MaterialTheme.shapes.extraSmall).clickable(onClickLabel = "Cambiar nombre", onClick = onTitle) else Modifier)
                    .padding(horizontal = 6.dp, vertical = 10.dp).semantics { heading() },
            )
        }
        actions()
    }
}

/** Título de una sección dentro de la pantalla, con una acción opcional a la derecha. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        action?.invoke()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = SectionLabel(text, modifier.padding(top = 14.dp))

// ------------------------------------------------------------------ Barra de abajo

class BarItem(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/** Barra de navegación: lo elegido lleva detrás el amarillo del flexómetro, con las esquinas de la app. */
@Composable
fun BottomBar(items: List<BarItem>, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val taller = MaterialTheme.taller
    Surface(modifier.fillMaxWidth(), color = cs.surfaceContainer) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 6.dp, vertical = 4.dp).selectableGroup(),
        ) {
            items.forEach { i ->
                Column(
                    Modifier.weight(1f).heightIn(min = 62.dp).clip(MaterialTheme.shapes.small)
                        .selectable(i.selected, role = Role.Tab, onClick = i.onClick).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier.width(54.dp).height(30.dp).clip(MaterialTheme.shapes.small).background(if (i.selected) taller.tape else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { Icon(i.icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = if (i.selected) taller.onTape else cs.onSurfaceVariant) }
                    Text(
                        i.label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                        color = if (i.selected) cs.onSurface else cs.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Botones

/** La acción principal de la pantalla. Solo una a la vista: es la única en amarillo. */
@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 52.dp), shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.taller.tape, contentColor = MaterialTheme.taller.onTape),
    ) { ButtonLabel(text, icon) }
}

/** Acción secundaria. */
@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 52.dp), shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) { ButtonLabel(text, icon) }
}

@Composable
private fun ButtonLabel(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Enlace a otra parte: texto al ras del margen y una punta que dice hacia dónde va. */
@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = HIcons.Next) {
    Row(
        modifier.clip(MaterialTheme.shapes.extraSmall).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.padding(start = 6.dp).size(14.dp))
    }
}

/** Opción de una lista corta (filtros, dirección, material). Con [several] se pueden elegir varias. */
@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, several: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.heightIn(min = 44.dp).clip(MaterialTheme.shapes.small)
            .background(if (selected) MaterialTheme.taller.pick else cs.surfaceContainer)
            .then(if (selected) Modifier else Modifier.border(1.dp, cs.outlineVariant, MaterialTheme.shapes.small))
            .selectable(selected, role = if (several) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (selected) MaterialTheme.taller.onPick else cs.onSurface
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
    }
}

/** Interruptor de 2 a 4 posiciones (Foto / 3D, vistas del plano). */
@Composable
fun <T> Switcher(options: List<T>, selected: T, text: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.clip(MaterialTheme.shapes.small).background(cs.surfaceContainer)
            .border(1.dp, cs.outlineVariant, MaterialTheme.shapes.small).padding(3.dp).selectableGroup(),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                (if (fill) Modifier.weight(1f) else Modifier).heightIn(min = 40.dp).clip(MaterialTheme.shapes.extraSmall)
                    .background(if (on) MaterialTheme.taller.pick else Color.Transparent)
                    .selectable(on, role = Role.Tab, onClick = { onSelect(o) })
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(text(o), style = MaterialTheme.typography.labelLarge, color = if (on) MaterialTheme.taller.onPick else cs.onSurfaceVariant, maxLines = 1) }
        }
    }
}

/** Sí / no con su explicación. Toda la fila se puede tocar. */
@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, help: String = "") {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (help.isNotEmpty()) Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.taller.onTape, checkedTrackColor = MaterialTheme.taller.tape, checkedBorderColor = MaterialTheme.taller.tape,
                uncheckedThumbColor = MaterialTheme.colorScheme.outline, uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}

// ------------------------------------------------------------------ Superficies y datos

/** Hoja de papel sobre la lámina: agrupa lo que va junto. */
@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(padding), content = content)
    }
}

/** Dato grande con su etiqueta. */
@Composable
fun Metric(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

/** Fila de datos separados por una raya. */
@Composable
fun MetricRow(items: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEachIndexed { i, (v, l) ->
            if (i > 0) Box(Modifier.width(1.dp).height(44.dp).background(MaterialTheme.colorScheme.outlineVariant).align(Alignment.CenterVertically))
            Metric(v, l, Modifier.weight(1f))
        }
    }
}

/** Renglón "concepto … valor". */
@Composable
fun Stat(label: String, value: String, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

/** Etiqueta chica con ícono, para las fotos del catálogo. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier.clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.taller.onTile.copy(alpha = 0.86f)).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
    }
}

/** Cuadrito con la letra de la pieza, del mismo color que en el dibujo. */
@Composable
fun LetterBadge(letter: String, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val ink = if (color.luminance() > 0.25f) Color(0xFF16191C) else Color(0xFFF0F2F3)
    Box(modifier.size(34.dp).clip(MaterialTheme.shapes.extraSmall).background(color), contentAlignment = Alignment.Center) {
        if (icon != null) Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
        else Text(letter, style = MaterialTheme.typography.titleLarge, color = ink, maxLines = 1)
    }
}

enum class NoteKind { TIP, WARNING, INFO }

/** Aviso dentro del contenido: consejo, peligro o dato. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, kind: NoteKind = NoteKind.TIP) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg, icon) = when (kind) {
        NoteKind.TIP -> Triple(cs.surfaceContainerHighest, cs.onSurface, HIcons.Tip)
        NoteKind.WARNING -> Triple(cs.tertiaryContainer, cs.onTertiaryContainer, HIcons.Warning)
        NoteKind.INFO -> Triple(cs.surfaceContainerHighest, cs.onSurface, HIcons.Tip)
    }
    Row(modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(bg).padding(14.dp)) {
        Icon(icon, contentDescription = when (kind) { NoteKind.WARNING -> "Cuidado"; else -> "Consejo" }, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = fg)
    }
}

/** Pantalla o lista vacía: qué falta y qué hacer. */
@Composable
fun EmptyState(title: String, text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 32.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

/** Línea de avance en tramos, uno por paso (o continua si son muchos). */
@Composable
fun Progress(done: Int, total: Int, modifier: Modifier = Modifier) {
    val on = MaterialTheme.taller.tape
    val off = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        if (total <= 0) return@Canvas
        val gap = if (total <= 24) 3.dp.toPx() else 0f
        val w = (size.width - gap * (total - 1)) / total
        for (i in 0 until total) {
            drawRect(
                if (i < done) on else off,
                topLeft = androidx.compose.ui.geometry.Offset(i * (w + gap), 0f),
                size = androidx.compose.ui.geometry.Size(w + if (gap == 0f) 0.5f else 0f, size.height),
            )
        }
    }
}

// ------------------------------------------------------------------ Imágenes

/** El diseño dibujado en 3D, sin cotas. [onTile] lo dibuja siempre claro, para ir junto a las fotos. */
@Composable
fun DesignThumb(
    design: Design,
    profileOf: (String) -> Profile,
    modifier: Modifier = Modifier,
    view: PlanView = PlanView.ISO,
    camera: Camera = Camera(),
    onTile: Boolean = false,
) {
    val density = LocalDensity.current.density
    val dark = MaterialTheme.taller.dark && !onTile
    Canvas(modifier) {
        drawIntoCanvas { c ->
            PlanRenderer.draw(
                c.nativeCanvas, 0f, 0f, size.width, size.height, design, profileOf,
                view, camera, null, PlanStyle.screen(density, dark), showDims = false,
            )
        }
    }
}

/** La punta de un perfil, a escala de [size]. */
@Composable
fun SectionIcon(profile: Profile, modifier: Modifier = Modifier, size: Dp = 34.dp) {
    val density = LocalDensity.current.density
    val dark = MaterialTheme.taller.dark
    Canvas(modifier.size(size)) {
        drawIntoCanvas { c ->
            val s = this.size.width
            TubeRenderer.drawSection(c.nativeCanvas, s / 2, s / 2, s * 0.86f, profile, TubeStyle.screen(density, dark))
        }
    }
}

// ------------------------------------------------------------------ Campos

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.onSurface,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
)

/** Nombre del campo, siempre a la vista y encima de él. */
@Composable
private fun FieldLabel(text: String) = Text(
    text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 4.dp).clearAndSetSemantics {},
)

/** Campo de texto con su etiqueta. [placeholder] solo da un ejemplo. */
@Composable
fun TextInput(label: String, value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier, singleLine: Boolean = true, placeholder: String = "") {
    Column(modifier.fillMaxWidth()) {
        FieldLabel(label)
        OutlinedTextField(
            value = value, onValueChange = onValue, singleLine = singleLine,
            placeholder = if (placeholder.isNotEmpty()) ({ Text(placeholder, maxLines = 1) }) else null,
            shape = MaterialTheme.shapes.small, colors = fieldColors(), modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

/**
 * Campo numérico que no pelea con lo que el usuario va escribiendo.
 * Con [suffix] = "mm" es una medida: [value] llega en mm, se muestra y se escribe
 * en la unidad elegida (cm por defecto) y [onValue] regresa mm.
 * Con [blankZero] un 0 se ve vacío (precios sin capturar). Sin [label] a la vista, [description]
 * es lo que lee el lector de pantalla.
 */
@Composable
fun NumberField(
    label: String,
    value: Double,
    onValue: (Double) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String = "mm",
    prefix: String = "",
    blankZero: Boolean = false,
    placeholder: String = "",
    description: String = "",
) {
    val isLength = suffix == "mm"
    val u = Units.unit
    fun shown(v: Double) = if (blankZero && v == 0.0) "" else if (isLength) Units.editText(v, u) else fmt(v)
    fun parse(s: String): Double? = if (blankZero && s.isBlank()) 0.0 else s.replace(',', '.').toDoubleOrNull()?.let { if (isLength) Units.toMm(it, u) else it }
    var text by remember(u) { mutableStateOf(shown(value)) }
    LaunchedEffect(value, u) {
        val p = parse(text)
        if (p == null || kotlin.math.abs(p - value) > 0.05) text = shown(value)
    }
    Column(modifier) {
        if (label.isNotEmpty()) FieldLabel(label)
        OutlinedTextField(
            value = text,
            onValueChange = { s ->
                text = s
                parse(s)?.let(onValue)
            },
            prefix = if (prefix.isNotEmpty()) ({ Text("$prefix ") }) else null,
            suffix = if (suffix.isNotEmpty()) ({ Text(if (isLength) u.suffix else suffix, maxLines = 1) }) else null,
            placeholder = if (placeholder.isNotEmpty()) ({ Text(placeholder, maxLines = 1) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.titleMedium,
            shape = MaterialTheme.shapes.small,
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = description.ifEmpty { label } },
        )
    }
}

/** El control que le toca a cada parámetro: flexómetro para medidas, contador para cantidades, barra para porcentajes. */
@Composable
fun ParamSlider(
    label: String,
    value: Double,
    min: Double,
    max: Double,
    onValue: (Double) -> Unit,
    modifier: Modifier = Modifier,
    unit: String = "mm",
    integer: Boolean = false,
    help: String = "",
) {
    when {
        integer -> Contador(label, value.roundToInt(), min.roundToInt(), max.roundToInt(), { onValue(it.toDouble()) }, modifier, help)
        unit == "mm" -> Flexometro(label, value, min, max, onValue, modifier, help)
        else -> Column(modifier.padding(vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("${value.roundToInt()} $unit", style = MaterialTheme.typography.headlineSmall)
            }
            PlainSlider(value.toFloat(), { onValue(it.roundToInt().toDouble()) }, min.toFloat()..max.toFloat())
            if (help.isNotEmpty()) Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Barra deslizable sencilla (porcentajes, separar piezas). */
@Composable
fun PlainSlider(value: Float, onValue: (Float) -> Unit, range: ClosedFloatingPointRange<Float> = 0f..1f, modifier: Modifier = Modifier) {
    Slider(
        value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValue, valueRange = range, modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.onSurface, activeTrackColor = MaterialTheme.taller.tape,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
    )
}

/** Selector con menú desplegable. [lead] dibuja algo a la izquierda de cada opción. */
@Composable
fun <T> Picker(
    label: String,
    options: List<T>,
    selected: T,
    text: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    detail: ((T) -> String)? = null,
    lead: (@Composable (T) -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label.isNotEmpty()) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        }
        Box {
            Surface(
                onClick = { open = true }, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (lead != null) { lead(selected); Spacer(Modifier.width(12.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(text(selected), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (detail != null) {
                            Text(detail(selected), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Icon(HIcons.Down, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                options.forEach { o ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(text(o), style = MaterialTheme.typography.titleSmall)
                                if (detail != null) Text(detail(o), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        leadingIcon = if (lead != null) ({ lead(o) }) else null,
                        trailingIcon = if (o == selected) ({ Icon(HIcons.Check, contentDescription = "Elegido", modifier = Modifier.size(20.dp)) }) else null,
                        onClick = { onSelect(o); open = false },
                    )
                }
            }
        }
    }
}

/** Perfil de acero con el dibujo de su punta. */
@Composable
fun ProfilePicker(label: String, options: List<Profile>, selected: Profile, onSelect: (Profile) -> Unit, modifier: Modifier = Modifier) =
    Picker(label, options, selected, { it.name }, onSelect, modifier, detail = { profileDesc(it) }, lead = { SectionIcon(it, size = 28.dp) })

// ------------------------------------------------------------------ Formatos

fun money(v: Double): String = "$" + String.format(java.util.Locale.US, "%,.2f", v)
fun kg(v: Double): String = String.format(java.util.Locale.US, "%.1f kg", v)
fun meters(mm: Double): String = if (Units.unit == LengthUnit.IN) String.format(java.util.Locale.US, "%.1f ft", mm / 304.8)
    else if (mm % 1000.0 == 0.0) "${(mm / 1000).roundToInt()} m" else String.format(java.util.Locale.US, "%.2f m", mm / 1000.0)

/** "1 tubo", "3 tubos". */
fun count(n: Int, one: String, many: String = one + "s"): String = "$n ${if (n == 1) one else many}"

/** Descripción de un perfil con la medida exterior en la unidad elegida y la pared en mm (como se vende). */
fun profileDesc(p: Profile): String = when (p.type) {
    ProfileType.SOLERA -> "${Units.len(p.a)} × ${fmt(p.t)} mm"
    ProfileType.CUADRADO_SOLIDO, ProfileType.REDONDO_SOLIDO -> Units.len(p.a)
    ProfileType.PTR_CUADRADO, ProfileType.TUBO_REDONDO -> "${Units.len(p.a)}, pared ${fmt(p.t)} mm"
    else -> "${Units.num(p.a)} × ${Units.len(p.bb)}, pared ${fmt(p.t)} mm"
}
