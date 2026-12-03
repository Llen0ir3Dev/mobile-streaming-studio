package dev.lenoir.nexus.stream

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.lenoir.nexus.MainActivity
import dev.lenoir.nexus.R
import dev.lenoir.nexus.VeyraApplication
import dev.lenoir.nexus.overlay.FloatingControlManager
import dev.lenoir.nexus.overlay.FloatingControlSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the live session alive when the studio is
 * backgrounded, the screen is locked or the user switches apps.
 *
 * StreamPack's upstream `StreamerService` hardcodes the `mediaProjection`
 * foreground-service type, which is wrong for camera captures. VEYRA therefore
 * uses this dedicated service with `camera|microphone` and hosts the floating
 * control in the same process.
 */
class StreamingService : Service() {

    private val session: StreamSession by lazy {
        (application as VeyraApplication).streamSession
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settingsRepository by lazy { FloatingControlSettingsRepository(this) }

    private var overlayManager: FloatingControlManager? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wasStreaming = false
    private var sawConnecting = false
    private var stopping = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForegroundCompat()
        observeSession()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> session.stop()
            ACTION_TOGGLE_MIC -> {
                session.toggleMicMuted()
                updateNotification()
            }

            ACTION_REFRESH_OVERLAY -> refreshOverlay()
        }
        startForegroundCompat()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping the studio away must not stop the live.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopping = true
        scope.cancel()
        overlayManager?.destroy()
        overlayManager = null
        releaseWakeLock()
        stopForegroundCompat()
        super.onDestroy()
    }

    private fun observeSession() {
        scope.launch {
            session.isConnectingFlow.collect { connecting ->
                if (connecting) {
                    sawConnecting = true
                    updateNotification()
                } else if (!session.isStreamingFlow.value && (sawConnecting || wasStreaming)) {
                    stopSelfSafely()
                }
            }
        }

        scope.launch {
            session.isStreamingFlow.collect { live ->
                if (stopping) return@collect
                updateNotification()
                if (live) {
                    wasStreaming = true
                    acquireWakeLock()
                    showOverlayIfEnabled()
                } else {
                    releaseWakeLock()
                    removeOverlay()
                    if (wasStreaming) stopSelfSafely()
                }
            }
        }

        scope.launch {
            session.lastErrorFlow.filterNotNull().collect {
                if (!session.isStreamingFlow.value) {
                    updateNotification()
                    stopSelfSafely()
                }
            }
        }

        scope.launch {
            session.micMutedFlow.collect {
                if (!stopping) updateNotification()
            }
        }
    }

    private fun showOverlayIfEnabled() {
        val settings = settingsRepository.load()
        if (!settings.enabled) return
        if (!Settings.canDrawOverlays(this)) {
            Log.i(TAG, "Floating control disabled: overlay permission not granted")
            return
        }
        val manager = overlayManager ?: FloatingControlManager(this, session).also {
            overlayManager = it
        }
        manager.start()
    }

    private fun refreshOverlay() {
        val settings = settingsRepository.load()
        if (!settings.enabled) {
            overlayManager?.destroy()
            overlayManager = null
            return
        }
        if (session.isStreamingFlow.value) {
            showOverlayIfEnabled()
            overlayManager?.refresh()
        }
    }

    private fun removeOverlay() {
        overlayManager?.destroy()
        overlayManager = null
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Veyra:StreamingService")
            .apply {
                setReferenceCounted(false)
                acquire()
            }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun startForegroundCompat() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            type
        )
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun stopSelfSafely() {
        if (stopping) return
        stopping = true
        releaseWakeLock()
        removeOverlay()
        stopForegroundCompat()
        stopSelf()
    }

    private fun updateNotification() {
        if (stopping) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            // The foreground service is still valid; only the drawer entry is
            // hidden until the user grants notifications.
            return
        }
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification())
        }.onFailure { Log.w(TAG, "Unable to update notification", it) }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, StreamingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val micIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, StreamingService::class.java).setAction(ACTION_TOGGLE_MIC),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val micLabel = if (session.micMutedFlow.value) {
            getString(R.string.notification_unmute_microphone)
        } else {
            getString(R.string.notification_mute_microphone)
        }
        val state = when {
            session.isStreamingFlow.value -> getString(R.string.notification_live_text)
            session.isConnectingFlow.value -> getString(R.string.notification_connecting_text)
            else -> getString(R.string.notification_idle_text)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle(getString(R.string.notification_live_title))
            .setContentText(state)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, micLabel, micIntent)
            .addAction(0, getString(R.string.notification_stop_live), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "StreamingService"
        private const val CHANNEL_ID = "veyra_live"
        private const val NOTIFICATION_ID = 0x5645 // "VE"

        private const val ACTION_STOP = "dev.lenoir.nexus.action.STOP_LIVE"
        private const val ACTION_TOGGLE_MIC = "dev.lenoir.nexus.action.TOGGLE_MIC"
        private const val ACTION_REFRESH_OVERLAY = "dev.lenoir.nexus.action.REFRESH_OVERLAY"

        /** Starts (or reuses) the foreground service before GO LIVE. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, StreamingService::class.java)
            )
        }

        /**
         * Applies floating-control settings to a running live. Does nothing when
         * no live is active, so the settings screen cannot spawn a stray service.
         */
        fun requestOverlayRefresh(context: Context) {
            val app = context.applicationContext as? VeyraApplication ?: return
            if (!app.streamSession.isStreamingFlow.value) return
            runCatching {
                context.startService(
                    Intent(context, StreamingService::class.java)
                        .setAction(ACTION_REFRESH_OVERLAY)
                )
            }
        }
    }
}
