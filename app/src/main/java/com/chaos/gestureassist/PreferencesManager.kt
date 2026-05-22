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
        get() = prefs.getString(KEY_FLOATING_HAND_POSITION, "右上") ?: "右上"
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
        const val DEFAULT_HOVER_MIN_MS = 2000

        val HOVER_OPTIONS_MS = listOf(1000, 2000, 3000)
        val POSITION_OPTIONS = listOf("左上", "右上", "左下", "右下")
    }
}
