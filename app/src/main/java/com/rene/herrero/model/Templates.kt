package com.rene.herrero.model

import kotlin.math.max
import kotlin.math.roundToInt

data class Param(
    val key: String,
    val label: String,
    val default: Double,
    val min: Double,
    val max: Double,
    val unit: String = "mm",
    /** Si es true el valor es un sí/no (0 o 1). */
    val toggle: Boolean = false,
    val integer: Boolean = false,
    val help: String = "",
    /** Mueve una parte del mecanismo (apertura, altura, abierto/cerrado); se puede animar. */
    val motion: Boolean = false,
)

class Generated(val members: List<Member>, val panels: List<Panel>, val hardware: List<Hardware> = emptyList())

class FurnitureTemplate(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val defaultProfileId: String,
    val params: List<Param>,
    val tips: List<String>,
    private val generator: (Builder) -> Unit,
) {
    fun defaults(): Map<String, Double> = params.associate { it.key to it.default }

    fun generate(values: Map<String, Double>, profile: Profile): Generated {
        val clean = params.associate { p ->
            val v = (values[p.key] ?: p.default).coerceIn(p.min, p.max)
            p.key to if (p.toggle || p.integer) v.roundToInt().toDouble() else v
        }
        val b = Builder(clean, profile)
        generator(b)
        return Generated(b.members.toList(), b.panels.toList(), b.hardware.toList())
    }
}

/** Ayudante para armar estructuras con un solo perfil (cuadrado). */
class Builder(private val values: Map<String, Double>, val profile: Profile) {
    val members = mutableListOf<Member>()
    val panels = mutableListOf<Panel>()
    val hardware = mutableListOf<Hardware>()
    private var n = 0

    /** Medida del perfil (lado). */
    val s: Double get() = profile.sectionW

    fun v(key: String): Double = values[key] ?: 0.0
    fun on(key: String): Boolean = (values[key] ?: 0.0) >= 0.5

    fun bar(name: String, axis: Axis, x: Double, y: Double, z: Double, length: Double, cutA: Int = 90, cutB: Int = 90) {
        if (length <= 0.5) return
        n++
        members += Member("m$n", name, profile.id, axis, x, y, z, length, false, cutA, cutB)
    }

    /** Barra con un perfil distinto al principal (por ejemplo el tubo interior de una pata telescópica). */
    fun barP(p: Profile, name: String, axis: Axis, x: Double, y: Double, z: Double, length: Double) {
        if (length <= 0.5) return
        n++
        members += Member("m$n", name, p.id, axis, x, y, z, length)
    }

    fun hw(type: HardwareType, name: String, x: Double, y: Double, z: Double, sx: Double, sy: Double, sz: Double) {
        n++
        hardware += Hardware("h$n", name, type, x, y, z, sx, sy, sz)
    }

    fun panel(name: String, material: String, x: Double, y: Double, z: Double, sx: Double, sy: Double, sz: Double) {
        if (sx <= 0 || sy <= 0 || sz <= 0) return
        n++
        panels += Panel("p$n", name, material, x, y, z, sx, sy, sz)
    }

    /** Cuatro patas verticales en las esquinas de un rectángulo. */
    fun legs(ox: Double, oy: Double, lx: Double, ly: Double, z: Double, height: Double, name: String = "Pata") {
        bar("$name delantera izq.", Axis.Z, ox, oy, z, height)
        bar("$name delantera der.", Axis.Z, ox + lx - s, oy, z, height)
        bar("$name trasera izq.", Axis.Z, ox, oy + ly - s, z, height)
        bar("$name trasera der.", Axis.Z, ox + lx - s, oy + ly - s, z, height)
    }

    /**
     * Marco perimetral horizontal entre patas (largueros en X entre patas, travesaños en Y entre patas).
     * Uniones a tope: las piezas van entre las patas.
     */
    fun ringBetweenLegs(ox: Double, oy: Double, lx: Double, ly: Double, z: Double, name: String) {
        bar("$name frente", Axis.X, ox + s, oy, z, lx - 2 * s)
        bar("$name atrás", Axis.X, ox + s, oy + ly - s, z, lx - 2 * s)
        bar("$name lado izq.", Axis.Y, ox, oy + s, z, ly - 2 * s)
        bar("$name lado der.", Axis.Y, ox + lx - s, oy + s, z, ly - 2 * s)
    }

