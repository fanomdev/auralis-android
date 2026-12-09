// LibreTranslateEngine.kt
// A private, self-hostable translation engine.
//
// Google's keyless endpoint works but sends the lyrics to Google. A LibreTranslate server (your
// own, or a public one you trust) keeps the words on hardware you choose, needs no account, and
// has a documented API. The key is optional: many instances don't ask for one.

package com.mochyy.mochymusic.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object LibreTranslateEngine {
    private const val LineMarker = "\n@@@\n"
    private const val BatchCharBudget = 1_500
    private val Json = "application/json; charset=utf-8".toMediaType()

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /** Returns null on any failure so a partial or misaligned translation is never shown. */
    suspend fun translate(
        lines: List<String>,
        targetLanguage: String,
        serverUrl: String,
        apiKey: String = "",
        sourceLanguage: String = "auto",
    ): List<String>? = withContext(Dispatchers.IO) {
        if (lines.isEmpty() || targetLanguage.isBlank() || serverUrl.isBlank()) return@withContext null

        val endpoint = serverUrl.trim().trimEnd('/') + "/translate"
        val out = ArrayList<String>(lines.size)
        val batch = ArrayList<String>()
        var budget = 0

        suspend fun flush(): Boolean {
            if (batch.isEmpty()) return true
            val translated = translateBatch(batch, endpoint, apiKey, sourceLanguage, targetLanguage)
                ?: return false
            out += translated
            batch.clear()
            budget = 0
            return true
        }

        for (line in lines) {
            if (budget + line.length > BatchCharBudget && batch.isNotEmpty()) {
                if (!flush()) return@withContext null
            }
            batch.add(line)
            budget += line.length + LineMarker.length
        }
        if (!flush()) return@withContext null
        if (out.size == lines.size) out else null
    }

    private fun translateBatch(
        lines: List<String>,
        endpoint: String,
        apiKey: String,
        source: String,
        target: String,
    ): List<String>? {
        val body = JSONObject()
            .put("q", lines.joinToString(LineMarker))
            .put("source", source.ifBlank { "auto" })
            .put("target", target)
        if (apiKey.isNotBlank()) body.put("api_key", apiKey)

        val request = Request.Builder()
            .url(endpoint)
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(Json))
            .build()

        val text = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body?.string().orEmpty()
        }
        val translated = runCatching { JSONObject(text).optString("translatedText") }.getOrNull().orEmpty()
        if (translated.isBlank()) return null

        val parts = translated.split(LineMarker)
        // Some instances reflow the marker. Splitting on a lone @@@ recovers them; anything still
        // misaligned is thrown away rather than putting the wrong words under the wrong line.
        val normalized = if (parts.size == lines.size) {
            parts
        } else {
            translated.split("@@@").map { it.trim('\n', ' ') }
        }
        if (normalized.size != lines.size) return null
        return normalized.map { it.trim('\n') }
    }
}
