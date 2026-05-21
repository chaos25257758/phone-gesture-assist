package com.chaos.gestureassist.gesture

sealed class GestureEvent {
    /** 快挥：近→远→近，总时长 < quickWaveMaxMs，触发向下翻页 */
    data object QuickWave : GestureEvent()

    /** 悬停后离开：近 ≥ hoverMinMs →远→近，触发向上翻页 */
    data object HoverAndLeave : GestureEvent()
}
