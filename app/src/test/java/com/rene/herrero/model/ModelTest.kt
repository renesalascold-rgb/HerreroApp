package com.rene.herrero.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilesTest {
    @Test
    fun ptrOneInchCal14WeightIsReasonable() {
        val p = ProfileCatalog.base.first { it.id == "ptr_1_14" }
        // 25.4 × 25.4 × 1.9 mm → ≈ 1.40 kg/m sin radios (tablas comerciales ~1.3–1.4)
        assertEquals(1.40, p.kgPerM, 0.05)
    }

    @Test
    fun soleraAndAngleAreas() {
        val sol = ProfileCatalog.base.first { it.id == "sol_1_18" }
        assertEquals(25.4 * 3.175, sol.areaMm2, 0.01)
        val ang = ProfileCatalog.base.first { it.id == "ang_1_18" }
        assertEquals(3.175 * (25.4 + 25.4 - 3.175), ang.areaMm2, 0.01)
    }

    @Test
    fun allCatalogIdsUnique() {
        val ids = ProfileCatalog.base.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }
}

class CutListTest {
    @Test
    fun packsPiecesIntoBarsWithKerf() {
        val pieces = listOf(2000.0, 2000.0, 2000.0, 1000.0)
        val (bars, over) = CutListCalculator.packBars(pieces, 6000.0, 3.0)
        assertTrue(over.isEmpty())
        // 2000+2000 caben con dos cortes; la tercera de 2000 ya no (6000-4006 = 1994), así que van 2 tramos
        assertEquals(2, bars.size)
        assertEquals(listOf(2000.0, 2000.0, 1000.0), bars[0].pieces)
        assertEquals(listOf(2000.0), bars[1].pieces)
    }

    @Test
    fun exactFitUsesSingleBar() {
        val (bars, _) = CutListCalculator.packBars(listOf(3000.0, 2997.0), 6000.0, 3.0)
        assertEquals(1, bars.size)
    }

    @Test
    fun oversizePiecesAreReported() {
        val (bars, over) = CutListCalculator.packBars(listOf(6500.0, 500.0), 6000.0, 3.0)
        assertEquals(listOf(6500.0), over)
        assertEquals(1, bars.size)
    }

    @Test
    fun groupsEqualCuts() {
        val t = Templates.byId("mesa_comedor")!!
        val p = ProfileCatalog.base.first { it.id == t.defaultProfileId }
        val g = t.generate(t.defaults(), p)
        val d = Design("x", "Mesa", g.members, g.panels)
        val r = CutListCalculator.compute(d, { id -> ProfileCatalog.base.first { it.id == id } }, { 0.0 }, emptyMap())
        val groups = r.profiles.single().groups
        // 4 patas iguales, 2 largueros iguales, 2 travesaños iguales
        assertEquals(listOf(4, 2, 2).sorted(), groups.map { it.qty }.sorted())
        assertEquals(8, r.joints)
    }
}

class TubesTest {
    private fun profile(id: String) = ProfileCatalog.base.first { it.id == id }

    @Test
    fun lettersGoPastZ() {
        assertEquals("A", groupLetter(0))
        assertEquals("Z", groupLetter(25))
        assertEquals("AA", groupLetter(26))
        assertEquals("AB", groupLetter(27))
    }

    @Test
    fun everyMemberLandsInExactlyOneTube() {
        val t = Templates.byId("librero")!!
        val g = t.generate(t.defaults(), profile(t.defaultProfileId))
        val d = Design("x", "Librero", g.members, g.panels)
        val r = CutListCalculator.compute(d, { profile(it) }, { 0.0 }, emptyMap())
        val placed = r.profiles.flatMap { p -> p.bars.flatMap { it.ids } }
        assertEquals(d.members.map { it.id }.sorted(), placed.sorted())
        // Cada barra tiene grupo con letra, y las letras no se repiten entre grupos
        assertTrue(d.members.all { r.groupOf[it.id]?.label?.isNotEmpty() == true })
        val labels = r.profiles.flatMap { p -> p.groups.map { it.label } }
        assertEquals(labels.size, labels.toSet().size)
        // Lo que se usa más lo que sobra más los discos = tubos comprados
        for (p in r.profiles) for (b in p.bars) {
            assertEquals(b.ids.size, b.pieces.size)
            assertTrue(b.used <= b.stock + b.kerf + 1e-6)
        }
        assertTrue(r.usage > 0.5 && r.usage <= 1.0)
    }
}

