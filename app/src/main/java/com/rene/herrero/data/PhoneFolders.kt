package com.rene.herrero.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import java.io.File

/**
 * Las carpetas de verdad, sin pedir permisos de almacenamiento.
 *
 * - Android 10 o más nuevo deja crear archivos en Documentos sin preguntar (MediaStore). Siguen ahí al desinstalar, pero
 *   ya no son "de la app": para leerlos al reinstalar hay que señalar la carpeta en el selector de Android.
 * - En Android 8 y 9 la carpeta se señala desde el principio en ese mismo selector.
 */
class PhoneFolders(context: Context) : BackupFolders {
    private val files: ContentResolver = context.contentResolver

    override val automatic: BackupFolder? = if (Build.VERSION.SDK_INT >= 29) DocumentsFolder(files) else null

    override fun leftBehind(): Boolean = previous() != null

    override fun read(picked: String): List<String> = attempt("leer la carpeta") {
        val here = children(root(Uri.parse(picked)))
        // Si señalaron Documentos en vez de HerreroApp, también se busca adentro
        val inside = here.filter { it.isFolder && it.name.equals(NAME, ignoreCase = true) }.flatMap { children(it.uri) }
        (here + inside).filter { !it.isFolder && (it.name.endsWith(".json", ignoreCase = true) || it.type == JSON) && it.size < 64_000_000 }
            .sortedByDescending { it.modified }.take(200)
            .mapNotNull { doc -> attempt("leer ${doc.name}") { files.openInputStream(doc.uri)!!.use { it.bufferedReader().readText() } } }
    }.orEmpty()

    override fun keep(picked: String): String? = attempt("usar la carpeta") {
        val tree = Uri.parse(picked)
        files.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val root = root(tree)
        val own = path(root).lastOrNull().equals(NAME, ignoreCase = true)
        val folder = if (own) root else children(root).firstOrNull { it.isFolder && it.name.equals(NAME, ignoreCase = true) }?.uri
            ?: DocumentsContract.createDocument(files, root, Document.MIME_TYPE_DIR, NAME)
        folder!!.toString()
    }

    override fun open(kept: String): BackupFolder? = runCatching { PickedFolder(files, Uri.parse(kept)) }.getOrNull()

    override fun isAutomatic(picked: String): Boolean = runCatching {
        DocumentsContract.getTreeDocumentId(Uri.parse(picked)).trimEnd('/').lowercase() in
            setOf("primary:documents/herreroapp", "primary:documents", "home:herreroapp", "home:")
    }.getOrDefault(false)

    private class Doc(val uri: Uri, val name: String, val type: String, val size: Long, val modified: Long) {
        val isFolder get() = type == Document.MIME_TYPE_DIR
    }

    private fun root(tree: Uri): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

    private fun children(folder: Uri): List<Doc> {
        val list = DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getDocumentId(folder))
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
        return files.query(list, columns, null, null, null)?.use { c ->
            buildList {
                while (c.moveToNext()) add(
                    Doc(
                        DocumentsContract.buildDocumentUriUsingTree(folder, c.getString(0)),
                        c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getLong(3), c.getLong(4),
                    ),
                )
            }
        }.orEmpty()
    }

    companion object {
        const val NAME = "HerreroApp"
        private const val JSON = "application/json"
        private const val STORAGE = "com.android.externalstorage.documents"

        /** La primera de estas carpetas que existe en la memoria del teléfono; null si no hay ninguna. */
        @Suppress("DEPRECATION") // sigue siendo la forma de saberlo sin pedir permisos
        private fun firstThatExists(vararg paths: String): String? = runCatching {
            paths.firstOrNull { File(Environment.getExternalStorageDirectory(), it).isDirectory }
        }.getOrNull()

        /** La carpeta que dejó una instalación anterior. */
        private fun previous(): String? = firstThatExists("${Environment.DIRECTORY_DOCUMENTS}/$NAME", NAME)

        /** Dónde abrir el selector de Android: en la carpeta de las copias si existe, o en Documentos; si no, en la raíz. */
        fun start(): Uri = DocumentsContract.buildDocumentUri(STORAGE, "primary:" + (previous() ?: firstThatExists(Environment.DIRECTORY_DOCUMENTS) ?: ""))

        /** "primary:Documents/HerreroApp" -> [Documents, HerreroApp] */
        private fun path(folder: Uri): List<String> = DocumentsContract.getDocumentId(folder).substringAfter(':').split('/').filter { it.isNotBlank() }

        /** Escribe y comprueba que haya quedado completo. */
        private fun ContentResolver.put(uri: Uri, text: String): Boolean = attempt("escribir") {
            val bytes = text.toByteArray()
            openOutputStream(uri, "w")!!.use { it.write(bytes) }
            val size = openFileDescriptor(uri, "r")!!.use { it.statSize }
            check(size < 0 || size == bytes.size.toLong()) { "quedó de $size en vez de ${bytes.size}" }
        } != null

        /** Con el almacenamiento todo puede fallar (sin espacio, sin permiso, carpeta borrada): se anota y se sigue. */
        private fun <T> attempt(what: String, action: () -> T): T? = runCatching(action).onFailure { Log.w(NAME, "Copias: no se pudo $what", it) }.getOrNull()
    }

    /** Documentos/HerreroApp por MediaStore. Solo ve los archivos que creó esta instalación. */
    @RequiresApi(29)
    private class DocumentsFolder(private val files: ContentResolver) : BackupFolder {
        override val label = "Documentos/$NAME"

        override fun create(name: String, text: String): String? = attempt("crear $name") {
            val about = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, JSON)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/$NAME")
            }
            val uri = files.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), about)!!
            if (files.put(uri, text)) uri.toString() else { files.delete(uri, null, null); null }
        }

        /** La consulta no encuentra lo que está en la papelera, aunque todavía se pueda abrir. */
        override fun exists(address: String): Boolean = runCatching {
            val uri = Uri.parse(address)
            files.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)!!.use { it.moveToFirst() } &&
                files.openFileDescriptor(uri, "r")!!.use { it.statSize } > 0
        }.getOrDefault(false)

        override fun delete(address: String) { attempt("borrar una copia vieja") { files.delete(Uri.parse(address), null, null) } }
    }

    /** Una carpeta que la persona señaló en el selector de Android. */
    private class PickedFolder(private val files: ContentResolver, private val folder: Uri) : BackupFolder {
        override val label: String = run {
            val id = DocumentsContract.getDocumentId(folder)
            val names = path(folder).mapIndexed { i, n ->
                if (i > 0) n else when (n) { "Documents" -> "Documentos"; "Download" -> "Descargas"; else -> n }
            }
            when {
                id.startsWith("home:") -> listOf("Documentos") + names
                id.startsWith("primary:") -> names
                else -> listOf("Tarjeta SD") + names
            }.joinToString("/")
        }

        override fun create(name: String, text: String): String? = attempt("crear $name") {
            val uri = DocumentsContract.createDocument(files, folder, JSON, name)!!
            if (files.put(uri, text)) uri.toString() else { delete(uri.toString()); null }
        }

        override fun exists(address: String): Boolean = runCatching {
            files.openFileDescriptor(Uri.parse(address), "r")!!.use { it.statSize } != 0L
        }.getOrDefault(false)

        override fun delete(address: String) { attempt("borrar una copia vieja") { DocumentsContract.deleteDocument(files, Uri.parse(address)) } }
    }
}
