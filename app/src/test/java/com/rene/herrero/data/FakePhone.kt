package com.rene.herrero.data

import java.io.File
import java.nio.file.Files

/**
 * Las carpetas de un teléfono de mentira, con las mismas reglas que Android: lo que hay en Documentos sobrevive al
 * desinstalar, pero la app reinstalada no puede leerlo ni cambiarlo hasta que la persona señala la carpeta.
 */
internal class FakePhone(private val android: Int = 34) {
    class Doc(val folder: String, var name: String, var text: String, val owner: Int)

    val docs = linkedMapOf<String, Doc>()
    /** Ya no cabe nada más. */
    var full = false
    /** Veces que se escribió un archivo. */
    var writes = 0
    /** Carpetas que ya no existen (tarjeta SD afuera, por ejemplo). */
    val gone = mutableSetOf<String>()

    private var ids = 0
    private var installs = 0

    val names get() = docs.values.map { it.name }

    /** Instala la app desde cero: archivos internos vacíos y otro dueño para lo que escriba. */
    fun install(): AppStore = AppStore(folder(), folders())

    fun folder(): File = Files.createTempDirectory("herrero").toFile()

    fun folders(): BackupFolders = object : BackupFolders {
        val me = ++installs
        override val automatic = if (android >= 29) Folder(DOCUMENTS, me, all = false) else null
        override fun leftBehind() = docs.values.any { it.folder == DOCUMENTS }
        override fun read(picked: String) = docs.values.filter { it.folder == picked }.map { it.text }
        override fun keep(picked: String) = if (picked in gone) null else picked
        override fun open(kept: String) = Folder(kept, me, all = true)
        override fun isAutomatic(picked: String) = picked == DOCUMENTS
    }

    private inner class Folder(override val label: String, val me: Int, val all: Boolean) : BackupFolder {
        private fun mine(address: String) = docs[address]?.takeIf { it.folder == label && (all || it.owner == me) && label !in gone }
        override fun create(name: String, text: String): String? {
            if (full || label in gone) return null
            val taken = docs.values.filter { it.folder == label }.map { it.name }
            val free = generateSequence(0) { it + 1 }.map { if (it == 0) name else name.replace(".json", " ($it).json") }.first { it !in taken }
            writes++
            return "doc${++ids}".also { docs[it] = Doc(label, free, text, me) }
        }
        override fun overwrite(address: String, text: String): Boolean {
            if (full) return false
            (mine(address) ?: return false).text = text
            writes++
            return true
        }
        override fun exists(address: String) = mine(address) != null
        override fun delete(address: String) { if (mine(address) != null) docs.remove(address) }
    }

    companion object { const val DOCUMENTS = "Documentos/HerreroApp" }
}
