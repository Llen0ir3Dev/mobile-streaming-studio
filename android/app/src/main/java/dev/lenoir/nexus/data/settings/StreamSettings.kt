package dev.lenoir.nexus.data.settings

/**
 * Streaming protocol supported by the app.
 */
enum class StreamProtocol {
    RTMP,
    RTMPS,
    SRT
}

/**
 * User-configured streaming destination.
 *
 * RTMP/RTMPS use a server URL plus a stream key. SRT uses a server URL plus an
 * optional stream id and passphrase.
 */
data class StreamSettings(
    val protocol: StreamProtocol = StreamProtocol.RTMP,
    val serverUrl: String = DEFAULT_RTMP_URL,
    val streamKey: String = "",
    val srtStreamId: String = "",
    val srtPassphrase: String = ""
) {
    /**
     * Builds the final URL handed to StreamPack.
     */
    fun toStreamUrl(): String {
        val base = serverUrl.trim()
        if (base.isEmpty()) return ""

        return when (protocol) {
            StreamProtocol.RTMP, StreamProtocol.RTMPS -> {
                val key = streamKey.trim()
                when {
                    key.isEmpty() -> base
                    base.endsWith("/") -> base + key
                    else -> "$base/$key"
                }
            }

            StreamProtocol.SRT -> {
                val params = buildList {
                    if (srtStreamId.isNotBlank()) {
                        add("streamid=" + encode(srtStreamId.trim()))
                    }
                    if (srtPassphrase.isNotBlank()) {
                        add("passphrase=" + encode(srtPassphrase.trim()))
                    }
                }
                if (params.isEmpty()) {
                    base
                } else {
                    base + (if (base.contains("?")) "&" else "?") + params.joinToString("&")
                }
            }
        }
    }

    /**
     * A safe, human-readable target for the studio status bar.
     *
     * Never includes the stream key or SRT passphrase.
     */
    fun displayTarget(): String {
        val url = toStreamUrl()
        if (url.isBlank()) return protocol.name

        return runCatching {
            val uri = java.net.URI(url)
            val host = uri.host
            if (host.isNullOrBlank()) {
                protocol.name
            } else {
                buildString {
                    append(uri.scheme ?: protocol.name.lowercase())
                    append("://")
                    append(host)
                    if (uri.port > 0) {
                        append(':')
                        append(uri.port)
                    }
                }
            }
        }.getOrDefault(protocol.name)
    }

    companion object {
        const val DEFAULT_RTMP_URL = "rtmp://my.server.url:1935/app"

        private fun encode(value: String): String =
            java.net.URLEncoder.encode(value, "UTF-8")
    }
}
