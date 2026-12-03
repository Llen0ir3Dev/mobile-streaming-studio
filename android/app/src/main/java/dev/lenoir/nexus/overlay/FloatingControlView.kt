package dev.lenoir.nexus.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import dev.lenoir.nexus.R
import dev.lenoir.nexus.overlay.FloatingControlShape.CIRCLE
import dev.lenoir.nexus.overlay.FloatingControlShape.COMPACT
import dev.lenoir.nexus.overlay.FloatingControlShape.RECTANGLE
import dev.lenoir.nexus.overlay.FloatingControlShape.ROUNDED
import kotlin.math.roundToInt

/**
 * The floating live control surface.
 *
 * This view only renders state and reports gestures. It never starts or stops
 * the media pipeline directly; the service/manager does that, so moving or
 * resizing the overlay cannot interrupt the stream.
 */
@SuppressLint("ViewConstructor")
class FloatingControlView(
    context: Context,
    private val listener: Listener
) : FrameLayout(context) {

    interface Listener {
        fun onMoveBy(dx: Int, dy: Int)
        fun onMoveFinished()
        fun onResizeBy(dw: Int, dh: Int)
        fun onResizeFinished()
        fun onExpand()
        fun onCollapse()
        fun onStopLive()
        fun onToggleMic()
        fun onOpenApp()
    }

    private val density = resources.displayMetrics.density
    private val surfaceColor = ContextCompat.getColor(context, R.color.veyra_surface)
    private val accentColor = ContextCompat.getColor(context, R.color.veyra_accent)
    private val liveColor = ContextCompat.getColor(context, R.color.veyra_live)
    private val warningColor = Color.parseColor("#FFB020")
    private val whiteColor = ContextCompat.getColor(context, R.color.white)
    private val mutedColor = ContextCompat.getColor(context, R.color.veyra_muted)
    private val primaryDarkColor = ContextCompat.getColor(context, R.color.veyra_primary_dark)

    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
    }

    private val headerRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(36)
    }

    private val statusDot = View(context)
    private val statusText = TextView(context).apply {
        textSize = 11f
        setTextColor(whiteColor)
        letterSpacing = 0.1f
        gravity = Gravity.CENTER_VERTICAL
        text = "LIVE"
    }

    private val collapseButton = makeSquareButton("⌄", "Collapse floating control")
    private val controlsRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private val durationText = TextView(context).apply {
        textSize = 12f
        setTextColor(whiteColor)
        gravity = Gravity.CENTER_VERTICAL
        maxLines = 1
        text = "00:00"
    }

    private val micButton = makeActionButton("MIC", "Mute microphone")
    private val stopButton = makeActionButton("STOP", "Stop live").apply {
        background = roundedBackground(dp(12).toFloat(), liveColor)
    }
    private val openButton = makeActionButton("APP", "Open VEYRA Studio")
    private val compactCollapseButton = makeSquareButton("⌄", "Collapse floating control")

    private val bubbleView = TextView(context).apply {
        gravity = Gravity.CENTER
        textSize = 10f
        setTextColor(whiteColor)
        letterSpacing = 0.06f
        text = "LIVE"
        background = ovalBackground()
    }

    private val resizeHandle = View(context).apply {
        // 48dp hit target with a 12dp drawn grip inside it.
        background = InsetDrawable(
            roundedBackground(dp(4).toFloat(), accentColor),
            dp(18)
        )
        contentDescription = "Resize floating control"
        isClickable = true
        isFocusable = true
    }

    private var collapsed = false
    private var currentAlpha = 1f
    private var compact = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    init {
        // Bubble is the collapsed representation.
        addView(bubbleView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // Header: live dot + state + collapse.
        headerRow.addView(statusDot, LinearLayout.LayoutParams(dp(8), dp(8)).apply {
            marginEnd = dp(6)
        })
        headerRow.addView(statusText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        headerRow.addView(collapseButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        panel.addView(headerRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Controls: duration + real mic mute + stop + open app.
        controlsRow.addView(durationText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        controlsRow.addView(micButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        controlsRow.addView(stopButton, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(4) })
        controlsRow.addView(openButton, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(4) })
        controlsRow.addView(compactCollapseButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        panel.addView(controlsRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val spacer = View(context)
        panel.addView(spacer, LinearLayout.LayoutParams(1, 0, 1f))

        addView(panel, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(resizeHandle, LayoutParams(dp(48), dp(48), Gravity.END or Gravity.BOTTOM))

        headerRow.setOnTouchListener(dragTouchListener())
        durationText.setOnTouchListener(dragTouchListener())
        bubbleView.setOnTouchListener(dragTouchListener(isBubble = true))
        resizeHandle.setOnTouchListener(resizeTouchListener())

        collapseButton.setOnClickListener { listener.onCollapse() }
        compactCollapseButton.setOnClickListener { listener.onCollapse() }
        micButton.setOnClickListener { listener.onToggleMic() }
        stopButton.setOnClickListener { listener.onStopLive() }
        openButton.setOnClickListener { listener.onOpenApp() }
    }

    fun applySettings(settings: FloatingControlSettings) {
        // Keep text and controls fully opaque; only the surfaces inherit the
        // user-selected transparency.
        alpha = 1f
        currentAlpha = settings.alpha
        collapsed = settings.collapsed
        compact = settings.shape == COMPACT

        bubbleView.visibility = if (collapsed) VISIBLE else GONE
        panel.visibility = if (collapsed) GONE else VISIBLE
        headerRow.visibility = if (compact) GONE else VISIBLE
        controlsRow.visibility = VISIBLE
        compactCollapseButton.visibility = if (compact) VISIBLE else GONE
        resizeHandle.visibility = if (collapsed || compact) GONE else VISIBLE
        durationText.visibility = if (settings.showDuration) VISIBLE else GONE
        micButton.visibility = if (settings.showMic) VISIBLE else GONE
        openButton.visibility = if (settings.showOpenApp) VISIBLE else GONE

        panel.background = panelBackground(settings.shape)
        bubbleView.background = ovalBackground()
    }

    fun setCollapsed(collapsed: Boolean) {
        this.collapsed = collapsed
        bubbleView.visibility = if (collapsed) VISIBLE else GONE
        panel.visibility = if (collapsed) GONE else VISIBLE
        resizeHandle.visibility = if (collapsed) GONE else VISIBLE
    }

    fun setLive(live: Boolean) {
        statusText.text = if (live) "LIVE" else "READY"
        statusText.setTextColor(if (live) liveColor else mutedColor)
        tintDot(if (live) liveColor else mutedColor)
        bubbleView.text = if (live) "LIVE" else "READY"
        bubbleView.setTextColor(if (live) whiteColor else mutedColor)
        // Stop remains available while connecting, so a failed link can be
        // cancelled from the overlay.
        stopButton.isEnabled = true
    }

    fun setConnecting(connecting: Boolean) {
        if (connecting) {
            statusText.text = "CONNECTING"
            statusText.setTextColor(warningColor)
            tintDot(warningColor)
            bubbleView.text = "LINK"
        }
    }

    fun setError() {
        statusText.text = "ERROR"
        statusText.setTextColor(liveColor)
        tintDot(liveColor)
        bubbleView.text = "ERR"
        bubbleView.setTextColor(liveColor)
    }

    fun setMicMuted(muted: Boolean) {
        micButton.text = if (muted) "MIC\nOFF" else "MIC\nON"
        micButton.background = roundedBackground(
            dp(12).toFloat(),
            if (muted) liveColor else primaryDarkColor
        )
        micButton.contentDescription = if (muted) "Unmute microphone" else "Mute microphone"
    }

    fun setDuration(text: String) {
        durationText.text = text
    }

    fun setResizeEnabled(enabled: Boolean) {
        resizeHandle.visibility = if (enabled) VISIBLE else GONE
    }

    private fun tintDot(color: Int) {
        statusDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
    }

    private fun panelBackground(shape: FloatingControlShape): GradientDrawable =
        GradientDrawable().apply {
            setColor(withAlpha(surfaceColor))
            if (shape == CIRCLE) {
                this.shape = GradientDrawable.OVAL
            } else {
                cornerRadius = when (shape) {
                    ROUNDED -> dp(20).toFloat()
                    RECTANGLE -> dp(4).toFloat()
                    COMPACT -> dp(28).toFloat()
                    CIRCLE -> 0f
                }
            }
            setStroke(dp(1), withAlpha(if (collapsed) liveColor else accentColor))
        }

    private fun ovalBackground(): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(withAlpha(surfaceColor))
        setStroke(dp(2), liveColor)
    }

    private fun withAlpha(color: Int): Int = Color.argb(
        (Color.alpha(color) * currentAlpha).roundToInt(),
        Color.red(color),
        Color.green(color),
        Color.blue(color)
    )

    private fun roundedBackground(radius: Float, color: Int): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = radius
            setColor(color)
        }

    private fun makeActionButton(label: String, description: String): TextView =
        TextView(context).apply {
            text = label
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(whiteColor)
            isClickable = true
            isFocusable = true
            contentDescription = description
            background = roundedBackground(dp(12).toFloat(), ContextCompat.getColor(context, R.color.veyra_primary_dark))
        }

    private fun makeSquareButton(label: String, description: String): TextView =
        TextView(context).apply {
            text = label
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(whiteColor)
            isClickable = true
            isFocusable = true
            contentDescription = description
        }

    private fun dragTouchListener(isBubble: Boolean = false): OnTouchListener =
        object : OnTouchListener {
            private var lastRawX = 0f
            private var lastRawY = 0f
            private var downRawX = 0f
            private var downRawY = 0f
            private var moved = false

            override fun onTouch(view: View, event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastRawX = event.rawX
                        lastRawY = event.rawY
                        downRawX = event.rawX
                        downRawY = event.rawY
                        moved = false
                        view.isPressed = true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - lastRawX
                        val dy = event.rawY - lastRawY
                        if (!moved &&
                            (kotlin.math.abs(event.rawX - downRawX) > touchSlop ||
                                kotlin.math.abs(event.rawY - downRawY) > touchSlop)
                        ) {
                            moved = true
                        }
                        if (moved && (dx != 0f || dy != 0f)) {
                            listener.onMoveBy(dx.roundToInt(), dy.roundToInt())
                            lastRawX = event.rawX
                            lastRawY = event.rawY
                        }
                    }

                    MotionEvent.ACTION_UP -> {
                        view.isPressed = false
                        if (moved) {
                            listener.onMoveFinished()
                        } else if (isBubble) {
                            listener.onExpand()
                        }
                    }

                    MotionEvent.ACTION_CANCEL -> {
                        view.isPressed = false
                        if (moved) listener.onMoveFinished()
                    }
                }
                return true
            }
        }

    private fun resizeTouchListener(): OnTouchListener =
        object : OnTouchListener {
            private var lastRawX = 0f
            private var lastRawY = 0f

            override fun onTouch(view: View, event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastRawX = event.rawX
                        lastRawY = event.rawY
                        view.isPressed = true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dw = (event.rawX - lastRawX).roundToInt()
                        val dh = (event.rawY - lastRawY).roundToInt()
                        if (dw != 0 || dh != 0) {
                            listener.onResizeBy(dw, dh)
                            lastRawX = event.rawX
                            lastRawY = event.rawY
                        }
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        view.isPressed = false
                        listener.onResizeFinished()
                    }
                }
                return true
            }
        }

    private fun dp(value: Int): Int = (value * density).roundToInt()
}
