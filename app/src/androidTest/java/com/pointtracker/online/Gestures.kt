package com.pointtracker.online

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Real touch input for the map. The map is a native view inside Compose, so these events are
 * injected at the input layer the same way a finger would arrive, which is the only honest way to
 * check that dragging and pinching actually reach it.
 */
object Gestures {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private fun event(action: Int, points: List<Pair<Float, Float>>, downTime: Long, time: Long): MotionEvent {
        val props = Array(points.size) { i ->
            MotionEvent.PointerProperties().apply {
                id = i
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(points.size) { i ->
            MotionEvent.PointerCoords().apply {
                x = points[i].first
                y = points[i].second
                pressure = 1f
                size = 1f
            }
        }
        return MotionEvent.obtain(
            downTime, time, action, points.size, props, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
    }

    private fun send(e: MotionEvent) {
        instrumentation.uiAutomation.injectInputEvent(e, true)
        e.recycle()
    }

    /** One finger drag from a to b. */
    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, steps: Int = 20, durationMs: Long = 500) {
        val down = SystemClock.uptimeMillis()
        send(event(MotionEvent.ACTION_DOWN, listOf(x1 to y1), down, down))
        for (i in 1..steps) {
            val f = i.toFloat() / steps
            send(
                event(
                    MotionEvent.ACTION_MOVE,
                    listOf((x1 + (x2 - x1) * f) to (y1 + (y2 - y1) * f)),
                    down, SystemClock.uptimeMillis()
                )
            )
            SystemClock.sleep(durationMs / steps)
        }
        send(event(MotionEvent.ACTION_UP, listOf(x2 to y2), down, SystemClock.uptimeMillis()))
    }

    /** A finger held in one place long enough for a long press. */
    fun longPress(x: Float, y: Float, holdMs: Long = 1200) {
        val down = SystemClock.uptimeMillis()
        send(event(MotionEvent.ACTION_DOWN, listOf(x to y), down, down))
        SystemClock.sleep(holdMs)
        send(event(MotionEvent.ACTION_UP, listOf(x to y), down, SystemClock.uptimeMillis()))
    }

    /** Two fingers moving apart (startGap to endGap) or together (endGap smaller than startGap). */
    fun pinch(cx: Float, cy: Float, startGap: Float, endGap: Float, steps: Int = 14) {
        val down = SystemClock.uptimeMillis()
        send(event(MotionEvent.ACTION_DOWN, listOf((cx - startGap) to cy), down, down))
        SystemClock.sleep(40)
        val pointerDown = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        send(
            event(
                pointerDown,
                listOf((cx - startGap) to cy, (cx + startGap) to cy),
                down, SystemClock.uptimeMillis()
            )
        )
        for (i in 1..steps) {
            val gap = startGap + (endGap - startGap) * (i.toFloat() / steps)
            send(
                event(
                    MotionEvent.ACTION_MOVE,
                    listOf((cx - gap) to cy, (cx + gap) to cy),
                    down, SystemClock.uptimeMillis()
                )
            )
            SystemClock.sleep(40)
        }
        val pointerUp = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        send(
            event(
                pointerUp,
                listOf((cx - endGap) to cy, (cx + endGap) to cy),
                down, SystemClock.uptimeMillis()
            )
        )
        send(event(MotionEvent.ACTION_UP, listOf((cx - endGap) to cy), down, SystemClock.uptimeMillis()))
    }
}
