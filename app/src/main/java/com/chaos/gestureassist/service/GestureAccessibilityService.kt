package com.chaos.gestureassist.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Path
import android.accessibilityservice.GestureDescription
import android.view.accessibility.AccessibilityEvent

class GestureAccessibilityService : AccessibilityService() {

    companion object {
        var instance: GestureAccessibilityService? = null
            private set

        fun isRunning(): Boolean = instance != null

        fun dispatchSwipe(direction: SwipeDirection): Boolean {
            return instance?.performSwipe(direction) ?: false
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    private fun performSwipe(direction: SwipeDirection): Boolean {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()

        val path = Path().apply {
            when (direction) {
                SwipeDirection.UP -> {
                    moveTo(w * 0.5f, h * 0.7f)
                    lineTo(w * 0.5f, h * 0.3f)
                }
                SwipeDirection.DOWN -> {
                    moveTo(w * 0.5f, h * 0.3f)
                    lineTo(w * 0.5f, h * 0.7f)
                }
            }
        }

        val stroke = GestureDescription.StrokeDescription(path, 0, 200)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()

        return dispatchGesture(gesture, null, null)
    }
}

enum class SwipeDirection { UP, DOWN }
