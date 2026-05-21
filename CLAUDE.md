# 手机手势辅助 (Phone Gesture Assist)

通过接近传感器识别隔空手势，利用 AccessibilityService 在其他应用中注入滑动/翻页事件。

> **当前状态：** 核心链路完成 (4/7 commits)，3 个 P0 bug 已修，待继续 commit 5-7。

---

## Commit 进度

| # | 内容 | 状态 |
|---|------|------|
| 1. Compose 基础设施 | 加 Compose 依赖，ComponentActivity + Material3 主题 | done |
| 2. 手势检测 | SensorManager 监听 + GestureDetector 状态机 | done |
| 3. AccessibilityService | 声明服务 + dispatchGesture 注入滑动 | done |
| 4. 前台服务串联 | Foreground Service + 持久通知 + 串 2→3→4 | done |
| — P0 修复 | BUG-1/2/权限补丁 | done |
| 5. 主界面 | 开关按钮 + 4 项配置 + SharedPreferences | **待做** |
| 6. 浮窗 + 磁贴 | 半透明小手浮窗 + Quick Settings Tile | 待做 |
| 7. 收尾打磨 | 免责弹窗、振动反馈、BUG-3/4/5、异常处理 | 待做 |

## 已修复 Bug（review.md 审计结果）

| ID | 等级 | 描述 | 状态 |
|----|------|------|------|
| BUG-1 | P0 | GestureDetector.WAIT_RETURN 无超时 → 加 1s Handler + hover 时间校验 | ~~fixed~~ |
| BUG-2 | P0 | START_STICKY null Intent 空转 → 加 null 分支 stopSelf | ~~fixed~~ |
| 权限 | P0 | 缺少 FOREGROUND_SERVICE_SPECIAL_USE → 已声明 | ~~fixed~~ |

## 遗留项（commit 7 处理）

| ID | 等级 | 描述 |
|----|------|------|
| BUG-3 | P1 | typeAllMask → 改 typeWindowStateChanged |
| BUG-4 | P2 | SENSOR_DELAY_FASTEST → 改 SENSOR_DELAY_UI |
| BUG-5 | P2 | 600ms~2s 死区 → 联动振动反馈做提示 |
| 测试 | — | 覆盖率为 0%，GestureDetector 纯逻辑可单测 |
| 混淆 | — | isMinifyEnabled=false，开 R8 可减体积 30-50% |

## 技术决策记录

- **配置持久化：** SharedPreferences（不用 DataStore，项目规模小，够用）
- **手势检测：** 必须跑在 Foreground Service 里（不在 Activity），功能需求决定的
- **WAIT_RETURN 超时：** Handler.postDelayed 1s，不作为精准计时，仅做垃圾回收
- **hover 路径校验：** totalTime < hoverMinMs + 2000ms，防止跨 session 误触发
- **代理问题：** 全局 gradle.properties 的 proxy 注释掉了，阿里云镜像不需要代理

---

## 手势定义

| 手势 | 传感器信号 | 时间特征 | 对应操作 |
|------|-----------|---------|---------|
| 快挥 | 近→远→近 | < 600ms（可调） | **向下翻页**（模拟手指上滑） |
| 悬停后离开 | 近→远→近 | 悬停 ≥ 2s（可调） | **向上翻页**（模拟手指下滑） |

**手势不分物理方向** — 接近传感器只有一个，只能报告近/远二值状态，无法区分手是从上往下还是从下往上。通过时间长短区分两个手势。

## 启用方式

| 方式 | 优先级 | 说明 |
|------|--------|------|
| 应用内开关 | 必须 | 主界面一个按钮，开/关 |
| Quick Settings 磁贴 | 加分 | 下拉通知栏快捷操作，`TileService` |

**不做悬浮按钮** — 违背简洁初衷，杀后台风险高。

## 用户可配置项

| 配置 | 范围 | 默认 |
|------|------|------|
| 快挥时间上限 | 200~1000ms | 600ms（低于此判定为快挥，高于为悬停） |
| 悬停时长 | 1/2/3 秒 | 2秒 |
| 振动反馈 | 开/关 | 关 |
| 小手浮窗位置 | 左上/右上/左下/右下 | 右上 |

## 手势作用范围

**全局生效，所有应用。** 首次启用弹免责确认：

> "手势辅助将在所有应用中生效。这意味着您在相册、浏览器、微信等任何界面中隔空挥手都可能触发翻页。请确认您已知晓。"

不设应用白名单，避免给用户增加操作负担。后续视反馈决定是否加入。

## UI 元素

| 元素 | 说明 |
|------|------|
| 主界面 | 开关按钮 + 四个配置项的滑块/选择器 |
| 小手浮窗 | 30-40% 透明度，屏幕边缘，标识"正在运行"，点击弹出关闭确认 |
| 状态栏通知 | 持久通知，前台服务保活所必须 |
| Quick Settings 磁贴 | 下拉通知栏一键开关 |

## 暂不做

- 点击手势（悬停=点赞）— 误触风险高，待后期评估
- 手势方向识别 — 单传感器硬件限制，无法实现
- 应用白名单 — 增加摩擦，初期不必要

---

## 当前源码结构

```
app/src/main/java/com/chaos/gestureassist/
├── MainActivity.kt          ← ComponentActivity + Compose setContent
├── MainScreen.kt             ← 占位 Composable（待 commit 5 改）
├── gesture/
│   ├── GestureEvent.kt       ← sealed: QuickWave, HoverAndLeave
│   ├── GestureDetector.kt    ← 状态机 (IDLE→NEAR→WAIT_RETURN)，1s timeout + 时间校验
│   └── GestureController.kt  ← 手势→SwipeDirection 映射
├── sensor/
│   └── ProximitySensorManager.kt  ← Android SensorManager 封装
├── service/
│   ├── GestureAccessibilityService.kt  ← dispatchGesture() 注入滑动
│   └── GestureForegroundService.kt     ← 前台服务编排所有组件
└── ui/theme/
    ├── Color.kt              ← Material3 颜色
    └── Theme.kt              ← 动态取色主题
```

## 技术概要

- **平台：** Android，最低 API 24 (Android 7.0)
- **语言：** Kotlin 2.0.21 + Compose Compiler Plugin
- **UI：** Jetpack Compose + Material 3
- **构建：** AGP 9.2.1 + Gradle 9.4.1 + JDK 21
- **镜像：** Aliyun Maven（settings.gradle.kts）
- **核心组件：**
  - `SensorManager` — 监听接近传感器
  - `AccessibilityService` — `dispatchGesture()` 注入滑动手势
  - `TileService` — Quick Settings 磁贴（待实现）
  - Foreground Service — 前台服务保活（已实现）
- **硬件依赖：** 内置接近传感器（通话黑屏那个），二值型或距离型均支持（`distance < maxRange`）

## 分发

- 直接分发 APK 文件，不上架商店
- 零费用零门槛
