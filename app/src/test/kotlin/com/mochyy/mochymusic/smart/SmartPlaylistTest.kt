// SmartPlaylistTest.kt

package com.mochyy.mochymusic.smart

import com.mochyy.mochymusic.db.entities.ArtistEntity
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.db.entities.SongEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SmartPlaylistTest {
    private fun song(
        id: String = "1",
        title: String = "Hello",
        artist: String = "Adele",
        genre: String? = "Soul",
        year: Int? = 2015,
        liked: Boolean = false,
    ) = Song(
        song = SongEntity(
            id = id, title = title, genre = genre, year = year, liked = liked,
            inLibrary = LocalDateTime.now(), duration = 300,
        ),
        artists = listOf(ArtistEntity(id = "a1", name = artist)),
        album = null,
    )

    @Test
    fun `empty rules match nothing`() {
        assertFalse(song().matchesAny(SmartPlaylist("x", "x", true, emptyList())))
    }

    @Test
    fun `contains artist matches case insensitively`() {
        val list = SmartPlaylist("x", "x", true, listOf(SmartRule(Field.Artist, Op.Contains, "adel")))
        assertTrue(song().matchesAny(list))
    }

    @Test
    fun `not contains inverts`() {
        val list = SmartPlaylist("x", "x", true, listOf(SmartRule(Field.Artist, Op.NotContains, "adel")))
        assertFalse(song().matchesAny(list))
    }

    @Test
    fun `match all needs every rule, match any needs one`() {
        val rules = listOf(SmartRule(Field.Artist, Op.Contains, "Adele"), SmartRule(Field.Genre, Op.Contains, "Rock"))
        assertFalse(song().matchesAny(SmartPlaylist("x", "x", true, rules)))
        assertTrue(song().matchesAny(SmartPlaylist("x", "x", false, rules)))
    }

    @Test
    fun `year numeric comparisons`() {
        val gt = SmartPlaylist("x", "x", true, listOf(SmartRule(Field.Year, Op.GreaterThan, "2000")))
        val lt = SmartPlaylist("x", "x", true, listOf(SmartRule(Field.Year, Op.LessThan, "2000")))
        assertTrue(song().matchesAny(gt))
        assertFalse(song().matchesAny(lt))
        assertFalse(song().copy(song = song().song.copy(year = null)).matchesAny(gt))
    }

    @Test
    fun `duration seconds equals`() {
        val list = SmartPlaylist("x", "x", true, listOf(SmartRule(Field.DurationSeconds, Op.Equals, "300")))
        assertTrue(song().matchesAny(list))
    }

    @Test
    fun `liked flag`() {
        val liked = SmartPlaylist("x", "x", true, listOf(SmartRule(Field.Liked, Op.Is, "true")))
        assertFalse(song(liked = false).matchesAny(liked))
        assertTrue(song(liked = true).matchesAny(liked))
    }

    @Test
    fun `op availability per kind`() {
        assertEquals(listOf(Op.Contains, Op.NotContains, Op.Equals), Field.Title.ops())
        assertEquals(listOf(Op.Equals, Op.GreaterThan, Op.LessThan), Field.Year.ops())
        assertEquals(listOf(Op.Is), Field.Liked.ops())
    }

    @Test
    fun `ai dj on device picks matching songs and skips nothing matching nothing`() {
        val songs = listOf(
            song(id = "1", title = "Rainy", artist = "A", genre = "Acoustic"),
            song(id = "2", title = "Party", artist = "B", genre = "Dance"),
            song(id = "3", title = "Calm", artist = "C", genre = "Ambient"),
        )
        val picks = AiDj.onDevicePick("calm songs for cooking", songs, null, 5)
        assertTrue(picks.isNotEmpty())
        assertTrue(picks.all { it in songs })
        assertFalse(picks.any { it.song.title == "Party" } && picks.size == 1)
    }
}