    /** Marco perimetral completo (sin patas): largueros completos en X y travesaños entre ellos. */
    fun ring(ox: Double, oy: Double, lx: Double, ly: Double, z: Double, name: String, miter: Boolean = false) {
        if (miter) {
            bar("$name frente", Axis.X, ox, oy, z, lx, 45, 45)
            bar("$name atrás", Axis.X, ox, oy + ly - s, z, lx, 45, 45)
            bar("$name lado izq.", Axis.Y, ox, oy, z, ly, 45, 45)
            bar("$name lado der.", Axis.Y, ox + lx - s, oy, z, ly, 45, 45)
        } else {
            bar("$name frente", Axis.X, ox, oy, z, lx)
            bar("$name atrás", Axis.X, ox, oy + ly - s, z, lx)
            bar("$name lado izq.", Axis.Y, ox, oy + s, z, ly - 2 * s)
            bar("$name lado der.", Axis.Y, ox + lx - s, oy + s, z, ly - 2 * s)
        }
    }
}

/** Mesa genérica: patas, marco superior, marco inferior opcional, cubierta y repisa. */
internal fun tableLike(b: Builder, topMaterial: String, topName: String) {
    val s = b.s
    val l = b.v("largo")
    val w = b.v("ancho")
    val h = b.v("alto")
    val top = b.v("cubierta")
    val vuelo = b.v("vuelo").coerceAtMost(minOf(l, w) / 4)
    val lf = max(l - 2 * vuelo, 3 * s)
    val wf = max(w - 2 * vuelo, 3 * s)
    val legH = h - top
    b.legs(vuelo, vuelo, lf, wf, 0.0, legH)
    b.ringBetweenLegs(vuelo, vuelo, lf, wf, legH - s, "Marco sup.")
    if (b.on("inferior")) {
        val zi = b.v("alturaInf").coerceIn(0.0, legH - 3 * s)
        b.ringBetweenLegs(vuelo, vuelo, lf, wf, zi, "Marco inf.")
        if (b.on("repisa")) {
            b.panel("Repisa inferior", "Madera", vuelo + s, vuelo, zi + s, lf - 2 * s, wf, 18.0)
        }
    }
    if (top > 0) b.panel(topName, topMaterial, 0.0, 0.0, legH, l, w, top)
}

internal fun tableParams(
    l: Double, w: Double, h: Double, top: Double, vuelo: Double,
    inferior: Boolean, alturaInf: Double, repisa: Boolean,
) = listOf(
    Param("largo", "Largo", l, 200.0, 3000.0),
    Param("ancho", "Fondo", w, 200.0, 1500.0),
    Param("alto", "Alto total", h, 150.0, 1200.0),
    Param("cubierta", "Grosor de cubierta", top, 0.0, 80.0, help = "0 = sin cubierta"),
    Param("vuelo", "Vuelo de cubierta", vuelo, 0.0, 200.0, help = "Cuánto sobresale la cubierta del marco por cada lado"),
    Param("inferior", "Marco inferior", if (inferior) 1.0 else 0.0, 0.0, 1.0, unit = "", toggle = true),
    Param("alturaInf", "Altura del marco inferior", alturaInf, 0.0, 800.0),
    Param("repisa", "Repisa sobre marco inferior", if (repisa) 1.0 else 0.0, 0.0, 1.0, unit = "", toggle = true),
)