class TemplatesTest {
    private fun profile(id: String) = ProfileCatalog.base.first { it.id == id }

    /** Valores por defecto y también con todas las opciones encendidas. */
    private fun variants(t: FurnitureTemplate): List<Map<String, Double>> = listOf(
        t.defaults(),
        t.defaults() + t.params.filter { it.toggle }.associate { it.key to 1.0 },
        t.defaults() + t.params.filter { it.toggle }.associate { it.key to 0.0 },
        t.defaults() + t.params.filter { it.motion }.associate { it.key to it.max },
        t.defaults() + t.params.filter { it.motion }.associate { it.key to (it.min + it.max) / 2 },
    )

    /** Tubo dentro de otro en el mismo eje (pata telescópica): se vale que se enciman. */
    private fun nested(a: Member, pa: Profile, b: Member, pb: Profile): Boolean =
        a.axis == b.axis && a.profileId != b.profileId &&
            run {
                val ba = a.box(pa); val bb = b.box(pb)
                fun inside(o: Box, i: Box) = when (a.axis) {
                    Axis.Z -> i.x0 >= o.x0 && i.x1 <= o.x1 && i.y0 >= o.y0 && i.y1 <= o.y1
                    Axis.X -> i.y0 >= o.y0 && i.y1 <= o.y1 && i.z0 >= o.z0 && i.z1 <= o.z1
                    Axis.Y -> i.x0 >= o.x0 && i.x1 <= o.x1 && i.z0 >= o.z0 && i.z1 <= o.z1
                }
                inside(ba, bb) || inside(bb, ba)
            }

    @Test
    fun everyTemplateBuildsSomething() {
        for (t in Templates.all) {
            val g = t.generate(t.defaults(), profile(t.defaultProfileId))
            assertTrue("${t.id} sin barras", g.members.isNotEmpty())
            assertTrue("${t.id} con largos inválidos", g.members.all { it.length > 0 })
            val ids = g.members.map { it.id } + g.panels.map { it.id }
            assertEquals("${t.id} ids repetidos", ids.size, ids.toSet().size)
        }
    }

    @Test
    fun barsDoNotGoThroughEachOther() {
        for (t in Templates.all) {
            for (vals in variants(t)) {
            val p0 = profile(t.defaultProfileId)
            val g = t.generate(vals, p0)
            val ms = g.members.filter { it.cutA == 90 && it.cutB == 90 }
            for (i in ms.indices) for (j in i + 1 until ms.size) {
                val pi = profile(ms[i].profileId); val pj = profile(ms[j].profileId)
                if (nested(ms[i], pi, ms[j], pj)) continue
                val a = ms[i].box(pi); val b = ms[j].box(pj)
                val ox = minOf(a.x1, b.x1) - maxOf(a.x0, b.x0)
                val oy = minOf(a.y1, b.y1) - maxOf(a.y0, b.y0)
                val oz = minOf(a.z1, b.z1) - maxOf(a.z0, b.z0)
                assertTrue(
                    "${t.id}: '${ms[i].name}' atraviesa '${ms[j].name}' (${vals})",
                    !(ox > 1.0 && oy > 1.0 && oz > 1.0),
                )
            }
            }
        }
    }

    @Test
    fun everyBarTouchesAnother() {
        for (t in Templates.all) {
            for (vals in variants(t)) {
            val p0 = profile(t.defaultProfileId)
            val g = t.generate(vals, p0)
            for (m in g.members) {
                val box = m.box(profile(m.profileId))
                assertTrue(
                    "${t.id}: '${m.name}' queda suelta (${vals})",
                    g.members.any { it !== m && it.box(profile(it.profileId)).facesTouch(box) },
                )
            }
            }
        }
    }

