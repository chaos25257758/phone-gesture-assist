package com.chaos.gestureassist.gesture

import android.os.Handler
import android.os.Looper
import android.os.SystemClock

class GestureDetector(
    private val quickWaveMaxMs: Int = 600,
    private val hoverMinMs: Int = 2000,
    private val onGestureDetected: (GestureEvent) -> Unit
) {
    private var state = State.IDLE
    private var nearStartTime = 0L
    private var isHoverPath = false
    private val handler = Handler(Looper.getMainLooper())
    private val timeoutRunnable = Runnable { reset() }

    fun onSensorChanged(isNear: Boolean) {
        val now = SystemClock.elapsedRealtime()

        when (state) {
            State.IDLE -> {
                if (isNear) {
                    nearStartTime = now
                    state = State.NEAR
                }
            }

            State.NEAR -> {
                if (!isNear) {
                    val nearDuration = now - nearStartTime
                    when {
                        nearDuration < quickWaveMaxMs -> {
                            isHoverPath = false
                            state = State.WAIT_RETURN
                            handler.postDelayed(timeoutRunnable, TIMEOUT_MS)
                        }
                        nearDuration >= hoverMinMs -> {
                            isHoverPath = true
                            state = State.WAIT_RETURN
                            handler.postDelayed(timeoutRunnable, TIMEOUT_MS)
                        }
                        else -> {
                            state = State.IDLE
                        }
                    }
                }
            }

            State.WAIT_RETURN -> {
                if (isNear) {
                    handler.removeCallbacks(timeoutRunnable)
                    if (isHoverPath) {
                        val totalTime = now - nearStartTime
                        if (totalTime < hoverMinMs + MAX_RETURN_MS) {
                            onGestureDetected(GestureEvent.HoverAndLeave)
                        }
                    } else {
                        val totalTime = now - nearStartTime
                        if (totalTime < quickWaveMaxMs) {
                            onGestureDetected(GestureEvent.QuickWave)
                        }
                    }
                    state = State.IDLE
                }
            }
        }
    }

    fun reset() {
        handler.removeCallbacks(timeoutRunnable)
        state = State.IDLE
        isHoverPath = false
        nearStartTime = 0L
    }

    private enum class State { IDLE, NEAR, WAIT_RETURN }

    companion object {
        private const val TIMEOUT_MS = 1000L
        private const val MAX_RETURN_MS = 2000L
    }
}
