// GoogleDriveCloud.kt

package com.mochyy.mochymusic.backup

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.time.Instant

/**
 * Backups in mochy's own hidden app data folder on Google Drive (the "appDataFolder" space).
 *
 * Nothing else in the person's Drive is listed or read, and the folder doesn't show up in their
 * files, which is the whole point of that space: a backup that stays out of the way.
 */
internal class GoogleDriveCloud(private val session: OAuthSession) : BackupCloud {

    // a backup can be big, so it goes up resumably in 8 MiB pieces that Drive accepts and the
    // page can show progress for
    override suspend fun upload(file: File, name: String, onProgress: (Float) -> Unit) {
        val size = file.length()
        val location = startSession(name, size) ?: throw CloudException(CloudProblem.Busy)
        val report = { sent: Long -> onProgress((sent.toDouble() / size).toFloat().coerceIn(0f, 1f)) }
        var offset = 0L
        var lastBody = ""
        var lastCode = 0
        while (offset < size) {
            val length = minOf(Chunk, size - offset)
            val end = offset + length
            val body = FileSliceBody(file, offset, length) { sent -> report(sent) }
            val reply = session.send { token ->
                Request.Builder()
                    .url(location)
                    .header("Authorization", "Bearer $token")
                    .header("Content-Range", "bytes $offset-${end - 1}/$size")
                    .put(body)
                    .build()
            }
            reply.use {
                lastCode = it.code
                lastBody = it.body.string()
            }
            // 308 is Drive saying "more please", and the last piece answers 200 with the file
            if (lastCode != 308 && lastCode !in 200..299) throw CloudException(problemOf(lastCode, lastBody))
            offset = end
        }
        report(size)
    }

    // Drive hands back a session address to PUT the pieces to; no body comes with the first request
    private suspend fun startSession(name: String, size: Long): String? {
        val meta = JSONObject().put("name", name).put("parents", org.json.JSONArray().put("appDataFolder"))
        val reply = session.text { token ->
            Request.Builder()
                .url("$Api/files?uploadType=resumable&fields=id,name,size,modifiedTime")
                .header("Authorization", "Bearer $token")
                .header("X-Upload-Content-Type", "application/zip")
                .header("X-Upload-Content-Length", size.toString())
                .post(meta.toString().toRequestBody(Json))
                .build()
        }
        if (!reply.ok) throw CloudException(problemOf(reply.code, reply.body))
        return reply.header("Location")
    }

    override suspend fun list(): List<CloudBackupFile> {
        val found = mutableListOf<CloudBackupFile>()
        var pageToken: String? = null
        while (true) {
            val url = buildString {
                append("$Api/files?spaces=appDataFolder&pageSize=1000")
                append("&orderBy=createdTime desc")
                append("&fields=nextPageToken,files(id,name,size,modifiedTime)")
                pageToken?.let { append("&pageToken=").append(java.net.URLEncoder.encode(it, "UTF-8")) }
            }
            val reply = session.text { token ->
                Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
            }
            if (!reply.ok) throw CloudException(problemOf(reply.code, reply.body))
            val json = JSONObject(reply.body)
            val files = json.optJSONArray("files")
            for (i in 0 until (files?.length() ?: 0)) {
                val entry = files!!.getJSONObject(i)
                val name = entry.optString("name")
                if (!BackupNames.isBackup(name)) continue
                found += CloudBackupFile(
                    id = entry.getString("id"),
                    name = name,
                    bytes = entry.optLong("size"),
                    modifiedAt = runCatching { Instant.parse(entry.optString("modifiedTime")).toEpochMilli() }.getOrDefault(0L),
                )
            }
            pageToken = json.optString("nextPageToken").ifBlank { null } ?: break
        }
        return found
    }

    override suspend fun download(backup: CloudBackupFile, into: File, onProgress: (Float) -> Unit) {
        session.send { token ->
            Request.Builder()
                .url("$Api/files/${backup.id}?alt=media")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
        }.use { response ->
            if (!response.isSuccessful) throw CloudException(problemOf(response.code, response.body.string()))
            response.saveTo(into, backup.bytes, onProgress)
        }
    }

    override suspend fun delete(backup: CloudBackupFile) {
        val reply = session.text { token ->
            Request.Builder()
                .url("$Api/files/${backup.id}")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
        }
        if (!reply.ok && reply.code != 404) throw CloudException(problemOf(reply.code, reply.body))
    }

    // Drive answers 403 for both "your token is gone" and "your drive is full", so the body decides
    private fun problemOf(code: Int, body: String): CloudProblem = when {
        code == 401 -> CloudProblem.SignedOut
        code == 403 && ("storageQuotaExceeded" in body || "quotaExceeded" in body) -> CloudProblem.Full
        code == 403 -> CloudProblem.SignedOut
        code == 404 -> CloudProblem.NotFound
        code == 507 -> CloudProblem.Full
        else -> CloudHttp.problemOf(code)
    }

    private companion object {
        const val Api = "https://www.googleapis.com/drive/v3"
        val Json = "application/json; charset=utf-8".toMediaType()
        const val Chunk = 8L * 1024 * 1024
    }
}
