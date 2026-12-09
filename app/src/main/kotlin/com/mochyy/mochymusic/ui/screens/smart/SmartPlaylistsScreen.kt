// SmartPlaylistsScreen.kt

package com.mochyy.mochymusic.ui.screens.smart

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.smart.Field
import com.mochyy.mochymusic.smart.Op
import com.mochyy.mochymusic.smart.SmartPlaylist
import com.mochyy.mochymusic.smart.SmartPlaylistStore
import com.mochyy.mochymusic.smart.SmartRule
import com.mochyy.mochymusic.smart.matchesAny
import com.mochyy.mochymusic.smart.ops
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold

@Composable
fun SmartPlaylistsScreen(navController: NavController) {
    val context = LocalContext.current
    val connection = com.mochyy.mochymusic.LocalPlayerConnection.current
    val database = connection?.database

    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    LaunchedEffect(database) {
        database?.songsByRowIdAsc()?.collect { songs = it }
    }

    var lists by remember { mutableStateOf(SmartPlaylistStore.read(context)) }
    var editing by remember { mutableStateOf<SmartPlaylist?>(null) }
    var openedId by remember { mutableStateOf<String?>(null) }

    val opened = lists.firstOrNull { it.id == openedId }
    val edit = editing

    fun reload() {
        lists = SmartPlaylistStore.read(context)
    }

    fun matching(list: SmartPlaylist): List<Song> = songs.filter { it.matchesAny(list) }

    fun play(list: SmartPlaylist) {
        val items = matching(list).map { it.toMediaItem() }
        if (items.isEmpty()) return
        connection?.playQueue(ListQueue(title = list.name, items = items))
    }

    SubSettingsScaffold(
        title = stringResource(R.string.smart_playlists_title),
        onBack = {
            when {
                editing != null -> editing = null
                openedId != null -> openedId = null
                else -> navController.navigateUp()
            }
        },
    ) {
        if (edit != null) {
            SmartEditor(edit) { changed -> editing = changed }
            Spacer(Modifier.height(12.dp))
            val preview = matching(edit)
            Text(
                "${preview.size} song${if (preview.size == 1) "" else "s"} match right now",
                color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {
                    SmartPlaylistStore.save(context, edit)
                    reload()
                    editing = null
                    openedId = edit.id
                }) { Text("Save") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { play(edit) }, enabled = matching(edit).isNotEmpty()) { Text("Play") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { editing = null }) { Text("Cancel") }
            }
            return@SubSettingsScaffold
        }

        if (opened != null) {
            val shown = matching(opened).take(60)
            val total = matching(opened).size
            Text(
                "$total song${if (total == 1) "" else "s"}",
                color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { play(opened) }, enabled = total > 0) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play")
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = {
                    editing = opened.copy()
                    openedId = null
                }) { Text("Edit") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    SmartPlaylistStore.delete(context, opened.id)
                    reload()
                    openedId = null
                }) { Text("Delete") }
            }
            Spacer(Modifier.height(12.dp))
            shown.forEach { song ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(song.song.title, color = Color.White, fontSize = 14.sp, maxLines = 1)
                    Text(
                        song.artists.joinToString { it.name },
                        color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, maxLines = 1,
                    )
                }
            }
            return@SubSettingsScaffold
        }

        Text(
            "Playlists that fill themselves in. Set rules; every song that matches plays.",
            color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, lineHeight = 19.sp,
        )
        Spacer(Modifier.height(14.dp))

        if (lists.isEmpty()) {
            Text("No smart playlists yet.", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
        }
        lists.forEach { list ->
            val count = matching(list).size
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { openedId = list.id }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        list.name.ifBlank { "Smart playlist" },
                        color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1,
                    )
                    Text(
                        "$count matching · ${list.rules.size} rule${if (list.rules.size == 1) "" else "s"}",
                        color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp,
                    )
                }
                IconButton(onClick = { play(list) }, enabled = count > 0) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.White)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { editing = SmartPlaylist(SmartPlaylistStore.newId(), "", true, emptyList()) }) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("New smart playlist")
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun SmartEditor(list: SmartPlaylist, onChange: (SmartPlaylist) -> Unit) {
    TextInput(list.name, "Name") { onChange(list.copy(name = it)) }
    Spacer(Modifier.height(12.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable { onChange(list.copy(matchAll = !list.matchAll)) },
    ) {
        Checkbox(checked = list.matchAll, onCheckedChange = { onChange(list.copy(matchAll = it)) })
        Text(if (list.matchAll) "Match ALL rules" else "Match ANY rule", color = Color.White, fontSize = 13.sp)
    }
    Spacer(Modifier.height(8.dp))
    list.rules.forEachIndexed { index, rule ->
        RuleRow(
            rule = rule,
            onChange = { changed ->
                onChange(list.copy(rules = list.rules.toMutableList().apply { set(index, changed) }))
            },
            onRemove = { onChange(list.copy(rules = list.rules.filterIndexed { i, _ -> i != index })) },
        )
        Spacer(Modifier.height(6.dp))
    }
    Spacer(Modifier.height(4.dp))
    OutlinedButton(onClick = { onChange(list.copy(rules = list.rules + SmartRule(Field.Title, Op.Contains, ""))) }) {
        Text("Add rule", fontSize = 12.sp)
    }
}

@Composable
private fun RuleRow(rule: SmartRule, onChange: (SmartRule) -> Unit, onRemove: () -> Unit) {
    val fieldOps = rule.field.ops()
    val op = if (rule.op in fieldOps) rule.op else fieldOps.first()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = {
                    val fields = Field.entries
                    val next = fields[(fields.indexOf(rule.field) + 1) % fields.size]
                    onChange(rule.copy(field = next, op = next.ops().first(), value = if (next.kind == Field.Kind.Bool) "true" else ""))
                },
                modifier = Modifier.weight(1f),
            ) { Text(rule.field.label, fontSize = 11.sp, maxLines = 1) }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(15.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { onChange(rule.copy(op = fieldOps[(fieldOps.indexOf(op) + 1) % fieldOps.size])) },
                modifier = Modifier.weight(1f),
            ) { Text(op.label, fontSize = 11.sp, maxLines = 1) }
            Spacer(Modifier.width(6.dp))
            if (rule.field.kind == Field.Kind.Bool) {
                val checked = rule.value.trim().equals("true", ignoreCase = true)
                Checkbox(checked = checked, onCheckedChange = { onChange(rule.copy(value = it.toString())) })
            } else {
                TextInput(rule.value, "value") { onChange(rule.copy(value = it)) }
            }
        }
    }
}

@Composable
private fun TextInput(value: String, placeholder: String, onChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
        cursorBrush = SolidColor(Color.White),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(placeholder, color = Color.White.copy(alpha = 0.35f), fontSize = 13.sp)
            inner()
        },
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
    )
}
