// TimeTravel.kt

package com.mochyy.mochymusic.smart

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.mochyy.mochymusic.constants.TimeTravelSnapshotsKey
import com.mochyy.mochymusic.utils.dataStore
import org.json.JSONArray
import org.json.JSONObject

/** A saved queue moment: just ids and a label, stored on the phone. */
data class QueueSnapshot(
    val id: String,
    val label: String,
    val songIds: List<String>,
    val timestamp: Long,
)

object TimeTravel {
    fun fromJson(raw: String): List<QueueSnapshot> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val arr = item.optJSONArray("songIds") ?: JSONArray()
                    val ids = buildList { for (j in 0 until arr.length()) add(arr.optString(j)) }
                    if (ids.isNotEmpty()) {
                        add(QueueSnapshot(
                            id = item.optString("id"),
                            label = item.optString("label").ifBlank { "Untitled moment" },
                            songIds = ids,
                            timestamp = item.optLong("timestamp"),
                        ))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun toJson(items: List<QueueSnapshot>): String {
        val array = JSONArray()
        items.forEach { snap ->
            array.put(JSONObject()
                .put("id", snap.id)
                .put("label", snap.label)
                .put("songIds", JSONArray(snap.songIds))
                .put("timestamp", snap.timestamp))
        }
        return array.toString()
    }

    suspend fun save(context: Context, label: String, songIds: List<String>) {
        if (songIds.isEmpty()) return
        val snapshot = QueueSnapshot(
            id = System.currentTimeMillis().toString(),
            label = label.ifBlank { "Untitled moment" },
            songIds = songIds.distinct().take(200),
            timestamp = System.currentTimeMillis(),
        )
        context.applicationContext.dataStore.edit { prefs ->
            val current = fromJson(prefs[TimeTravelSnapshotsKey].orEmpty()).toMutableList()
            current.add(0, snapshot)
            prefs[TimeTravelSnapshotsKey] = toJson(current.take(30))
        }
    }

    suspend fun delete(context: Context, id: String) {
        context.applicationContext.dataStore.edit { prefs ->
            val current = fromJson(prefs[TimeTravelSnapshotsKey].orEmpty()).filterNot { it.id == id }
            prefs[TimeTravelSnapshotsKey] = toJson(current)
        }
    }
}
