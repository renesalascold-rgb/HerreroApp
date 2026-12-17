package com.rene.herrero.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.rene.herrero.model.Design
import com.rene.herrero.model.ProfileCatalog
import com.rene.herrero.model.Templates
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Láminas con los muebles de 4 en 4 (2 × 2), en el orden de Templates.all.
 * Son la referencia de geometría para las fotos del catálogo (art/FOTOS.md).
 * Solo corren con CAPTURAS=1.
 */
class CapturasReferencias {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 2048, screenHeight = 2048, softButtons = false),
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 100.0,
        useDeviceResolution = true,
    )

    @Before
    fun setUp() = assumeTrue(System.getenv("CAPTURAS") == "1")

    @Test
    fun laminas() {
        Templates.all.chunked(4).forEachIndexed { page, chunk ->
            paparazzi.snapshot("30_ref_%02d".format(page + 1)) {
                val unit = LocalDensity.current.density
                val style = PlanStyle(
                    member = 0xFF3A3F45.toInt(), memberEdge = 0xFF0B0C0D.toInt(), panel = 0xFFCFA36B.toInt(), panelEdge = 0xFF6B4A2B.toInt(),
                    selected = 0xFFFFC400.toInt(), dim = 0xFF333333.toInt(), text = 0xFF111111.toInt(), ground = 0x14000000, unit = unit,
                )
                Column(Modifier.fillMaxSize().background(Color(0xFFE9ECEE))) {
                    (0..1).forEach { r ->
                        Row(Modifier.fillMaxWidth().weight(1f)) {
                            (0..1).forEach { c ->
                                val t = chunk.getOrNull(r * 2 + c)
                                Canvas(Modifier.weight(1f).fillMaxHeight().padding(10.dp)) {
                                    if (t != null) {
                                        val g = t.generate(t.defaults(), ProfileCatalog.base.first { it.id == t.defaultProfileId })
                                        val d = Design(t.id, t.name, g.members, g.panels, hardware = g.hardware)
                                        drawIntoCanvas { cv ->
                                            PlanRenderer.draw(
                                                cv.nativeCanvas, 0f, 0f, size.width, size.height, d,
                                                { id -> ProfileCatalog.base.firstOrNull { it.id == id } ?: ProfileCatalog.fallback },
                                                PlanView.ISO, Camera(), null, style, showDims = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
