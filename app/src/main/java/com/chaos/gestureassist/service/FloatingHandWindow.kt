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
            text = "🤚"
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
                "左上" -> Gravity.TOP or Gravity.START
                "左下" -> Gravity.BOTTOM or Gravity.START
                "右下" -> Gravity.BOTTOM or Gravity.END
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
        val windowCtx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.createWindowContext(
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null
            )
        } else {
            @Suppress("DEPRECATION")
            context.createWindowContext(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else
                    WindowManager.LayoutParams.TYPE_PHONE,
                null
            )
        }

        AlertDialog.Builder(windowCtx ?: context)
            .setTitle("关闭手势辅助？")
            .setMessage("点击确定将停止手势辅助服务")
            .setPositiveButton("确定") { _, _ ->
                GestureForegroundService.stop(context)
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
