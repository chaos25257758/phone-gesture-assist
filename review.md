# Phone Gesture Assist — 代码审查报告 v2

**日期：** 2026-05-22
**审查范围：** 工作区最新代码（含未提交修改），15 个 Kotlin 文件
**审查方法：** 静态分析 + 全链路逐行追踪 + 状态机路径枚举，未运行

---

## 一、上次 review 遗留项更新

| Bug | 上次状态 | 当前状态 |
|-----|---------|---------|
| BUG-1 WAIT_RETURN 无超时 | P0 | **已修** — 加了 1s Handler.postDelayed 超时 + hover 路径 totalTime 校验 |
| BUG-2 START_STICKY null Intent | P0 | **已修** — null Intent 分支调 stopSelf + 返回 START_NOT_STICKY |
| BUG-3 typeAllMask | P1 | **已修** — 改为 typeWindowStateChanged |
| BUG-4 SENSOR_DELAY_FASTEST | P2 | **已修** — 改为 SENSOR_DELAY_UI |
| BUG-5 600ms~2s 死区 | P2 | **部分修** — 加了 onDeadZone 回调连振动反馈 |

---

## 二、当前架构

```
MainScreen(Compose UI)
  ├── 开关 + 4配置项 + 免责弹窗 + 无障碍引导弹窗
  ├── GestureForegroundService.start/stop()
  │     ├── ProximitySensorManager (SENSOR_DELAY_UI)
  │     ├── GestureDetector (1s timeout + dead-zone 振动)
  │     ├── GestureController
  │     ├── FloatingHandWindow (半透明悬浮 🤚)
  │     └── Vibrator (振动反馈)
  └── GestureAccessibilityService
        └── dispatchGesture (200ms 垂直滑动)

GestureTileService (Quick Settings 磁贴)
PreferencesManager (SharedPreferences 封装)
```

**新增文件（未提交）：**
- [PreferencesManager.kt](app/src/main/java/com/chaos/gestureassist/PreferencesManager.kt) — SharedPreferences 封装，4 配置项 + 免责状态
- [FloatingHandWindow.kt](app/src/main/java/com/chaos/gestureassist/service/FloatingHandWindow.kt) — 半透明悬浮窗，传感器 near/far 切换透明度
- [GestureTileService.kt](app/src/main/java/com/chaos/gestureassist/service/GestureTileService.kt) — Quick Settings 磁贴

---

## 三、翻页不生效 — 根因分析

经过全链路逐行追踪，以下按影响程度排序。

### 根因 #1 [P0·致命]：`isAccessibilityServiceEnabled` 永远返回 false

**影响：** 用户无法通过 UI 启动前台服务 → 手势检测管线从不运行 → 翻页完全不生效。

