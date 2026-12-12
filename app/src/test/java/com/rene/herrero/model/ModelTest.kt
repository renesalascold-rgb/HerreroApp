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
    fun atLeastFiftyMechanismDesigns() {
        assertTrue(MechTemplates.list.size >= 50)
        val ids = Templates.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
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
