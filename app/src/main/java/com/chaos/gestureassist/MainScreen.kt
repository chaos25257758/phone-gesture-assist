package com.chaos.gestureassist

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.chaos.gestureassist.service.GestureAccessibilityService
import com.chaos.gestureassist.service.GestureForegroundService

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }

    var serviceEnabled by remember { mutableStateOf(prefs.isServiceEnabled) }
    var quickWaveMaxMs by remember { mutableStateOf(prefs.quickWaveMaxMs.toFloat()) }
    var hoverMinMs by remember { mutableStateOf(prefs.hoverMinMs) }
    var vibrationEnabled by remember { mutableStateOf(prefs.vibrationEnabled) }
    var floatingPosition by remember { mutableStateOf(prefs.floatingHandPosition) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showDisclaimerDialog by remember { mutableStateOf(!prefs.disclaimerAccepted) }

    if (showDisclaimerDialog) {
        AlertDialog(
            onDismissRequest = { showDisclaimerDialog = false },
            title = { Text(stringResource(R.string.disclaimer_title)) },
            text = { Text(stringResource(R.string.disclaimer_text)) },
            confirmButton = {
                TextButton(onClick = {
                    prefs.disclaimerAccepted = true
                    showDisclaimerDialog = false
                    if (!isAccessibilityServiceEnabled(context)) {
                        showAccessibilityDialog = true
                    } else {
                        prefs.isServiceEnabled = true
                        serviceEnabled = true
                        GestureForegroundService.start(context)
                    }
                }) { Text(stringResource(R.string.disclaimer_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDisclaimerDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showAccessibilityDialog) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDialog = false },
            title = { Text(stringResource(R.string.accessibility_dialog_title)) },
            text = { Text(stringResource(R.string.accessibility_dialog_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showAccessibilityDialog = false
                    val intent = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                    intent.data = Uri.parse("package:${context.packageName}")
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                }) { Text(stringResource(R.string.accessibility_direct_button)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAccessibilityDialog = false
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text(stringResource(R.string.accessibility_system_list_button)) }
            }
        )
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Switch(
                checked = serviceEnabled,
                onCheckedChange = { checked ->
                    if (checked) {
                        if (!prefs.disclaimerAccepted) {
                            showDisclaimerDialog = true
                        } else if (!isAccessibilityServiceEnabled(context)) {
                            showAccessibilityDialog = true
                        } else {
                            prefs.isServiceEnabled = true
                            serviceEnabled = true
                            GestureForegroundService.start(context)
                        }
                    } else {
                        prefs.isServiceEnabled = false
                        serviceEnabled = false
                        GestureForegroundService.stop(context)
                    }
                }
            )
            Text(
                text = if (serviceEnabled)
                    stringResource(R.string.service_enabled)
                else
                    stringResource(R.string.service_disabled),
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Quick wave max
            Text(
                stringResource(R.string.quick_wave_label, quickWaveMaxMs.toInt()),
                style = MaterialTheme.typography.bodyLarge
            )
            Slider(
                value = quickWaveMaxMs,
                onValueChange = { quickWaveMaxMs = it },
                onValueChangeFinished = {
                    val snapped = (quickWaveMaxMs / 50).toInt() * 50
                    prefs.quickWaveMaxMs = snapped
                    quickWaveMaxMs = snapped.toFloat()
                    if (serviceEnabled) {
                        GestureForegroundService.updateConfig(snapped, hoverMinMs)
                    }
                },
                valueRange = 200f..950f,
                steps = 14
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Hover duration
            Text(stringResource(R.string.hover_duration_label), style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PreferencesManager.HOVER_OPTIONS_MS.forEach { ms ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = hoverMinMs == ms,
                            onClick = {
                                hoverMinMs = ms
                                prefs.hoverMinMs = ms
                                if (serviceEnabled) {
                                    GestureForegroundService.updateConfig(prefs.quickWaveMaxMs, ms)
                                }
                            }
                        )
                        Text(
                            stringResource(R.string.hover_seconds, ms / 1000),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Vibration
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.vibration_label), style = MaterialTheme.typography.bodyLarge)
                Spacer(modifier = Modifier.weight(1f))
                Switch(
                    checked = vibrationEnabled,
                    onCheckedChange = {
                        vibrationEnabled = it
                        prefs.vibrationEnabled = it
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Floating hand position
            Text(stringResource(R.string.floating_position_label), style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PreferencesManager.POSITION_OPTIONS.forEach { posKey ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = floatingPosition == posKey,
                            onClick = {
                                floatingPosition = posKey
                                prefs.floatingHandPosition = posKey
                            }
                        )
                        Text(
                            stringResource(PreferencesManager.positionToDisplayRes(posKey)),
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Accessibility status
            val a11yEnabled = isAccessibilityServiceEnabled(context)
            Text(
                text = if (a11yEnabled)
                    stringResource(R.string.accessibility_status_enabled)
                else
                    stringResource(R.string.accessibility_status_disabled),
                style = MaterialTheme.typography.bodySmall,
                color = if (a11yEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            if (!a11yEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }) { Text(stringResource(R.string.accessibility_system_list_button)) }
                    TextButton(onClick = {
                        val intent = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                        intent.data = Uri.parse("package:${context.packageName}")
                        try {
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    }) { Text(stringResource(R.string.accessibility_direct_button)) }
                }
            }

            // Overlay permission status
            val overlayGranted = Settings.canDrawOverlays(context)
            Text(
                text = if (overlayGranted)
                    stringResource(R.string.overlay_permission_granted)
                else
                    stringResource(R.string.overlay_permission_denied),
                style = MaterialTheme.typography.bodySmall,
                color = if (overlayGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            if (!overlayGranted) {
                TextButton(onClick = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                }) { Text(stringResource(R.string.grant_overlay_permission)) }
            }
        }
    }
}

private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expected = ComponentName(context, GestureAccessibilityService::class.java)
    val setting = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return setting.split(":").any { part ->
        ComponentName.unflattenFromString(part)?.equals(expected) == true
    }
}
