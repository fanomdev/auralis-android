// WearBridgeService.kt

package com.mochyy.mochymusic.wear

import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.mochyy.mochymusic.extensions.metadata
import com.mochyy.mochymusic.extensions.togglePlayPause
import com.mochyy.mochymusic.link.LinkPlayer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
/**
 * The phone half of the Wear companion. The watch sends short command messages; this service
 * answers by publishing now-playing as a DataItem, which Wear delivers to every connected watch.
 * Nothing here opens a socket or needs the phone to be discoverable — the paired Google account
 * is the link.
 */
@AndroidEntryPoint
class WearBridgeService : WearableListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        scope.launch { while (isActive) { publish(); delay(PublishEveryMs) } }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != CommandPath) return
        val command = String(event.data, Charsets.UTF_8)
        main.post { handle(command) }
    }

    private fun handle(command: String) {
        val connection = LinkPlayer.current() ?: return
        when (command) {
            "toggle" -> connection.player.togglePlayPause()
            "play" -> connection.play()
            "pause" -> connection.pause()
            "next" -> connection.seekToNext()
            "previous" -> connection.seekToPrevious()
            "volume_up" -> connection.player.increaseDeviceVolume(C.VOLUME_FLAG_SHOW_UI)
            "volume_down" -> connection.player.decreaseDeviceVolume(C.VOLUME_FLAG_SHOW_UI)
            else -> Unit
        }
    }

    private fun publish() {
        val connection = LinkPlayer.current()
        val player = connection?.player
        val metadata = runCatching { player?.currentMediaItem?.metadata }.getOrNull()
        val request = PutDataMapRequest.create(StatePath)
        request.dataMap.apply {
            putBoolean(KeyActive, metadata != null)
            putString(KeyTitle, metadata?.title.orEmpty())
            putString(KeyArtist, metadata?.artists?.joinToString { it.name }.orEmpty())
            putString(KeySongId, metadata?.id.orEmpty())
            putBoolean(KeyPlaying, player?.playWhenReady == true)
            putLong(KeyPosition, runCatching { player?.currentPosition ?: 0L }.getOrDefault(0L))
            putLong(KeyDuration, runCatching { player?.duration ?: 0L }.getOrDefault(0L))
            putLong(KeyStamp, System.currentTimeMillis())
        }
        runCatching {
            Wearable.getDataClient(this).putDataItem(request.asPutDataRequest().setUrgent())
                .addOnFailureListener { Timber.tag(Tag).v(it, "watch didn't get the state") }
        }
    }

    private companion object {
        const val Tag = "WearBridge"
        const val CommandPath = "/auralis/command"
        const val StatePath = "/auralis/state"
        const val KeyActive = "active"
        const val KeyTitle = "title"
        const val KeyArtist = "artist"
        const val KeySongId = "songId"
        const val KeyPlaying = "playing"
        const val KeyPosition = "position"
        const val KeyDuration = "duration"
        const val KeyStamp = "stamp"
        const val PublishEveryMs = 1_000L
    }
}
