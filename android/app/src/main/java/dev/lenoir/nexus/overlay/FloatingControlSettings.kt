package dev.lenoir.nexus.overlay

import android.content.Context
import android.content.SharedPreferences

/**
 * Shape of the floating live control.
 */
enum class FloatingControlShape {
    CIRCLE,
    ROUNDED,
    RECTANGLE,
    COMPACT
}

/**
 * Persisted floating-control preferences.
 */
data class FloatingControlSettings(
    val enabled: Boolean = true,
    val alpha: Float = 0.92f,
    val scale: Float = 1.0f,
    val shape: FloatingControlShape = FloatingControlShape.ROUNDED,
    val showMic: Boolean = true,
    val showDuration: Boolean = true,
    val showOpenApp: Boolean = true,
    val collapsed: Boolean = false,
    val x: Int = UNSET_POSITION,
    val y: Int = UNSET_POSITION
) {
    companion object {
        const val UNSET_POSITION = -1
        const val MIN_ALPHA = 0.3f
        const val MAX_ALPHA = 1.0f
        const val MIN_SCALE = 0.9f
        const val MAX_SCALE = 1.5f
    }
}

/**
 * Stores [FloatingControlSettings] outside the stream credentials preferences.
 */
class FloatingControlSettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): FloatingControlSettings = FloatingControlSettings(
        enabled = prefs.getBoolean(KEY_ENABLED, true),
        alpha = prefs.getFloat(KEY_ALPHA, 0.92f)
            .coerceIn(FloatingControlSettings.MIN_ALPHA, FloatingControlSettings.MAX_ALPHA),
        scale = prefs.getFloat(KEY_SCALE, 1.0f)
            .coerceIn(FloatingControlSettings.MIN_SCALE, FloatingControlSettings.MAX_SCALE),
        shape = runCatching {
            FloatingControlShape.valueOf(
                prefs.getString(KEY_SHAPE, FloatingControlShape.ROUNDED.name)
                    ?: FloatingControlShape.ROUNDED.name
            )
        }.getOrDefault(FloatingControlShape.ROUNDED),
        showMic = prefs.getBoolean(KEY_SHOW_MIC, true),
        showDuration = prefs.getBoolean(KEY_SHOW_DURATION, true),
        showOpenApp = prefs.getBoolean(KEY_SHOW_OPEN_APP, true),
        collapsed = prefs.getBoolean(KEY_COLLAPSED, false),
        x = prefs.getInt(KEY_X, FloatingControlSettings.UNSET_POSITION),
        y = prefs.getInt(KEY_Y, FloatingControlSettings.UNSET_POSITION)
    )

    fun save(settings: FloatingControlSettings) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putFloat(KEY_ALPHA, settings.alpha)
            .putFloat(KEY_SCALE, settings.scale)
            .putString(KEY_SHAPE, settings.shape.name)
            .putBoolean(KEY_SHOW_MIC, settings.showMic)
            .putBoolean(KEY_SHOW_DURATION, settings.showDuration)
            .putBoolean(KEY_SHOW_OPEN_APP, settings.showOpenApp)
            .putBoolean(KEY_COLLAPSED, settings.collapsed)
            .putInt(KEY_X, settings.x)
            .putInt(KEY_Y, settings.y)
            .apply()
    }

    fun update(transform: (FloatingControlSettings) -> FloatingControlSettings): FloatingControlSettings {
        val updated = transform(load())
        save(updated)
        return updated
    }

    fun savePosition(x: Int, y: Int) {
        prefs.edit().putInt(KEY_X, x).putInt(KEY_Y, y).apply()
    }

    fun saveCollapsed(collapsed: Boolean) {
        prefs.edit().putBoolean(KEY_COLLAPSED, collapsed).apply()
    }

    fun resetPosition() {
        prefs.edit()
            .putInt(KEY_X, FloatingControlSettings.UNSET_POSITION)
            .putInt(KEY_Y, FloatingControlSettings.UNSET_POSITION)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "veyra_floating_control"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_ALPHA = "alpha"
        private const val KEY_SCALE = "scale"
        private const val KEY_SHAPE = "shape"
        private const val KEY_SHOW_MIC = "show_mic"
        private const val KEY_SHOW_DURATION = "show_duration"
        private const val KEY_SHOW_OPEN_APP = "show_open_app"
        private const val KEY_COLLAPSED = "collapsed"
        private const val KEY_X = "x"
        private const val KEY_Y = "y"
    }
}
