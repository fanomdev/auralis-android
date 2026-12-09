// PartyClient.kt

package com.mochyy.mochymusic.link.party

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import com.mochyy.mochymusic.di.ApplicationScope
import com.mochyy.mochymusic.extensions.metadata
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.link.LinkCredentials
import com.mochyy.mochymusic.link.LinkIdentity
import com.mochyy.mochymusic.link.LinkPlayer
import com.mochyy.mochymusic.link.LinkSongs
import com.mochyy.mochymusic.link.LinkWire
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.playback.queues.ListQueue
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
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/** the device this one is listening along with */
@Immutable
data class PartyJoin(val id: String, val name: String)

/**
 * Listen Together, guest side: follows a host's song and second. It plays the same song from its
 * own source, so only a small state message crosses the wi-fi, and nudges the position when the
 * two drift more than a blink apart.
 */
@Singleton
class PartyClient @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _joined = MutableStateFlow<PartyJoin?>(null)
    val joined: StateFlow<PartyJoin?> = _joined.asStateFlow()

    private val _now = MutableStateFlow<PartyNow?>(null)
    val now: StateFlow<PartyNow?> = _now.asStateFlow()

    // a one-line reason when following stopped, for the sheet
    private val _problem = MutableStateFlow<String?>(null)
    val problem: StateFlow<String?> = _problem.asStateFlow()

    private val main = Handler(Looper.getMainLooper())
    private var loop: Job? = null

    // host clock minus this phone's clock, measured on join and refined while it listens
    @Volatile private var offset = 0L

    fun join(host: com.mochyy.mochymusic.link.phone.LiveDevice) {
        if (_joined.value?.id == host.id) return
        leave()
        _joined.value = PartyJoin(host.id, host.name)
        _problem.value = null
        offset = 0L
        loop = scope.launch(Dispatchers.IO) {
            val credentials = LinkCredentials(LinkIdentity.id(context), host.key)
            val base = LinkWire.baseUrl(host.host, host.port)
            measureOffset(base, credentials)
            while (isActive) {
                val reply = runCatching {
                    LinkWire.get("$base/party", credentials).use { response ->
                        if (!response.isSuccessful) return@use null
                        JSONObject(response.body.string())
                    }
                }.getOrNull()
                if (reply == null) {
                    _problem.value = "Can't reach ${host.name} right now"
                } else if (!reply.optBoolean("active")) {
                    _problem.value = "${host.name} stopped listening together"
                    _joined.value = null
                    break
                } else {
                    _problem.value = null
                    apply(PartyNow(
                        hostName = reply.optString("host").ifBlank { host.name },
                        song = reply.optJSONObject("song")?.let(LinkSongs::fromJson),
                        playing = reply.optBoolean("playing"),
                        position = reply.optLong("position"),
                        duration = reply.optLong("duration"),
                        updatedAt = reply.optLong("at"),
                        listeners = reply.optInt("listeners"),
                    ))
                }
                delay(PollMs)
            }
        }
    }

    fun leave() {
        loop?.cancel()
        loop = null
        _joined.value = null
        _now.value = null
        _problem.value = null
    }

    // ntp in miniature: three asks, and the fastest answer is the one least bent by the wi-fi
    private fun measureOffset(base: String, credentials: LinkCredentials) {
        var best = Long.MAX_VALUE
        repeat(3) {
            val sent = System.currentTimeMillis()
            val hostNow = runCatching {
                LinkWire.get("$base/party/time", credentials).use { response ->
                    if (!response.isSuccessful) null else JSONObject(response.body.string()).optLong("t")
                }
            }.getOrNull() ?: return@repeat
            val received = System.currentTimeMillis()
            val rtt = received - sent
            if (rtt < best) {
                best = rtt
                offset = hostNow - (sent + received) / 2
            }
        }
    }

    private fun apply(state: PartyNow) {
        _now.value = state
        val song = state.song ?: return
        val connection = LinkPlayer.current() ?: return
        val hostNow = System.currentTimeMillis() + offset
        val target = state.positionAt(hostNow)
        main.post {
            val player = runCatching { connection.player }.getOrNull() ?: return@post
            val current = runCatching { player.currentMediaItem?.metadata }.getOrNull()
            if (current?.id != song.id) {
                // a new song on the host: take it from the top, at the host's second
                connection.service.playQueue(
                    ListQueue(
                        title = "Listen Together",
                        items = listOf(song.toMediaItem()),
                        startIndex = 0,
                        position = target,
                    ),
                    playWhenReady = state.playing,
                )
                return@post
            }
            val drift = target - runCatching { player.currentPosition }.getOrDefault(0L)
            if (abs(drift) > ToleranceMs) connection.seekTo(target)
            if (state.playing && !player.playWhenReady) connection.play()
            if (!state.playing && player.playWhenReady) connection.pause()
        }
    }

    private companion object {
        const val PollMs = 1_200L
        const val ToleranceMs = 500L
        const val Tag = "Party"
    }
}
