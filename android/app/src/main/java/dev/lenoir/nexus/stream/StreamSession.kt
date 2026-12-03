package dev.lenoir.nexus.stream

import android.content.Context
import android.os.SystemClock
import io.github.thibaultbee.streampack.core.interfaces.releaseBlocking
import io.github.thibaultbee.streampack.core.interfaces.startStream
import io.github.thibaultbee.streampack.core.streamers.single.SingleStreamer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Process-wide live session.
 *
 * The [SingleStreamer] intentionally lives at application scope: the studio
 * Activity is only a client. Closing, rotating or backgrounding the Activity
 * must never stop or release the streamer. [StreamingService] keeps the process
 * alive with a camera|microphone foreground service while [isStreamingFlow] is
 * true.
 *
 * All commands run on an application-owned coroutine scope so they survive
 * Activity destruction.
 */
class StreamSession(context: Context) {
    private val applicationContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The StreamPack streamer shared by the studio, the service and the overlay. */
    val streamer: SingleStreamer = SingleStreamer(applicationContext)

    val isStreamingFlow: StateFlow<Boolean> = streamer.isStreamingFlow
    val throwableFlow: StateFlow<Throwable?> = streamer.throwableFlow

    private val _isConnecting = MutableStateFlow(false)
    val isConnectingFlow: StateFlow<Boolean> = _isConnecting.asStateFlow()

    private val _lastError = MutableStateFlow<Throwable?>(null)
    val lastErrorFlow: StateFlow<Throwable?> = _lastError.asStateFlow()

    private val _startedAtElapsed = MutableStateFlow<Long?>(null)

    /** Elapsed realtime at which the current live started, or `null` when idle. */
    val startedAtElapsedFlow: StateFlow<Long?> = _startedAtElapsed.asStateFlow()

    private val _micMuted = MutableStateFlow(streamer.audioInput.isMuted)
    val micMutedFlow: StateFlow<Boolean> = _micMuted.asStateFlow()

    private val _cameraMuted = MutableStateFlow(streamer.videoInput.isMuted)
    val cameraMutedFlow: StateFlow<Boolean> = _cameraMuted.asStateFlow()

    @Volatile
    private var stopRequested = false

    init {
        scope.launch {
            streamer.isStreamingFlow.collect { streaming ->
                if (streaming) {
                    _startedAtElapsed.value = SystemClock.elapsedRealtime()
                    _lastError.value = null
                } else {
                    _startedAtElapsed.value = null
                }
            }
        }
        scope.launch {
            streamer.throwableFlow.filterNotNull().collect { throwable ->
                // Errors emitted while live are transport errors; keep them for
                // the studio/overlay and let the streamer attempt reconnection.
                if (!streamer.isStreamingFlow.value) {
                    _lastError.value = throwable
                }
            }
        }
    }

    /**
     * Starts the live. No-op when already live or connecting, so a double tap on
     * GO LIVE (or the notification/overlay) cannot start two sessions.
     */
    fun start(url: String) {
        if (url.isBlank() || streamer.isStreamingFlow.value || _isConnecting.value) return

        stopRequested = false
        _lastError.value = null
        _isConnecting.value = true

        scope.launch {
            try {
                streamer.startStream(url)
                if (stopRequested) {
                    runCatching { streamer.stopStream() }
                }
            } catch (throwable: Throwable) {
                _lastError.value = throwable
            } finally {
                _isConnecting.value = false
            }
        }
    }

    /** Stops the live. Also cancels a pending connection attempt. */
    fun stop() {
        stopRequested = true
        scope.launch {
            runCatching {
                if (streamer.isStreamingFlow.value) {
                    streamer.stopStream()
                }
            }.onFailure { throwable ->
                _lastError.value = throwable
            }
            _isConnecting.value = false
        }
    }

    /**
     * Mutes/unmutes the microphone through StreamPack's real audio input.
     * Muting drops captured samples; it never tears down the transport.
     */
    fun setMicMuted(muted: Boolean) {
        runCatching { streamer.audioInput.setMuted(muted) }
            .onSuccess { _micMuted.value = muted }
    }

    fun toggleMicMuted() = setMicMuted(!_micMuted.value)

    /**
     * Mutes/unmutes the camera feed through StreamPack's real video input.
     * The live transport keeps running; only frames are dropped.
     */
    fun setCameraMuted(muted: Boolean) {
        runCatching { streamer.videoInput.setMuted(muted) }
            .onSuccess { _cameraMuted.value = muted }
    }

    fun toggleCameraMuted() = setCameraMuted(!_cameraMuted.value)

    /** Live duration in milliseconds, or 0 when not streaming. */
    fun elapsedMillis(): Long {
        val startedAt = _startedAtElapsed.value ?: return 0L
        return (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
    }

    fun clearLastError() {
        _lastError.value = null
    }

    /** Releases the streamer. Only the process owner should call this. */
    fun release() {
        runCatching { streamer.releaseBlocking() }
    }
}
