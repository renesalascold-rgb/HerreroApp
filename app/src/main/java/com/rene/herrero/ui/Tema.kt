package com.rene.herrero.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import com.rene.herrero.R
import com.rene.herrero.export.PdfExporter

/** Apariencia elegida en Ajustes. Claro es la de fábrica: se lee mejor en el patio o el taller. */
enum class ThemeMode(val label: String) {
    LIGHT("Clara"), DARK("Oscura"), SYSTEM("Automática");

    companion object {
        fun from(id: String?): ThemeMode = values().firstOrNull { it.name == id } ?: LIGHT
    }
}

private val Ink = Color(0xFF16191C)
/** El gris exacto del fondo de las fotos ya comprimidas: así no se nota dónde acaba la foto. */
private val Tile = Color(0xFFE3E8E9)

/**
 * Colores del taller que Material no tiene.
 *  - [tape] amarillo de flexómetro: medir y la acción principal de cada pantalla.
 *  - [spark] metal al rojo: solo para soldadura y avisos.
 *  - [tile] fondo de las fotos del catálogo (igual en claro y oscuro, porque las fotos lo traen).
 *  - [canvas] fondo de los dibujos.
 *  - [pick] la opción elegida en filtros e interruptores: tinta en claro, papel en oscuro.
 */
@Immutable
class TallerColors(
    val dark: Boolean,
    val tape: Color,
    val tapeEdge: Color,
    val onTape: Color,
    val tapeRed: Color,
    val tile: Color,
    val onTile: Color,
    val canvas: Color,
    val spark: Color,
    val ok: Color,
    val okSoft: Color,
    val pick: Color,
    val onPick: Color,
)

private val TallerClaro = TallerColors(
    dark = false,
    tape = Color(0xFFFFC629), tapeEdge = Color(0xFFDD9F00), onTape = Ink, tapeRed = Color(0xFFA3120B),
    tile = Tile, onTile = Ink, canvas = Tile,
    spark = Color(0xFFB93A0A), ok = Color(0xFF256D45), okSoft = Color(0xFFDCEFE2),
    pick = Ink, onPick = Color.White,
)

private val TallerOscuro = TallerColors(
    dark = true,
    tape = Color(0xFFFFC629), tapeEdge = Color(0xFFDD9F00), onTape = Ink, tapeRed = Color(0xFFA3120B),
    tile = Tile, onTile = Ink, canvas = Color(0xFF22282C),
    spark = Color(0xFFFF8A4C), ok = Color(0xFF8FD3A6), okSoft = Color(0xFF1E3828),
    pick = Color(0xFFE6EAEC), onPick = Ink,
)

val LocalTaller = staticCompositionLocalOf { TallerClaro }

val MaterialTheme.taller: TallerColors
    @Composable @ReadOnlyComposable get() = LocalTaller.current

