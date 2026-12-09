// AiDj.kt

package com.mochyy.mochymusic.smart

import com.mochyy.mochymusic.db.entities.Song
import kotlinx.coroutines.Dispatchers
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
 * Natural-language → queue. No API key needed: a keyless on-device scorer reads the words in your
 * request, expands moods, matches what it can see (title, artist, album, genre, year, liked,
 * recently added) and fills the queue. With an OpenRouter key set, it asks a model to choose from
 * your actual library instead. It never invents songs; it only picks what's already there.
 */
object AiDj {
    private const val PickCount = 25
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

    suspend fun pick(
        query: String,
        library: List<Song>,
        seed: Song? = null,
        apiKey: String = "",
        baseUrl: String = "https://openrouter.ai/api/v1",
        model: String = "",
        count: Int = PickCount,
        geminiApiKey: String = "",
    ): List<Song> = withContext(Dispatchers.IO) {
        val pool = library.filter { it.song.duration != 0 }
        if (pool.isEmpty() || query.isBlank()) return@withContext emptyList()
        // a cloud model is sharper when there's one; anything it says that isn't in the library is dropped.
        // Gemini wins when its key is set, then OpenRouter, then the keyless on-device scorer.
        if (geminiApiKey.isNotBlank()) {
            val cloud = cloudPickGemini(query, pool, geminiApiKey, count)
            if (cloud != null && cloud.isNotEmpty()) return@withContext cloud
        }
        if (apiKey.isNotBlank()) {
            val cloud = cloudPick(query, pool, apiKey, baseUrl, model, count)
            if (cloud != null && cloud.isNotEmpty()) return@withContext cloud
        }
        onDevicePick(query, pool, seed, count)
    }

    // ------------------------------------------------------------- on-device

    private val StopWords = setOf(
        "a", "an", "and", "any", "are", "be", "build", "can", "create", "dj", "for", "from",
        "get", "give", "i", "i'm", "in", "is", "it", "like", "make", "me", "more", "music",
        "my", "of", "on", "or", "pick", "play", "playlist", "please", "queue", "some", "song",
        "songs", "something", "than", "that", "the", "then", "this", "to", "want", "what",
        "with", "you", "your",
    )

    /** common words in a request, mapped to words likely to appear in tags, plus mood guessing */
    private val Moods = mapOf(
        "calm" to listOf("calm", "chill", "relax", "soft", "acoustic", "ambient", "soul", "jazz", "classical", "piano", "lofi", "lo-fi"),
        "chill" to listOf("chill", "calm", "relax", "lofi", "lo-fi", "ambient", "soul", "jazz"),
        "cooking" to listOf("soul", "jazz", "pop", "funk", "bossa", "latin", "french", "italian", "lounge", "acoustic"),
        "dinner" to listOf("jazz", "soul", "acoustic", "lounge", "classical", "bossa", "pop"),
        "focus" to listOf("instrumental", "ambient", "classical", "lofi", "lo-fi", "piano", "electronic", "study", "focus"),
        "work" to listOf("instrumental", "ambient", "lofi", "lo-fi", "pop", "electronic", "focus"),
        "study" to listOf("instrumental", "classical", "lofi", "lo-fi", "piano", "ambient"),
        "workout" to listOf("workout", "power", "gym", "energy", "electronic", "dance", "rock", "metal", "fast", "pop"),
        "energy" to listOf("energy", "dance", "electronic", "rock", "pop", "fast", "party"),
        "faster" to listOf("fast", "energy", "dance", "rock", "electronic", "party", "pop"),
        "speed" to listOf("fast", "energy", "rock", "electronic"),
        "party" to listOf("party", "dance", "electronic", "pop", "funk", "hip-hop", "hip hop"),
        "sad" to listOf("sad", "slow", "melancholy", "lonely", "soul", "blues", "piano", "acoustic"),
        "sleep" to listOf("sleep", "calm", "ambient", "acoustic", "soft", "classical", "piano"),
        "morning" to listOf("acoustic", "pop", "soul", "jazz", "indie", "sunny", "soft"),
        "drive" to listOf("rock", "pop", "electronic", "synth", "indie", "fast"),
        "night" to listOf("chill", "ambient", "electronic", "soul", "rnb", "r&b"),
        "summer" to listOf("pop", "dance", "funk", "reggae", "beach", "sunny", "latin"),
    )

