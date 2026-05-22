package com.chaos.gestureassist.gesture

import com.chaos.gestureassist.service.GestureAccessibilityService
import com.chaos.gestureassist.service.SwipeDirection

class GestureController {
    fun onGestureDetected(event: GestureEvent) {
        if (!GestureAccessibilityService.isRunning()) {
            android.util.Log.w(TAG, "手势已检测但辅助功能未运行，丢弃: $event")
            return
        }

        val direction = when (event) {
            GestureEvent.QuickWave -> SwipeDirection.UP
            GestureEvent.HoverAndLeave -> SwipeDirection.DOWN
        }
        val ok = GestureAccessibilityService.dispatchSwipe(direction)
        if (!ok) {
            android.util.Log.w(TAG, "dispatchGesture 失败: $event → $direction")
        }
    }

    companion object {
        private const val TAG = "GestureController"
    }
}