/** Lámina clara, papel blanco y tinta. En claro los botones fuertes son de tinta; el amarillo se reserva. */
private val LightScheme: ColorScheme = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFC629),
    onPrimaryContainer = Ink,
    inversePrimary = Color(0xFFFFC629),
    secondary = Color(0xFF545E66),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E7E8),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFFB93A0A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE6D8),
    onTertiaryContainer = Color(0xFF5A1D00),
    background = Color(0xFFF2F4F5),
    onBackground = Ink,
    surface = Color(0xFFF2F4F5),
    onSurface = Ink,
    surfaceVariant = Color(0xFFE3E7E8),
    onSurfaceVariant = Color(0xFF545E66),
    surfaceTint = Color(0xFFF2F4F5),
    inverseSurface = Color(0xFF24292D),
    inverseOnSurface = Color(0xFFF0F2F3),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFBE4E1),
    onErrorContainer = Color(0xFF8C1D18),
    outline = Color(0xFF7D878E),
    outlineVariant = Color(0xFFD2D8DC),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDDE2E4),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE6EAEC),
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFC629),
    onPrimary = Ink,
    primaryContainer = Color(0xFFFFC629),
    onPrimaryContainer = Ink,
    inversePrimary = Color(0xFF6B4E00),
    secondary = Color(0xFFA9B3BA),
    onSecondary = Ink,
    secondaryContainer = Color(0xFF2E353A),
    onSecondaryContainer = Color(0xFFF0F2F3),
    tertiary = Color(0xFFFF8A4C),
    onTertiary = Color(0xFF3A1200),
    tertiaryContainer = Color(0xFF4A2310),
    onTertiaryContainer = Color(0xFFFFDCC9),
    background = Color(0xFF131618),
    onBackground = Color(0xFFF0F2F3),
    surface = Color(0xFF131618),
    onSurface = Color(0xFFF0F2F3),
    surfaceVariant = Color(0xFF2A3034),
    onSurfaceVariant = Color(0xFFA9B3BA),
    surfaceTint = Color(0xFF131618),
    inverseSurface = Color(0xFFF0F2F3),
    inverseOnSurface = Ink,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF5C120D),
    errorContainer = Color(0xFF4A1D1A),
    onErrorContainer = Color(0xFFFFB4AB),
    outline = Color(0xFF6E7880),
    outlineVariant = Color(0xFF333A40),
    surfaceBright = Color(0xFF2E353A),
    surfaceDim = Color(0xFF131618),
    surfaceContainerLowest = Color(0xFF0E1012),
    surfaceContainerLow = Color(0xFF1B1F22),
    surfaceContainer = Color(0xFF1B1F22),
    surfaceContainerHigh = Color(0xFF22272B),
    surfaceContainerHighest = Color(0xFF2E353A),
)

/** Barlow para leer; Barlow Condensed para títulos y medidas, como los números de un flexómetro. */
val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
)

private fun head(size: Int, line: Int, w: FontWeight = FontWeight.SemiBold) = TextStyle(
    fontFamily = BarlowCondensed, fontWeight = w, fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = 0.sp, fontFeatureSettings = "tnum",
)

private fun text(size: Int, line: Int, w: FontWeight = FontWeight.Normal, spacing: TextUnit = 0.sp) = TextStyle(
    fontFamily = Barlow, fontWeight = w, fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = spacing, fontFeatureSettings = "tnum",
)

val HerreroType = Typography(
    displayLarge = head(56, 56, FontWeight.Bold),
    displayMedium = head(46, 46, FontWeight.Bold),
    displaySmall = head(38, 40, FontWeight.Bold),
    headlineLarge = head(34, 36, FontWeight.Bold),
    headlineMedium = head(28, 31, FontWeight.Bold),
    headlineSmall = head(24, 28),
    titleLarge = head(22, 26),
    titleMedium = text(16, 22, FontWeight.SemiBold),
    titleSmall = text(15, 20, FontWeight.SemiBold),
    bodyLarge = text(16, 24),
    bodyMedium = text(15, 21),
    bodySmall = text(13, 18),
    labelLarge = text(15, 20, FontWeight.SemiBold),
    labelMedium = text(13, 17, FontWeight.Medium),
    labelSmall = text(12, 15, FontWeight.Medium),
)

/** Esquinas chicas, como las del PTR; solo las hojas que suben desde abajo son más redondas. */
val HerreroShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

/** Tema de HerreroApp: úsalo alrededor de cualquier pantalla. */
@Composable
fun HerreroTheme(mode: ThemeMode = ThemeMode.LIGHT, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    // Los dibujos y el PDF usan las mismas letras que la app
    remember(context) {
        fun font(id: Int) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull()
        val condensed = font(R.font.barlow_condensed_semibold)
        PlanRenderer.typeface = condensed
        TubeRenderer.typeface = condensed
        PdfExporter.useFonts(font(R.font.barlow_regular), font(R.font.barlow_semibold), condensed)
    }
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    if (window != null) {
        SideEffect {
            val bars = WindowCompat.getInsetsController(window, view)
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(LocalTaller provides if (dark) TallerOscuro else TallerClaro) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, shapes = HerreroShapes, typography = HerreroType) {
            Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground, content = content)
        }
    }
}
