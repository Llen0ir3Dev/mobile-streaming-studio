package dev.lenoir.nexus.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class StreamSettingsTest {
    @Test
    fun rtmpCombinesServerUrlAndStreamKey() {
        val settings = StreamSettings(
            protocol = StreamProtocol.RTMP,
            serverUrl = "rtmp://host:1935/app",
            streamKey = "abc"
        )

        assertEquals("rtmp://host:1935/app/abc", settings.toStreamUrl())
    }

    @Test
    fun rtmpKeepsExistingTrailingSlash() {
        val settings = StreamSettings(
            protocol = StreamProtocol.RTMPS,
            serverUrl = "rtmps://host:443/app/",
            streamKey = "key"
        )

        assertEquals("rtmps://host:443/app/key", settings.toStreamUrl())
    }

    @Test
    fun rtmpWithoutStreamKeyReturnsServerUrl() {
        val settings = StreamSettings(
            protocol = StreamProtocol.RTMP,
            serverUrl = "rtmp://host:1935/app",
            streamKey = ""
        )

        assertEquals("rtmp://host:1935/app", settings.toStreamUrl())
    }

    @Test
    fun srtAppendsStreamIdAndPassphrase() {
        val settings = StreamSettings(
            protocol = StreamProtocol.SRT,
            serverUrl = "srt://host:9998",
            srtStreamId = "live",
            srtPassphrase = "secret"
        )

        assertEquals(
            "srt://host:9998?streamid=live&passphrase=secret",
            settings.toStreamUrl()
        )
    }

    @Test
    fun srtUsesAmpersandWhenUrlAlreadyHasQuery() {
        val settings = StreamSettings(
            protocol = StreamProtocol.SRT,
            serverUrl = "srt://host:9998?mode=caller",
            srtStreamId = "live"
        )

        assertEquals(
            "srt://host:9998?mode=caller&streamid=live",
            settings.toStreamUrl()
        )
    }

    @Test
    fun blankServerUrlProducesEmptyUrl() {
        val settings = StreamSettings(serverUrl = "   ")

        assertEquals("", settings.toStreamUrl())
    }

    @Test
    fun displayTargetMasksRtmpStreamKey() {
        val settings = StreamSettings(
            protocol = StreamProtocol.RTMP,
            serverUrl = "rtmp://host:1935/app",
            streamKey = "super-secret"
        )

        assertEquals("rtmp://host:1935", settings.displayTarget())
    }

    @Test
    fun displayTargetMasksSrtParams() {
        val settings = StreamSettings(
            protocol = StreamProtocol.SRT,
            serverUrl = "srt://host:9998",
            srtStreamId = "live",
            srtPassphrase = "super-secret"
        )

        assertEquals("srt://host:9998", settings.displayTarget())
    }
}
