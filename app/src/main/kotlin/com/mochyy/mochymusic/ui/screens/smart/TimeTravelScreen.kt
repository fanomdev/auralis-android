// TimeTravelScreen.kt

package com.mochyy.mochymusic.ui.screens.smart

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.TimeTravelSnapshotsKey
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.smart.TimeTravel
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Replay an evening exactly: the songs you heard, in the order you heard them. */
@Composable
fun TimeTravelScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val connection = com.mochyy.mochymusic.LocalPlayerConnection.current
    val database = connection?.database

    val (raw, setRaw) = rememberPreference(TimeTravelSnapshotsKey, defaultValue = "")
    val snapshots = remember(raw) { TimeTravel.fromJson(raw) }

    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    LaunchedEffect(database) { database?.songsByRowIdAsc()?.collect { songs = it } }

    var label by remember { mutableStateOf("") }

    fun saveMoment() {
        if (database == null) return
        scope.launch {
            val ids = database.recentEvents(60).first()
                .map { it.event.songId }
                .distinct()
            TimeTravel.save(context, label, ids)
            label = ""
        }
    }

    SubSettingsScaffold(
        title = stringResource(R.string.ai_dj_title),
        onBack = { navController.navigateUp() },
    ) {
        Text(
            "Save the last stretch of your listening history, then play it back in the same order.",
            color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, lineHeight = 19.sp,
        )
        Spacer(Modifier.height(10.dp))
        BasicTextField(
            value = label,
            onValueChange = { label = it },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
            cursorBrush = SolidColor(Color.White),
            decorationBox = { inner ->
                if (label.isEmpty()) Text("Name this moment (optional)", color = Color.White.copy(alpha = 0.35f), fontSize = 14.sp)
                inner()
            },
            modifier = Modifier.fillMaxWidth().padding(4.dp),
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = ::saveMoment, enabled = database != null) { Text("Save this moment") }
        Spacer(Modifier.height(14.dp))

        if (snapshots.isEmpty()) {
            Text("No saved moments yet.", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
        }
        snapshots.forEach { snap ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(
                    snap.label + "  ·  ${snap.songIds.size} songs",
                    color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = {
                    val byId = songs.associateBy { it.id }
                    val items = snap.songIds.mapNotNull { byId[it]?.toMediaItem() }
                    if (items.isNotEmpty()) connection?.playQueue(ListQueue(title = snap.label, items = items))
                }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Play")
                }
                Spacer(Modifier.width(6.dp))
                OutlinedButton(onClick = {
                    scope.launch { TimeTravel.delete(context, snap.id) }
                }) { Text("Delete") }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}
