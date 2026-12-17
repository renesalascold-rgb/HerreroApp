package com.rene.herrero.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import com.rene.herrero.model.AssemblyStep
import com.rene.herrero.model.Axis
import com.rene.herrero.model.StepKind
import com.rene.herrero.model.DEFAULT_KERF
import com.rene.herrero.model.DEFAULT_STOCK
import com.rene.herrero.model.Design
import com.rene.herrero.model.Hardware
import com.rene.herrero.model.HardwareType
import com.rene.herrero.model.Member
import com.rene.herrero.model.Panel
import com.rene.herrero.model.Profile
import com.rene.herrero.model.ProfileCatalog
import com.rene.herrero.model.ProfileType
import com.rene.herrero.ui.LengthUnit
import com.rene.herrero.ui.Units
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

data class Settings(
    val stock: Double = DEFAULT_STOCK,
    val kerf: Double = DEFAULT_KERF,
    /** Precio por tramo, por id de perfil. Lo captura el usuario (no se inventan precios). */
    val barPrices: Map<String, Double> = emptyMap(),
    /** Precio por m², por material de tablero. */
    val panelPrices: Map<String, Double> = emptyMap(),
    val customProfiles: List<Profile> = emptyList(),
    /** Ya vio los consejos del diseñador. */
    val tipsSeen: Boolean = false,
    /** Unidad de medida para mostrar: CM (por defecto), MM o IN. */
    val unit: String = "CM",
    /** Hoja estándar de tablero (mm) y grosor de sierra. */
    val sheetLength: Double = 2440.0,
    val sheetWidth: Double = 1220.0,
    val saw: Double = 3.0,
    /** Respetar la veta al acomodar piezas en la hoja. */
    val grain: Boolean = true,
    /** kg/m³ por material de tablero (si no está, se usa el valor de fábrica). */
    val densities: Map<String, Double> = emptyMap(),
    /** Apariencia: LIGHT (de fábrica), DARK o SYSTEM. */
    val theme: String = "LIGHT",
)

/**
 * Guarda todo en archivos JSON dentro de la app (sin internet, sin cuentas).
 * Diseños: files/designs/<id>.json · Ajustes: files/settings.json
 * Esos archivos se borran al desinstalar; por eso cada cambio se copia también fuera de la app ([backup]).
 */
class AppStore internal constructor(root: File, folders: BackupFolders = NoFolders, memory: File = root) {
    private val dir = File(root, "designs").apply { mkdirs() }
    private val settingsFile = File(root, "settings.json")
    private val disk = Executors.newSingleThreadExecutor()
    /** Proyectos que cambiaron y todavía no se escriben. */
    private val pending = ConcurrentHashMap<String, Design>()

    val designs = mutableStateListOf<Design>()
    val settings = mutableStateOf(Settings())

    /** Copia en una carpeta del teléfono que no se borra con la app. */
    val backup = Backup(File(memory, "backup.json"), folders)

    /** Versión nueva disponible (se revisa al abrir la app). */
    val update = mutableStateOf<Updater.Release?>(null)
    /** Ya se revisó en esta sesión. */
    var updateChecked = false

    init {
        settings.value = runCatching { readSettings(JSONObject(settingsFile.readText())) }.getOrDefault(Settings())
        Units.state.value = LengthUnit.from(settings.value.unit)
        val loaded = dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty().mapNotNull { f ->
            runCatching { readDesign(JSONObject(f.readText())) }.getOrNull()
        }
        designs.addAll(loaded.sortedByDescending { it.updatedAt })
        // Por si la última vez se cerró antes de copiar, o alguien borró la carpeta; si todo está igual no escribe nada
        changed()
    }

    private fun changed() = backup.changed(designs.toList(), settings.value)

    val allProfiles: List<Profile> get() = ProfileCatalog.base + settings.value.customProfiles

    fun profile(id: String): Profile =
        allProfiles.firstOrNull { it.id == id } ?: ProfileCatalog.fallback

    fun design(id: String): Design? = designs.firstOrNull { it.id == id }

    fun save(design: Design) {
        val d = design.copy(updatedAt = System.currentTimeMillis())
        val i = designs.indexOfFirst { it.id == d.id }
        if (i >= 0) designs.removeAt(i)
        designs.add(0, d)
        write(d)
        changed()
    }

    /** Pone proyectos que vienen de una copia, con su fecha. Los que ya existen (mismo id) se reemplazan. */
    private fun put(list: List<Design>) {
        if (list.isEmpty()) return
        val ids = list.map { it.id }.toSet()
        val all = (designs.filter { it.id !in ids } + list).sortedByDescending { it.updatedAt }
        designs.clear()
        designs.addAll(all)
        list.forEach(::write)
    }

