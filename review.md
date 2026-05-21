# Phone Gesture Assist — 代码审查报告

**日期：** 2026-05-22
**审查范围：** 全部源码（12 个 Kotlin 文件）、Gradle 配置、AndroidManifest、资源文件
**审查方法：** 静态分析 + 状态机路径枚举，未运行

---

## 一、架构总览

```
ProximitySensorManager  →  GestureDetector(状态机)  →  GestureController  →  AccessibilityService
       ↑                                                       ↓
  GestureForegroundService (前台保活，编排所有组件)         滑动注入目标应用
```

四层分离清晰，职责单一。sealed class 表示手势类型、enum 驱动状态机、Companion object 做静态访问——Kotlin 写法地道。

**需关注的设计选择：**
- `GestureController` 通过 `GestureAccessibilityService.Companion` 静态方法直接访问服务，无接口抽象。小项目够用，但单元测试无法 mock，若未来加手势类型会导致 Controller 和 AccessibilityService 紧耦合。当前规模下不建议引入 DI 框架，但如果写测试遇到障碍，可在 Controller 构造参数中注入一个 `(SwipeDirection) -> Unit` 的 lambda。

---

## 二、Bug 详细分析

### BUG-1 [P0]：GestureDetector 状态机 WAIT_RETURN 无超时

**文件：** `app/src/main/java/com/chaos/gestureassist/gesture/GestureDetector.kt`
**位置：** 第 44-55 行 `State.WAIT_RETURN` 分支

**状态机流程图：**

```
                    ┌──────────────────────────────────┐
                    │                                  │
                    ▼                                  │
    ┌──────┐  near  ┌──────┐  far<600ms or far≥2s  ┌──────────────┐
    │ IDLE │───────→│ NEAR │───────────────────────→│ WAIT_RETURN  │
    └──────┘        └──────┘                        └──────────────┘
        ↑              │    │                              │
        │   far在      │    │                              │ near
        │  600ms~2s间  │    │                              │
        └──────────────┘    └──────────────────────────────┘
                                (无超时，永久等待)
```

**问题：** 当手离开传感器后进入 `WAIT_RETURN`，如果手再也不回来（用户走开、放下手机），状态机永久卡在此状态。没有超时机制。

**复现路径 1（快挥路径 — 静默失效）：**

1. 手靠近 → IDLE→NEAR，`nearStartTime=T1`
2. 手远离（<600ms）→ NEAR→WAIT_RETURN，`isHoverPath=false`
3. 用户放下手机走开，10 分钟后拿起
4. 手靠近 → 命中 WAIT_RETURN + isNear
5. `totalTime = now - T1`，远大于 600ms → QuickWave **不触发**
6. 状态跳到 IDLE → 但**当前 near 事件被吞掉了**，传感器实际是 near，状态机却是 IDLE（失同步）
7. 下次传感器上报时（如果值有变化）才能重新进入 NEAR

**复现路径 2（悬停路径 — 更严重，会误触发）：**

1. 手靠近 ≥2s → NEAR→WAIT_RETURN，`isHoverPath=true`
2. 用户走开，1 小时后回来
3. 手靠近 → 命中 WAIT_RETURN + isNear + `isHoverPath=true`
4. **无条件触发 `onGestureDetected(GestureEvent.HoverAndLeave)`** ← 没有任何时间校验！
5. 用户只是拿起手机，却被识别为「悬停后离开」

**根本原因：** WAIT_RETURN 状态缺少对「手从此不再回来」的处理。`isHoverPath` 分支完全没做 `totalTime` 重校验。

**修复建议：**
- 在 `WAIT_RETURN` 的 near 事件处理中，对 `isHoverPath=true` 的分支也加入时间校验（用 `now - nearStartTime` 是否在合理范围内）
- 增加超时机制：进入 WAIT_RETURN 时记录时间，若 1000ms 内手未回来，自动 `reset()` 回 IDLE
- 或者用 `Handler.postDelayed` 在进入 WAIT_RETURN 时设一个超时回调

---

### BUG-2 [P0]：GestureForegroundService 返回 START_STICKY 导致空转

**文件：** `app/src/main/java/com/chaos/gestureassist/service/GestureForegroundService.kt`
**位置：** 第 35 行 `return START_STICKY`

**问题：** `onStartCommand` 无条件返回 `START_STICKY`。当 Service 被系统 kill 后，系统会用 **null Intent** 重启它：

```kotlin
override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {       // intent 为 null → 什么也不做
        ACTION_START -> ...
        ACTION_STOP -> ...
    }
    return START_STICKY           // 但 Service 仍然运行，空转耗电
}
```

在传感器不可用的设备上（`sensorManager.isAvailable() == false`），`startDetection()` 虽然会调用 `stopSelf()`，但 `START_STICKY` 会让系统重新创建 Service → 再次失败 → 循环。

**修复建议：**
- 传感器不可用时返回 `START_NOT_STICKY`
- 或者 `onStartCommand` 中 intent 为 null 时调用 `stopSelf()`

---

### BUG-3 [P1]：AccessibilityService 订阅所有事件类型

**文件：** `app/src/main/res/xml/accessibility_service_config.xml`
**位置：** 第 3 行

```xml
android:accessibilityEventTypes="typeAllMask"
```

**问题：** 此项目只需要**注入手势**（`canPerformGestures="true"`），不需要监听任何无障碍事件。`typeAllMask` 会让系统把所有窗口变化、内容变化、焦点变化等事件序列化后跨进程传递给此 Service，即使 `onAccessibilityEvent` 是空实现，序列化和 IPC 开销依然发生。

