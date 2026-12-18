package com.izedra.listacompra.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Versión publicada en GitHub Releases y la dirección de su APK. */
data class AppRelease(val version: String, val apkUrl: String)

/** Consulta la última Release del repositorio de la app. */
class UpdateChecker(private val repo: String = REPO) {

    /** Devuelve la última Release si es más nueva que [currentVersion]; si no, null. */
    suspend fun newerThan(currentVersion: String): AppRelease? =
        latest()?.takeIf { isNewer(it.version, currentVersion) }

    private suspend fun latest(): AppRelease? = withContext(Dispatchers.IO) {
        val conn = URL("https://api.github.com/repos/$repo/releases/latest").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            parseRelease(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val REPO = "Izedra/listacompra"
        private const val TIMEOUT_MS = 10_000

        /** Extrae versión (sin la «v» de la etiqueta) y el primer APK adjunto. */
        fun parseRelease(json: String): AppRelease? {
            val obj = JSONObject(json)
            val assets = obj.optJSONArray("assets") ?: return null
            val apk = (0 until assets.length())
                .map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk") }
                ?: return null
            return AppRelease(
                version = obj.getString("tag_name").removePrefix("v"),
                apkUrl = apk.getString("browser_download_url"),
            )
        }

        /** Compara versiones numéricas tipo 1.2.3; lo que no es número se ignora. */
        fun isNewer(remote: String, current: String): Boolean {
            val r = parts(remote)
            val c = parts(current)
            for (i in 0 until maxOf(r.size, c.size)) {
                val diff = r.getOrElse(i) { 0 } - c.getOrElse(i) { 0 }
                if (diff != 0) return diff > 0
            }
            return false
        }

        private fun parts(version: String): List<Int> =
            version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    }
}
