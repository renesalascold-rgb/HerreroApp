package com.rene.herrero.data

import androidx.compose.runtime.mutableStateOf
import com.rene.herrero.model.Design
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Una carpeta del teléfono donde se dejan copias. Cada archivo se reconoce por su dirección. */
interface BackupFolder {
    /** Su nombre, para enseñarlo: "Documentos/HerreroApp". */
    val label: String
    /** Crea un archivo y regresa su dirección; null si no quedó completo. */
    fun create(name: String, text: String): String?
    fun exists(address: String): Boolean
    fun delete(address: String)
}

/** Las carpetas que da el teléfono ([PhoneFolders]). Las pruebas ponen unas de mentira. */
interface BackupFolders {
    /** La que se puede usar sin preguntar nada; null en Android 8 y 9. */
    val automatic: BackupFolder?
    /** ¿Está en el teléfono la carpeta de cuando la app estuvo instalada antes? */
    fun leftBehind(): Boolean
    /** Textos de las copias que hay en una carpeta señalada por la persona. */
    fun read(picked: String): List<String>
    /** Deja lista una carpeta señalada para copiar siempre ahí y regresa cómo volver a abrirla; null si no se puede. */
    fun keep(picked: String): String?
    fun open(kept: String): BackupFolder?
    /** La carpeta señalada es la misma que se usa sola. */
    fun isAutomatic(picked: String): Boolean
}

/** Sin carpetas: para las pruebas que no revisan las copias. */
object NoFolders : BackupFolders {
    override val automatic: BackupFolder? = null
    override fun leftBehind() = false
    override fun read(picked: String) = emptyList<String>()
    override fun keep(picked: String): String? = null
    override fun open(kept: String): BackupFolder? = null
    override fun isAutomatic(picked: String) = false
}

/**
 * Copia automática fuera de la app, para que desinstalarla no borre nada.
 *
 * Al desinstalar, Android borra los archivos internos pero no los de Documentos. Cada cambio se copia ahí solo, con el
 * mismo formato de «Guardar copia». Queda un archivo por día y se conservan los de los últimos siete días con cambios.
 *
 * Un archivo nunca se reescribe: se hace uno nuevo y luego se borra el anterior. Así siempre hay una copia completa,
 * aunque el teléfono se apague a la mitad, y al recuperar nunca se lee contenido viejo (Android puede tener en memoria
 * lo que decía antes un archivo que se reescribió).
 *
 * Al reinstalar, Android no deja leer esos archivos hasta que la persona señala la carpeta. Entonces [join] junta las
 * copias: de cada instalación usa la última, y de cada proyecto, la versión más nueva.
 */
