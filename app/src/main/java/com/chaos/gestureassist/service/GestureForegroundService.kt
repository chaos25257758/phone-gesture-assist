package com.chaos.gestureassist.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.chaos.gestureassist.MainActivity
import com.chaos.gestureassist.gesture.GestureController
import com.chaos.gestureassist.gesture.GestureDetector
import com.chaos.gestureassist.sensor.ProximitySensorManager

class GestureForegroundService : Service() {

    private lateinit var gestureController: GestureController
    private lateinit var gestureDetector: GestureDetector
    private lateinit var sensorManager: ProximitySensorManager

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        gestureController = GestureController()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startDetection()
            ACTION_STOP -> {
                stopDetection()
                stopSelf()
            }
            null -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    private fun startDetection() {
        startForeground(NOTIFICATION_ID, buildNotification())

        gestureDetector = GestureDetector(
            onGestureDetected = { gestureController.onGestureDetected(it) }
        )
        sensorManager = ProximitySensorManager(this) { isNear ->
            gestureDetector.onSensorChanged(isNear)
        }

        if (!sensorManager.isAvailable()) {
            stopDetection()
            stopSelf()
            return
        }
        sensorManager.start()
    }

    private fun stopDetection() {
        if (::sensorManager.isInitialized) {
            sensorManager.stop()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "手势辅助",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "手势辅助前台服务通知" }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("手势辅助已开启")
        .setContentText("隔空手势监听中")
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .setOngoing(true)
        .build()

    companion object {
        const val ACTION_START = "com.chaos.gestureassist.action.START"
        const val ACTION_STOP = "com.chaos.gestureassist.action.STOP"
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "gesture_foreground"

        fun start(context: android.content.Context) {
            val intent = Intent(context, GestureForegroundService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun stop(context: android.content.Context) {
            val intent = Intent(context, GestureForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
