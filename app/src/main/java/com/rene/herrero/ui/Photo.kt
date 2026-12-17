package com.rene.herrero.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fotos ya leídas, al tamaño en que se ven. El catálogo enseña 60: se leen fuera del hilo de la
 * pantalla para que deslizar no se trabe, y las últimas se quedan a la mano.
 */
private object PhotoCache {
    private val lru = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 8).coerceAtMost(40L * 1024 * 1024).toInt()) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    operator fun get(key: String): ImageBitmap? = lru.get(key)

    /** null si el teléfono no tiene memoria para leerla: se queda el cuadro liso, sin cerrar la app. */
    fun load(context: Context, res: Int, half: Boolean): ImageBitmap? {
        val o = BitmapFactory.Options().apply { inScaled = false; inSampleSize = if (half) 2 else 1 }
        return runCatching { BitmapFactory.decodeResource(context.resources, res, o) }.getOrNull()?.asImageBitmap()
    }

    fun keep(key: String, image: ImageBitmap) { lru.put(key, image) }
}

/** La foto [res] para un espacio de [width] pixeles de ancho; null mientras se lee. */
@Composable
internal fun rememberPhoto(res: Int, width: Int): ImageBitmap? {
    val context = LocalContext.current
    // Las fotos miden de 840 a 1200 px: en los cuadritos basta con la mitad
    val half = width in 1..440
    val key = "$res/$half"
    // En las capturas de prueba no hay tiempo de esperar
    if (LocalInspectionMode.current) return remember(key) { PhotoCache.load(context, res, half) }
    val image by produceState(PhotoCache[key], key) {
        value = PhotoCache[key] ?: withContext(Dispatchers.IO) { PhotoCache.load(context, res, half) }?.also { PhotoCache.keep(key, it) }
    }
    return image
}

/** Foto que llena su espacio. [description] vacía = decorativa. */
@Composable
fun Photo(
    res: Int,
    modifier: Modifier = Modifier,
    description: String? = null,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Crop,
) {
    BoxWithConstraints(modifier) {
        val image = rememberPhoto(res, constraints.maxWidth)
        val still = LocalInspectionMode.current
        val seen = remember { Animatable(if (image != null || still) 1f else 0f) }
        LaunchedEffect(image != null) { if (image != null && seen.value < 1f) seen.animateTo(1f, tween(180)) }
        if (image != null) {
            Image(
                image, contentDescription = description, contentScale = contentScale, alignment = alignment,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = seen.value },
            )
        }
    }
}
