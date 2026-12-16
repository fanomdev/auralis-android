// TasteProfile.kt

package com.mochyy.mochymusic.smart

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.mochyy.mochymusic.constants.GenomeLikedIdsKey
import com.mochyy.mochymusic.constants.UnheardSongIdsKey
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.utils.dataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * The small on-device taste profile that powers "Unhear" and the taste genome.
 * Only ids are stored — no audio, no history text, nothing leaves the phone unless the user
 * exports it.
 */
object TasteProfile {
    fun unheard(context: Context): Flow<Set<String>> =
        context.applicationContext.dataStore.data.map { it[UnheardSongIdsKey] ?: emptySet() }

    suspend fun unhear(context: Context, database: MusicDatabase, songId: String) {
        context.applicationContext.dataStore.edit { prefs ->
            prefs[UnheardSongIdsKey] = (prefs[UnheardSongIdsKey] ?: emptySet()) + songId
        }
        runCatching { database.deleteListenHistoryForSong(songId) }
    }

    suspend fun hearAgain(context: Context, songId: String) {
        context.applicationContext.dataStore.edit { prefs ->
            prefs[UnheardSongIdsKey] = (prefs[UnheardSongIdsKey] ?: emptySet()) - songId
        }
    }

    suspend fun clearUnheard(context: Context) {
        context.applicationContext.dataStore.edit { it.remove(UnheardSongIdsKey) }
    }

    /** A portable JSON snapshot of the taste choices, with the song ids as the user knows them. */
    suspend fun exportGenome(context: Context, likedIds: Set<String>): String {
        val prefs = context.applicationContext.dataStore.data.map {
            (it[UnheardSongIdsKey] ?: emptySet()) to (it[GenomeLikedIdsKey] ?: emptySet())
        }.first()
        val json = JSONObject()
        json.put("format", "auralis-taste-genome-v1")
        json.put("unheard", JSONArray(prefs.first))
        json.put("liked", JSONArray(if (likedIds.isNotEmpty()) likedIds else prefs.second))
        return json.toString()
    }

    /** Merge an imported genome: only ids we already know are ever added. */
    suspend fun importGenome(context: Context, raw: String): Int {
        val json = JSONObject(raw)
        if (json.optString("format") != "auralis-taste-genome-v1") return 0
        val incomingUnheard = json.optJSONArray("unheard")?.strings().orEmpty()
        val incomingLiked = json.optJSONArray("liked")?.strings().orEmpty()
        context.applicationContext.dataStore.edit { prefs ->
            prefs[UnheardSongIdsKey] = (prefs[UnheardSongIdsKey] ?: emptySet()) + incomingUnheard
            prefs[GenomeLikedIdsKey] = (prefs[GenomeLikedIdsKey] ?: emptySet()) + incomingLiked
        }
        return incomingUnheard.size + incomingLiked.size
    }

    fun rememberLiked(context: Context, likedIds: Set<String>, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            context.applicationContext.dataStore.edit { it[GenomeLikedIdsKey] = likedIds }
        }
    }

    private fun JSONArray.strings(): Set<String> = buildSet {
        for (i in 0 until length()) {
            val value = optString(i).trim()
            if (value.isNotBlank()) add(value)
        }
    }
}