    fun onDevicePick(query: String, pool: List<Song>, seed: Song?, count: Int): List<Song> {
        val lower = query.lowercase()
        val words = lower.split(Regex("[^a-z0-9'&-]+")).filter { it.length > 1 && it !in StopWords }
        val expanded = buildSet {
            addAll(words)
            Moods.forEach { (trigger, expansions) -> if (trigger in lower || words.any { it == trigger }) addAll(expansions) }
        }
        val moreLikeThis = Regex("more like this|similar to this|like this|like this one|more of this").containsMatchIn(lower)
        val seedWords = if (moreLikeThis && seed != null) seed.words() else emptySet()
        val scoringWords = expanded + seedWords
        // the song that prompted "more like this" shouldn't come back first; it's already playing
        val available = if (moreLikeThis && seed != null) pool.filterNot { it.id == seed.id } else pool

        fun Song.score(): Double {
            val own = words()
            var score = 0.0
            scoringWords.forEach { w -> if (w in own) score += 3.0 }
            expanded.forEach { w -> if (w in own) score += 1.5 }
            if (song.liked) score += 1.0
            if (song.isDownloaded) score += 0.5
            val added = song.inLibrary ?: song.date
            if (added != null && java.time.Duration.between(added, java.time.LocalDateTime.now()).toDays() < 30) score += 0.4
            // a name in the request wins outright
            val haystack = (song.title + " " + artists.joinToString(" ") { it.name } + " " + song.albumName.orEmpty() + " " + song.genre.orEmpty()).lowercase()
            words.forEach { w -> if (w in haystack) score += 4.0 }
            score += kotlin.random.Random.nextDouble() * 0.6   // don't always play the same matches
            return score
        }

        val ranked = available.sortedByDescending { it.score() }
        // keep one song per artist in a row so the mix breathes
        val chosen = mutableListOf<Song>()
        val chosenIds = mutableSetOf<String>()
        val recentArtists = ArrayDeque<String>()
        for (song in ranked) {
            if (chosen.size >= count) break
            if (!chosenIds.add(song.id)) continue   // never suggest the same song twice in one pick
            val artist = song.artists.firstOrNull()?.name.orEmpty().lowercase()
            if (artist.isNotBlank() && artist in recentArtists.takeLast(3)) continue
            chosen += song
            if (artist.isNotBlank()) recentArtists.addLast(artist)
        }
        return chosen
    }

    private fun Song.words(): Set<String> =
        (song.title + " " + artists.joinToString(" ") { it.name } + " " + song.albumName.orEmpty() + " " + song.genre.orEmpty())
            .lowercase().split(Regex("[^a-z0-9'&-]+")).filter { it.length > 1 && it !in StopWords }.toSet()

    // ------------------------------------------------------------- cloud

