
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
        return createKeyboard()
    }

    private fun createKeyboard(): View {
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

        keyboard.addView(toolbar,
            LinearLayout.LayoutParams(
                -1, 48.dp()
            )
        )

        addRow(keyboard, "1234567890")
        addRow(keyboard, "qwertyuiop")
        addRow(keyboard, "asdfghjkl")
        
        addSpecialRow(keyboard)

        return keyboard
    }

    private fun addRow(
        parent: LinearLayout,
        letters: String
    ) {
        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER
        row.orientation = LinearLayout.HORIZONTAL

        for (letter in letters) {
            addKey(row, letter.toString())
        }

        parent.addView(
            row,
            LinearLayout.LayoutParams(
                -1, 52.dp()
            )
        )
    }

    private fun addSpecialRow(parent: LinearLayout) {
        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER
        row.orientation = LinearLayout.HORIZONTAL

        addKey(row, "⇧")
        addKey(row, "zxcvbnm")
        addKey(row, "⌫")

        parent.addView(
            row,
            LinearLayout.LayoutParams(-1, 52.dp())
        )

        val bottom = LinearLayout(this)
        bottom.gravity = Gravity.CENTER
        bottom.orientation = LinearLayout.HORIZONTAL

        addKey(bottom, "?123")
        addKey(bottom, ",")
        addKey(bottom, "☺")
        addKey(bottom, "SPACE")
        addKey(bottom, ".")
        addKey(bottom, "↵")

        parent.addView(
            bottom,
            LinearLayout.LayoutParams(-1, 58.dp())
        )
    }

    private fun addKey(
        row: LinearLayout,
        label: String
    ) {
        val key = TextView(this).apply {
            text = label
            textSize = if (label == "SPACE") 15f else 20f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(65, 35, 50))
            typeface = Typeface.create(
                "serif", Typeface.ITALIC
            )

            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 12.dp().toFloat()
                setColor(
                    if (label == "SPACE" ||
                        label == "⇧") white else peach
                )
            }

            setOnClickListener {
                val connection = currentInputConnection

                when (label) {
                    "⌫" -> connection?.deleteSurroundingText(1, 0)
                    "SPACE" -> connection?.commitText(" ", 1)
                    "↵" -> connection?.performEditorAction(
                        EditorInfo.IME_ACTION_DONE
                    )
                    "⇧" -> { }
                    "?123" -> { }
                    "☺" -> { }
                    else -> connection?.commitText(label, 1)
                }
            }
        }

        val weight = if (label == "SPACE") 4f else 1f

        val params = LinearLayout.LayoutParams(
            0, -1, weight
        )

        params.setMargins(3, 4, 3, 4)
        row.addView(key, params)
    }

    private fun Int.dp(): Int {
        return (this * resources.displayMetrics.density).toInt()
    }
}
