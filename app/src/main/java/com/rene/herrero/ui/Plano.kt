package com.rene.herrero.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import com.rene.herrero.model.Box as Box3
import com.rene.herrero.model.Design
import com.rene.herrero.model.Profile
import com.rene.herrero.model.Vec3

/**
 * Las fotos del catálogo se hicieron a partir de este mismo dibujo. Ocupando esta fracción del
 * cuadro, foto y dibujo caen en el mismo lugar y uno se puede fundir en el otro.
 */
const val PHOTO_FRAME = 0.949f

/**
 * Lienzo con el plano: en 3D se gira arrastrando, en 2D se desplaza; pellizcar hace zoom y tocar selecciona.
 * [resetKey] reinicia la cámara cuando cambia. [onTile] lo dibuja siempre claro y sin fondo, para ir sobre una foto.
 * [inset] es el espacio que ocupan los botones encima del dibujo: el mueble se acomoda en lo que queda libre.
 */
@Composable
fun InteractivePlan(
    design: Design,
    profileOf: (String) -> Profile,
    view: PlanView,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Any = 0,
    memberColors: Map<String, Int>? = null,
    ghost: Box3? = null,
    snaps: List<Vec3>? = null,
    activeSnap: Int = -1,
    onSnapTap: ((Int) -> Unit)? = null,
    onDoubleTap: (() -> Unit)? = null,
    options: RenderOptions = RenderOptions(),
    onTile: Boolean = false,
    inset: PaddingValues = PaddingValues(),
    onMoved: () -> Unit = {},
) {
    val moved by rememberUpdatedState(onMoved)
    val density = LocalDensity.current.density
    val dark = MaterialTheme.taller.dark && !onTile
    val hits = remember { arrayOf<List<Hit>>(emptyList()) }
    val snapScreen = remember { mutableListOf<FloatArray>() }
    var camera by remember(view, resetKey) { mutableStateOf(Camera()) }
    val select by rememberUpdatedState(onSelect)
    val snapTap by rememberUpdatedState(onSnapTap)
    val dbl by rememberUpdatedState(onDoubleTap)
    val placing = onSnapTap != null

    // Animaciones de la pieza fantasma: parpadeo suave y deslizamiento al cambiar de imán
    val alpha = if (ghost != null) {
        val pulse = rememberInfiniteTransition(label = "fantasma")
        pulse.animateFloat(
            initialValue = 0.45f, targetValue = 0.85f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "alpha",
        ).value
    } else 0.6f
    val gx by animateFloatAsState((ghost?.x0 ?: 0.0).toFloat(), tween(220), label = "gx")
    val gy by animateFloatAsState((ghost?.y0 ?: 0.0).toFloat(), tween(220), label = "gy")
    val gz by animateFloatAsState((ghost?.z0 ?: 0.0).toFloat(), tween(220), label = "gz")

    Canvas(
        modifier
            .then(if (onTile) Modifier else Modifier.background(MaterialTheme.taller.canvas).clipToBounds())
            .pointerInput(view, resetKey) {
                detectTransformGestures { _, pan, zoom, _ ->
                    moved()
                    val c = camera
                    camera = if (view == PlanView.ISO) {
                        c.copy(
                            yaw = c.yaw + pan.x * 0.008f,
                            pitch = (c.pitch + pan.y * 0.008f).coerceIn(-0.15f, 1.5707f),
                            zoom = (c.zoom * zoom).coerceIn(0.3f, 8f),
                        )
                    } else {
                        c.copy(panX = c.panX + pan.x, panY = c.panY + pan.y, zoom = (c.zoom * zoom).coerceIn(0.3f, 10f))
                    }
                }
            }
            .pointerInput(placing) {
                if (placing) {
                    detectTapGestures(
                        onDoubleTap = { dbl?.invoke() },
                        onTap = { o ->
                            var best = -1
                            var bestD = (44f * density) * (44f * density)
                            snapScreen.forEachIndexed { i, p ->
                                val dx = p[0] - o.x; val dy = p[1] - o.y
                                val d2 = dx * dx + dy * dy
                                if (d2 < bestD) { bestD = d2; best = i }
                            }
                            if (best >= 0) snapTap?.invoke(best)
                        },
                    )
                } else {
                    detectTapGestures { o -> select(hits[0].pick(o.x, o.y)) }
                }
            },
    ) {
        val g = ghost?.let { Box3(gx.toDouble(), gy.toDouble(), gz.toDouble(), gx + it.sx, gy + it.sy, gz + it.sz) }
        val overlay = if (g != null || snaps != null) {
            Overlay(ghost = g, ghostAlpha = alpha, snaps = snaps, activeSnap = activeSnap, snapOut = snapScreen)
        } else null
        val l = inset.calculateLeftPadding(layoutDirection).toPx(); val t = inset.calculateTopPadding().toPx()
        val r = inset.calculateRightPadding(layoutDirection).toPx(); val bt = inset.calculateBottomPadding().toPx()
        drawIntoCanvas { c ->
            hits[0] = PlanRenderer.draw(
                c.nativeCanvas, l, t, size.width - l - r, size.height - t - bt, design, profileOf,
                view, camera, selectedId, PlanStyle.screen(density, dark), showDims = view != PlanView.ISO,
                memberColors = memberColors, overlay = overlay, options = options,
            )
        }
    }
}

/**
 * El mueble terminado y su dibujo en el mismo encuadre: al cambiar [showPhoto] la foto se funde
 * en el plano (o al revés). El dibujo se puede girar.
 */
@Composable
fun PhotoPlan(photo: Int?, design: Design, profileOf: (String) -> Profile, showPhoto: Boolean, modifier: Modifier = Modifier, description: String? = null) {
    val k by animateFloatAsState(if (showPhoto && photo != null) 1f else 0f, tween(420), label = "foto")
    Box(modifier.background(MaterialTheme.taller.tile).clipToBounds(), contentAlignment = Alignment.Center) {
        if (k < 1f) {
            Box(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true), contentAlignment = Alignment.Center) {
                InteractivePlan(
                    design, profileOf, PlanView.ISO, null, {}, Modifier.fillMaxSize(PHOTO_FRAME),
                    options = RenderOptions(dims3d = true, tight = true), onTile = true,
                )
            }
        }
        if (k > 0f && photo != null) {
            Image(
                painterResource(photo), contentDescription = description, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = k }.background(Color.Transparent),
            )
        }
    }
}
