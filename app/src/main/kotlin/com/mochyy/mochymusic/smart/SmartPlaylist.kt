// SmartPlaylist.kt

package com.mochyy.mochymusic.smart

import android.content.Context
import androidx.core.content.edit
import com.mochyy.mochymusic.db.entities.Song
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.util.UUID

/** What a rule can look at. Values are matched against what Auralis already knows; no schema changes. */
enum class Field(val label: String, val kind: Kind) {
    Title("Song title", Kind.Text),
    Artist("Artist", Kind.Text),
    Album("Album", Kind.Text),
    Genre("Genre", Kind.Text),
    Year("Year", Kind.Number),
    DurationSeconds("Length (seconds)", Kind.Number),
    AddedDaysAgo("Added in the last N days", Kind.Number),
    Liked("Liked", Kind.Bool),
    Local("On this device", Kind.Bool),
    Downloaded("Downloaded", Kind.Bool),
    ;

    enum class Kind { Text, Number, Bool }
}

enum class Op(val label: String) {
    Contains("contains"),
    NotContains("doesn't contain"),
    Equals("equals"),
    GreaterThan("more than"),
    LessThan("less than"),
    Is("is"),
    IsNot("isn't"),
}

fun Field.ops(): List<Op> = when (kind) {
    Field.Kind.Text -> listOf(Op.Contains, Op.NotContains, Op.Equals)
    Field.Kind.Number -> listOf(Op.Equals, Op.GreaterThan, Op.LessThan)
    Field.Kind.Bool -> listOf(Op.Is)
}

data class SmartRule(val field: Field, val op: Op, val value: String)

data class SmartPlaylist(
    val id: String,
    val name: String,
    val matchAll: Boolean = true,
    val rules: List<SmartRule> = emptyList(),
)

// ------------------------------------------------------------------ matching

fun Song.matches(rule: SmartRule): Boolean {
    val needle = rule.value.trim()
    fun num(s: String): Double? = s.trim().toDoubleOrNull()
    return when (rule.field) {
        Field.Title -> matchText(song.title, rule)
        Field.Artist -> matchText(artists.joinToString(" ") { it.name }, rule)
        Field.Album -> matchText(song.albumName.orEmpty() + " " + album?.title.orEmpty(), rule)
        Field.Genre -> matchText(song.genre.orEmpty(), rule)
        Field.Year -> matchNumber(song.year?.toDouble(), rule, num(needle))
        Field.DurationSeconds -> matchNumber(song.duration.takeIf { it > 0 }?.toDouble(), rule, num(needle))
        Field.AddedDaysAgo -> {
            val wanted = num(needle) ?: return false
            val added = song.inLibrary ?: song.date ?: return false
            val daysAgo = java.time.Duration.between(added, LocalDateTime.now()).toDays().toDouble()
            // "added in the last N days": number means "within", anything else can't match
            daysAgo <= wanted
        }
        Field.Liked -> matchBool(song.liked, rule)
        Field.Local -> matchBool(song.isLocal, rule)
        Field.Downloaded -> matchBool(song.isDownloaded, rule)
    }
}

private fun matchText(haystack: String, rule: SmartRule): Boolean {
    val needle = rule.value.trim()
    val contained = haystack.contains(needle, ignoreCase = true)
    return when (rule.op) {
        Op.Contains -> contained
        Op.NotContains -> !contained
        Op.Equals -> haystack.trim().equals(needle, ignoreCase = true)
        else -> false
    }
}

private fun matchNumber(actual: Double?, rule: SmartRule, wanted: Double?): Boolean {
    if (actual == null || wanted == null) return false
    return when (rule.op) {
        Op.Equals -> actual == wanted
        Op.GreaterThan -> actual > wanted
        Op.LessThan -> actual < wanted
        else -> false
    }
}

private fun matchBool(actual: Boolean, rule: SmartRule): Boolean {
    val wanted = rule.value.trim().equals("true", ignoreCase = true) || rule.value == "1"
    return when (rule.op) {
        Op.IsNot -> actual != wanted
        else -> actual == wanted
    }
}

fun Song.matchesAny(playlist: SmartPlaylist): Boolean = when {
    playlist.rules.isEmpty() -> false
    playlist.matchAll -> playlist.rules.all { matches(it) }
    else -> playlist.rules.any { matches(it) }
}

// ------------------------------------------------------------------ storing (app data, no database schema)

object SmartPlaylistStore {
    private const val Prefs = "smart_playlists"
    private const val Key = "lists"

    fun read(context: Context): List<SmartPlaylist> {
        val prefs = context.getSharedPreferences(Prefs, Context.MODE_PRIVATE)
        val raw = prefs.getString(Key, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val rulesJson = obj.optJSONArray("rules")
                SmartPlaylist(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = obj.optString("name").ifBlank { "Smart playlist" },
                    matchAll = obj.optBoolean("matchAll", true),
                    rules = (0 until (rulesJson?.length() ?: 0)).mapNotNull { r ->
                        val rule = rulesJson?.optJSONObject(r) ?: return@mapNotNull null
                        val field = runCatching { Field.valueOf(rule.optString("field")) }.getOrNull() ?: return@mapNotNull null
                        val op = runCatching { Op.valueOf(rule.optString("op")) }.getOrNull() ?: return@mapNotNull null
                        SmartRule(field, op, rule.optString("value"))
                    },
                )
            }
        }.getOrDefault(emptyList())
    }

    fun write(context: Context, lists: List<SmartPlaylist>) {
        val array = JSONArray()
        lists.forEach { list ->
            val rules = JSONArray()
            list.rules.forEach { rule ->
                rules.put(
                    JSONObject()
                        .put("field", rule.field.name)
                        .put("op", rule.op.name)
                        .put("value", rule.value),
                )
            }
            array.put(
                JSONObject()
                    .put("id", list.id)
                    .put("name", list.name)
                    .put("matchAll", list.matchAll)
                    .put("rules", rules),
            )
        }
        context.getSharedPreferences(Prefs, Context.MODE_PRIVATE).edit { putString(Key, array.toString()) }
    }

    fun save(context: Context, list: SmartPlaylist) {
        val current = read(context).toMutableList()
        val index = current.indexOfFirst { it.id == list.id }
        if (index >= 0) current[index] = list else current += list
        write(context, current)
    }

    fun delete(context: Context, id: String) = write(context, read(context).filterNot { it.id == id })

    fun newId(): String = UUID.randomUUID().toString()
}