object Templates {
    /**
     * Diseños revisados uno por uno (geometría sin cruces, todo apoyado y conectado, se ve bien).
     * Los demás generadores se quedan en el código pero no se muestran.
     */
    val CURATED = listOf(
        // Mesas y escritorios
        "mesa_comedor", "mesa_marco", "escritorio", "escritorio_l", "mesa_centro", "mesa_bistro", "mesa_c", "barra", "mesa_asador",
        "mesa_extensible", "mesa_centro_extensible", "escritorio_extension", "escritorio_ajustable", "mesa_dibujo", "mesa_centro_elevable", "mesa_giratoria",
        // Asientos
        "silla", "banco", "banca_marco", "banco_alto", "taburete_redondo", "banco_giratorio", "banca_cajon",
        // Guardado
        "librero", "estante_industrial", "consola", "buro", "buro_cajon", "cajonera", "comoda", "archivero", "mueble_tv_cajones",
        "zapatera_puertas", "credenza", "alacena_corrediza", "vitrina", "locker", "mueble_bano_puertas", "mueble_lavabo", "gabinete_cocina",
        // Recámara
        "base_cama", "base_cama_cajones", "cama_nido",
        // Con ruedas
        "carrito_servicio", "carrito_bar", "carro_herramientas", "isla_movil", "carrito_taller", "carrito_lena", "base_movil",
        // Taller
        "banco_trabajo", "banco_trabajo_cajones", "banco_trabajo_ajustable",
        // Casa y exterior
        "perchero_arbol", "perchero_pared", "soporte_tv", "barandal", "pergola", "puerta_granero", "porton_corredizo",
    )

