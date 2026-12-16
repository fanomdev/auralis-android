// AiDjScreen.kt

package com.mochyy.mochymusic.ui.screens.smart

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.AiDjGeminiKey
import com.mochyy.mochymusic.constants.OpenRouterApiKey
import com.mochyy.mochymusic.constants.OpenRouterBaseUrlKey
import com.mochyy.mochymusic.constants.OpenRouterModelKey
import com.mochyy.mochymusic.constants.SandbaseApiKey
import com.mochyy.mochymusic.constants.UnheardSongIdsKey
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.extensions.metadata
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.smart.AiDj
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun AiDjScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val connection = com.mochyy.mochymusic.LocalPlayerConnection.current
    val database = connection?.database

    val (apiKey) = rememberPreference(OpenRouterApiKey, defaultValue = "")
    val (geminiKey, setGeminiKey) = rememberPreference(AiDjGeminiKey, defaultValue = "")
    val (baseUrl) = rememberPreference(OpenRouterBaseUrlKey, defaultValue = "https://openrouter.ai/api/v1")
    val (model) = rememberPreference(OpenRouterModelKey, defaultValue = "")
    val (sandbaseKey, setSandbaseKey) = rememberPreference(SandbaseApiKey, defaultValue = "")
    val (unheard) = rememberPreference(UnheardSongIdsKey, defaultValue = emptySet<String>())

    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    LaunchedEffect(database) { database?.songsByRowIdAsc()?.collect { songs = it } }

    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<List<Song>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var usedAi by remember { mutableStateOf(false) }

    val suggestions = listOf(
        "Calm songs for cooking",
        "Something faster like this",
        "More like this",
        "Focus music for work",
        "Sad songs",
        "Workout",
        "Party",
    )

    fun ask(prompt: String) {
        query = prompt
        if (busy || songs.isEmpty()) return
        busy = true
        val currentSong = connection?.player?.currentMediaItem?.metadata
        val seed = songs.firstOrNull { it.id == currentSong?.id }
        scope.launch {
            val picks = AiDj.pick(
                query = prompt,
                library = songs.filterNot { it.id in unheard },
                seed = seed,
                apiKey = if (sandbaseKey.isNotBlank()) sandbaseKey else apiKey,
                baseUrl = if (sandbaseKey.isNotBlank()) com.mochyy.mochymusic.smart.Sandbase.BaseUrl else baseUrl,
                model = if (sandbaseKey.isNotBlank()) com.mochyy.mochymusic.smart.Sandbase.DefaultModel else model,
                geminiApiKey = geminiKey,
            )
            result = picks
            usedAi = geminiKey.isNotBlank() || apiKey.isNotBlank() || sandbaseKey.isNotBlank()
            busy = false
        }
    }

    fun playPicks() {
        val items = result.map { it.toMediaItem() }
        if (items.isEmpty()) return
        connection?.playQueue(ListQueue(title = query.ifBlank { "AI DJ" }, items = items))
    }

    SubSettingsScaffold(
        title = stringResource(R.string.ai_dj_title),
        onBack = { navController.navigateUp() },
    ) {
        Text(
            "Ask for anything. Auralis picks from songs you already have — no invented tracks.",
            color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, lineHeight = 19.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            when {
                geminiKey.isNotBlank() -> "Choosing with Gemini, on-device scorer as backup"
                sandbaseKey.isNotBlank() -> "Choosing with SandBase, on-device scorer as backup"
                apiKey.isNotBlank() -> "Choosing with an AI model, on-device scorer as backup"
                else -> "Choosing on-device. Paste a key below for sharper picks."
            },
            color = Color.White.copy(alpha = 0.4f), fontSize = 11.sp,
        )
        Spacer(Modifier.height(10.dp))

        BasicTextField(
            value = geminiKey,
            onValueChange = setGeminiKey,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
            cursorBrush = SolidColor(Color.White),
            visualTransformation = PasswordVisualTransformation(),
            decorationBox = { inner ->
                if (geminiKey.isEmpty()) Text("Gemini API key (optional)", color = Color.White.copy(alpha = 0.35f), fontSize = 12.sp)
                inner()
            },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).padding(4.dp),
        )
        Spacer(Modifier.height(14.dp))

        BasicTextField(
            value = sandbaseKey,
            onValueChange = setSandbaseKey,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
            cursorBrush = SolidColor(Color.White),
            visualTransformation = PasswordVisualTransformation(),
            decorationBox = { inner ->
                if (sandbaseKey.isEmpty()) Text("SandBase API key (optional)", color = Color.White.copy(alpha = 0.35f), fontSize = 12.sp)
                inner()
            },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).padding(4.dp),
        )
        Spacer(Modifier.height(14.dp))

        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
            cursorBrush = SolidColor(Color.White),
            decorationBox = { inner ->
                if (query.isEmpty()) Text("What should it play?", color = Color.White.copy(alpha = 0.35f), fontSize = 14.sp)
                inner()
            },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).padding(4.dp),
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { ask(query) }, enabled = query.isNotBlank() && !busy) { Text("Ask the DJ") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = ::playPicks, enabled = result.isNotEmpty() && !busy) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Play")
            }
            if (busy) {
                Spacer(Modifier.width(10.dp))
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
            }
        }
        Spacer(Modifier.height(12.dp))

        suggestions.forEach { suggestion ->
            androidx.compose.material3.OutlinedButton(
                onClick = { ask(suggestion) },
                enabled = !busy && songs.isNotEmpty(),
                modifier = Modifier.padding(vertical = 2.dp),
            ) { Text(suggestion, fontSize = 11.sp, maxLines = 1) }
        }
        Spacer(Modifier.height(14.dp))

        if (result.isNotEmpty()) {
            Text(
                "${result.size} songs" + if (usedAi) "" else "",
                color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp,
            )
            Spacer(Modifier.height(8.dp))
            result.take(40).forEach { song ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(song.song.title, color = Color.White, fontSize = 14.sp, maxLines = 1)
                    Text(
                        song.artists.joinToString { it.name } + song.song.genre?.let { " · $it" }.orEmpty(),
                        color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}
