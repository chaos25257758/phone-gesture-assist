package com.chaos.gestureassist.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.chaos.gestureassist.MainActivity
import com.chaos.gestureassist.PreferencesManager
import com.chaos.gestureassist.R
import com.chaos.gestureassist.gesture.GestureController
import com.chaos.gestureassist.gesture.GestureDetector
import com.chaos.gestureassist.sensor.ProximitySensorManager

class GestureForegroundService : Service() {

    private lateinit var gestureController: GestureController
    private lateinit var gestureDetector: GestureDetector
    private lateinit var sensorManager: ProximitySensorManager
    private var floatingWindow: FloatingHandWindow? = null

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

        val prefs = PreferencesManager(this)
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as? Vibrator
        }

        gestureDetector = GestureDetector(
            quickWaveMaxMs = prefs.quickWaveMaxMs,
            hoverMinMs = prefs.hoverMinMs,
            onGestureDetected = { gestureController.onGestureDetected(it) },
            onDeadZone = {
                if (prefs.vibrationEnabled && vibrator?.hasVibrator() == true) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createOneShot(
                            50, VibrationEffect.DEFAULT_AMPLITUDE
                        ))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(50)
                    }
                }
            }
        ).also { detectorInstance = it }
        sensorManager = ProximitySensorManager(this) { isNear ->
            floatingWindow?.setNear(isNear)
            gestureDetector.onSensorChanged(isNear)
        }

        if (!sensorManager.isAvailable()) {
            stopDetection()
            stopSelf()
            return
        }
        sensorManager.start()

        floatingWindow = FloatingHandWindow(this).also { it.show() }
        isRunning = true
    }

    private fun stopDetection() {
        if (::sensorManager.isInitialized) {
            sensorManager.stop()
        }
        floatingWindow?.hide()
        floatingWindow = null
        isRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = getString(R.string.notification_channel_desc) }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(getString(R.string.notification_title))
        .setContentText(getString(R.string.notification_content))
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
        @Volatile var isRunning: Boolean = false
            private set
        private var detectorInstance: GestureDetector? = null
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "gesture_foreground"

        fun updateConfig(quickWaveMaxMs: Int, hoverMinMs: Int) {
            detectorInstance?.updateConfig(quickWaveMaxMs, hoverMinMs)
        }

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
