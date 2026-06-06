package com.chaos.gestureassist.service

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import com.chaos.gestureassist.PreferencesManager
import com.chaos.gestureassist.R

class FloatingHandWindow(private val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var handView: TextView? = null
    private var isShowing = false

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (isShowing || !Settings.canDrawOverlays(context)) return

        val prefs = PreferencesManager(context)
        val position = prefs.floatingHandPosition

        handView = TextView(context).apply {
            text = "🤚" // 🤚
            textSize = 28f
            alpha = 0.35f
            setPadding(8, 4, 8, 4)

            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_DOWN) {
                    showCloseDialog()
                }
                true
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = when (position) {
                PreferencesManager.POSITION_TOP_LEFT -> Gravity.TOP or Gravity.START
                PreferencesManager.POSITION_BOTTOM_LEFT -> Gravity.BOTTOM or Gravity.START
                PreferencesManager.POSITION_BOTTOM_RIGHT -> Gravity.BOTTOM or Gravity.END
                else -> Gravity.TOP or Gravity.END
            }
            x = 16
            y = 16
        }

        windowManager.addView(handView, params)
        isShowing = true
    }

    fun setNear(isNear: Boolean) {
        handView?.post {
            handView?.alpha = if (isNear) 1.0f else 0.35f
        }
    }

    fun hide() {
        handView?.let {
            windowManager.removeView(it)
        }
        handView = null
        isShowing = false
    }

    private fun showCloseDialog() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            WindowManager.LayoutParams.TYPE_PHONE

        val windowCtx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.createWindowContext(type, null)
        } else {
            @Suppress("DEPRECATION")
            context.createWindowContext(type, null)
        }

        if (windowCtx == null) return

        AlertDialog.Builder(windowCtx)
            .setTitle(R.string.floating_close_title)
            .setMessage(R.string.floating_close_message)
            .setPositiveButton(R.string.confirm) { _, _ ->
                GestureForegroundService.stop(context)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
