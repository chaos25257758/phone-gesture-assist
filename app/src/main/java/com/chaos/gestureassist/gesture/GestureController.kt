package com.chaos.gestureassist.gesture

import com.chaos.gestureassist.service.GestureAccessibilityService
import com.chaos.gestureassist.service.SwipeDirection

class GestureController {
    fun onGestureDetected(event: GestureEvent) {
        if (!GestureAccessibilityService.isRunning()) return

        when (event) {
            GestureEvent.QuickWave -> {
                GestureAccessibilityService.dispatchSwipe(SwipeDirection.UP)
            }
            GestureEvent.HoverAndLeave -> {
                GestureAccessibilityService.dispatchSwipe(SwipeDirection.DOWN)
            }
        }
    }
}