    private fun write(d: Design) {
        // Al jalar el flexómetro llegan decenas de cambios por segundo: se escribe en otro hilo y solo el último
        if (pending.put(d.id, d) == null) disk.execute {
            pending.remove(d.id)?.let { last -> writeSafely(File(dir, "${last.id}.json")) { writeDesign(last).toString() } }
        }
    }

    fun delete(id: String) {
        designs.removeAll { it.id == id }
        pending.remove(id)
        disk.execute { File(dir, "$id.json").delete() }
        changed()
    }

    /** Espera a que termine de escribirse lo pendiente (para las pruebas). */
    internal fun flush() { disk.submit {}.get() }

    /** Todos los proyectos y ajustes en un solo JSON, para «Guardar copia». */
    fun exportAll(): JSONObject = backup.sign(writeAll(designs, settings.value).put("exportedAt", System.currentTimeMillis()))

    /**
     * «Abrir copia»: agrega los proyectos de un archivo. Los que ya existen (mismo id) quedan como en la copia.
     * Regresa cuántos proyectos traía.
     */
    fun importAll(text: String): Int {
        val found = Backup.join(listOf(text)) ?: error("El archivo no es una copia de HerreroApp")
        take(found, found.designs)
        return found.designs.size
    }

    /** Qué pasó al señalar una carpeta. */
    class Opened(
        /** Proyectos que llegaron; null si ahí no había ninguna copia. */
        val arrived: Int?,
        /** Las copias ya se hacen en esa carpeta (o se quedan en la de siempre, si no se pidió cambiarla). */
        val ok: Boolean,
    )

    /**
     * La persona señaló una carpeta. Se traen los proyectos que haya ahí y, si se quiso cambiar ([move]) o todavía no se
     * había elegido ninguna, desde ahora las copias van a esa carpeta. De cada proyecto se queda la versión más nueva.
     */
    suspend fun openFolder(picked: String, move: Boolean): Opened {
        val found = withContext(Dispatchers.IO) { backup.look(picked) }
        val fresh = found?.designs.orEmpty().filter { d -> (design(d.id)?.updatedAt ?: -1L) < d.updatedAt }
        if (found != null) take(found, fresh)
        val ok = if (move || (found != null && backup.state.value.place == null)) withContext(Dispatchers.IO) { backup.use(picked) } else true
        changed()
        return Opened(found?.let { fresh.size }, ok)
    }

    private fun take(found: Backup.Found, list: List<Design>) {
        put(list)
        backup.include(found.installs)
        found.settings?.let { from -> updateSettings { fill(it, from) } }
        changed()
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        val s = transform(settings.value)
        settings.value = s
        Units.state.value = LengthUnit.from(s.unit)
        writeSafely(settingsFile) { writeSettings(s).toString() }
        changed()
    }

