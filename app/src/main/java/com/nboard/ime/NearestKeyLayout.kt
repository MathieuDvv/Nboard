package com.nboard.ime

import android.content.Context
import android.graphics.Rect
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout

data class KeyHitRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

internal fun nearestKeyRectIndex(
    x: Float,
    y: Float,
    rects: List<KeyHitRect>,
    maxDistance: Float
): Int? {
    var bestIndex: Int? = null
    var bestDistanceSquared = maxDistance * maxDistance
    rects.forEachIndexed { index, rect ->
        val dx = when {
            x < rect.left -> rect.left - x
            x > rect.right -> x - rect.right
            else -> 0f
        }
        val dy = when {
            y < rect.top -> rect.top - y
            y > rect.bottom -> y - rect.bottom
            else -> 0f
        }
        val distanceSquared = dx * dx + dy * dy
        if (distanceSquared <= bestDistanceSquared) {
            bestDistanceSquared = distanceSquared
            bestIndex = index
        }
    }
    return bestIndex
}

/** Sends every finger to its nearest key, on its own, so fast overlapping taps never lose a letter. */
class NearestKeyLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {
    private class Press(val key: View, val downTime: Long, val keyX: Float, val keyY: Float)

    private val presses = mutableMapOf<Int, Press>()

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelPresses(event)
                return press(event)
            }
            MotionEvent.ACTION_POINTER_DOWN -> press(event)
            MotionEvent.ACTION_MOVE -> for (index in 0 until event.pointerCount) {
                presses[event.getPointerId(index)]?.let { send(it, event, index, MotionEvent.ACTION_MOVE) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val canceled = event.flags and MotionEvent.FLAG_CANCELED != 0
                presses.remove(event.getPointerId(event.actionIndex))?.let {
                    send(it, event, event.actionIndex, if (canceled) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP)
                }
            }
            MotionEvent.ACTION_CANCEL -> cancelPresses(event)
        }
        return true
    }

    private fun press(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val key = findNearestKey(event.getX(index), event.getY(index)) ?: return false
        val origin = Rect(0, 0, key.width, key.height).also { offsetDescendantRectToMyCoords(key, it) }
        val press = Press(key, event.eventTime, origin.left.toFloat(), origin.top.toFloat())
        presses[event.getPointerId(index)] = press
        return send(press, event, index, MotionEvent.ACTION_DOWN)
    }

    private fun cancelPresses(event: MotionEvent) {
        val held = presses.values.toList()
        presses.clear()
        held.forEach { send(it, event, 0, MotionEvent.ACTION_CANCEL) }
    }

    /** The key may already be off screen if typing redrew the rows. It still finishes its own tap. */
    private fun send(press: Press, event: MotionEvent, index: Int, action: Int): Boolean {
        val x = event.getX(index)
        val y = event.getY(index)
        val screenX = event.rawX - event.x
        val screenY = event.rawY - event.y
        val single = MotionEvent.obtain(
            press.downTime, event.eventTime, action, x + screenX, y + screenY, event.metaState
        )
        single.offsetLocation(-screenX - press.keyX, -screenY - press.keyY)
        return try {
            press.key.dispatchTouchEvent(single)
        } finally {
            single.recycle()
        }
    }

    private fun findNearestKey(x: Float, y: Float): View? {
        val candidates = mutableListOf<View>()
        collectKeyLeaves(this, candidates)
        if (candidates.isEmpty()) return null

        val rects = candidates.map { candidate ->
            val rect = Rect(0, 0, candidate.width, candidate.height)
            offsetDescendantRectToMyCoords(candidate, rect)
            KeyHitRect(rect.left, rect.top, rect.right, rect.bottom)
        }
        val maxDistance = 24f * resources.displayMetrics.density
        val index = nearestKeyRectIndex(x, y, rects, maxDistance) ?: return null
        return candidates[index]
    }

    private fun collectKeyLeaves(parent: ViewGroup, output: MutableList<View>) {
        for (index in 0 until parent.childCount) {
            val child = parent.getChildAt(index)
            if (!child.isShown || !child.isEnabled || child.width <= 0 || child.height <= 0) {
                continue
            }
            when (child) {
                is ViewGroup -> collectKeyLeaves(child, output)
                is Button,
                is ImageButton -> output.add(child)
            }
        }
    }
}
