// TasteGenomeScreen.kt

package com.mochyy.mochymusic.ui.screens.smart

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.UnheardSongIdsKey
import com.mochyy.mochymusic.smart.TasteProfile
import com.mochyy.mochymusic.ui.component.SubSettingsScaffold
import com.mochyy.mochymusic.utils.rememberPreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Your taste as a small portable file: songs you unheard and songs you chose to carry over.
 * Nothing is uploaded; import and export are local files and clipboard only.
 */
@Composable
fun TasteGenomeScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connection = com.mochyy.mochymusic.LocalPlayerConnection.current
    val database = connection?.database

    val (unheard, setUnheard) = rememberPreference(UnheardSongIdsKey, defaultValue = emptySet<String>())
    var exported by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            val count = TasteProfile.importGenome(context, raw)
            message = if (count > 0) "Imported $count taste choices." else "That file wasn't an Auralis taste genome."
        }
    }

    SubSettingsScaffold(
        title = stringResource(R.string.ai_dj_title),
        onBack = { navController.navigateUp() },
    ) {
        Text("Your taste genome stays on this phone. Share the file yourself if you want to.", fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Text("Unheard songs: ${unheard.size}", fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))

        unheard.forEach { id ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(id, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    scope.launch { TasteProfile.hearAgain(context, id) }
                }) { Text("Hear again") }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row {
            Button(onClick = {
                scope.launch {
                    val liked = database?.likedSongsByRowIdAsc()?.first()
                        ?.map { it.id }?.toSet() ?: emptySet()
                    exported = TasteProfile.exportGenome(context, liked)
                }
            }) { Text("Export") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                Text("Import")
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Auralis taste genome", exported))
                message = "Copied to clipboard."
            }, enabled = exported.isNotBlank()) { Text("Copy") }
        }
        Spacer(Modifier.height(8.dp))
        if (message.isNotBlank()) Text(message, fontSize = 12.sp)
        Spacer(Modifier.height(40.dp))
    }
}
