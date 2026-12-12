package com.rene.herrero.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Actualizaciones desde GitHub Releases del repositorio de la app.
 * Cada compilación publica la versión "v1.0.N" con el archivo HerreroApp.apk;
 * N es también el versionCode de la app, así se compara cuál es más nueva.
 */
object Updater {
    const val REPO = "renesalascold-rgb/herreroapp"

    data class Release(
        val versionCode: Long,
        val versionName: String,
        val notes: String,
        val apkUrl: String,
        val sizeBytes: Long,
        val pageUrl: String,
    )

    fun currentVersionCode(context: Context): Long = runCatching {
        PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))
    }.getOrDefault(0L)

    fun currentVersionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    /** La versión publicada más reciente, o null si no hay internet o no hay versiones. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "HerreroApp")
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            try {
                if (c.responseCode != 200) return@runCatching null
                val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                val tag = o.optString("tag_name")
                val code = tag.substringAfterLast('.').toLongOrNull() ?: return@runCatching null
                val assets = o.optJSONArray("assets") ?: return@runCatching null
                var url = ""
                var size = 0L
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) {
                        url = a.optString("browser_download_url")
                        size = a.optLong("size", 0L)
                        break
                    }
                }
                if (url.isEmpty()) return@runCatching null
                Release(
                    versionCode = code,
                    versionName = tag.removePrefix("v"),
                    notes = o.optString("body").trim(),
                    apkUrl = url,
                    sizeBytes = size,
                    pageUrl = o.optString("html_url"),
                )
            } finally {
                c.disconnect()
            }
        }.getOrNull()
    }

    /** Descarga el APK al caché de la app. [onProgress] va de 0 a 1. */
    suspend fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "HerreroApp-${release.versionName}.apk")
        val c = URL(release.apkUrl).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "HerreroApp")
        c.instanceFollowRedirects = true
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        try {
            if (c.responseCode !in 200..299) error("El servidor respondió ${c.responseCode}")
            val total = c.contentLengthLong.takeIf { it > 0 } ?: release.sizeBytes
            c.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (total > 0) withContext(Dispatchers.Main) { onProgress((done.toFloat() / total).coerceIn(0f, 1f)) }
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        out
    }

    /** ¿Ya tiene permiso para instalar apps de esta fuente? */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Abre los ajustes de Android para permitir que HerreroApp instale actualizaciones. */
    fun askInstallPermission(context: Context) {
        val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }

    /** Abre el instalador de Android con el APK descargado. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }
}
