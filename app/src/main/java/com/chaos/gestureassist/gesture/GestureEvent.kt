package com.chaos.gestureassist.gesture

sealed class GestureEvent {
    /** Quick wave: Near→Far transition within quickWaveMaxMs. Triggers scroll down. */
    data object QuickWave : GestureEvent()

    /** Hover and leave: Near held for ≥ hoverMinMs, then Far. Triggers scroll up. */
    data object HoverAndLeave : GestureEvent()
}