    @Test
    fun mechanismDoesNotChangeCutList() {
        for (t in Templates.all.filter { tt -> tt.params.any { it.motion } }) {
            val p0 = profile(t.defaultProfileId)
            val states = t.params.filter { it.motion }.let { ms ->
                listOf(ms.associate { it.key to it.min }, ms.associate { it.key to it.max })
            }
            val cuts = states.map { st ->
                t.generate(t.defaults() + st, p0).members.map { Math.round(it.length) to it.profileId }.sortedBy { it.toString() }
            }
            assertEquals("${t.id}: cambian los cortes al mover el mecanismo", cuts[0], cuts[1])
        }
    }

    @Test
    fun curatedDesignsExistAndAreUnique() {
        val ids = Templates.all.map { it.id }
        assertEquals(Templates.CURATED.size, ids.size)
        assertEquals(ids.size, ids.toSet().size)
    }

    /**
     * Revisión de calidad de cada diseño mostrado, abierto y cerrado:
     * todo apoyado (nada flota), sin piezas que se atraviesen y rodajas en el piso.
     */
    @Test
    fun curatedDesignsAreSound() {
        for (t in Templates.all) {
            val p0 = ProfileCatalog.base.first { it.id == t.defaultProfileId }
            val moving = t.params.filter { it.motion }
            val states = if (moving.isEmpty()) listOf(emptyMap()) else listOf(moving.associate { it.key to it.min }, moving.associate { it.key to it.max })
            for (st in states) {
                val g = t.generate(t.defaults() + st, p0)
                val boxes = g.members.map { it.box(ProfileCatalog.base.firstOrNull { p -> p.id == it.profileId } ?: p0) } +
                    g.panels.map { it.box } + g.hardware.map { it.box }
                val names = g.members.map { it.name } + g.panels.map { it.name } + g.hardware.map { it.name }
                val zMin = boxes.minOf { it.z0 }
                // Conectividad: cada grupo de piezas que se tocan debe llegar al piso o a la pared (diseños colgantes no entran en la lista)
                val n = boxes.size
                val group = IntArray(n) { -1 }
                var g0 = 0
                for (s0 in 0 until n) {
                    if (group[s0] >= 0) continue
                    val stack = ArrayDeque(listOf(s0)); group[s0] = g0
                    while (stack.isNotEmpty()) {
                        val u = stack.removeLast()
                        for (v in 0 until n) if (group[v] < 0 && boxes[u].touches(boxes[v], 1.5)) { group[v] = g0; stack.addLast(v) }
                    }
                    g0++
                }
                for (k in 0 until g0) {
                    val idx = (0 until n).filter { group[it] == k }
                    assertTrue("${t.id}: flota ${idx.take(3).map { names[it] }}", idx.any { boxes[it].z0 <= zMin + 1.5 })
                }
                for (h in g.hardware.filter { it.type == HardwareType.RODAJA || it.type == HardwareType.RODAJA_FRENO }) {
                    assertEquals("${t.id}: ${h.name} no está en el piso", zMin, h.box.z0, 2.0)
                }
            }
        }
    }

    @Test
    fun diningTableMatchesRequestedSize() {
        val t = Templates.byId("mesa_comedor")!!
        val p = profile(t.defaultProfileId)
        val g = t.generate(t.defaults(), p)
        val d = Design("x", "Mesa", g.members, g.panels)
        val b = d.bounds { profile(it) }!!
        assertEquals(1600.0, b.sx, 0.01)
        assertEquals(900.0, b.sy, 0.01)
        assertEquals(760.0, b.sz, 0.01)
        // Patas: alto total menos cubierta
        val leg = g.members.first { it.axis == Axis.Z }
        assertEquals(730.0, leg.length, 0.01)
        // Larguero entre patas: largo del marco menos dos perfiles
        val apron = g.members.first { it.axis == Axis.X }
        assertEquals(1600.0 - 2 * 40.0 - 2 * p.sectionW, apron.length, 0.01)
    }

    @Test
    fun valuesAreClampedToRange() {
        val t = Templates.byId("banco")!!
        val g = t.generate(mapOf("largo" to 99999.0), profile(t.defaultProfileId))
        val d = Design("x", "Banco", g.members, g.panels)
        val b = d.bounds { profile(it) }!!
        assertEquals(3000.0, b.sx, 0.01)
    }

