// The watch side of the Auralis companion: now-playing state in, transport commands out.

package music.fanom.auralis.wear

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.NodeClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object WearData {
    data class State(
        val active: Boolean = false,
        val title: String = "Auralis",
        val artist: String = "Open Auralis on your phone",
        val playing: Boolean = false,
        val position: Long = 0L,
        val duration: Long = 0L,
        val stamp: Long = 0L,
    ) {
        val progress: Float get() = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private const val Tag = "AuralisWear"
    private const val StatePath = "/auralis/state"
    private const val CommandPath = "/auralis/command"
    const val PrefsName = "auralis_wear"
    private var started = false

    fun start(context: Context) {
        if (started) return
        started = true
        val listener = object : DataClient.OnDataChangedListener {
            override fun onDataChanged(events: DataEventBuffer) {
                events.forEach { event -> if (event.type == DataEvent.TYPE_CHANGED) read(event.dataItem) }
            }
        }
        Wearable.getDataClient(context).addListener(listener)
    }

    private fun read(item: com.google.android.gms.wearable.DataItem) {
        if (item.uri.path != StatePath) return
        val map = runCatching { DataMapItem.fromDataItem(item).dataMap }.getOrNull() ?: return
        val state = State(
            active = map.getBoolean(KeyActive, false),
            title = map.getString(KeyTitle).orEmpty().ifBlank { "Auralis" },
            artist = map.getString(KeyArtist).orEmpty().ifBlank { "Open Auralis on your phone" },
            playing = map.getBoolean(KeyPlaying, false),
            position = map.getLong(KeyPosition, 0L),
            duration = map.getLong(KeyDuration, 0L),
            stamp = map.getLong(KeyStamp, 0L),
        )
        _state.value = state
        // the tile runs in another process and can't see the flow, so it reads these instead
        savedPrefs?.edit()
            ?.putString(KeyTitle, state.title)
            ?.putString(KeyArtist, state.artist)
            ?.putBoolean(KeyPlaying, state.playing)
            ?.putLong(KeyPosition, state.position)
            ?.putLong(KeyDuration, state.duration)
            ?.apply()
    }

    var savedPrefs: SharedPreferences? = null

    fun command(context: Context, command: String) {
        Wearable.getNodeClient(context).connectedNodes.addOnSuccessListener { nodes: List<com.google.android.gms.wearable.Node> ->
            val messageClient: MessageClient = Wearable.getMessageClient(context)
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, CommandPath, command.toByteArray(Charsets.UTF_8))
                    .addOnFailureListener { error -> Log.w(Tag, "couldn't send $command to ${node.displayName}", error) }
            }
        }
    }

    private const val KeyActive = "active"
    private const val KeyTitle = "title"
    private const val KeyArtist = "artist"
    private const val KeyPlaying = "playing"
    private const val KeyPosition = "position"
    private const val KeyDuration = "duration"
    private const val KeyStamp = "stamp"
}
