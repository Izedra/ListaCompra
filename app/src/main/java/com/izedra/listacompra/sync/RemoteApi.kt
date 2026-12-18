package com.izedra.listacompra.sync

import com.izedra.listacompra.data.ShoppingItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Acceso a las tablas `lists` e `items` del servidor. Cada lista se identifica por su código. */
interface RemoteApi {
    suspend fun createList(code: String)
    suspend fun listExists(code: String): Boolean
    suspend fun fetch(code: String): List<ShoppingItem>
    suspend fun upsert(code: String, items: List<ShoppingItem>)
    suspend fun delete(code: String, ids: List<String>)
}

/**
 * Cliente REST (PostgREST) de Supabase, sin SDK. El código de la lista viaja en la
 * cabecera `x-list-code`, que las políticas RLS usan para filtrar las filas.
 */
class SupabaseRemoteApi(baseUrl: String, private val apiKey: String) : RemoteApi {
    private val base = baseUrl.trimEnd('/') + "/rest/v1"
    private val endpoint = "$base/items"

    override suspend fun createList(code: String) {
        request(
            "POST", "$base/lists", code,
            JSONObject().put("code", code).put("created_at", System.currentTimeMillis()).toString(),
            mapOf("Prefer" to "return=minimal"),
        )
    }

    override suspend fun listExists(code: String): Boolean =
        JSONArray(request("GET", "$base/lists?select=code&code=eq.${enc(code)}", code)).length() > 0

    override suspend fun fetch(code: String): List<ShoppingItem> {
        val body = request("GET", "$endpoint?select=*&list_code=eq.${enc(code)}", code)
        val array = JSONArray(body)
        return (0 until array.length()).map { array.getJSONObject(it).toItem() }
    }

    override suspend fun upsert(code: String, items: List<ShoppingItem>) {
        if (items.isEmpty()) return
        val array = JSONArray()
        items.forEach { array.put(it.toJson(code)) }
        request(
            "POST", endpoint, code, array.toString(),
            mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
        )
    }

    override suspend fun delete(code: String, ids: List<String>) {
        if (ids.isEmpty()) return
        val list = ids.joinToString(",") { "\"$it\"" }
        request("DELETE", "$endpoint?id=in.(${enc(list)})&list_code=eq.${enc(code)}", code)
    }

    private suspend fun request(
        method: String,
        url: String,
        code: String,
        body: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("apikey", apiKey)
            // Las claves antiguas (anon, JWT) también van en Authorization; las nuevas, no.
            if (apiKey.startsWith("eyJ")) conn.setRequestProperty("Authorization", "Bearer $apiKey")
            conn.setRequestProperty("x-list-code", code)
            conn.setRequestProperty("Accept", "application/json")
            extraHeaders.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IOException("HTTP $status: $text")
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    private fun ShoppingItem.toJson(code: String) = JSONObject()
        .put("id", id)
        .put("list_code", code)
        .put("name", name)
        .put("quantity", quantity)
        .put("purchased", purchased)
        .put("created_at", createdAt)
        .put("updated_at", updatedAt)

    private fun JSONObject.toItem() = ShoppingItem(
        id = getString("id"),
        name = getString("name"),
        quantity = getInt("quantity"),
        purchased = getBoolean("purchased"),
        createdAt = getLong("created_at"),
        updatedAt = getLong("updated_at"),
    )

    private companion object {
        const val TIMEOUT_MS = 10_000
    }
}
