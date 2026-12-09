// PartySession.kt

package com.mochyy.mochymusic.link.party

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.media3.common.Player
import com.mochyy.mochymusic.di.ApplicationScope
import com.mochyy.mochymusic.extensions.metadata
import com.mochyy.mochymusic.link.LinkIdentity
import com.mochyy.mochymusic.link.LinkPlayer
import com.mochyy.mochymusic.link.LinkSongs
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.playback.PlayerConnection
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** what the host is playing, as every device listening along is told it */
@Immutable
data class PartyNow(
    val hostName: String,
    val song: MediaMetadata?,
    val playing: Boolean,
    val position: Long,
    val duration: Long,
    // the host's clock when this was read, so a guest can work out where the song is by now
    val updatedAt: Long,
    val listeners: Int,
) {
    /** where the song is at a moment on the host's clock */
    fun positionAt(hostNow: Long): Long {
        if (!playing) return position
        val moved = position + (hostNow - updatedAt).coerceAtLeast(0L)
        return if (duration > 0) moved.coerceAtMost(duration) else moved
    }
}

/**
 * Listen Together, host side: one device plays, and the paired devices on the same wi-fi follow
 * the same song at the same second. Nothing is streamed and nothing leaves the network; every
 * device already knows how to play the song itself, so only the position travels.
 */
@Singleton
class PartySession @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    private val _now = MutableStateFlow<PartyNow?>(null)
    val now: StateFlow<PartyNow?> = _now.asStateFlow()

    // devices that asked for the state lately, so the host can say how many are listening
    private val listeners = ConcurrentHashMap<String, Long>()
    private var ticker: Job? = null

    /** true when a session is up, or was just started; false when there's no player to lead with */
    fun start(): Boolean {
        if (_active.value) return true
        val connection = LinkPlayer.current() ?: return false
        _active.value = true
        ticker = scope.launch(Dispatchers.Main) {
            while (isActive) {
                publish(connection)
                delay(TickMs)
            }
        }
        return true
    }

    fun stop() {
        ticker?.cancel()
        ticker = null
        listeners.clear()
        _active.value = false
        _now.value = null
    }

    /** a guest asked for the state: remember it, and answer */
    fun heard(guestId: String) {
        listeners[guestId] = System.currentTimeMillis()
        // drop devices that stopped asking, so the count doesn't keep ghosts
        val cutoff = System.currentTimeMillis() - ListenerForgetMs
        listeners.entries.removeAll { it.value < cutoff }
    }

    fun stateJson(): JSONObject {
        val state = _now.value
        val json = JSONObject()
            .put("active", _active.value)
            .put("host", LinkIdentity.name(context))
            .put("t", System.currentTimeMillis())
        if (state == null) return json
        json.put("playing", state.playing)
            .put("position", state.position)
            .put("duration", state.duration)
            .put("at", state.updatedAt)
            .put("listeners", state.listeners)
        state.song?.let { json.put("song", LinkSongs.toJson(it)) }
        return json
    }

    private fun publish(connection: PlayerConnection) {
        val player = runCatching { connection.player }.getOrNull() ?: return
        val song = runCatching { player.currentMediaItem?.metadata }.getOrNull()
        val playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED &&
            player.playbackState != Player.STATE_IDLE
        _now.value = PartyNow(
            hostName = LinkIdentity.name(context),
            song = song,
            playing = playing,
            position = runCatching { player.currentPosition }.getOrDefault(0L).coerceAtLeast(0L),
            duration = runCatching { player.duration }.getOrDefault(0L).coerceAtLeast(0L),
            updatedAt = System.currentTimeMillis(),
            listeners = listeners.size,
        )
    }

    private companion object {
        const val TickMs = 500L
        const val ListenerForgetMs = 20_000L
    }
}