    @Test
    fun bedFrameFitsMattressWithClearance() {
        val t = Templates.byId("base_cama")!!
        val g = t.generate(t.defaults(), profile(t.defaultProfileId))
        val d = Design("x", "Cama", g.members, g.panels)
        val b = d.bounds { profile(it) }!!
        assertEquals(1900.0 + 40.0, b.sx, 0.01)
        assertEquals(1350.0 + 40.0, b.sy, 0.01)
    }
}

class SnappingTest {
    private val p = ProfileCatalog.base.first { it.id == "ptr_1_14" }

    @Test
    fun emptyDesignSnapsToOrigin() {
        val pts = Snapping.points(Design("x", "vacío"), { p })
        assertEquals(listOf(Vec3(0.0, 0.0, 0.0)), pts)
        val pl = Snapping.placements(pts[0], 100.0, 25.4, 25.4, emptyList())
        assertEquals(4, pl.size) // las 4 que quedan sobre el piso
        assertTrue(pl.all { it.z0 >= 0 })
    }

    @Test
    fun legAttachesUnderRailEnd() {
        // Larguero horizontal a 700 mm de alto; la pata nueva se pega en su esquina inferior
        val rail = Member("r", "Larguero", p.id, Axis.X, 0.0, 0.0, 700.0, 1000.0)
        val d = Design("x", "t", listOf(rail))
        val leg = Member("n", "Pata", p.id, Axis.Z, 0.0, 0.0, 0.0, 700.0)
        val size = leg.box(p)
        val corner = Vec3(0.0, 0.0, 700.0)
        val pl = Snapping.placements(corner, size.sx, size.sy, size.sz, Snapping.boxes(d) { p })
        assertTrue(pl.isNotEmpty())
        val best = pl.first()
        // Nunca atraviesa el larguero y queda tocándolo cara con cara
        assertTrue(!rail.box(p).overlapsVolume(best))
        assertTrue(rail.box(p).facesTouch(best))
        // La mejor opción queda debajo del larguero, apoyada en el piso
        assertEquals(0.0, best.z0, 0.01)
    }
}

class SheetsTest {
    private fun piece(i: Int, l: Double, w: Double) = SheetPiece("p$i", "Pieza $i", "MDF", l, w, 18.0)

    @Test
    fun piecesStayInsideSheetAndDoNotOverlap() {
        val ps = (0 until 14).map { piece(it, 600.0 + it * 20, 300.0 + it * 10) }
        val (sheets, over) = SheetPacker.pack(ps, 2440.0, 1220.0, 3.0, grain = false)
        assertTrue(over.isEmpty())
        assertEquals(14, sheets.sumOf { it.placed.size })
        for (s in sheets) {
            for (p in s.placed) {
                assertTrue(p.x >= 0 && p.y >= 0 && p.x + p.w <= 2440.0 + 1e-6 && p.y + p.h <= 1220.0 + 1e-6)
            }
            for (i in s.placed.indices) for (j in i + 1 until s.placed.size) {
                val a = s.placed[i]; val b = s.placed[j]
                // Entre piezas queda al menos el grosor de la sierra
                val apart = a.x + a.w + 3.0 <= b.x + 1e-6 || b.x + b.w + 3.0 <= a.x + 1e-6 ||
                    a.y + a.h + 3.0 <= b.y + 1e-6 || b.y + b.h + 3.0 <= a.y + 1e-6
                assertTrue("piezas encimadas", apart)
            }
        }
    }

    @Test
    fun grainKeepsPiecesUnrotated() {
        val ps = (0 until 6).map { piece(it, 1000.0, 400.0) }
        val (sheets, _) = SheetPacker.pack(ps, 2440.0, 1220.0, 3.0, grain = true)
        assertTrue(sheets.flatMap { it.placed }.none { it.rotated })
        // 2 a lo largo × 3 a lo ancho = 6 en una hoja
        assertEquals(1, sheets.size)
    }