class Backup internal constructor(
    private val memory: File,
    private val folders: BackupFolders,
    private val now: () -> Long = System::currentTimeMillis,
    private val pause: Long = 1500L,
) {
    /** Lo que se enseña en Ajustes y en el inicio. */
    data class State(
        /** Carpeta donde se copia; null = falta elegir una. */
        val place: String? = null,
        /** Hora de la última copia; 0 = todavía ninguna. */
        val at: Long = 0L,
        /** La última vez no se pudo escribir. */
        val failed: Boolean = false,
        /** Quedaron copias de cuando la app estuvo instalada antes. */
        val leftBehind: Boolean = false,
    )

    /** Lo que se encontró en una carpeta, ya junto. */
    class Found(val designs: List<Design>, val settings: Settings?, val installs: Map<String, Long>)

    private class Content(val designs: List<Design>, val settings: Settings) {
        /** Una app recién instalada no tiene nada que proteger. */
        val blank get() = designs.isEmpty() && settings.barPrices.isEmpty() && settings.panelPrices.isEmpty() && settings.customProfiles.isEmpty()
    }
    private class Copy(val address: String, val day: String)

    val state = mutableStateOf(State())

    private val disk = Executors.newSingleThreadScheduledExecutor { Thread(it, "copias").apply { isDaemon = true } }
    private val pending = AtomicReference<Content?>(null)
    private var waiting: ScheduledFuture<*>? = null

    /** Cada instalación firma sus copias, para distinguirlas de las que dejaron las de antes. */
    private var install = UUID.randomUUID().toString().take(8)
    /** Instalaciones cuyas copias ya se juntaron aquí, y hasta qué momento. */
    @Volatile private var included = emptyMap<String, Long>()

    // De aquí para abajo solo se tocan desde el hilo de las copias
    /** Carpeta que eligió la persona; null = la automática. */
    private var kept: String? = null
    private var copies = emptyList<Copy>()
    private var print = ""
    private var at = 0L

    init {
        runCatching {
            val o = JSONObject(memory.readText())
            install = o.getString("install")
            included = readDates(o.optJSONObject("includes"))
            kept = o.optString("folder").ifEmpty { null }
            val a = o.getJSONArray("copies")
            copies = (0 until a.length()).map { i -> a.getJSONObject(i).let { Copy(it.getString("address"), it.getString("day")) } }
            print = o.optString("print")
            at = o.optLong("at")
        }
        state.value = State(folder()?.label, at, leftBehind = copies.isEmpty() && folders.leftBehind())
    }

    private fun folder(): BackupFolder? = kept?.let { folders.open(it) } ?: folders.automatic

    /** Algo cambió: se copia en cuanto pase un momento sin más cambios. */
    @Synchronized
    fun changed(designs: List<Design>, settings: Settings) {
        pending.set(Content(designs, settings))
        schedule(pause)
    }

    /** La app pasa a segundo plano: lo pendiente se copia ya. */
    @Synchronized
    fun hurry() {
        if (pending.get() != null) schedule(0)
    }

    private fun schedule(delay: Long) {
        waiting?.cancel(false)
        waiting = disk.schedule({ runCatching { copy() }.onFailure { publish(failed = true) } }, delay, TimeUnit.MILLISECONDS)
    }

    private fun copy() {
        val content = pending.getAndSet(null) ?: return
        if (copies.isEmpty() && content.blank) return
        val folder = folder() ?: return publish()
        val body = AppStore.writeAll(content.designs, content.settings)
        val fresh = digest(body.toString())
        val last = copies.lastOrNull()
        if (last != null && fresh == print && folder.exists(last.address)) return publish()

        val t = now()
        val (day, hour) = SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(Date(t)).split(' ')
        val address = folder.create("HerreroApp $day $hour.json", sign(body.put("exportedAt", t)).toString())
        if (address == null) {
            if (kept == null || folders.automatic == null) return publish(failed = true)
            // La carpeta elegida ya no está (la borraron, sacaron la tarjeta): se vuelve a la de siempre
            kept = null
            copies = emptyList()
            pending.compareAndSet(null, content)
            return copy()
        }
        // Ya hay una copia completa: ahora sí se borra la de hace rato, y las de hace muchos días
        val days = copies.filter { it.day != day }.takeLast(KEEP - 1) + Copy(address, day)
        val old = copies - days.toSet()
        copies = days
        print = fresh
        at = t
        remember()
        old.forEach { folder.delete(it.address) }
        publish()
    }

    private fun publish(failed: Boolean = false) = show { it.copy(place = folder()?.label, at = at, failed = failed) }

    /** El estado lo cambian la pantalla y el hilo de las copias: uno a la vez. */
    private fun show(change: (State) -> State) = synchronized(state) { state.value = change(state.value) }

    private fun remember() {
        val o = JSONObject().put("install", install).put("includes", JSONObject(included)).put("folder", kept ?: "").put("print", print).put("at", at)
        o.put("copies", JSONArray().apply { copies.forEach { put(JSONObject().put("address", it.address).put("day", it.day)) } })
        AppStore.writeSafely(memory) { o.toString() }
    }

    /** Pone de qué instalación es una copia y cuáles otras ya trae adentro. */
    internal fun sign(o: JSONObject): JSONObject = o.put("install", install).put("includes", JSONObject(included))

    /** Lo que hay en una carpeta señalada; null si ahí no hay copias de la app. Lee archivos: fuera del hilo de la pantalla. */
    fun look(picked: String): Found? = join(folders.read(picked))

    /** Lo de estas instalaciones ya está en la app: si luego se borra un proyecto, sus copias viejas no lo regresan. */
    internal fun include(installs: Map<String, Long>) {
        val all = included.toMutableMap()
        for ((id, t) in installs) if (id != install) all[id] = maxOf(all[id] ?: 0L, t)
        included = all
        show { it.copy(leftBehind = false) }
        disk.execute {
            print = "" // para que la próxima copia ya diga cuáles trae adentro, aunque no haya llegado nada nuevo
            remember()
        }
    }

    /** De aquí en adelante se copia en la carpeta señalada. Falso si Android no deja escribir ahí. */
    fun use(picked: String): Boolean {
        val k = if (folders.automatic != null && folders.isAutomatic(picked)) null else folders.keep(picked) ?: return false
        disk.submit {
            if (k != kept) {
                kept = k
                copies = emptyList()
                print = ""
                at = 0L
                remember()
            }
            publish()
        }.get()
        return true
    }

    /** La persona prefirió empezar de cero: no se vuelve a ofrecer en esta sesión (en Ajustes sigue). */
    fun ignoreLeftBehind() = show { it.copy(leftBehind = false) }

    /** Copia lo pendiente y espera a que termine (para las pruebas). */
    internal fun flush() { hurry(); disk.submit {}.get() }

    companion object {
        /** Días con cambios que se conservan. */
        internal const val KEEP = 7

        private fun digest(s: String): String =
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

        private fun readDates(o: JSONObject?): Map<String, Long> {
            if (o == null) return emptyMap()
            val r = mutableMapOf<String, Long>()
            o.keys().forEach { k -> r[k] = o.optLong(k) }
            return r
        }

        /** Junta varias copias; null si ninguna es de HerreroApp. Las dañadas se saltan. */
        internal fun join(texts: List<String>): Found? {
            class One(val install: String, val at: Long, val includes: Map<String, Long>, val designs: List<Design>, val settings: Settings?)
            val all = texts.mapIndexedNotNull { i, text ->
                runCatching {
                    val o = JSONObject(text)
                    val a = o.getJSONArray("designs")
                    check(o.getString("app") == "HerreroApp")
                    One(
                        // Las copias de versiones viejas no dicen de qué instalación son: se usan todas
                        o.optString("install").ifEmpty { "?$i" }, o.optLong("exportedAt"), readDates(o.optJSONObject("includes")),
                        (0 until a.length()).mapNotNull { runCatching { AppStore.readDesign(a.getJSONObject(it)) }.getOrNull() },
                        o.optJSONObject("settings")?.let { runCatching { AppStore.readSettings(it) }.getOrNull() },
                    )
                }.getOrNull()
            }
            val latest = all.groupBy { it.install }.values.map { l -> l.maxBy { it.at } }
            val use = latest.filter { one -> latest.none { (it.includes[one.install] ?: -1L) >= one.at } }.sortedByDescending { it.at }
            if (use.isEmpty()) return null
            val installs = mutableMapOf<String, Long>()
            for (one in latest) {
                if (!one.install.startsWith("?")) installs[one.install] = maxOf(installs[one.install] ?: 0L, one.at)
                for ((id, t) in one.includes) installs[id] = maxOf(installs[id] ?: 0L, t)
            }
            return Found(
                designs = use.flatMap { it.designs }.groupBy { it.id }.values.map { l -> l.maxBy { it.updatedAt } }.sortedByDescending { it.updatedAt },
                settings = use.mapNotNull { it.settings }.reduceOrNull { newer, older -> AppStore.fill(newer, older) },
                installs = installs,
            )
        }
    }
}
