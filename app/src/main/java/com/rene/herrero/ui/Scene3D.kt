package com.rene.herrero.ui

import androidx.compose.ui.graphics.Color
import com.google.android.filament.Engine
import com.google.android.filament.MaterialInstance
import com.rene.herrero.model.Axis
import com.rene.herrero.model.Box
import com.rene.herrero.model.Design
import com.rene.herrero.model.HardwareShapes
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileType
import com.rene.herrero.model.weldJoints
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size
import io.github.sceneview.node.CubeNode
import io.github.sceneview.node.CylinderNode
import io.github.sceneview.node.Node
import io.github.sceneview.node.SphereNode

/**
 * Convierte el diseño (mm, Z hacia arriba) en nodos de SceneView (metros, Y hacia arriba).
 * El frente del mueble (Y = 0) mira hacia la cámara (+Z). El piso queda en Y = 0.
 */
class Scene3D(
    private val engine: Engine,
    private val materialLoader: MaterialLoader,
    val design: Design,
    private val profileOf: (String) -> Profile,
) {
    class Piece(val id: String, val node: Node, val center: Position, val kind: Kind, val baseColor: Color) {
        /** Partes con color propio (herrajes de varias piezas, como las rodajas). */
        var parts: List<Triple<io.github.sceneview.node.RenderableNode, Color, Kind>> = emptyList()
    }
    enum class Kind { STEEL, PANEL, HARDWARE }

    val bounds: Box? = design.bounds(profileOf)
    private val cx = bounds?.let { (it.x0 + it.x1) / 2 } ?: 0.0
    private val cy = bounds?.let { (it.y0 + it.y1) / 2 } ?: 0.0
    private val z0 = bounds?.z0 ?: 0.0

    /** Largo, fondo y alto en metros. */
    val sizeM: Triple<Float, Float, Float> =
        Triple(((bounds?.sx ?: 1.0) / 1000).toFloat(), ((bounds?.sy ?: 1.0) / 1000).toFloat(), ((bounds?.sz ?: 1.0) / 1000).toFloat())

    private val cache = HashMap<String, MaterialInstance>()

    fun material(color: Color, kind: Kind): MaterialInstance {
        val key = "${color.value}-$kind"
        return cache.getOrPut(key) {
            when (kind) {
                Kind.STEEL -> materialLoader.createColorInstance(color, metallic = 0.85f, roughness = 0.35f, reflectance = 0.5f)
                Kind.PANEL -> materialLoader.createColorInstance(color, metallic = 0f, roughness = 0.75f, reflectance = 0.3f)
                Kind.HARDWARE -> materialLoader.createColorInstance(color, metallic = 0.6f, roughness = 0.4f, reflectance = 0.5f)
            }
        }
    }

    private fun center(b: Box): Position = Position(
        ((b.x0 + b.x1) / 2 - cx).toFloat() / 1000f,
        ((b.z0 + b.z1) / 2 - z0).toFloat() / 1000f,
        -((b.y0 + b.y1) / 2 - cy).toFloat() / 1000f,
    )

    private fun size(b: Box): Size = Size((b.sx / 1000).toFloat(), (b.sz / 1000).toFloat(), (b.sy / 1000).toFloat())

    val pieces: List<Piece> = buildList {
        val steel = Color(0xFF8C939B)
        for (m in design.members) {
            val p = profileOf(m.profileId)
            val b = m.box(p)
            val c = center(b)
            val round = p.type == ProfileType.TUBO_REDONDO || p.type == ProfileType.REDONDO_SOLIDO
            val node: Node = if (round) {
                CylinderNode(
                    engine,
                    radius = (p.sectionW / 2000).toFloat(),
                    height = (m.length / 1000).toFloat(),
                    center = Position(0f, 0f, 0f),
                    sideCount = 20,
                    materialInstance = material(steel, Kind.STEEL),
                ).apply {
                    // El cilindro nace vertical (eje Y del mundo = Z del diseño)
                    rotation = when (m.axis) {
                        Axis.Z -> Rotation(0f, 0f, 0f)
                        Axis.X -> Rotation(0f, 0f, 90f)
                        Axis.Y -> Rotation(90f, 0f, 0f)
                    }
                }
            } else {
                CubeNode(engine, size = size(b), center = Position(0f, 0f, 0f), materialInstance = material(steel, Kind.STEEL))
            }
            node.position = c
            node.name = m.id
            add(Piece(m.id, node, c, Kind.STEEL, steel))
        }
        for (pl in design.panels) {
            val col = Color(PlanRenderer.materialColor(pl.material) ?: 0xFFB9844F.toInt()).copy(alpha = 1f)
            val c = center(pl.box)
            val node = CubeNode(engine, size = size(pl.box), center = Position(0f, 0f, 0f), materialInstance = material(col, Kind.PANEL))
            node.position = c
            node.name = pl.id
            add(Piece(pl.id, node, c, Kind.PANEL, col))
        }
        for (h in design.hardware) {
            val col = Color(h.type.color.toInt())
            val c = center(h.box)
            val group = Node(engine).apply { name = h.id }
            val parts = ArrayList<Triple<io.github.sceneview.node.RenderableNode, Color, Kind>>()
            for (shp in HardwareShapes.of(h)) {
                val pc = Color(shp.color.toInt())
                val kind = if (shp.metal) Kind.HARDWARE else Kind.PANEL
                val sc = center(shp.box)
                val rel = Position(sc.x - c.x, sc.y - c.y, sc.z - c.z)
                val child: io.github.sceneview.node.RenderableNode = when (shp.cylAxis) {
                    null -> CubeNode(engine, size = size(shp.box), center = Position(0f, 0f, 0f), materialInstance = material(pc, kind))
                    else -> {
                        val b = shp.box
                        val (len, r) = when (shp.cylAxis) {
                            Axis.X -> b.sx to minOf(b.sy, b.sz) / 2
                            Axis.Y -> b.sy to minOf(b.sx, b.sz) / 2
                            Axis.Z -> b.sz to minOf(b.sx, b.sy) / 2
                        }
                        CylinderNode(
                            engine, radius = (r / 1000).toFloat(), height = (len / 1000).toFloat(),
                            center = Position(0f, 0f, 0f), sideCount = 24, materialInstance = material(pc, kind),
                        ).apply {
                            rotation = when (shp.cylAxis) {
                                Axis.Z -> Rotation(0f, 0f, 0f)
                                Axis.X -> Rotation(0f, 0f, 90f)
                                Axis.Y -> Rotation(90f, 0f, 0f)
                            }
                        }
                    }
                }
                child.position = rel
                child.name = h.id
                group.addChildNode(child)
                parts += Triple(child, pc, kind)
            }
            group.position = c
            add(Piece(h.id, group, c, Kind.HARDWARE, col).also { it.parts = parts })
        }
    }

    /** Puntos de soldadura (esferitas amarillas), apagados al inicio. */
    val welds: List<Node> = weldJoints(design, profileOf).map { j ->
        SphereNode(engine, radius = 0.008f, center = Position(0f, 0f, 0f), materialInstance = material(Color(0xFFFFD54F), Kind.HARDWARE)).apply {
            position = Position(((j.x - cx) / 1000).toFloat(), ((j.z - z0) / 1000).toFloat(), (-(j.y - cy) / 1000).toFloat())
            isVisible = false
            isTouchable = false
        }
    }

    val allNodes: List<Node> get() = pieces.map { it.node } + welds

    fun idOf(node: Node?): String? {
        var n = node
        while (n != null) {
            n.name?.let { name -> if (pieces.any { it.id == name }) return name }
            n = n.parent
        }
        return null
    }

    /**
     * Aplica selección (las demás piezas semitransparentes), vista explosionada y soldaduras.
     */
    fun apply(selected: String?, explode: Float, showWelds: Boolean) {
        val mid = Position(0f, sizeM.third / 2, 0f)
        for (p in pieces) {
            val c = p.center
            val k = explode * 0.9f
            p.node.position = Position(c.x + (c.x - mid.x) * k, c.y + (c.y - mid.y) * k, c.z + (c.z - mid.z) * k)
            val color = when {
                selected == null -> p.baseColor
                p.id == selected -> Color(0xFFFF7A1A)
                else -> p.baseColor.copy(alpha = 0.18f)
            }
            (p.node as? io.github.sceneview.node.RenderableNode)?.materialInstance = material(color, p.kind)
            for ((node, base, kind) in p.parts) {
                node.materialInstance = material(
                    when {
                        selected == null -> base
                        p.id == selected -> Color(0xFFFF7A1A)
                        else -> base.copy(alpha = 0.18f)
                    },
                    kind,
                )
            }
        }
        welds.forEach { it.isVisible = showWelds && explode == 0f }
    }

    fun destroy() {
        allNodes.forEach { runCatching { it.destroy() } }
    }
}
