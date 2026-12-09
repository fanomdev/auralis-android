// GoogleClientConfig.kt

package com.mochyy.mochymusic.backup

import android.content.Context
import androidx.core.content.edit
import com.mochyy.mochymusic.BuildConfig

/**
 * The Google OAuth "Desktop app" client that Google Drive backups sign in through.
 *
 * A build can carry one in BuildConfig, and anyone else can paste their own from the backup page:
 * Google has no client that works for every fork, and a desktop client's id and secret only name
 * the app in the token call, so they are safe to keep on the phone.
 */
object GoogleClientConfig {
    private const val Prefs = "mochy_google_drive"
    private const val IdKey = "client_id"
    private const val SecretKey = "client_secret"

    @Volatile private var loaded = false

    @Volatile var clientId: String = BuildConfig.GOOGLE_DRIVE_CLIENT_ID
        private set

    @Volatile var clientSecret: String = BuildConfig.GOOGLE_DRIVE_CLIENT_SECRET
        private set

    /** reads what the person saved, once, falling back to whatever the build shipped with */
    fun load(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.getSharedPreferences(Prefs, Context.MODE_PRIVATE)
            val savedId = prefs.getString(IdKey, null)
            val savedSecret = prefs.getString(SecretKey, null)
            if (savedId != null) clientId = savedId
            if (savedSecret != null) clientSecret = savedSecret
            loaded = true
        }
    }

    fun save(context: Context, id: String, secret: String) {
        val cleanId = id.trim()
        val cleanSecret = secret.trim()
        clientId = cleanId
        clientSecret = cleanSecret
        loaded = true
        context.getSharedPreferences(Prefs, Context.MODE_PRIVATE).edit {
            putString(IdKey, cleanId)
            putString(SecretKey, cleanSecret)
        }
    }

    fun clear(context: Context) {
        clientId = BuildConfig.GOOGLE_DRIVE_CLIENT_ID
        clientSecret = BuildConfig.GOOGLE_DRIVE_CLIENT_SECRET
        loaded = true
        context.getSharedPreferences(Prefs, Context.MODE_PRIVATE).edit { clear() }
    }

    /** true when there is an id to sign in with, from the build or from the backup page */
    val isSet: Boolean get() = clientId.isNotBlank()
}