**文件：** [MainScreen.kt:230-237](app/src/main/java/com/chaos/gestureassist/MainScreen.kt#L230-L237) 和 [GestureTileService.kt:52-59](app/src/main/java/com/chaos/gestureassist/service/GestureTileService.kt#L52-L59)

```kotlin
private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expected = ComponentName(context, GestureAccessibilityService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.split(":").contains(expected)
}
```

**根因：** `ComponentName.flattenToString()` 返回**完整类名**，但 `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` 存储的是**短格式**。

```
flattenToString()   → "com.chaos.gestureassist/com.chaos.gestureassist.service.GestureAccessibilityService"
Settings.Secure 存储 → "com.chaos.gestureassist/.service.GestureAccessibilityService"
                          ↑ 短格式：包名前缀缩写成 "."
```

`split(":").contains()` 做的是**精确字符串匹配**，所以即使辅助功能已在系统中开启，此函数永远返回 `false`。

**死锁流程（复现路径）：**

```
用户打开 App → 接受免责声明 → isAccessibilityServiceEnabled() 返回 false
  → 弹出"需要开启辅助功能"对话框
  → 用户点击"直达本应用"→ 跳转系统设置
  → 用户在系统设置里开启了辅助功能
  → 返回 App
  → 拨动开关 → isAccessibilityServiceEnabled() 仍然返回 false
  → 再次弹出"需要开启辅助功能"对话框
  → 无限循环，服务永远无法启动
```

**同样影响磁贴：** GestureTileService 的 `onClick()` 也用了同样的检查，点击磁贴只会反复跳到系统设置，无法切到 ACTIVE 状态。

**修复方案：**

方案 A（最小改动）—— 把 `flattenToString()` 换成 `flattenToShortString()`：
```kotlin
val expected = ComponentName(context, GestureAccessibilityService::class.java).flattenToShortString()
```

方案 B（更健壮）—— 用 `ComponentName.unflattenFromString()` 解析，然后 `equals()` 比较：
```kotlin
private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expected = ComponentName(context, GestureAccessibilityService::class.java)
    val setting = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val splitter = android.text.TextUtils.SimpleStringSplitter(':')
    splitter.setString(setting)
    while (splitter.hasNext()) {
        val cn = ComponentName.unflattenFromString(splitter.next())
        if (cn != null && cn == expected) return true
    }
    return false
}
```

方案 B 的优势：`unflattenFromString()` 同时兼容短格式和长格式，且 `ComponentName.equals()` 比较的是 package + class，不依赖字符串格式。兼容不同厂商 ROM 的差异。

**两个调用点都要修：** MainScreen.kt 和 GestureTileService.kt。

---

### 根因 #2 [P0·致命]：GestureController 静默丢弃所有手势

**影响：** 即使前台服务通过某种方式启动了（比如 adb 手动发 Intent），如果 AccessibilityService 未在系统设置中开启，`onServiceConnected()` 从未被调用 → `instance` 永远为 null → 所有手势被静默丢弃，无任何用户反馈。

**文件：** [GestureController.kt:8](app/src/main/java/com/chaos/gestureassist/gesture/GestureController.kt#L8)

```kotlin
fun onGestureDetected(event: GestureEvent) {
    if (!GestureAccessibilityService.isRunning()) return  // ← 静默丢弃
    ...
}
```

**问题：** 没有 else 分支。手势被检测到、状态机正确运转、但 Controller 什么也不做 —— 用户完全不知道发生了什么。

**修复建议：** 至少在 else 分支加一个 Toast 或日志，告知用户「请在系统设置中开启辅助功能」。

但修复根因 #1 后，正常流程中用户已经开启了辅助功能，此问题不会触发。这里更多是**防御性编程**的问题 —— 如果辅助功能因某种原因断开了，应该有信号告知用户。

---

### 根因 #3 [P1]：Switch 开关的 onCheckedChange 与弹窗逻辑存在竞态

**文件：** [MainScreen.kt:92-108](app/src/main/java/com/chaos/gestureassist/MainScreen.kt#L92-L108)

```kotlin
Switch(
    checked = serviceEnabled,
    onCheckedChange = { checked ->
        if (checked) {
            // 免责未接受 → 弹免责弹窗（弹窗内不会直接开服务，要等用户点确认）
            // 免责已接受 但 辅助功能未开 → 弹辅助弹窗（弹窗内不会直接开服务）
            // 都满足 → 开服务
        } else {
            // 关服务
        }
    }
)
```

当前 Switch 的 `checked` 用的是 `serviceEnabled` 这个 Compose state。当用户通过**弹窗的确认按钮**开启服务时（免责弹窗"已知晓，继续"按钮直接调 `GestureForegroundService.start`），`serviceEnabled` 被设为 true，Switch 变 ON。但下次用户点 Switch 关掉再开时，又会走一遍检查。

这个流程本身是 OK 的（修完根因 #1 就能正常工作），但逻辑分散在 Switch、免责弹窗、辅助弹窗三处，维护时容易出 bug。

**建议：** 提取一个 `tryEnableService()` 函数，统一处理「检查免责→检查辅助功能→启动服务」的流程。

---

### 根因 #4 [P2]：`dispatchGesture` 返回值未检查

**文件：** [GestureAccessibilityService.kt:57](app/src/main/java/com/chaos/gestureassist/service/GestureAccessibilityService.kt#L57)

```kotlin
dispatchGesture(gesture, null, null)
```

`dispatchGesture()` 返回 `Boolean`：
- `true` = 手势已加入调度队列
- `false` = 手势被拒绝（上一手势未完成、服务未连接、目标窗口不接受等）

当前忽略了返回值，手势注入失败时完全不知道。

**修复建议：** 至少记录日志。如果要给用户反馈，可以用回调参数做振动提示。

---

### 根因 #5 [P2]：悬浮窗 `show()` 静默失败

**文件：** [FloatingHandWindow.kt:22](app/src/main/java/com/chaos/gestureassist/service/FloatingHandWindow.kt#L22)

```kotlin
fun show() {
    if (isShowing || !Settings.canDrawOverlays(context)) return  // ← 静默跳过
    ...
}
```

如果用户未授权悬浮窗权限，浮窗不显示，但无任何提示。用户看到「小手浮窗位置」选项但看不到浮窗，会困惑。

MainScreen 底部已经显示了悬浮窗权限状态和授权按钮，但浮窗 `show()` 本身不说原因。

---

## 四、API 触达问题（用户行为相关，非代码 bug）

### 接近传感器物理位置

Android 手机的接近传感器**几乎都在屏幕顶部听筒旁边**，不在屏幕正面。浮窗 `🤚` 显示在屏幕角落 → 用户可能对着屏幕挥手 → 传感器检测不到。这是硬件限制，需要在用户引导中说明挥手位置。

---

## 五、完整启动链路检查表（修完根因 #1 后逐项验证）

| 步骤 | 组件 | 检查点 |
|------|------|--------|
| 1 | MainScreen | 免责弹窗 → 用户确认 → `isAccessibilityServiceEnabled` 返回 true |
| 2 | MainScreen | Switch ON → `GestureForegroundService.start(context)` |
| 3 | GestureForegroundService | `onStartCommand` 收到 ACTION_START |
| 4 | GestureForegroundService | `startForeground()` 成功，通知栏出现 |
| 5 | ProximitySensorManager | 传感器可用，`registerListener` 成功 |
| 6 | FloatingHandWindow | 悬浮窗权限已授权，`🤚` 出现 |
| 7 | GestureAccessibilityService | `onServiceConnected()` 已调用，`instance != null` |
| 8 | GestureDetector | 传感器上报 near/far，状态机正常运转 |
| 9 | GestureController | `isRunning()` 返回 true，滑动注入 |
| 10 | GestureAccessibilityService | `dispatchGesture` 返回 true，目标应用翻页 |

当前链路在第 1→2 步就断了（根因 #1）。

---

## 六、代码质量更新

相比上次 review 的改进：
- 状态机超时 ✓
- START_STICKY 处理 ✓  
- 传感器采样率 ✓
- 事件类型收敛 ✓
- 配置持久化 ✓（PreferencesManager）
- 振动反馈联动死区 ✓
- 免责弹窗 ✓
- 辅助功能引导弹窗 ✓

### 新引入值得关注的点

| 文件 | 问题 | 等级 |
|------|------|------|
| GestureTileService | `isAccessibilityServiceEnabled` 同样用了 `flattenToString` | P0 |
| FloatingHandWindow:82-88 | `createWindowContext` 可能返回 null（用了 `!!` 强制非空），在部分 Android 版本可能崩溃 | P1 |
| GestureForegroundService:60-63 | `startDetection()` 每次创建新的 GestureDetector/SensorManager，旧 SensorManager 的 listener 未先注销（重复 start 场景） | P2 |
| MainScreen:123-125 | Slider 的 `onValueChangeFinished` 中 `(quickWaveMaxMs / 50).toInt() * 50` 在 Compose recomposition 间可能读到旧值 | P2 |

---

## 七、测试覆盖

无变化——仍为 0%。建议优先给 `GestureDetector` 写单元测试（纯 JVM，不依赖 Android）。

---

## 八、指标卡（更新）

| 指标 | v1 | v2 | 变化 |
|------|-----|-----|------|
| 源码文件 | 12 | 15 | +3 |
| 已知 P0 Bug | 2 | 2（均为新发现） | v1 的两个 P0 已修 |
| 已知 P1 | 1 | 1 | v1 的已修，新增 FloatingHandWindow NPE |
| 已知 P2 | 2 | 2 | v1 的两个已修，新增 2 个 |
| 功能完成度 | ~30% | ~85% | UI 层基本完成 |
| 测试覆盖率 | 0% | 0% | 无变化 |
| 圈复杂度 | ~8 | ~8 | 无变化 |

---

## 九、修复优先级

| 顺序 | 根因 | 说明 |
|------|------|------|
| **1st** | #1 `flattenToString` → `flattenToShortString` | 修了这个，功能基本能跑 |
| **2nd** | #2 GestureController 加 else 日志/提示 | 防止以后静默失败无法排查 |
| **3rd** | #4 `dispatchGesture` 返回值检查 | 确认手势真的注入成功了 |
| **4th** | FloatingHandWindow `!!` 改安全调用 | 避免崩溃 |
| **5th** | #3 提取 `tryEnableService()` 统一入口 | 代码整洁，非紧急 |
