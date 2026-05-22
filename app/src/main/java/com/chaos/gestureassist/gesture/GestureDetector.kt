package com.chaos.gestureassist.gesture

import android.os.SystemClock
import android.util.Log

class GestureDetector(
    private var quickWaveMaxMs: Int = 600,
    private var hoverMinMs: Int = 1500,
    private val onGestureDetected: (GestureEvent) -> Unit,
    private val onDeadZone: (() -> Unit)? = null
) {
    private var nearStartTime = 0L
    private var isNear = false

    fun onSensorChanged(near: Boolean) {
        val now = SystemClock.elapsedRealtime()

        if (near && !isNear) {
            // 远→近：开始计时
            nearStartTime = now
            isNear = true
            Log.d(TAG, "near start")
        } else if (!near && isNear) {
            // 近→远：检查时长，触发手势
            val duration = now - nearStartTime
            isNear = false
            Log.d(TAG, "near end, duration=${duration}ms")

            when {
                duration < quickWaveMaxMs -> {
                    Log.i(TAG, ">>> 触发 QuickWave")
                    onGestureDetected(GestureEvent.QuickWave)
                }
                duration >= hoverMinMs -> {
                    Log.i(TAG, ">>> 触发 HoverAndLeave")
                    onGestureDetected(GestureEvent.HoverAndLeave)
                }
                else -> {
                    Log.d(TAG, "dead zone, ignored")
                    onDeadZone?.invoke()
                }
            }
        }
    }

    fun updateConfig(quickWaveMaxMs: Int, hoverMinMs: Int) {
        this.quickWaveMaxMs = quickWaveMaxMs
        this.hoverMinMs = hoverMinMs
        Log.d(TAG, "config updated: quickWaveMaxMs=$quickWaveMaxMs, hoverMinMs=$hoverMinMs")
    }

    fun reset() {
        isNear = false
        nearStartTime = 0L
    }

    companion object {
        private const val TAG = "GestureDetector"
    }
}
