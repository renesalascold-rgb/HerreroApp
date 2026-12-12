@file:OptIn(ExperimentalMaterial3Api::class)

package com.rene.herrero.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.fillMaxSize
import com.rene.herrero.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rene.herrero.model.Design
import com.rene.herrero.model.Profile
import com.rene.herrero.model.fmt

val Orange = Color(0xFFFF8A3D)

/**
 * Paleta "taller": grafito neutro (60 %), acero (30 %) y naranja de chispa solo para
 * la acción principal y lo seleccionado (10 %).
 */
val HerreroColors = darkColorScheme(
    primary = Orange,
    onPrimary = Color(0xFF1B0D03),
    primaryContainer = Color(0xFF2A2F35),
    onPrimaryContainer = Color(0xFFF1F3F5),
    secondary = Color(0xFFA9B6C3),
    onSecondary = Color(0xFF12161A),
    secondaryContainer = Color(0xFF2C343D),
    onSecondaryContainer = Color(0xFFE3E9EF),
    tertiary = Color(0xFFFFB27A),
    onTertiary = Color(0xFF2A1404),
    background = Color(0xFF111214),
    onBackground = Color(0xFFECEDEF),
    surface = Color(0xFF111214),
    onSurface = Color(0xFFECEDEF),
    surfaceVariant = Color(0xFF24272B),
    onSurfaceVariant = Color(0xFF9CA3AB),
    surfaceContainerLowest = Color(0xFF0B0C0D),
    surfaceContainerLow = Color(0xFF16181A),
    surfaceContainer = Color(0xFF1A1C1F),
    surfaceContainerHigh = Color(0xFF1F2225),
    surfaceContainerHighest = Color(0xFF272A2E),
    outline = Color(0xFF3A3F45),
    outlineVariant = Color(0xFF2A2E33),
    error = Color(0xFFFF6B6B),
)

private val Fira = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.fira_regular, FontWeight.Normal),
    androidx.compose.ui.text.font.Font(R.font.fira_medium, FontWeight.Medium),
    androidx.compose.ui.text.font.Font(R.font.fira_semibold, FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(R.font.fira_bold, FontWeight.Bold),
)

/** Fira Sans: técnica y legible, con números tabulares para las medidas. */
val HerreroType: androidx.compose.material3.Typography = run {
    val base = androidx.compose.material3.Typography()
    fun androidx.compose.ui.text.TextStyle.f(w: FontWeight? = null, ls: Double? = null) = copy(
        fontFamily = Fira,
        fontWeight = w ?: fontWeight,
        letterSpacing = ls?.let { androidx.compose.ui.unit.TextUnit(it.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp) } ?: letterSpacing,
        fontFeatureSettings = "tnum",
    )
    androidx.compose.material3.Typography(
        displayLarge = base.displayLarge.f(FontWeight.Bold), displayMedium = base.displayMedium.f(FontWeight.Bold), displaySmall = base.displaySmall.f(FontWeight.Bold),
        headlineLarge = base.headlineLarge.f(FontWeight.Bold, -0.5), headlineMedium = base.headlineMedium.f(FontWeight.Bold, -0.3), headlineSmall = base.headlineSmall.f(FontWeight.SemiBold, -0.2),
        titleLarge = base.titleLarge.f(FontWeight.SemiBold, -0.2), titleMedium = base.titleMedium.f(FontWeight.SemiBold, 0.0), titleSmall = base.titleSmall.f(FontWeight.SemiBold, 0.0),
        bodyLarge = base.bodyLarge.f(ls = 0.1), bodyMedium = base.bodyMedium.f(ls = 0.1), bodySmall = base.bodySmall.f(ls = 0.2),
        labelLarge = base.labelLarge.f(FontWeight.SemiBold, 0.1), labelMedium = base.labelMedium.f(FontWeight.Medium, 0.3), labelSmall = base.labelSmall.f(FontWeight.Medium, 0.4),
    )
}

/** Encabezado de sección: pequeño, en mayúsculas y gris, para ordenar sin gritar. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
        )
        action?.invoke()
    }
}

/** Dato grande con su etiqueta (resúmenes de cortes y tubos). */
@Composable
fun Metric(value: String, label: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Column(
        modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

/** Tarjeta plana con borde fino: la superficie estándar de la app. */
@Composable
fun Panel(modifier: Modifier = Modifier, padding: androidx.compose.ui.unit.Dp = 16.dp, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.material3.Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) { Column(Modifier.padding(padding), content = content) }
}

/** Tema de HerreroApp: úsalo alrededor de cualquier pantalla. */
@Composable
fun HerreroTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = HerreroColors, shapes = HerreroShapes, typography = HerreroType) {
        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground, content = content)
    }
}

val HerreroShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

/** Ilustración de cada tema de la guía (dibujadas en art/illustrations.py). */
fun guideImage(id: String): Int = when (id) {
    "seguridad" -> R.drawable.ill_guia_seguridad
    "procesos" -> R.drawable.ill_guia_procesos
    "electrodos" -> R.drawable.ill_guia_electrodos
    "tecnica" -> R.drawable.ill_guia_tecnica
    "armado" -> R.drawable.ill_guia_armado
    "minimalista" -> R.drawable.ill_guia_minimalista
    "acabado" -> R.drawable.ill_guia_acabado
    "herramientas" -> R.drawable.ill_guia_herramientas
    "mecanismos" -> R.drawable.ill_guia_mecanismos
    "glosario" -> R.drawable.ill_guia_glosario
    else -> R.drawable.ill_guia_ajuste
}

