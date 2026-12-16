// DiscordConfig.kt

package com.mochyy.mochymusic.discord

import com.mochyy.mochymusic.BuildConfig
import com.mochyy.mochymusic.constants.DiscordClientIdKey
import androidx.datastore.preferences.core.Preferences

/**
 * The application id Discord signs in through. It can be set at build time, or entered in
 * Settings at runtime, so a packaged app does not need to be rebuilt to connect a different
 * Discord application.
 */
object DiscordConfig {
    @Volatile var clientId: String = BuildConfig.DISCORD_CLIENT_ID
        private set

    @Volatile private var useRuntime = false

    val redirectUri: String
        get() = if (useRuntime) "auralis-discord:/authorize/callback"
        else "discord-${clientId.ifBlank { "unset" }}:/authorize/callback"

    /** Called from the settings screen and from the startup collector. */
    fun apply(prefs: Preferences) {
        val runtime = prefs[DiscordClientIdKey]?.trim().orEmpty()
        useRuntime = runtime.isNotBlank()
        clientId = if (useRuntime) runtime else BuildConfig.DISCORD_CLIENT_ID
    }

    fun applyEdited(value: String) {
        val trimmed = value.trim()
        useRuntime = trimmed.isNotBlank()
        clientId = if (useRuntime) trimmed else BuildConfig.DISCORD_CLIENT_ID
    }
}
