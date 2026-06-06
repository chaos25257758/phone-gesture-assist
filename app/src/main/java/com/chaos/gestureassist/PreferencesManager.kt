package com.chaos.gestureassist

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isServiceEnabled: Boolean
        get() = prefs.getBoolean(KEY_SERVICE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SERVICE_ENABLED, value).apply()

    var quickWaveMaxMs: Int
        get() = prefs.getInt(KEY_QUICK_WAVE_MAX_MS, DEFAULT_QUICK_WAVE_MAX_MS)
        set(value) = prefs.edit().putInt(KEY_QUICK_WAVE_MAX_MS, value).apply()

    var hoverMinMs: Int
        get() = prefs.getInt(KEY_HOVER_MIN_MS, DEFAULT_HOVER_MIN_MS)
        set(value) = prefs.edit().putInt(KEY_HOVER_MIN_MS, value).apply()

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATION_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, value).apply()

    var floatingHandPosition: String
        get() = prefs.getString(KEY_FLOATING_HAND_POSITION, POSITION_TOP_RIGHT) ?: POSITION_TOP_RIGHT
        set(value) = prefs.edit().putString(KEY_FLOATING_HAND_POSITION, value).apply()

    var disclaimerAccepted: Boolean
        get() = prefs.getBoolean(KEY_DISCLAIMER_ACCEPTED, false)
        set(value) = prefs.edit().putBoolean(KEY_DISCLAIMER_ACCEPTED, value).apply()

    companion object {
        private const val PREFS_NAME = "gesture_assist_prefs"

        private const val KEY_SERVICE_ENABLED = "service_enabled"
        private const val KEY_QUICK_WAVE_MAX_MS = "quick_wave_max_ms"
        private const val KEY_HOVER_MIN_MS = "hover_min_ms"
        private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        private const val KEY_FLOATING_HAND_POSITION = "floating_hand_position"
        private const val KEY_DISCLAIMER_ACCEPTED = "disclaimer_accepted"

        const val DEFAULT_QUICK_WAVE_MAX_MS = 600
        const val DEFAULT_HOVER_MIN_MS = 1500

        // Position keys (stored in prefs, NOT display strings)
        const val POSITION_TOP_LEFT = "top_left"
        const val POSITION_TOP_RIGHT = "top_right"
        const val POSITION_BOTTOM_LEFT = "bottom_left"
        const val POSITION_BOTTOM_RIGHT = "bottom_right"

        val POSITION_OPTIONS = listOf(
            POSITION_TOP_LEFT,
            POSITION_TOP_RIGHT,
            POSITION_BOTTOM_LEFT,
            POSITION_BOTTOM_RIGHT
        )

        val HOVER_OPTIONS_MS = listOf(800, 1500, 2500)

        fun positionToDisplayRes(positionKey: String): Int = when (positionKey) {
            POSITION_TOP_LEFT -> R.string.position_top_left
            POSITION_TOP_RIGHT -> R.string.position_top_right
            POSITION_BOTTOM_LEFT -> R.string.position_bottom_left
            POSITION_BOTTOM_RIGHT -> R.string.position_bottom_right
            else -> R.string.position_top_right
        }
    }
}
