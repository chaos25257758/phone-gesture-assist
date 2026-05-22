package com.chaos.gestureassist.service

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.chaos.gestureassist.PreferencesManager

class GestureTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val prefs = PreferencesManager(this)

        if (GestureForegroundService.isRunning) {
            GestureForegroundService.stop(this)
            prefs.isServiceEnabled = false
        } else {
            if (!isAccessibilityServiceEnabled()) {
                qsTile.state = Tile.STATE_INACTIVE
                qsTile.updateTile()
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivityAndCollapse(intent)
                return
            }
            prefs.isServiceEnabled = true
            GestureForegroundService.start(this)
        }
        updateTileState()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        updateTileState()
    }

    private fun updateTileState() {
        qsTile.state = if (GestureForegroundService.isRunning)
            Tile.STATE_ACTIVE
        else
            Tile.STATE_INACTIVE
        qsTile.updateTile()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(this, GestureAccessibilityService::class.java)
        val setting = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return setting.split(":").any { part ->
            ComponentName.unflattenFromString(part)?.equals(expected) == true
        }
    }
}
