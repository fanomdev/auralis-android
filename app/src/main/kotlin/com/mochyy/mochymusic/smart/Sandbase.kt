// Sandbase.kt

package com.mochyy.mochymusic.smart

import com.mochyy.mochymusic.db.entities.Song
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.util.concurrent.TimeUnit

/**
 * One small client for the SandBase API (https://api.sandbase.ai/v1).
 *
 * The key is passed in by the caller every time. It comes from the user's Settings entry, is
 * sealed on disk by SecretPreferences, and is never written into this file, the APK, a commit
 * or a log line. With no key, callers fall back to Auralis's own on-device behaviour.
 */
object Sandbase {
    const val BaseUrl = "https://api.sandbase.ai/v1"
    const val DefaultModel = "deepseek/deepseek-v4-flash"
    const val DefaultVoice = "Wise_Woman"

    private val Json = "application/json; charset=utf-8".toMediaType()

    private val client by lazy {
        OkHttpClient.Builder()
            .dispatcher(com.mochyy.mochymusic.utils.AppProxy.dispatcher)
            .connectionPool(com.mochyy.mochymusic.utils.AppProxy.connectionPool)
            .followSslRedirects(false)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /** Chat completions. Returns the assistant's text, or null when anything failed. */
    suspend fun chat(system: String, user: String, key: String, model: String = DefaultModel): String? =
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (key.isBlank()) return@withContext null
            val body = JSONObject()
                .put("model", model.trim().ifBlank { DefaultModel })
                .put("messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", user)))
                .put("max_tokens", 400)
                .put("temperature", 0.6)
            val request = Request.Builder()
                .url("$BaseUrl/chat/completions")
                .header("Authorization", "Bearer $key")
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody(Json))
                .build()
            runCatching {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val json = JSONObject(response.body?.string().orEmpty())
                    val content = json.optJSONArray("choices")?.optJSONObject(0)
                        ?.optJSONObject("message")?.optString("content").orEmpty()
                    content.ifBlank { null }
                }
            }.onFailure { Timber.tag("Sandbase").w(it, "chat call failed") }.getOrNull()
        }

    /** Pick real songs from the library using the SandBase model via the existing OpenAI-compatible DJ path. */
    suspend fun pick(
        query: String,
        library: List<Song>,
        key: String,
        count: Int = 25,
        model: String = DefaultModel,
    ): List<Song> {
        if (key.isBlank()) {
            return AiDj.pick(query = query, library = library, count = count)
        }
        return AiDj.pick(
            query = query,
            library = library,
            apiKey = key,
            baseUrl = BaseUrl,
            model = model.trim().ifBlank { DefaultModel },
            count = count,
        )
    }

    /**
     * Text to speech through the unified run API. Submits a run, then polls until it finishes.
     * Returns a playable audio URL, or null. The key is never logged.
     */
    suspend fun speak(
        text: String,
        key: String,
        voice: String = DefaultVoice,
        ttsModel: String = "minimax/speech/2.8/hd",
    ): String? = withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (key.isBlank() || text.isBlank()) return@withContext null
        val body = JSONObject()
            .put("model", ttsModel)
            .put("text", text.take(500))
            .put("voice_id", voice.ifBlank { DefaultVoice })
        val submit = Request.Builder()
            .url("$BaseUrl/run")
            .header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(Json))
            .build()
        val runId = runCatching {
            client.newCall(submit).execute().use { response ->
                if (!response.isSuccessful) return@use ""
                val json = JSONObject(response.body?.string().orEmpty())
                json.optString("id").ifBlank { json.optString("run_id") }
            }
        }.onFailure { Timber.tag("Sandbase").w(it, "tts submit failed") }.getOrNull().orEmpty()
        if (runId.isBlank()) return@withContext null

        repeat(30) { attempt ->
            if (attempt > 0) delay(2_000L)
            val poll = Request.Builder()
                .url("$BaseUrl/run/$runId")
                .header("Authorization", "Bearer $key")
                .build()
            val result = runCatching {
                client.newCall(poll).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val json = JSONObject(response.body?.string().orEmpty())
                    val status = json.optString("status")
                    if (status.equals("failed", ignoreCase = true) ||
                        status.equals("error", ignoreCase = true)
                    ) return@use null
                    if (!status.equals("completed", ignoreCase = true) &&
                        !status.equals("succeeded", ignoreCase = true) &&
                        !status.equals("success", ignoreCase = true)
                    ) return@use null
                    audioUrl(json)
                }
            }.onFailure { Timber.tag("Sandbase").w(it, "tts poll failed") }.getOrNull()
            if (result != null) return@withContext result
        }
        null
    }

    /** The run API has used a few shapes over time; accept the common ones. */
    private fun audioUrl(json: JSONObject): String? {
        val candidates = listOf(
            json.optString("audio_url"),
            json.optString("url"),
            json.optJSONObject("output")?.optString("url"),
            json.optJSONObject("output")?.optString("audio_url"),
            json.optJSONObject("result")?.optString("audio_url"),
            json.optJSONArray("output")?.optJSONObject(0)?.optString("url"),
        )
        return candidates.firstOrNull { !it.isNullOrBlank() && it.startsWith("http") }
    }
}
