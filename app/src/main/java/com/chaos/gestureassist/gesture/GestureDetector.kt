package com.chaos.gestureassist.gesture

import android.os.SystemClock

class GestureDetector(
    private val quickWaveMaxMs: Int = 600,
    private val hoverMinMs: Int = 2000,
    private val onGestureDetected: (GestureEvent) -> Unit
) {
    private var state = State.IDLE
    private var nearStartTime = 0L
    private var isHoverPath = false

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
                        }
                        nearDuration >= hoverMinMs -> {
                            isHoverPath = true
                            state = State.WAIT_RETURN
                        }
                        else -> {
                            state = State.IDLE
                        }
                    }
                }
            }

            State.WAIT_RETURN -> {
                if (isNear) {
                    if (isHoverPath) {
                        onGestureDetected(GestureEvent.HoverAndLeave)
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
        state = State.IDLE
        isHoverPath = false
        nearStartTime = 0L
    }

    private enum class State { IDLE, NEAR, WAIT_RETURN }
}
