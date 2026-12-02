package dev.lenoir.nexus.data.storage

import android.content.Context
import android.content.SharedPreferences
import dev.lenoir.nexus.data.settings.StreamProtocol
import dev.lenoir.nexus.data.settings.StreamSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Persists stream settings in [SharedPreferences] and exposes them as flows.
 */
class StorageRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(load())
    val settingsFlow: StateFlow<StreamSettings> = _settingsFlow.asStateFlow()

    /** The resolved URL passed to StreamPack. */
    val urlStringFlow: Flow<String> = settingsFlow.map { it.toStreamUrl() }

    fun save(settings: StreamSettings) {
        prefs.edit()
            .putString(KEY_PROTOCOL, settings.protocol.name)
            .putString(KEY_SERVER_URL, settings.serverUrl)
            .putString(KEY_STREAM_KEY, settings.streamKey)
            .putString(KEY_SRT_STREAM_ID, settings.srtStreamId)
            .putString(KEY_SRT_PASSPHRASE, settings.srtPassphrase)
            .apply()
        _settingsFlow.value = settings
    }

    private fun load(): StreamSettings {
        val protocol = prefs.getString(KEY_PROTOCOL, null)
            ?.let { name -> runCatching { StreamProtocol.valueOf(name) }.getOrNull() }
            ?: StreamProtocol.RTMP

        return StreamSettings(
            protocol = protocol,
            serverUrl = prefs.getString(KEY_SERVER_URL, StreamSettings.DEFAULT_RTMP_URL)
                ?: StreamSettings.DEFAULT_RTMP_URL,
            streamKey = prefs.getString(KEY_STREAM_KEY, "") ?: "",
            srtStreamId = prefs.getString(KEY_SRT_STREAM_ID, "") ?: "",
            srtPassphrase = prefs.getString(KEY_SRT_PASSPHRASE, "") ?: ""
        )
    }

    companion object {
        private const val PREFS_NAME = "veyra_settings"
        private const val KEY_PROTOCOL = "protocol"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_STREAM_KEY = "stream_key"
        private const val KEY_SRT_STREAM_ID = "srt_stream_id"
        private const val KEY_SRT_PASSPHRASE = "srt_passphrase"
    }
}
