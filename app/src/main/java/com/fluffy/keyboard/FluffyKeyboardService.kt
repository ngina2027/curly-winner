
package com.fluffy.keyboard

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView

class FluffyKeyboardService : InputMethodService() {

    private val pink = Color.rgb(194, 112, 145)
    private val white = Color.rgb(255, 245, 250)
    private val peach = Color.rgb(247, 194, 174)

    override fun onCreateInputView(): View {
        val keyboard = LinearLayout(this)
        keyboard.orientation = LinearLayout.VERTICAL
        keyboard.setPadding(5, 10, 5, 10)
        keyboard.setBackgroundColor(pink)

        val toolbar = TextView(this).apply {
            text = "‹     ↶     ↷     🌐     ☺     ⋯"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
            setBackgroundColor(white)
        }

        keyboard.addView(toolbar, LinearLayout.LayoutParams(-1, dp(48)))

        addRow(keyboard, "1234567890")
        addRow(keyboard, "qwertyuiop")
        addRow(keyboard, "asdfghjkl")

        val bottom = LinearLayout(this)
        bottom.orientation = LinearLayout.HORIZONTAL
        bottom.gravity = Gravity.CENTER

        addKey(bottom, "⇧")
        addRowKeys(bottom, "zxcvbnm")
        addKey(bottom, "⌫")

        keyboard.addView(bottom, LinearLayout.LayoutParams(-1, dp(55)))

        val last = LinearLayout(this)
        last.orientation = LinearLayout.HORIZONTAL
        last.gravity = Gravity.CENTER

        addKey(last, "?123")
        addKey(last, ",")
        addKey(last, "☺")
        addKey(last, "SPACE")
        addKey(last, ".")
        addKey(last, "↵")

        keyboard.addView(last, LinearLayout.LayoutParams(-1, dp(58)))

        return keyboard
    }

    private fun addRow(parent: LinearLayout, letters: String) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER
        addRowKeys(row, letters)
        parent.addView(row, LinearLayout.LayoutParams(-1, dp(55)))
    }

    private fun addRowKeys(row: LinearLayout, letters: String) {
        for (letter in letters) {
            addKey(row, letter.toString())
        }
    }

    private fun addKey(row: LinearLayout, label: String) {
        val key = TextView(this).apply {
            text = label
            textSize = if (label == "SPACE") 15f else 20f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(65, 35, 50))
            typeface = Typeface.create("serif", Typeface.ITALIC)

            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (label == "SPACE" || label == "⇧") white else peach)
            }

            setOnClickListener {
                val connection = currentInputConnection

                when (label) {
                    "⌫" -> connection?.deleteSurroundingText(1, 0)
                    "SPACE" -> connection?.commitText(" ", 1)
                    "↵" -> connection?.performEditorAction(EditorInfo.IME_ACTION_DONE)
                    "⇧", "?123", "☺" -> { }
                    else -> connection?.commitText(label, 1)
                }
            }
        }

        val params = LinearLayout.LayoutParams(
            0, -1, if (label == "SPACE") 4f else 1f
        )
        params.setMargins(2, 4, 2, 4)
        row.addView(key, params)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