    companion object {
        @Volatile private var instance: AppStore? = null
        fun get(context: Context): AppStore =
            instance ?: synchronized(this) {
                instance ?: context.applicationContext.let { app ->
                    // noBackupFilesDir: lo que sabe de sus copias es de esta instalación, no debe llegar a otra por la nube de Google
                    AppStore(app.filesDir, PhoneFolders(app), app.noBackupFilesDir).also { instance = it }
                }
            }

        /** Escribe en un archivo aparte y luego lo cambia de nombre: si el teléfono se apaga a la mitad, queda el anterior. */
        internal fun writeSafely(file: File, text: () -> String) {
            runCatching {
                val t = text()
                val tmp = File(file.path + ".tmp")
                tmp.writeText(t)
                if (!tmp.renameTo(file)) { file.writeText(t); tmp.delete() }
            }
        }

        /** Ajustes que llegan en una copia: lo que la persona ya cambió en esta app manda, y de la copia se toma lo demás. */
        internal fun fill(current: Settings, from: Settings): Settings {
            val factory = Settings()
            fun <T> pick(get: (Settings) -> T): T = if (get(current) == get(factory)) get(from) else get(current)
            return Settings(
                stock = pick { it.stock },
                kerf = pick { it.kerf },
                barPrices = from.barPrices + current.barPrices,
                panelPrices = from.panelPrices + current.panelPrices,
                customProfiles = current.customProfiles + from.customProfiles.filter { p -> current.customProfiles.none { it.id == p.id } },
                tipsSeen = current.tipsSeen || from.tipsSeen,
                unit = pick { it.unit },
                sheetLength = pick { it.sheetLength },
                sheetWidth = pick { it.sheetWidth },
                saw = pick { it.saw },
                grain = pick { it.grain },
                densities = from.densities + current.densities,
                theme = pick { it.theme },
            )
        }

        // ---------- JSON ----------

        /** Todo lo que hay que cuidar, en un solo JSON. */
        internal fun writeAll(designs: List<Design>, settings: Settings): JSONObject = JSONObject().apply {
            put("app", "HerreroApp")
            put("format", 1)
            put("settings", writeSettings(settings))
            put("designs", JSONArray().apply { designs.forEach { put(writeDesign(it)) } })
        }

        fun writeDesign(d: Design): JSONObject = JSONObject().apply {
            put("id", d.id)
            put("name", d.name)
            put("templateId", d.templateId ?: "")
            put("templateProfileId", d.templateProfileId ?: "")
            put("notes", d.notes)
            put("updatedAt", d.updatedAt)
            // Formato 2: medidas en mm (igual que antes); la unidad de pantalla vive en ajustes.
            put("format", 2)
            put("params", JSONObject().apply { d.params.forEach { (k, v) -> put(k, v) } })
            put("members", JSONArray().apply {
                d.members.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id); put("name", m.name); put("profileId", m.profileId)
                        put("axis", m.axis.name); put("x", m.x); put("y", m.y); put("z", m.z)
                        put("length", m.length); put("rotated", m.rotated)
                        put("cutA", m.cutA); put("cutB", m.cutB)
                    })
                }
            })
            put("hardware", JSONArray().apply {
                d.hardware.forEach { h ->
                    put(JSONObject().apply {
                        put("id", h.id); put("name", h.name); put("type", h.type.name)
                        put("x", h.x); put("y", h.y); put("z", h.z)
                        put("sx", h.sx); put("sy", h.sy); put("sz", h.sz)
                    })
                }
            })
            put("panels", JSONArray().apply {
                d.panels.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id); put("name", p.name); put("material", p.material)
                        put("x", p.x); put("y", p.y); put("z", p.z)
                        put("sx", p.sx); put("sy", p.sy); put("sz", p.sz)
                        put("edges", p.edges)
                    })
                }
            })
            put("cutDone", JSONArray().apply { d.cutDone.forEach { put(it) } })
            put("stepsDone", JSONArray().apply { d.stepsDone.forEach { put(it) } })
            d.customSteps?.let { steps ->
                put("customSteps", JSONArray().apply {
                    steps.forEach { st ->
                        put(JSONObject().apply {
                            put("id", st.id); put("kind", st.kind.name); put("title", st.title)
                            put("detail", st.detail); put("notes", st.notes); put("welds", st.welds)
                            put("show", JSONArray().apply { st.show.forEach { put(it) } })
                            put("focus", JSONArray().apply { st.focus.forEach { put(it) } })
                        })
                    }
                })
            }
        }

        fun readDesign(o: JSONObject): Design {
            val params = mutableMapOf<String, Double>()
            o.optJSONObject("params")?.let { po -> po.keys().forEach { k -> params[k] = po.optDouble(k, 0.0) } }
            val members = mutableListOf<Member>()
            o.optJSONArray("members")?.let { a ->
                for (i in 0 until a.length()) {
                    val m = a.getJSONObject(i)
                    members += Member(
                        id = m.getString("id"),
                        name = m.optString("name", "Barra"),
                        profileId = m.optString("profileId", ProfileCatalog.fallback.id),
                        axis = runCatching { Axis.valueOf(m.getString("axis")) }.getOrDefault(Axis.X),
                        x = m.optDouble("x", 0.0), y = m.optDouble("y", 0.0), z = m.optDouble("z", 0.0),
                        length = m.optDouble("length", 100.0),
                        rotated = m.optBoolean("rotated", false),
                        cutA = m.optInt("cutA", 90), cutB = m.optInt("cutB", 90),
                    )
                }
            }
            val panels = mutableListOf<Panel>()
            o.optJSONArray("panels")?.let { a ->
                for (i in 0 until a.length()) {
                    val p = a.getJSONObject(i)
                    panels += Panel(
                        id = p.getString("id"),
                        name = p.optString("name", "Tablero"),
                        material = p.optString("material", "Madera"),
                        x = p.optDouble("x", 0.0), y = p.optDouble("y", 0.0), z = p.optDouble("z", 0.0),
                        sx = p.optDouble("sx", 100.0), sy = p.optDouble("sy", 100.0), sz = p.optDouble("sz", 18.0),
                        edges = p.optInt("edges", -1),
                    )
                }
            }
            val hardware = mutableListOf<Hardware>()
            o.optJSONArray("hardware")?.let { a ->
                for (i in 0 until a.length()) {
                    val h = a.getJSONObject(i)
                    val type = runCatching { HardwareType.valueOf(h.getString("type")) }.getOrNull() ?: continue
                    hardware += Hardware(
                        id = h.getString("id"), name = h.optString("name", type.label), type = type,
                        x = h.optDouble("x", 0.0), y = h.optDouble("y", 0.0), z = h.optDouble("z", 0.0),
                        sx = h.optDouble("sx", 40.0), sy = h.optDouble("sy", 40.0), sz = h.optDouble("sz", 40.0),
                    )
                }
            }
            fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }
            val customSteps = o.optJSONArray("customSteps")?.let { a ->
                (0 until a.length()).map { i ->
                    val st = a.getJSONObject(i)
                    AssemblyStep(
                        id = st.optString("id", "paso$i"),
                        kind = runCatching { StepKind.valueOf(st.optString("kind")) }.getOrDefault(StepKind.OTRO),
                        title = st.optString("title"),
                        detail = st.optString("detail"),
                        show = strings(st.optJSONArray("show")),
                        focus = strings(st.optJSONArray("focus")),
                        welds = st.optBoolean("welds", false),
                        notes = st.optString("notes"),
                    )
                }
            }
            return Design(
                hardware = hardware,
                cutDone = strings(o.optJSONArray("cutDone")).toSet(),
                stepsDone = strings(o.optJSONArray("stepsDone")).toSet(),
                customSteps = customSteps,
                id = o.getString("id"),
                name = o.optString("name", "Proyecto"),
                members = members,
                panels = panels,
                templateId = o.optString("templateId", "").ifBlank { null },
                templateProfileId = o.optString("templateProfileId", "").ifBlank { null },
                params = params,
                notes = o.optString("notes", ""),
                updatedAt = o.optLong("updatedAt", 0L),
            )
        }

        private fun mapToJson(m: Map<String, Double>) = JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }
        private fun jsonToMap(o: JSONObject?): Map<String, Double> {
            if (o == null) return emptyMap()
            val r = mutableMapOf<String, Double>()
            o.keys().forEach { k -> r[k] = o.optDouble(k, 0.0) }
            return r
        }

        fun writeSettings(s: Settings): JSONObject = JSONObject().apply {
            put("stock", s.stock)
            put("kerf", s.kerf)
            put("tipsSeen", s.tipsSeen)
            put("unit", s.unit)
            put("theme", s.theme)
            put("sheetLength", s.sheetLength); put("sheetWidth", s.sheetWidth); put("saw", s.saw)
            put("grain", s.grain)
            put("densities", mapToJson(s.densities))
            put("format", 2)
            put("barPrices", mapToJson(s.barPrices))
            put("panelPrices", mapToJson(s.panelPrices))
            put("customProfiles", JSONArray().apply {
                s.customProfiles.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id); put("type", p.type.name); put("name", p.name)
                        put("a", p.a); put("b", p.b); put("t", p.t)
                    })
                }
            })
        }

        fun readSettings(o: JSONObject): Settings {
            val customs = mutableListOf<Profile>()
            o.optJSONArray("customProfiles")?.let { a ->
                for (i in 0 until a.length()) {
                    val p = a.getJSONObject(i)
                    customs += Profile(
                        id = p.getString("id"),
                        type = runCatching { ProfileType.valueOf(p.getString("type")) }.getOrDefault(ProfileType.PTR_CUADRADO),
                        name = p.optString("name", "Perfil"),
                        a = p.optDouble("a", 25.4), b = p.optDouble("b", 25.4), t = p.optDouble("t", 1.9),
                        custom = true,
                    )
                }
            }
            return Settings(
                stock = o.optDouble("stock", DEFAULT_STOCK),
                kerf = o.optDouble("kerf", DEFAULT_KERF),
                barPrices = jsonToMap(o.optJSONObject("barPrices")),
                panelPrices = jsonToMap(o.optJSONObject("panelPrices")),
                customProfiles = customs,
                tipsSeen = o.optBoolean("tipsSeen", false),
                unit = o.optString("unit", "CM"),
                theme = o.optString("theme", "LIGHT"),
                sheetLength = o.optDouble("sheetLength", 2440.0),
                sheetWidth = o.optDouble("sheetWidth", 1220.0),
                saw = o.optDouble("saw", 3.0),
                grain = o.optBoolean("grain", true),
                densities = jsonToMap(o.optJSONObject("densities")),
            )
        }
    }
}