    val all: List<FurnitureTemplate> = (listOf(
        FurnitureTemplate(
            "mesa_comedor", "Mesa de comedor", "Mesas",
            "Mesa de 4 patas con marco perimetral y cubierta de madera. Clásica minimalista.",
            "ptr_112_14",
            tableParams(1600.0, 900.0, 760.0, 30.0, 40.0, false, 150.0, false),
            listOf(
                "Altura estándar de comedor: 74–77 cm. Deja al menos 60 cm por persona a lo largo.",
                "Si el largo pasa de 1.80 m usa PTR de 1½\" o 2\" para que no se sienta flexible.",
            ),
        ) { tableLike(it, "Madera", "Cubierta") },
        FurnitureTemplate(
            "escritorio", "Escritorio", "Mesas",
            "Escritorio de trabajo con marco sencillo. Se puede agregar repisa inferior.",
            "ptr_1_14",
            tableParams(1200.0, 600.0, 750.0, 25.0, 20.0, false, 120.0, false),
            listOf(
                "Altura cómoda: 72–76 cm. Fondo mínimo de 60 cm si usas monitor.",
                "Deja libre el marco frontal o súbelo para que no choquen las rodillas.",
            ),
        ) { tableLike(it, "Madera", "Cubierta") },
        FurnitureTemplate(
            "mesa_centro", "Mesa de centro", "Mesas",
            "Mesa baja de sala con marco inferior y repisa para revistas.",
            "ptr_1_14",
            tableParams(1000.0, 550.0, 420.0, 25.0, 0.0, true, 80.0, true),
            listOf("Altura típica: 40–45 cm, a la altura del asiento del sillón o un poco más baja."),
        ) { tableLike(it, "Madera", "Cubierta") },
        FurnitureTemplate(
            "buro", "Buró / mesa auxiliar", "Mesas",
            "Mesa pequeña de noche o auxiliar con repisa inferior.",
            "tc_1_18",
            tableParams(450.0, 400.0, 550.0, 18.0, 0.0, true, 120.0, true),
            listOf("Ponla a la altura del colchón o hasta 5 cm más alta."),
        ) { tableLike(it, "Madera", "Cubierta") },
        FurnitureTemplate(
            "consola", "Consola / recibidor", "Mesas",
            "Mesa angosta para pasillo o entrada, con repisa abajo.",
            "tc_1_18",
            tableParams(1000.0, 300.0, 800.0, 25.0, 0.0, true, 150.0, true),
            listOf("Fondo de 25–35 cm para que no estorbe el paso. Fíjala a la pared si es muy alta y angosta."),
        ) { tableLike(it, "Madera", "Cubierta") },
        FurnitureTemplate(
            "banco", "Banca", "Asientos",
            "Banca larga con asiento de madera y marco inferior para rigidez.",
            "ptr_1_14",
            tableParams(1200.0, 350.0, 450.0, 30.0, 0.0, true, 120.0, false),
            listOf("Altura de asiento: 43–46 cm. Usa madera de al menos 3 cm o refuerza al centro si pasa de 1.2 m."),
        ) { tableLike(it, "Madera", "Asiento") },
        FurnitureTemplate(
            "banco_alto", "Banco alto / taburete", "Asientos",
            "Banco para barra o desayunador con marco reposapiés.",
            "ptr_1_14",
            tableParams(350.0, 350.0, 650.0, 25.0, 0.0, true, 250.0, false),
            listOf(
                "Barra de 90 cm → banco de 60–65 cm. Barra de 105 cm → banco de 75 cm.",
                "El marco inferior funciona como reposapiés: ponlo a unos 25–30 cm del piso.",
            ),
        ) { tableLike(it, "Madera", "Asiento") },
        FurnitureTemplate(
            "banco_trabajo", "Banco de trabajo", "Taller",
            "Mesa robusta de taller con repisa inferior para herramienta.",
            "ptr_112_14",
            tableParams(1500.0, 700.0, 900.0, 40.0, 30.0, true, 200.0, true),
            listOf(
                "Altura ideal: a la altura de tu muñeca con el brazo colgando (unos 85–95 cm).",
                "Para soldar encima, usa cubierta de placa de acero en vez de madera.",
            ),
        ) { tableLike(it, "Madera", "Cubierta") },
        FurnitureTemplate(
            "librero", "Librero / estante", "Almacenaje",
            "Estante abierto de varios niveles con repisas de madera.",
            "tc_1_18",
            listOf(
                Param("largo", "Largo", 800.0, 300.0, 2400.0),
                Param("ancho", "Fondo", 300.0, 150.0, 800.0),
                Param("alto", "Alto", 1800.0, 400.0, 2600.0),
                Param("niveles", "Número de niveles", 5.0, 2.0, 10.0, unit = "", integer = true),
                Param("primer", "Altura del primer nivel", 100.0, 0.0, 600.0),
                Param("repisa", "Grosor de repisas", 18.0, 0.0, 50.0, help = "0 = sin repisas de madera"),
            ),
            listOf(
                "Para libros, separa los niveles 28–35 cm. Ancla a la pared cualquier mueble de más de 1.2 m.",
                "Repisas de más de 90 cm de largo se pandean: usa madera de 25 mm o agrega un travesaño al centro.",
            ),
        ) { b ->
            val s = b.s
            val l = b.v("largo")
            val w = b.v("ancho")
            val h = b.v("alto")
            val niveles = b.v("niveles").roundToInt().coerceAtLeast(2)
            val z0 = b.v("primer").coerceIn(0.0, h - 2 * s)
            val zTop = h - s
            b.legs(0.0, 0.0, l, w, 0.0, h, "Poste")
            for (i in 0 until niveles) {
                val z = z0 + (zTop - z0) * i / (niveles - 1)
                b.ringBetweenLegs(0.0, 0.0, l, w, z, "Nivel ${i + 1}")
                val t = b.v("repisa")
                if (t > 0) {
                    if (i == niveles - 1) b.panel("Repisa ${i + 1}", "Madera", 0.0, 0.0, h, l, w, t)
                    else b.panel("Repisa ${i + 1}", "Madera", s, 0.0, z + s, l - 2 * s, w, t)
                }
            }
        },
        FurnitureTemplate(
            "base_cama", "Base de cama", "Recámara",
            "Base tipo plataforma con largueros, travesaños y viga central con patas.",
            "ptr_112_14",
            listOf(
                Param("colchonL", "Largo del colchón", 1900.0, 1000.0, 2200.0, help = "Individual 190, King 200"),
                Param("colchonA", "Ancho del colchón", 1350.0, 700.0, 2000.0, help = "Ind. 100, Matr. 135, Queen 150, King 190–200"),
                Param("alto", "Altura de la base", 300.0, 100.0, 600.0),
                Param("holgura", "Holgura por lado", 20.0, 0.0, 100.0),
                Param("listones", "Travesaños de apoyo", 7.0, 3.0, 15.0, unit = "", integer = true),
                Param("central", "Viga y patas centrales", 1.0, 0.0, 1.0, unit = "", toggle = true),
                Param("tabla", "Triplay de apoyo", 0.0, 0.0, 1.0, unit = "", toggle = true),
            ),
            listOf(
                "Medidas de colchón en México: Individual 100×190, Matrimonial 135×190, Queen 150×200, King 190×200 cm.",
                "Separa los travesaños máximo 30 cm o pon triplay de 12–15 mm encima.",
            ),
        ) { b ->
            val s = b.s
            val hg = b.v("holgura")
            val lf = b.v("colchonL") + 2 * hg
            val wf = b.v("colchonA") + 2 * hg
            val h = b.v("alto")
            b.legs(0.0, 0.0, lf, wf, 0.0, h - s)
            b.ring(0.0, 0.0, lf, wf, h - s, "Marco")
            val n = b.v("listones").roundToInt().coerceAtLeast(2)
            // Travesaños sobre los largueros, repartidos a lo largo
            for (i in 0 until n) {
                val x = (lf - s) * i / (n - 1)
                b.bar("Travesaño ${i + 1}", Axis.Y, x, 0.0, h, wf)
            }
            if (b.on("central")) {
                val yc = (wf - s) / 2
                b.bar("Viga central", Axis.X, s, yc, h - s, lf - 2 * s)
                b.bar("Pata central 1", Axis.Z, (lf - s) / 3, yc, 0.0, h - s)
                b.bar("Pata central 2", Axis.Z, (lf - s) * 2 / 3, yc, 0.0, h - s)
            }
            if (b.on("tabla")) b.panel("Triplay de apoyo", "Triplay", 0.0, 0.0, h + s, lf, wf, 15.0)
        },
        FurnitureTemplate(
            "perchero", "Perchero / rack de ropa", "Recámara",
            "Rack de piso con base rectangular, dos postes y barra superior.",
            "tc_1_18",
            listOf(
                Param("largo", "Largo", 1200.0, 500.0, 2000.0),
                Param("ancho", "Fondo de la base", 450.0, 250.0, 700.0),
                Param("alto", "Alto", 1700.0, 900.0, 2200.0),
                Param("repisa", "Repisa en la base", 1.0, 0.0, 1.0, unit = "", toggle = true),
            ),
            listOf(
                "Para ropa larga (vestidos, abrigos) la barra debe quedar a 1.60–1.75 m.",
                "Si usarás ruedas, suelda una placa o tuerca en cada esquina de la base.",
            ),
        ) { b ->
            val s = b.s
            val l = b.v("largo")
            val w = b.v("ancho")
            val h = b.v("alto")
            b.ring(0.0, 0.0, l, w, 0.0, "Base")
            val yc = (w - s) / 2
            b.bar("Poste izq.", Axis.Z, 0.0, yc, s, h - 2 * s)
            b.bar("Poste der.", Axis.Z, l - s, yc, s, h - 2 * s)
            b.bar("Barra superior", Axis.X, 0.0, yc, h - s, l)
            if (b.on("repisa")) b.panel("Repisa de base", "Madera", s, s, s, l - 2 * s, w - 2 * s, 18.0)
        },
        FurnitureTemplate(
            "repisa_pared", "Repisa de pared", "Almacenaje",
            "Marco horizontal con travesaños que se atornilla a la pared y lleva tabla encima.",
            "tc_34_18",
            listOf(
                Param("largo", "Largo", 900.0, 300.0, 2400.0),
                Param("ancho", "Fondo", 250.0, 120.0, 500.0),
                Param("separacion", "Separación máx. de travesaños", 400.0, 150.0, 800.0),
                Param("tabla", "Grosor de tabla", 25.0, 0.0, 50.0, help = "0 = sin tabla"),
            ),
            listOf(
                "Atornilla el larguero trasero a la pared con taquetes cada 40 cm, idealmente a montantes.",
                "Barrena el larguero trasero antes de pintar para no dañar el acabado.",
            ),
        ) { b ->
            val s = b.s
            val l = b.v("largo")
            val w = b.v("ancho")
            b.ring(0.0, 0.0, l, w, 0.0, "Marco", miter = true)
            val sep = b.v("separacion")
            val spans = kotlin.math.ceil((l - s) / sep).toInt().coerceAtLeast(1)
            for (i in 1 until spans) {
                val x = (l - s) * i / spans
                b.bar("Travesaño ${i}", Axis.Y, x, s, 0.0, w - 2 * s)
            }
            val t = b.v("tabla")
            if (t > 0) b.panel("Tabla", "Madera", 0.0, 0.0, s, l, w, t)
        },
    ) + MoreTemplates.list + MechTemplates.list).filter { it.id in CURATED }.sortedBy { CURATED.indexOf(it.id) }


    fun byId(id: String?): FurnitureTemplate? = all.firstOrNull { it.id == id }
}