**修复建议：** 改为最小集合。Android 要求至少注册一种事件类型，可仅保留一种低频率类型：

```xml
android:accessibilityEventTypes="typeWindowStateChanged"
```

---

### BUG-4 [P2]：传感器采样率过高

**文件：** `app/src/main/java/com/chaos/gestureassist/sensor/ProximitySensorManager.kt`
**位置：** 第 31 行

```kotlin
return sensorManager.registerListener(listener, s, SensorManager.SENSOR_DELAY_FASTEST)
```

**问题：** 手势识别的时间阈值是 600ms 和 2000ms，不需要微秒级采样。`SENSOR_DELAY_FASTEST` = 0ms 延迟 = 传感器以硬件最大速率采样，显著增加功耗。

**延迟常量参考：**

| 常量 | 典型延迟 | 适用场景 |
|------|---------|---------|
| `SENSOR_DELAY_FASTEST` | 0ms | 游戏、VR |
| `SENSOR_DELAY_GAME` | ~20ms | 游戏 |
| `SENSOR_DELAY_UI` | ~60ms | 一般交互 |
| `SENSOR_DELAY_NORMAL` | ~200ms | 屏幕旋转 |

**修复建议：** 改为 `SENSOR_DELAY_UI`，60ms 采样周期对于 600ms 的最小手势窗口足够（10 个采样点以上）。

---

### BUG-5 [P2]：600ms~2s 之间的静默死区

**文件：** `app/src/main/java/com/chaos/gestureassist/gesture/GestureDetector.kt`
**位置：** 第 37-39 行

```kotlin
else -> {
    state = State.IDLE   // 600ms ≤ nearDuration < 2000ms → 静默丢弃
}
```

**问题：** 符合规格定义（快挥 <600ms，悬停 ≥2s），但用户手靠近 1 秒离开→什么都不会发生→用户困惑「是不是坏了？」。不是逻辑 bug，是 UX 问题。

**修复建议：** 不做手势识别，但给振动反馈（如果开了振动开关）提示「检测到动作但不符合手势」。与规格中的振动反馈联动实现。

---

## 三、功能完成度 vs CLAUDE.md 规格

| 功能 | 优先级 | 规格 | 当前状态 |
|------|--------|------|---------|
| 应用内开关 | 必须 | 主界面一个按钮 | 未实现（UI 仅有占位文字"手势辅助"） |
| 快挥时间上限 | 必须 | 200–1000ms 可调 | 硬编码 600ms |
| 悬停时长 | 必须 | 1/2/3s 可选 | 硬编码 2s |
| 振动反馈 | 必须 | 开/关 | 未实现 |
| 小手浮窗位置 | 必须 | 四角可选，默认右上 | 未实现 |
| Quick Settings 磁贴 | 加分 | TileService | 未实现 |
| 免责确认弹窗 | 必须 | 首次启用弹窗 | 未实现 |
| 状态栏通知 | 必须 | 前台服务保活 | 已实现 |
| 核心检测管线 | 必须 | sensor→detect→inject | 已实现（有 BUG-1） |
| 手势→翻页映射 | 必须 | 快挥=下滑，悬停=上滑 | 已实现 |

---

## 四、测试覆盖

| 文件 | 内容 | 状态 |
|------|------|------|
| `ExampleUnitTest.kt` | `assertEquals(4, 2+2)` | 模板占位 |
| `ExampleInstrumentedTest.kt` | packageName 校验 | 模板占位 |

实际测试覆盖率：**0%。** 以下关键逻辑完全没有测试：

- `GestureDetector` 状态机 3 状态 × 2 布尔输入 = 多条路径
- `GestureController` 手势→滑动方向映射
- `ProximitySensorManager` 近/远阈值判定（`distance < maxRange`）
- `GestureForegroundService` 启动/停止生命周期

状态机是纯 JVM 可测试的代码（不依赖 Android），测试收益最高。

---

## 五、其他发现

### AndroidManifest 缺少权限声明

```xml
<!-- 当前 manifest 已有 -->
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />

<!-- 缺少（Android 14+，targetSdk 36 需要） -->
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
```

`foregroundServiceType="specialUse"` 在 Android 14+ 必须配合 `FOREGROUND_SERVICE_SPECIAL_USE` 权限，否则 `startForeground()` 会抛 `SecurityException`。

### Gradle 并行编译未开启

`gradle.properties` 第 13 行被注释：

```properties
# org.gradle.parallel=true
```

多模块项目可受益，当前单模块影响不大，但建议开启。

### Release 构建未开启混淆

`app/build.gradle.kts` 第 26 行：

```kotlin
isMinifyEnabled = false
```

项目直接分发 APK，开启 R8 可缩减体积 30-50%。建议 future work。

---

## 六、指标卡

| 指标 | 当前值 | 说明 |
|------|--------|------|
| 源码文件数 | 12 Kotlin | 含 2 个模板测试 |
| Git 提交数 | 7 | 线性干净，feat/docs/build 规范 |
| 圈复杂度（GestureDetector） | ~8 | 可接受（≤10 安全线） |
| 测试覆盖率 | 0% | 核心逻辑目标 ≥80% |
| 已知 Bug | 2×P0 + 1×P1 + 2×P2 | — |
| Bus Factor | 1 | 个人项目正常，文档可等效提高 |
| CI/CD | 无 | 小项目暂不需要 |
