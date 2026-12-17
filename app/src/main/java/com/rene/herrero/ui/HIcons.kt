package com.rene.herrero.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Íconos propios, dibujados con la misma línea de 2 puntos y puntas rectas, como marcas de rayador.
 * Cuadrícula de 24.
 */
object HIcons {
    private fun line(name: String, vararg paths: String, width: Float = 2f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    addPathNodes(it),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Butt,
                    strokeLineJoin = StrokeJoin.Miter,
                    strokeLineMiter = 8f,
                )
            }
        }.build()

    // ---- Navegación
    /** Mesa: tus proyectos. */
    val Table = line("table", "M2,8h20", "M5,9v11", "M19,9v11", "M5,15h14")
    /** Silla de lado: el catálogo. */
    val Chair = line("chair", "M7,2v20", "M6,13h12", "M17,13v9", "M7,5h3v5h-3")
    /** Puntas de tubo apiladas: materiales. */
    val Tubes = line("tubes", "M3,13h8v8h-8z", "M13,13h8v8h-8z", "M8,3h8v8h-8z")
    /** Careta de soldar: la guía. */
    val Mask = line("mask", "M5,3h14v9.5c0,5 -3.2,8.5 -7,8.5s-7,-3.5 -7,-8.5z", "M8,8h8v4h-8z")

    // ---- Editor
    /** Escuadra: el plano. */
    val Square = line("square", "M4,3v17h17z", "M8,12.7v3.3h3.3z")
    /** Un tramo de tubo con su punta. */
    val Tube = line("tube", "M2,10h15v7h-15z", "M17,10l4,-4v7l-4,4", "M2,10l4,-4h15", "M7.5,10v7", "M12,10v7")
    /** Disco de corte. */
    val Blade = line("blade", "M12,3.5a8.5,8.5 0,1 0,0 17a8.5,8.5 0,1 0,0 -17", "M12,9.8a2.2,2.2 0,1 0,0 4.4a2.2,2.2 0,1 0,0 -4.4", "M12,3v3.4M21,12h-3.4M12,21v-3.4M3,12h3.4")
    /** Lista con palomitas: el armado. */
    val Steps = line("steps", "M3,6l2,2l3.5,-4", "M3,13l2,2l3.5,-4", "M3,20l2,2l3.5,-4", "M12,6.5h9M12,13.5h9M12,20.5h9")
    val Pencil = line("pencil", "M4,20l1,-4.5l11,-11l3.5,3.5l-11,11z", "M13.5,7l3.5,3.5")
    /** Cubo en isométrico (vista realista). */
    val Cube = line("cube", "M12,2.6l8.2,4.7v9.4l-8.2,4.7l-8.2,-4.7v-9.4z", "M3.8,7.3l8.2,4.7l8.2,-4.7", "M12,12v9.4")
    /** Esquinas de cámara con un cubo: ver en mi cuarto. */
    val Room = line("room", "M3,8v-5h5M16,3h5v5M21,16v5h-5M8,21h-5v-5", "M12,7l4.5,2.6v4.8l-4.5,2.6l-4.5,-2.6v-4.8z")
    val Layers = line("layers", "M12,3l9,5l-9,5l-9,-5z", "M3,12.5l9,5l9,-5", "M3,17l9,5l9,-5")
    val Center = line("center", "M12,2v5M12,17v5M2,12h5M17,12h5", "M12,8a4,4 0,1 0,0 8a4,4 0,1 0,0 -8")
    val Expand = line("expand", "M4,10v-6h6M14,4h6v6M20,14v6h-6M10,20h-6v-6")
    val Collapse = line("collapse", "M10,3v7h-7M21,10h-7v-7M14,21v-7h7M3,14h7v7")

    // ---- Acciones
    val Back = line("back", "M21,12h-17", "M11,5l-7,7l7,7")
    val Next = line("next", "M9,5l7,7l-7,7")
    val ArrowRight = line("arrow_right", "M3,12h17", "M13,5l7,7l-7,7")
    val ArrowUp = line("arrow_up", "M12,21v-17", "M5,11l7,-7l7,7")
    val ArrowDown = line("arrow_down", "M12,3v17", "M5,13l7,7l7,-7")
    /** Hacia el frente y hacia el fondo, como se ven en el dibujo 3D. */
    val ArrowFront = line("arrow_front", "M19,5l-13,13", "M6,8v10h10")
    val ArrowDeep = line("arrow_deep", "M5,19l13,-13", "M8,6h10v10")
    val Down = line("down", "M5,9l7,7l7,-7")
    val Up = line("up", "M5,15l7,-7l7,7")
    val Undo = line("undo", "M8,4l-5,5l5,5", "M3,9h11a6,6 0,0 1,0 12h-4")
    val Redo = line("redo", "M16,4l5,5l-5,5", "M21,9h-11a6,6 0,0 0,0 12h4")
    val Plus = line("plus", "M12,4v16M4,12h16")
    val Minus = line("minus", "M4,12h16")
    val Close = line("close", "M5,5l14,14M19,5l-14,14")
    val Check = line("check", "M4,12.5l5.5,5.5l11,-12", width = 2.5f)
    val Search = line("search", "M10.5,4a6.5,6.5 0,1 0,0 13a6.5,6.5 0,1 0,0 -13", "M15.2,15.2l5.8,5.8")
    val Share = line("share", "M12,15v-12", "M7,8l5,-5l5,5", "M5,12v9h14v-9")
    val Save = line("save", "M12,3v12", "M7,10l5,5l5,-5", "M4,20h16")
    val Trash = line("trash", "M3,6h18", "M9,6v-3h6v3", "M6,6l1,15h10l1,-15", "M10,10v7M14,10v7")
    val Folder = line("folder", "M3,20v-15h7l2.500,3h8.500v12z", "M3,11.500h18")
    val Copy = line("copy", "M8,8h13v13h-13z", "M16,8v-5h-13v13h5")
    val Mirror = line("mirror", "M12,2v20", "M9,6l-6,11h6z", "M15,6l6,11h-6z")
    val Sliders = line("sliders", "M3,7h9M18,7h3M3,17h3M12,17h9", "M15,4a3,3 0,1 0,0 6a3,3 0,1 0,0 -6", "M9,14a3,3 0,1 0,0 6a3,3 0,1 0,0 -6")

    // ---- Señales
    val Warning = line("warning", "M12,3.5l9.5,17h-19z", "M12,9.5v5.5M12,16.5v2")
    /** Foco: consejo. */
    val Tip = line("tip", "M9,16.5c-2,-1.3 -3.2,-3.2 -3.2,-5.7a6.2,6.2 0,0 1,12.4 0c0,2.500 -1.200,4.400 -3.200,5.700z", "M9,20h6")
    val Wheel = line("wheel", "M6,3h12", "M9,3v6M15,3v6", "M12,9a6,6 0,1 0,0 12a6,6 0,1 0,0 -12", "M12,13.500a1.500,1.500 0,1 0,0 3a1.500,1.500 0,1 0,0 -3")
    /** Flechas opuestas: el mueble se mueve o se abre. */
    val Motion = line("motion", "M3,8h16", "M15,3.500l4.500,4.500l-4.500,4.500", "M21,16h-16", "M9,11.500l-4.500,4.500l4.500,4.500")

    // ---- Rellenos
    private fun solid(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { addPath(addPathNodes(it), fill = SolidColor(Color.Black)) }
        }.build()

    val More = solid("more", "M10.300,3.300h3.400v3.400h-3.400z", "M10.300,10.300h3.400v3.400h-3.400z", "M10.300,17.300h3.400v3.400h-3.400z")
    /** Chispa de soldadura. */
    val Spark = solid("spark", "M12,1l2.400,7.600l7.600,-2.600l-5,6l5,6l-7.600,-2.600l-2.400,7.600l-2.400,-7.600l-7.600,2.600l5,-6l-5,-6l7.600,2.600z")
}
