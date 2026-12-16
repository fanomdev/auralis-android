// DownloadFolderDialog.kt

package com.mochyy.mochymusic.ui.component

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.playback.DownloadFolderChoice
import kotlinx.coroutines.launch

// drawn once above the app on the first download; more than one copy would expose the picker twice
@Composable
fun DownloadFolderDialogHost() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree == null) {
            DownloadFolderChoice.dismiss()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            if (!DownloadFolderChoice.remember(context, tree)) {
                TopToaster.error(context.getString(R.string.download_location_folder_failed))
            }
        }
    }

    val showing by DownloadFolderChoice.showing.collectAsState()
    if (!showing) return

    DefaultDialog(
        onDismiss = { DownloadFolderChoice.dismiss() },
        title = { Text(stringResource(R.string.download_location_title)) },
        buttons = {
            TextButton(onClick = { DownloadFolderChoice.dismiss() }) {
                Text(stringResource(R.string.download_location_normal))
            }
            TextButton(
                onClick = {
                    DownloadFolderChoice.chooseFolder()
                    picker.launch(null)
                },
            ) {
                Text(stringResource(R.string.download_location_choose))
            }
        },
    ) {
        Text(
            text = stringResource(R.string.download_location_message),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 18.dp),
        )
    }
}