/** Imagen recortada con un degradado que se funde con el fondo (abajo o a la izquierda). */
@Composable
fun Illustration(res: Int, modifier: Modifier = Modifier, fadeBottom: Boolean = false, fadeLeft: Boolean = false) {
    Box(modifier) {
        Image(
            painter = painterResource(res),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        val bg = MaterialTheme.colorScheme.background
        if (fadeBottom) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to bg)))
        }
        if (fadeLeft) {
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to bg.copy(alpha = 0.92f), 0.55f to Color.Transparent)))
        }
    }
}

/** Etiqueta redonda pequeña. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier.background(color, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Campo numérico que no pelea con lo que el usuario va escribiendo. */
/**
 * Campo numérico que no pelea con lo que el usuario va escribiendo.
 * Con [suffix] = "mm" es una medida: [value] llega en mm, se muestra y se escribe
 * en la unidad elegida (cm por defecto) y [onValue] regresa mm.
 */
@Composable
fun NumberField(
    label: String,
    value: Double,
    onValue: (Double) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String = "mm",
) {
    val isLength = suffix == "mm"
    val u = Units.unit
    fun shown(v: Double) = if (isLength) Units.editText(v, u) else fmt(v)
    fun parse(s: String): Double? = s.replace(',', '.').toDoubleOrNull()?.let { if (isLength) Units.toMm(it, u) else it }
    var text by remember(u) { mutableStateOf(shown(value)) }
    LaunchedEffect(value, u) {
        val p = parse(text)
        if (p == null || kotlin.math.abs(p - value) > 0.05) text = shown(value)
    }
    OutlinedTextField(
        value = text,
        onValueChange = { s ->
            text = s
            parse(s)?.let(onValue)
        },
        label = if (label.isNotEmpty()) ({ Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }) else null,
        suffix = if (suffix.isNotEmpty()) ({ Text(if (isLength) u.suffix else suffix) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.titleMedium,
        shape = MaterialTheme.shapes.small,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = modifier,
    )
}

/** Ajusta un valor del deslizador a pasos cómodos: enteros, 1 mm o 10 mm según el rango. */
fun snapValue(v: Double, min: Double, max: Double, integer: Boolean): Double = when {
    integer -> Math.round(v).toDouble()
    max - min > 600 -> Math.round(v / 10.0) * 10.0
    else -> Math.round(v).toDouble()
}.coerceIn(min, max)

/** Medida con deslizador y campo para escribir el valor exacto. */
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
    Column(modifier.padding(vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            NumberField(
                "", value, { v -> if (v in min..max) onValue(v) },
                Modifier.width(if (integer) 92.dp else 112.dp), suffix = unit,
            )
        }
        androidx.compose.material3.Slider(
            value = value.toFloat().coerceIn(min.toFloat(), max.toFloat()),
            onValueChange = { onValue(snapValue(it.toDouble(), min, max, integer)) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = if (integer) ((max - min).toInt().coerceIn(0, 30) - 1).coerceAtLeast(0) else 0,
            colors = androidx.compose.material3.SliderDefaults.colors(
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                activeTickColor = MaterialTheme.colorScheme.onPrimary,
                inactiveTickColor = MaterialTheme.colorScheme.outline,
            ),
        )
        if (help.isNotEmpty()) {
            Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Selector simple con menú desplegable. */
@Composable
fun <T> Picker(
    label: String,
    options: List<T>,
    selected: T,
    text: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text(selected), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { o ->
                    DropdownMenuItem(text = { Text(text(o)) }, onClick = { onSelect(o); open = false })
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    SectionLabel(text, modifier.padding(top = 10.dp, bottom = 4.dp))
}

/** Miniatura del diseño en 3D, sin cotas. */
@Composable
fun DesignThumb(
    design: Design,
    profileOf: (String) -> Profile,
    modifier: Modifier = Modifier,
    view: PlanView = PlanView.ISO,
    camera: Camera = Camera(),
) {
    val density = LocalDensity.current.density
    Canvas(modifier) {
        drawIntoCanvas { c ->
            PlanRenderer.draw(
                c.nativeCanvas, 0f, 0f, size.width, size.height, design, profileOf,
                view, camera, null, PlanStyle.screen(density), showDims = false,
            )
        }
    }
}

fun money(v: Double): String = "$" + String.format(java.util.Locale.US, "%,.2f", v)
fun kg(v: Double): String = String.format(java.util.Locale.US, "%.1f kg", v)
fun meters(mm: Double): String = if (Units.unit == LengthUnit.IN) String.format(java.util.Locale.US, "%.1f ft", mm / 304.8)
    else String.format(java.util.Locale.US, "%.2f m", mm / 1000.0)

/** Descripción de un perfil con la medida exterior en la unidad elegida y la pared en mm (como se vende). */
fun profileDesc(p: com.rene.herrero.model.Profile): String = when (p.type) {
    com.rene.herrero.model.ProfileType.SOLERA -> "${Units.len(p.a)} × ${fmt(p.t)} mm"
    com.rene.herrero.model.ProfileType.CUADRADO_SOLIDO, com.rene.herrero.model.ProfileType.REDONDO_SOLIDO -> Units.len(p.a)
    com.rene.herrero.model.ProfileType.PTR_CUADRADO, com.rene.herrero.model.ProfileType.TUBO_REDONDO -> "${Units.len(p.a)}, pared ${fmt(p.t)} mm"
    else -> "${Units.num(p.a)} × ${Units.len(p.bb)}, pared ${fmt(p.t)} mm"
}