    @Test
    fun hugePieceIsReportedAsOversize() {
        val (sheets, over) = SheetPacker.pack(listOf(piece(1, 3000.0, 1500.0)), 2440.0, 1220.0, 3.0, true)
        assertTrue(sheets.isEmpty())
        assertEquals(1, over.size)
    }

    @Test
    fun edgeBandingAutoRule() {
        val mdf = Panel("a", "A", "MDF", 0.0, 0.0, 0.0, 500.0, 300.0, 18.0)
        val wood = mdf.copy(material = "Madera")
        assertEquals(15, mdf.edgeMask())
        assertEquals(0, wood.edgeMask())
        assertEquals("4 lados", edgeText(15))
        assertEquals("1 largo + 2 anchos", edgeText(1 or 4 or 8))
    }

    @Test
    fun weightsUseSteelAndWoodDensity() {
        val p = ProfileCatalog.base.first { it.id == "ptr_1_14" }
        val m = Member("m", "Pata", p.id, Axis.Z, 0.0, 0.0, 0.0, 1000.0)
        assertEquals(p.kgPerM, m.weightKg(p), 1e-9)
        val board = Panel("t", "Tabla", "MDF", 0.0, 0.0, 0.0, 1000.0, 1000.0, 18.0)
        assertEquals(0.018 * 750.0, board.weightKg(), 1e-6)
    }
}

class AssemblyTest {
    private fun profile(id: String) = ProfileCatalog.base.first { it.id == id }

    @Test
    fun tableStepsCoverEveryPiece() {
        val t = Templates.byId("mesa_comedor")!!
        val g = t.generate(t.defaults() + ("inferior" to 1.0), profile(t.defaultProfileId))
        val d = Design("x", "Mesa", g.members, g.panels)
        val steps = AssemblyPlanner.generate(d) { profile(it) }
        val kinds = steps.map { it.kind }
        assertEquals(StepKind.CORTAR, kinds.first())
        assertEquals(StepKind.ACABADO, kinds.last())
        assertTrue(StepKind.SOLDAR in kinds && StepKind.ESCUADRAR in kinds && StepKind.MONTAR in kinds)
        // Al soldar ya se ven todas las barras; al final, todo
        val soldar = steps.first { it.kind == StepKind.SOLDAR }
        assertEquals(d.members.map { it.id }.toSet(), soldar.show.toSet())
        assertEquals((d.members.map { it.id } + d.panels.map { it.id }).toSet(), steps.last().show.toSet())
        // Los pasos de punteo van sumando piezas
        val punteo = steps.filter { it.kind == StepKind.PUNTEAR }
        for (i in 1 until punteo.size) assertTrue(punteo[i].show.size > punteo[i - 1].show.size)
    }

    @Test
    fun weldJointsMatchJointCount() {
        val t = Templates.byId("mesa_comedor")!!
        val g = t.generate(t.defaults(), profile(t.defaultProfileId))
        val d = Design("x", "Mesa", g.members, g.panels)
        assertEquals(8, weldJoints(d) { profile(it) }.size)
    }
}

class CatalogoTest {
    private fun profile(id: String) = ProfileCatalog.base.first { it.id == id }

    /** Un peso absurdo delata un tablero con el grosor equivocado (cajones de lámina de 12 mm, por ejemplo). */
    @Test
    fun ningunMueblePesaUnaBarbaridad() {
        val heavy = Templates.all.mapNotNull { t ->
            val g = t.generate(t.defaults(), profile(t.defaultProfileId))
            val kg = g.members.sumOf { it.weightKg(profile(it.profileId)) } + g.panels.sumOf { it.weightKg() }
            if (kg > 160) "${t.name}: ${Math.round(kg)} kg" else null
        }
        assertTrue(heavy.joinToString(), heavy.isEmpty())
    }

    @Test
    fun cajonesDeLaminaSonDeLamina() {
        val t = Templates.byId("carro_herramientas")!!
        val g = t.generate(t.defaults(), profile(t.defaultProfileId))
        val sheet = g.panels.filter { it.material == "Lámina" }
        assertTrue(sheet.isNotEmpty())
        assertTrue(sheet.all { minOf(it.sx, it.sy, it.sz) <= 1.5 })
    }
}