    /** Same shortlist + prompt as OpenRouter, but Google's Gemini answers instead. */
    private suspend fun cloudPickGemini(
        query: String,
        pool: List<Song>,
        apiKey: String,
        count: Int,
        model: String = "gemini-3.5-flash-lite",
    ): List<Song>? {
        val byId = pool.associateBy { it.id }
        val shortlist = onDevicePick(query, pool, null, 250).ifEmpty { pool.take(250) }
        val listing = shortlist.joinToString("\n") { song ->
            listOf(
                song.id,
                song.song.title.replace('\n', ' ').take(60),
                song.artists.joinToString { it.name }.take(40),
                song.song.genre.orEmpty().take(24),
                song.song.year?.toString().orEmpty(),
                if (song.song.liked) "liked" else "",
            ).joinToString(" | ").trimEnd(' ', '|')
        }
        val system = "You are a picky music DJ. Given a request and a list of songs as " +
            "`id | title | artist | genre | year | liked`, choose up to $count ids from THAT list that best fit the request's mood, " +
            "style, era, tempo or reference. Order best first. Answer with ONLY a JSON array of ids, e.g. [\"id1\",\"id2\"]. " +
            "Never invent ids or songs; fewer is better than padding. Vary the picks; don't just repeat one song."
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", "Request: $query\n\nSongs:\n$listing")))))
            .put("generationConfig", JSONObject()
                .put("maxOutputTokens", 1_500)
                .put("temperature", 0.5)
                .put("responseMimeType", "application/json"))
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(Json))
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val json = JSONObject(response.body?.string().orEmpty())
                val content = json.optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
                    ?.optString("text").orEmpty()
                val start = content.indexOf('[')
                val end = content.lastIndexOf(']')
                if (start == -1 || end <= start) return@use null
                val ids = JSONArray(content.substring(start, end + 1))
                val out = mutableListOf<Song>()
                val seen = mutableSetOf<String>()
                for (i in 0 until ids.length()) {
                    val id = ids.optString(i).trim()
                    val song = byId[id] ?: continue
                    if (seen.add(id)) out += song
                }
                out.take(count)
            }
        }.onFailure { Timber.tag("AiDj").w(it, "Gemini pick didn't come back") }.getOrNull()
    }

    private suspend fun cloudPick(
        query: String,
        pool: List<Song>,
        apiKey: String,
        baseUrl: String,
        model: String,
        count: Int,
    ): List<Song>? {
        val byId = pool.associateBy { it.id }
        // pre-rank on-device to send the likeliest hundreds, not an entire library
        val shortlist = onDevicePick(query, pool, null, 250).ifEmpty { pool.take(250) }
        val listing = shortlist.joinToString("\n") { song ->
            listOf(
                song.id,
                song.song.title.replace('\n', ' ').take(60),
                song.artists.joinToString { it.name }.take(40),
                song.song.genre.orEmpty().take(24),
                song.song.year?.toString().orEmpty(),
                if (song.song.liked) "liked" else "",
            ).joinToString(" | ").trimEnd(' ', '|')
        }
        val system = "You are a picky music DJ. Given a request and a list of songs as " +
            "`id | title | artist | genre | year | liked`, choose up to $count ids from THAT list that best fit the request's mood, " +
            "style, era, tempo or reference. Order best first. Answer with ONLY a JSON array of ids, e.g. [\"id1\",\"id2\"]. " +
            "Never invent ids or songs; fewer is better than padding."
        val body = JSONObject()
            .put("model", model.trim().ifBlank { "openai/gpt-4o-mini" })
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", "Request: $query\n\nSongs:\n$listing")))
            .put("max_tokens", 1_500)
        val resolved = baseUrl.trim().ifBlank { "https://openrouter.ai/api/v1" }.trimEnd('/')
        val request = Request.Builder()
            .url("$resolved/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body.toString().toRequestBody(Json))
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val json = JSONObject(response.body?.string().orEmpty())
                val content = json.optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content").orEmpty()
                val start = content.indexOf('[')
                val end = content.lastIndexOf(']')
                if (start == -1 || end <= start) return@use null
                val ids = JSONArray(content.substring(start, end + 1))
                val out = mutableListOf<Song>()
                val seen = mutableSetOf<String>()
                for (i in 0 until ids.length()) {
                    val id = ids.optString(i).trim()
                    val song = byId[id] ?: continue
                    if (seen.add(id)) out += song
                }
                out.take(count)
            }
        }.onFailure { Timber.tag("AiDj").w(it, "cloud pick didn't come back") }.getOrNull()
    }
}
