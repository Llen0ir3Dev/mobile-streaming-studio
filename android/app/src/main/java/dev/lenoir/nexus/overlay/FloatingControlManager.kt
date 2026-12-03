package dev.lenoir.nexus.overlay

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import dev.lenoir.nexus.MainActivity
import dev.lenoir.nexus.stream.StreamSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Hosts [FloatingControlView] in a `WindowManager` overlay while a live is
 * running. It only observes the [StreamSession] and sends commands back; the
 * overlay never owns or interrupts the media pipeline.
 */
class FloatingControlManager(
    context: Context,
    private val session: StreamSession
) {
    private val appContext = context.applicationContext
    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val settingsRepository = FloatingControlSettingsRepository(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val density = appContext.resources.displayMetrics.density

    private var settings: FloatingControlSettings = settingsRepository.load()
    private var view: FloatingControlView? = null
    private var params: WindowManager.LayoutParams? = null
    private var attached = false
    private var observing = false

    fun start() {
        observeSession()
        refresh()
    }

    /**
     * Re-reads persisted settings and attaches/detaches or restyles the overlay.
     * Safe to call while live: no media operation is performed here.
     */
    fun refresh() {
        settings = settingsRepository.load()
        if (!settings.enabled || !Settings.canDrawOverlays(appContext)) {
            detach()
            return
        }
        if (!attached) {
            attach()
        } else {
            applyToView()
        }
    }

    fun destroy() {
        detach()
        scope.cancel()
    }

    private fun attach() {
        if (attached) return
        val overlayView = FloatingControlView(appContext, listener)
        overlayView.applySettings(settings)
        overlayView.setLive(session.isStreamingFlow.value)
        overlayView.setMicMuted(session.micMutedFlow.value)

        val layoutParams = createLayoutParams()
        params = layoutParams
        view = overlayView

        try {
            windowManager.addView(overlayView, layoutParams)
            attached = true
        } catch (throwable: Throwable) {
            // Some OEMs deny overlays even after the special permission is
            // granted. Streaming continues without the floating control.
            Log.w(TAG, "Unable to attach floating control", throwable)
            view = null
            params = null
            attached = false
        }
    }

    private fun detach() {
        val current = view ?: return
        try {
            windowManager.removeView(current)
        } catch (throwable: Throwable) {
            Log.w(TAG, "Unable to remove floating control", throwable)
        }
        view = null
        params = null
        attached = false
    }

    private fun createLayoutParams(): WindowManager.LayoutParams {
        val (width, height) = sizeFor(settings)
        val screenWidth = appContext.resources.displayMetrics.widthPixels
        val screenHeight = appContext.resources.displayMetrics.heightPixels

        val defaultX = (screenWidth - width - dp(24)).coerceAtLeast(0)
        val defaultY = dp(72)
        val x = if (settings.x == FloatingControlSettings.UNSET_POSITION) defaultX else settings.x
        val y = if (settings.y == FloatingControlSettings.UNSET_POSITION) defaultY else settings.y

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        return WindowManager.LayoutParams(
            width,
            height,
            type,
            // Keep the window focusable so TalkBack/keyboard users can reach
            // Stop, while outside touches still go to the app underneath.
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x.coerceIn(0, max(0, screenWidth - width))
            this.y = y.coerceIn(0, max(0, screenHeight - height))
        }
    }

    private fun applyToView() {
        val current = view ?: return
        current.applySettings(settings)
        current.setLive(session.isStreamingFlow.value)
        current.setMicMuted(session.micMutedFlow.value)
        updateWindowSize()
    }

    private fun updateWindowSize() {
        val layoutParams = params ?: return
        val current = view ?: return
        val (width, height) = sizeFor(settings)
        if (layoutParams.width == width && layoutParams.height == height) return
        layoutParams.width = width
        layoutParams.height = height
        clampPosition(layoutParams)
        runCatching { windowManager.updateViewLayout(current, layoutParams) }
            .onFailure { Log.w(TAG, "Unable to resize floating control", it) }
    }

    private fun sizeFor(settings: FloatingControlSettings): Pair<Int, Int> {
        if (settings.collapsed) return dp(56) to dp(56)
        val scale = settings.scale
        return when (settings.shape) {
            FloatingControlShape.CIRCLE -> dp((208 * scale).roundToInt()) to dp((208 * scale).roundToInt())
            FloatingControlShape.COMPACT -> dp((300 * scale).roundToInt()) to dp((72 * scale).roundToInt())
            FloatingControlShape.RECTANGLE,
            FloatingControlShape.ROUNDED -> dp((240 * scale).roundToInt()) to dp((140 * scale).roundToInt())
        }
    }

    private fun observeSession() {
        if (observing) return
        observing = true

        scope.launch {
            session.isStreamingFlow.collect { live ->
                view?.setLive(live)
            }
        }
        scope.launch {
            session.isConnectingFlow.collect { connecting ->
                if (connecting) {
                    view?.setConnecting(true)
                } else if (session.lastErrorFlow.value == null) {
                    view?.setLive(session.isStreamingFlow.value)
                }
            }
        }
        scope.launch {
            session.lastErrorFlow.filterNotNull().collect {
                view?.setError()
            }
        }
        scope.launch {
            session.micMutedFlow.collect { muted ->
                view?.setMicMuted(muted)
            }
        }
        scope.launch {
            while (isActive) {
                view?.setDuration(formatDuration(session.elapsedMillis()))
                delay(1_000)
            }
        }
    }

    private val listener = object : FloatingControlView.Listener {
        override fun onMoveBy(dx: Int, dy: Int) {
            val layoutParams = params ?: return
            val current = view ?: return
            layoutParams.x += dx
            layoutParams.y += dy
            clampPosition(layoutParams)
            runCatching { windowManager.updateViewLayout(current, layoutParams) }
                .onFailure { Log.w(TAG, "Unable to move floating control", it) }
        }

        override fun onMoveFinished() {
            val layoutParams = params ?: return
            settingsRepository.savePosition(layoutParams.x, layoutParams.y)
        }

        override fun onResizeBy(dw: Int, dh: Int) {
            val layoutParams = params ?: return
            if (settings.collapsed) return
            val delta = max(dw, dh)
            if (delta == 0) return

            val baseWidth = sizeFor(settings.copy(scale = 1f)).first
            if (baseWidth <= 0) return
            val targetWidth = layoutParams.width + delta
            val newScale = (targetWidth.toFloat() / baseWidth)
                .coerceIn(FloatingControlSettings.MIN_SCALE, FloatingControlSettings.MAX_SCALE)

            settings = settings.copy(scale = newScale)
            settingsRepository.save(settings)
            updateWindowSize()
        }

        override fun onResizeFinished() = Unit

        override fun onExpand() {
            settings = settings.copy(collapsed = false)
            settingsRepository.saveCollapsed(false)
            settingsRepository.save(settings)
            view?.setCollapsed(false)
            updateWindowSize()
            applyToView()
        }

        override fun onCollapse() {
            settings = settings.copy(collapsed = true)
            settingsRepository.saveCollapsed(true)
            settingsRepository.save(settings)
            view?.setCollapsed(true)
            updateWindowSize()
            applyToView()
        }

        override fun onStopLive() {
            session.stop()
        }

        override fun onToggleMic() {
            session.toggleMicMuted()
        }

        override fun onOpenApp() {
            val intent = Intent(appContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { appContext.startActivity(intent) }
                .onFailure { Log.w(TAG, "Unable to open VEYRA Studio", it) }
        }
    }

    private fun clampPosition(layoutParams: WindowManager.LayoutParams) {
        val screenWidth = appContext.resources.displayMetrics.widthPixels
        val screenHeight = appContext.resources.displayMetrics.heightPixels
        layoutParams.x = layoutParams.x.coerceIn(0, max(0, screenWidth - layoutParams.width))
        layoutParams.y = layoutParams.y.coerceIn(0, max(0, screenHeight - layoutParams.height))
    }

    private fun formatDuration(millis: Long): String {
        val totalSeconds = millis / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()

    companion object {
        private const val TAG = "FloatingControl"
    }
}
