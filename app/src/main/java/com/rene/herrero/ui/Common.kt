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

val Orange = Color(0xFFFF7A1A)

val HerreroColors = darkColorScheme(
    primary = Orange,
    onPrimary = Color(0xFF1A0E05),
    primaryContainer = Color(0xFF4A2A12),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = Color(0xFF9AA4AE),
    onSecondary = Color(0xFF111417),
    secondaryContainer = Color(0xFF2E3338),
    onSecondaryContainer = Color(0xFFDDE3E9),
    tertiary = Color(0xFFD9A066),
    background = Color(0xFF141414),
    onBackground = Color(0xFFE8E8E8),
    surface = Color(0xFF141414),
    onSurface = Color(0xFFE8E8E8),
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = Color(0xFFBDBDBD),
    surfaceContainerLowest = Color(0xFF0F0F0F),
    surfaceContainerLow = Color(0xFF1A1A1A),
    surfaceContainer = Color(0xFF1E1E1E),
    surfaceContainerHigh = Color(0xFF242424),
    surfaceContainerHighest = Color(0xFF2B2B2B),
    outline = Color(0xFF5A5A5A),
    outlineVariant = Color(0xFF3A3A3A),
    error = Color(0xFFFF6B6B),
)

val HerreroShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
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
@Composable
fun NumberField(
    label: String,
    value: Double,
    onValue: (Double) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String = "mm",
) {
    var text by remember { mutableStateOf(fmt(value)) }
    LaunchedEffect(value) {
        if (text.replace(',', '.').toDoubleOrNull() != value) text = fmt(value)
    }
    OutlinedTextField(
        value = text,
        onValueChange = { s ->
            text = s
            s.replace(',', '.').toDoubleOrNull()?.let(onValue)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        suffix = if (suffix.isNotEmpty()) ({ Text(suffix) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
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
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = 12.dp, bottom = 6.dp),
    )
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
fun meters(mm: Double): String = String.format(java.util.Locale.US, "%.2f m", mm / 1000.0)
