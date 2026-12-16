// DownloadFolderChoice.kt

package com.mochyy.mochymusic.playback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.mochyy.mochymusic.constants.DownloadFolderUriKey
import com.mochyy.mochymusic.constants.DownloadLocationAskedKey
import com.mochyy.mochymusic.utils.dataStore
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean

// the one-time folder question on the first download; the host in MainActivity draws it wherever the download started
object DownloadFolderChoice {
    private const val LOG_TAG = "AuralisDownload"
    private val checked = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _showing = MutableStateFlow(false)
    val showing: StateFlow<Boolean> = _showing.asStateFlow()

    // downloads started while the question or the folder picker is open, in case they finish before a folder is picked
    @Volatile private var waitingForChoice = false
    private val pendingIds = Collections.synchronizedSet(HashSet<String>())

    fun ask(context: Context, songId: String? = null) {
        if (waitingForChoice && songId != null) pendingIds += songId
        if (!checked.compareAndSet(false, true)) return
        waitingForChoice = true
        if (songId != null) pendingIds += songId
        val app = context.applicationContext
        scope.launch {
            if (app.dataStore.data.first()[DownloadLocationAskedKey] == true) {
                waitingForChoice = false
                pendingIds.clear()
                return@launch
            }
            // marked straight away so a burst of downloads asks only once
            app.dataStore.edit { it[DownloadLocationAskedKey] = true }
            _showing.value = true
        }
    }

    // "Normal" or tapping outside: no folder, and nothing waiting to be copied
    fun dismiss() {
        _showing.value = false
        waitingForChoice = false
        pendingIds.clear()
    }

    // "Choose folder": keep listening for finishers while the system picker is open
    fun chooseFolder() {
        _showing.value = false
    }

    // keeps access to the picked folder and remembers it for finished downloads to be copied into
    suspend fun remember(context: Context, tree: Uri): Boolean {
        val app = context.applicationContext
        val taken = runCatching {
            app.contentResolver.takePersistableUriPermission(
                tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.isSuccess
        if (!taken) {
            dismiss()
            return false
        }
        app.dataStore.edit { it[DownloadFolderUriKey] = tree.toString() }
        waitingForChoice = false
        val ids = synchronized(pendingIds) {
            pendingIds.toList().also { pendingIds.clear() }
        }
        if (ids.isNotEmpty()) {
            runCatching {
                val entry = EntryPointAccessors.fromApplication(app, DownloadExporterEntryPoint::class.java)
                val downloads = entry.downloadUtil().downloads.value
                ids.filter { id -> downloads[id]?.state == Download.STATE_COMPLETED }
                    .forEach { id -> entry.downloadExporter().copyCompletedSongTo(tree, id) }
            }.onFailure { Log.w(LOG_TAG, "Couldn't copy downloads that finished while picking a folder", it) }
        }
        return true
    }
}

// every download trigger goes through here so the first one can ask about the folder; the download starts either way
fun sendAddDownload(context: Context, request: DownloadRequest) {
    DownloadFolderChoice.ask(context, request.id)
    DownloadService.sendAddDownload(context, ExoDownloadService::class.java, request, false)
}
