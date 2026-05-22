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
            title = { Text("免责声明") },
            text = { Text("手势辅助将在所有应用中生效。这意味着您在相册、浏览器、微信等任何界面中隔空挥手都可能触发翻页。请确认您已知晓。") },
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
                }) { Text("已知晓，继续") }
            },
            dismissButton = {
                TextButton(onClick = { showDisclaimerDialog = false }) { Text("取消") }
            }
        )
    }

    if (showAccessibilityDialog) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDialog = false },
            title = { Text("需要开启辅助功能") },
            text = { Text("请找到「PhoneGestureAssist」并开启。如果列表里找不到，试试「直达本应用」。") },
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
                }) { Text("直达本应用") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAccessibilityDialog = false
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }) { Text("打开系统列表") }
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
            // 总开关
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
                text = if (serviceEnabled) "手势辅助已开启" else "手势辅助已关闭",
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 快挥时间上限
            Text("快挥时间上限：${quickWaveMaxMs.toInt()}ms", style = MaterialTheme.typography.bodyLarge)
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

            // 悬停时长
            Text("悬停时长", style = MaterialTheme.typography.bodyLarge)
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
                        Text("${ms / 1000}秒", modifier = Modifier.padding(end = 8.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 振动反馈
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("振动反馈", style = MaterialTheme.typography.bodyLarge)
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

            // 浮窗位置
            Text("小手浮窗位置", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PreferencesManager.POSITION_OPTIONS.forEach { pos ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = floatingPosition == pos,
                            onClick = {
                                floatingPosition = pos
                                prefs.floatingHandPosition = pos
                            }
                        )
                        Text(pos, modifier = Modifier.padding(end = 4.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // 辅助功能状态
            val a11yEnabled = isAccessibilityServiceEnabled(context)
            Text(
                text = "辅助功能：${if (a11yEnabled) "已开启" else "未开启"}",
                style = MaterialTheme.typography.bodySmall,
                color = if (a11yEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            if (!a11yEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }) { Text("系统列表") }
                    TextButton(onClick = {
                        val intent = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                        intent.data = Uri.parse("package:${context.packageName}")
                        try {
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    }) { Text("直达本应用") }
                }
            }

            // 悬浮窗权限状态
            val overlayGranted = Settings.canDrawOverlays(context)
            Text(
                text = "悬浮窗权限：${if (overlayGranted) "已授权" else "未授权"}",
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
                }) { Text("授权悬浮窗权限") }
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
