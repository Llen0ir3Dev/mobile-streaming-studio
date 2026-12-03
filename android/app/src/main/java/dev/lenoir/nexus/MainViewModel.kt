package dev.lenoir.nexus

import android.Manifest
import android.media.AudioFormat
import android.media.MediaFormat
import android.os.Build
import android.util.Size
import androidx.annotation.RequiresPermission
import androidx.core.net.toUri
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import dev.lenoir.nexus.data.rotation.RotationRepository
import dev.lenoir.nexus.data.storage.StorageRepository
import dev.lenoir.nexus.stream.StreamSession
import dev.lenoir.nexus.utils.NetworkUtils
import io.github.thibaultbee.streampack.core.elements.sources.audio.audiorecord.MicrophoneSourceFactory
import io.github.thibaultbee.streampack.core.interfaces.setCameraId
import io.github.thibaultbee.streampack.core.streamers.single.AudioConfig
import io.github.thibaultbee.streampack.core.streamers.single.SingleStreamer
import io.github.thibaultbee.streampack.core.streamers.single.VideoConfig
import io.github.thibaultbee.streampack.core.utils.extensions.isClosedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Studio-side client of the application-scoped [StreamSession].
 *
 * This ViewModel configures and observes the streamer but deliberately does not
 * own its lifecycle: leaving the studio must not release an active live.
 */
class MainViewModel(
    private val storageRepository: StorageRepository,
    private val rotationRepository: RotationRepository,
    private val session: StreamSession
) : ViewModel() {
    private val defaultDispatcher = Dispatchers.Default

    /** Streamer exposed only for preview/configuration APIs. */
    val streamer: SingleStreamer
        get() = session.streamer

    val isStreamingLiveData: LiveData<Boolean> = session.isStreamingFlow.asLiveData()
    val isTryingConnectionLiveData: LiveData<Boolean> = session.isConnectingFlow.asLiveData()
    val micMutedLiveData: LiveData<Boolean> = session.micMutedFlow.asLiveData()
    val cameraMutedLiveData: LiveData<Boolean> = session.cameraMutedFlow.asLiveData()

    /** A LiveData to observe async disconnection errors. */
    val closedThrowableLiveData: LiveData<Throwable> =
        session.throwableFlow.filterNotNull().filter { it.isClosedException }.asLiveData()

    /** A LiveData to observe streamer errors. */
    val throwableLiveData: LiveData<Throwable> =
        session.throwableFlow.filterNotNull().filter { !it.isClosedException }.asLiveData()

    /** Errors raised while establishing the connection. */
    val pendingConnectionFailedLiveData: LiveData<Throwable> =
        session.lastErrorFlow.filterNotNull().asLiveData()

    /** Masked destination shown in the studio status bar. */
    val streamTargetLiveData: LiveData<String> =
        storageRepository.settingsFlow.map { it.displayTarget() }.asLiveData()

    init {
        viewModelScope.launch(defaultDispatcher) {
            rotationRepository.rotationFlow.collect {
                session.streamer.setTargetRotation(it)
            }
        }
    }

    /** Starts the live on the application scope. */
    fun startStream() {
        viewModelScope.launch {
            session.start(storageRepository.urlStringFlow.first())
        }
    }

    /** Stops the live; [StreamingService] observes the session and shuts down. */
    fun stopStream() {
        session.stop()
    }

    fun setMicMuted(muted: Boolean) {
        session.setMicMuted(muted)
    }

    fun setCameraMuted(muted: Boolean) {
        session.setCameraMuted(muted)
    }

    private fun canReconfigure(): Boolean =
        !session.isStreamingFlow.value && !session.isConnectingFlow.value

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun setAudioConfig() {
        if (!canReconfigure()) return
        val audioConfig = AudioConfig(
            mimeType = MediaFormat.MIMETYPE_AUDIO_AAC,
            sampleRate = 44100,
            channelConfig = AudioFormat.CHANNEL_IN_STEREO
        )
        viewModelScope.launch {
            session.streamer.setAudioConfig(audioConfig)
        }
    }

    fun setVideoConfig() {
        if (!canReconfigure()) return
        val videoConfig = VideoConfig(
            mimeType = MediaFormat.MIMETYPE_VIDEO_AVC,
            resolution = Size(1280, 720),
            fps = 25
        )
        viewModelScope.launch {
            session.streamer.setVideoConfig(videoConfig)
        }
    }

    fun setAudioSource() {
        if (!canReconfigure()) return
        viewModelScope.launch {
            session.streamer.setAudioSource(MicrophoneSourceFactory())
        }
    }

    @RequiresPermission(Manifest.permission.CAMERA)
    fun setCameraId(cameraId: String) {
        if (!canReconfigure()) return
        viewModelScope.launch {
            session.streamer.setCameraId(cameraId)
        }
    }

    suspend fun hasStreamTarget(): Boolean =
        storageRepository.urlStringFlow.first().isNotBlank()

    suspend fun needsLocalNetworkPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) return false
        val descriptor = storageRepository.urlStringFlow.first()
        val host = descriptor.toUri().host
        return host?.let { NetworkUtils.isLocalHost(it) } ?: false
    }
}
