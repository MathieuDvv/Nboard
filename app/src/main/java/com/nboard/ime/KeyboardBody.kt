package com.nboard.ime

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.children
import kotlin.math.roundToInt

/** Keep the bottom controls anchored even when the suggestion strip is empty. */
class KeyboardBody(context: Context, attrs: AttributeSet) : LinearLayout(context, attrs) {
    var numberRow = false
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        fun px(dp: Int) = (dp * resources.displayMetrics.density).roundToInt()
        val budget = px(48) + (if (numberRow) 4 else 3) * (px(KEY_HEIGHT_DP) + px(8))
        val exact = MeasureSpec.makeMeasureSpec(budget, MeasureSpec.EXACTLY)
        val keys = findViewById<View>(R.id.keyRowsContainer)
        val panel = if (keys.visibility != GONE) keys
            else if (findViewById<View>(R.id.clipboardPanel).visibility == VISIBLE)
                findViewById(R.id.clipboardPanel) else findViewById(R.id.emojiPanel)
        // Measure the header independently, including search, AI or voice controls.
        var available = budget
        for (child in children) {
            if (child === panel || child.visibility == GONE) continue
            // Browsing fills the panel. Search uses only its toolbar above the keys.
            if (child.id == R.id.emojiPanel) child.layoutParams.height = LayoutParams.WRAP_CONTENT
            measureChildWithMargins(child, widthMeasureSpec, 0, exact, 0)
            val lp = child.layoutParams as LayoutParams
            available -= child.measuredHeight + lp.topMargin + lp.bottomMargin
        }
        if (panel === keys) {
            val rows = findViewById<LinearLayout>(R.id.keyRowsStack).children
                .filterIsInstance<LinearLayout>().filter { it.visibility == VISIBLE }.toList()
            val height = (available / rows.size.coerceAtLeast(1) - px(8)).coerceIn(1, px(KEY_HEIGHT_DP))
            for (row in rows) for (key in row.children) {
                if (key.layoutParams.height != height) {
                    key.layoutParams.height = height
                    key.forceLayout()
                    row.forceLayout()
                    keys.forceLayout()
                    findViewById<View>(R.id.keyRowsStack).forceLayout()
                }
            }
        } else {
            panel.layoutParams.height = (available - (panel.layoutParams as LayoutParams).bottomMargin).coerceAtLeast(1)
            panel.forceLayout()
        }
        super.onMeasure(widthMeasureSpec, exact)
    }
}
