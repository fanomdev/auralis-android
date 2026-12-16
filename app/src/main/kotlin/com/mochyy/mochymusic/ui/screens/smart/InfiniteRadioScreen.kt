// InfiniteRadioScreen.kt

package com.mochyy.mochymusic.ui.screens.smart

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.SandbaseApiKey
import com.mochyy.mochymusic.constants.SandbaseModelKey
import com.mochyy.mochymusic.constants.SandbaseVoiceKey
import com.mochyy.mochymusic.constants.UnheardSongIdsKey
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.extensions.metadata
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.smart.Sandbase
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.launch

/**
 * A station that never runs out: it fills the queue from songs you already own, and every skip
 * is fed back into the next pick. With a SandBase key it uses a model; without one it falls back
 * to Auralis's on-device scorer, so the feature is never locked behind a key.
 */
@Composable
fun InfiniteRadioScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val connection = com.mochyy.mochymusic.LocalPlayerConnection.current
    val database = connection?.database

    val (key, setKey) = rememberPreference(SandbaseApiKey, defaultValue = "")
    val (model, setModel) = rememberPreference(SandbaseModelKey, defaultValue = Sandbase.DefaultModel)
    val (voice, setVoice) = rememberPreference(SandbaseVoiceKey, defaultValue = Sandbase.DefaultVoice)
    val (unheard) = rememberPreference(UnheardSongIdsKey, defaultValue = emptySet<String>())

    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    LaunchedEffect(database) { database?.songsByRowIdAsc()?.collect { songs = it } }

    var vibe by remember { mutableStateOf("Late night, calm and a little sad") }
    var busy by remember { mutableStateOf(false) }
    var lastLine by remember { mutableStateOf("") }

    fun refill(extra: String = "") {
        if (busy || songs.isEmpty()) return
        busy = true
        val prompt = vibe + if (extra.isBlank()) "" else " Avoid anything like: $extra"
        scope.launch {
            val picks = Sandbase.pick(prompt, songs.filterNot { it.id in unheard }, key, count = 50, model = model)
            if (picks.isNotEmpty()) {
                connection?.playQueue(ListQueue(title = "Infinite radio", items = picks.map { it.toMediaItem() }))
                lastLine = if (key.isNotBlank()) "Picked from your library with SandBase." else "Picked on-device."
            }
            busy = false
        }
    }

    fun djSays() {
        if (busy || key.isBlank()) return
        busy = true
        scope.launch {
            val current = connection?.player?.currentMediaItem?.metadata?.title.orEmpty()
            val system = "You are a late-night radio DJ. One short sentence, warm and a little playful, maximum 18 words."
            val line = Sandbase.chat(system, "Introduce the next song: $current", key, model)
                ?: "Here comes another one from your library."
            lastLine = line
            val url = Sandbase.speak(line, key, voice)
            if (url != null) {
                runCatching {
                    val player = MediaPlayer()
                    player.setDataSource(url)
                    player.setOnPreparedListener { it.start() }
                    player.setOnCompletionListener { it.release() }
                    player.prepareAsync()
                }
            }
            busy = false
        }
    }

    SubSettingsScaffold(
        title = stringResource(R.string.ai_dj_title),
        onBack = { navController.navigateUp() },
    ) {
        Text(
            "A station that keeps going. Skips teach it what to avoid. Your key stays on this phone.",
            color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, lineHeight = 19.sp,
        )
        Spacer(Modifier.height(10.dp))

        BasicTextField(
            value = key,
            onValueChange = setKey,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
            cursorBrush = SolidColor(Color.White),
            visualTransformation = PasswordVisualTransformation(),
            decorationBox = { inner ->
                if (key.isEmpty()) Text("SandBase API key (optional)", color = Color.White.copy(alpha = 0.35f), fontSize = 12.sp)
                inner()
            },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).padding(4.dp),
        )
        Spacer(Modifier.height(8.dp))

        BasicTextField(
            value = vibe,
            onValueChange = { vibe = it },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
            cursorBrush = SolidColor(Color.White),
            decorationBox = { inner ->
                if (vibe.isEmpty()) Text("What should the station feel like?", color = Color.White.copy(alpha = 0.35f), fontSize = 14.sp)
                inner()
            },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).padding(4.dp),
        )
        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { refill() }, enabled = vibe.isNotBlank() && !busy) { Text("Start station") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                val skipped = connection?.player?.currentMediaItem?.metadata?.title.orEmpty()
                refill(skipped)
            }, enabled = !busy) { Text("Skip this") }
            if (busy) {
                Spacer(Modifier.width(10.dp))
                CircularProgressIndicator(modifier = Modifier.padding(2.dp), strokeWidth = 2.dp, color = Color.White)
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = ::djSays, enabled = key.isNotBlank() && !busy) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Let the DJ announce it")
        }
        Spacer(Modifier.height(12.dp))
        if (lastLine.isNotBlank()) {
            Text(lastLine, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(40.dp))
    }
}
