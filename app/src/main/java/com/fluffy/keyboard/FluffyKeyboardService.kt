package com.fluffy.keyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.*
import android.graphics.*
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import kotlin.math.hypot
import kotlin.random.Random

class FluffyKeyboardService : InputMethodService() {
    private var view: FluffyView? = null
    override fun onCreateInputView(): View = FluffyView(this).also { view = it }
    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        view?.reload()
    }
    override fun onUpdateSelection(a: Int, b: Int, c: Int, e: Int, f: Int, g: Int) {
        super.onUpdateSelection(a, b, c, e, f, g)
        view?.suggest()
    }
}

private class Theme(val back: Int, val fur: IntArray, val text: Int)

private fun c(hex: String) = Color.parseColor(hex)

private val common = ("the and you that for are with have this not but was can what all " +
    "your when there how will about good morning night thank thanks please hello okay " +
    "love today tomorrow school home come going want need know see time just like").split(" ")

private val emojiPages = listOf(
    "😀😂🤣😊😍🥰😘😎🤔😴😭😡🥳😇🙈🙏👍👎👏💪❤💕💔✨🔥🎉🌸🌻🌹🎂",
    "🐶🐱🐰🐻🐼🐨🦊🐸🐥🦋🐝🐢🍎🍓🍇🍉🥑🍰🍩🍫☕⚽🎵📚🚗✈🌈⭐🌙☀"
).map { page ->
    page.codePoints().toArray().map { String(Character.toChars(it)) }.chunked(10)
}

private val themes = listOf(
    Theme(c("#8E3F5F"), intArrayOf(c("#F4A6C0"), c("#FBE3EC"), c("#F3B49B")), c("#4A1F2E")),
    Theme(c("#6B3A86"), intArrayOf(c("#C9A7EE"), c("#F6EFFF"), c("#F2A9DA")), c("#35184A")),
    Theme(c("#9C8540"), intArrayOf(c("#FFF3C4"), c("#A9CBF5"), c("#FFFBEA")), c("#3B3418")),
    Theme(c("#5E8F3C"), intArrayOf(c("#CDEBAA"), c("#FAFFF2"), c("#F8D49A")), c("#2B401A")),
    Theme(c("#101433"), intArrayOf(c("#2E3F86"), c("#4B2A6E"), c("#27335F")), c("#FFFFFF")),
    Theme(c("#B23A48"), intArrayOf(c("#FFB3B8"), c("#FFF0F0"), c("#F47C86")), c("#4A0E15")),
    Theme(c("#2E7C8F"), intArrayOf(c("#A8E6EF"), c("#F0FDFF"), c("#BFD7FF")), c("#0E3640")),
    Theme(c("#222222"), intArrayOf(c("#444444"), c("#555555"), c("#6A4A5A")), c("#FFFFFF"))
)

private class Key(val label: String, val weight: Float = 1f, val word: Boolean = false) {
    val box = RectF()
    var color = 0
}

private class FluffyView(private val service: InputMethodService) : View(service) {
    private val d = resources.displayMetrics.density
    private val prefs = service.getSharedPreferences("fluffy", Context.MODE_PRIVATE)
    private var themeIndex = prefs.getInt("theme", 0) % themes.size
    private val theme get() = themes[themeIndex]
    private var shift = false
    private var symbols = false
    private var emoji = -1
    private var words = listOf("I", "the", "you")
    private var rows = listOf<List<Key>>()
    private val cache = HashMap<String, Bitmap>()
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val handler = Handler(Looper.getMainLooper())
    private var deletePointer = -1
    private var bottomInset = 0
    private val decorations = mapOf("r" to "🌸", "u" to "🌼", "d" to "🌼", "j" to "🌻")

    private val repeatDelete = object : Runnable {
        override fun run() {
            delete()
            handler.postDelayed(this, 60)
        }
    }

    init {
        setOnApplyWindowInsetsListener { _, insets ->
            @Suppress("DEPRECATION")
            bottomInset = insets.systemWindowInsetBottom
            requestLayout()
            insets
        }
        build()
    }

    private fun letters(s: String) = s.map { Key(it.toString()) }

    fun reload() {
        themeIndex = prefs.getInt("theme", 0) % themes.size
        build()
        requestLayout()
        suggest()
    }

    private fun secret(): Boolean {
        val type = service.currentInputEditorInfo?.inputType ?: return false
        val v = type and InputType.TYPE_MASK_VARIATION
        return v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            (type and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER &&
                v == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
    }

    private fun current() = service.currentInputConnection
        ?.getTextBeforeCursor(30, 0)?.toString()?.takeLastWhile { it.isLetter() } ?: ""

    fun suggest() {
        if (!prefs.getBoolean("suggest", true)) return
        val start = if (secret()) "" else current()
        val learned = prefs.all.keys.filter { it.startsWith("w_") }
            .sortedByDescending { prefs.getInt(it, 0) }.map { it.drop(2) }
        val found = (learned + common).distinct()
            .filter { it.startsWith(start, true) && it != start }.take(3)
        if (found != words) {
            words = found
            build()
        }
    }

    private fun learn() {
        val word = current().lowercase()
        if (word.length < 3 || secret() || !prefs.getBoolean("suggest", true)) return
        prefs.edit().putInt("w_$word", prefs.getInt("w_$word", 0) + 1).apply()
    }

    private fun build() {
        val top = letters("1234567890")
        val middle = if (symbols)
            listOf(letters("@#$%&-+()/"), letters("*\"':;!?_="))
        else
            listOf(letters("qwertyuiop"), letters("asdfghjkl"))
        val third = listOf(Key("⇧", 1.5f)) +
            letters(if (symbols) "<>[]{}~" else "zxcvbnm") +
            Key("⌫", 1.5f)
        val bottom = listOf(
            Key(if (symbols) "ABC" else "?123", 1.5f), Key(","), Key("😊"),
            Key("⚙"), Key("🌐"), Key("space", 3f), Key("."), Key("↵", 1.5f)
        )
        var all = middle + listOf(third, bottom)
        if (prefs.getBoolean("numbers", true) || symbols) all = listOf(top) + all
        if (emoji >= 0) all = emojiPages[emoji].map { row -> row.map { Key(it) } } +
            listOf(listOf(Key("ABC", 2f), Key("more", 2f), Key("space", 4f), Key("⌫", 2f)))
        else if (prefs.getBoolean("suggest", true))
            all = listOf(words.map { Key(it, word = true) }) + all
        rows = all
        rows.forEachIndexed { r, row ->
            row.forEachIndexed { i, key ->
                key.color = theme.fur[(r * 2 + i * i + i / 3) % theme.fur.size]
            }
        }
        if (width > 0) place()
        invalidate()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        setMeasuredDimension(
            MeasureSpec.getSize(widthSpec),
            (rows.size * (48 + prefs.getInt("size", 1) * 6) * d).toInt() + bottomInset
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        cache.clear()
        place()
    }

    private fun place() {
        val rowHeight = (height - bottomInset - 8 * d) / rows.size
        rows.forEachIndexed { r, row ->
            val total = row.sumOf { it.weight.toDouble() }.toFloat()
            val unit = (width - 8 * d) / maxOf(total, 10f)
            var x = (width - unit * total) / 2
            val y = 4 * d + r * rowHeight
            for (key in row) {
                key.box.set(
                    x + 2 * d, y + 4 * d,
                    x + unit * key.weight - 2 * d, y + rowHeight - 4 * d
                )
                x += unit * key.weight
            }
        }
    }

    // Draws one furry key once, then reuses the picture
    private fun furKey(w: Int, h: Int, color: Int): Bitmap =
        cache.getOrPut("$w,$h,$color") { furBitmap(d, w, h, color) }

    override fun onDraw(canvas: Canvas) {
        if (width == 0) return
        canvas.drawColor(theme.back)
        for (row in rows) for (key in row) {
            val b = key.box
            canvas.drawBitmap(
                furKey(b.width().toInt(), b.height().toInt(), key.color),
                b.left - 5 * d, b.top - 5 * d, null
            )
            val label = when {
                key.label == "space" -> "🌻  English  🌸"
                shift && key.label.length == 1 -> key.label.uppercase()
                else -> key.label
            }
            text.textSize = (if (label.length > 1 && !key.word) 15 else 21) * d
            // soft halo so letters stay readable on the fur
            text.setShadowLayer(4 * d, 0f, 0f, mix(key.color, theme.text, 0f))
            text.color = theme.text
            canvas.drawText(
                label, b.centerX(),
                b.centerY() - (text.ascent() + text.descent()) / 2, text
            )
            if (!symbols) decorations[key.label]?.let {
                text.textSize = 12 * d
                canvas.drawText(it, b.right - 7 * d, b.bottom - 2 * d, text)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val i = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(i)
                val y = event.getY(i)
                val key = rows.flatten().firstOrNull { it.box.contains(x, y) }
                if (key != null) {
                    if (prefs.getBoolean("vibrate", true)) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (key.word) {
                        val input = service.currentInputConnection
                        input?.deleteSurroundingText(current().length, 0)
                        input?.commitText(key.label + " ", 1)
                    } else press(key.label, event.getPointerId(i))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                if (event.getPointerId(i) == deletePointer) stopDelete()
            MotionEvent.ACTION_CANCEL -> stopDelete()
        }
        return true
    }

    private fun press(label: String, pointer: Int) {
        val input = service.currentInputConnection
        when (label) {
            "⇧" -> { shift = !shift; invalidate() }
            "?123" -> { symbols = true; shift = false; build(); requestLayout() }
            "ABC" -> {
                if (emoji >= 0) emoji = -1 else symbols = false
                build()
                requestLayout()
            }
            "😊" -> { emoji = 0; build(); requestLayout() }
            "more" -> { emoji = (emoji + 1) % emojiPages.size; build() }
            "⚙" -> service.startActivity(
                Intent(service, SettingsActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "🌐" -> (service.getSystemService(Context.INPUT_METHOD_SERVICE)
                    as InputMethodManager).showInputMethodPicker()
            "⌫" -> {
                stopDelete()
                deletePointer = pointer
                delete()
                handler.postDelayed(repeatDelete, 400)
            }
            "↵" -> if (!service.sendDefaultEditorAction(true))
                service.sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
            "space" -> { learn(); input?.commitText(" ", 1) }
            else -> {
                if (label in listOf(",", ".", "?", "!")) learn()
                input?.commitText(if (shift) label.uppercase() else label, 1)
                if (shift) { shift = false; invalidate() }
            }
        }
    }

    private fun delete() {
        val input = service.currentInputConnection ?: return
        if (input.getSelectedText(0).isNullOrEmpty())
            service.sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        else
            input.commitText("", 1)
    }

    private fun stopDelete() {
        handler.removeCallbacks(repeatDelete)
        deletePointer = -1
    }

    override fun onDetachedFromWindow() {
        stopDelete()
        super.onDetachedFromWindow()
    }
}

private fun mix(a: Int, b: Int, t: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
    )

private fun furBitmap(d: Float, w: Int, h: Int, color: Int): Bitmap {
            val pad = 5 * d
            val bitmap = Bitmap.createBitmap(
                (w + pad * 2).toInt(), (h + pad * 2).toInt(), Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bitmap)
            val random = Random(color + w * 31)
            val body = RectF(pad, pad, pad + w, pad + h)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            paint.color = mix(color, Color.BLACK, 0.12f)
            paint.setShadowLayer(3 * d, 0f, 2 * d, 0x66000000)
            canvas.drawRoundRect(body, 11 * d, 11 * d, paint)
            paint.clearShadowLayer()

            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            val path = Path()

            fun strand(x: Float, y: Float) {
                val dx = x - body.centerX()
                val dy = y - body.centerY()
                val far = hypot(dx, dy) + 1f
                val length = (3 + random.nextFloat() * 4) * d
                val endX = x + dx / far * length + (random.nextFloat() - 0.5f) * 4 * d
                val endY = y + dy / far * length + random.nextFloat() * 2 * d
                paint.color = if (random.nextFloat() < 0.65f)
                    mix(color, Color.WHITE, random.nextFloat() * 0.75f)
                else
                    mix(color, Color.BLACK, random.nextFloat() * 0.18f)
                paint.alpha = 210
                paint.strokeWidth = (0.4f + random.nextFloat() * 0.6f) * d
                path.reset()
                path.moveTo(x, y)
                path.quadTo(
                    (x + endX) / 2 + (random.nextFloat() - 0.5f) * 3 * d,
                    (y + endY) / 2 - random.nextFloat() * 2 * d,
                    endX, endY
                )
                canvas.drawPath(path, paint)
            }

            val count = (w * h / (d * d) * 0.8f).toInt()
            repeat(count) {
                strand(
                    body.left + 2 * d + random.nextFloat() * (w - 4 * d),
                    body.top + 2 * d + random.nextFloat() * (h - 4 * d)
                )
            }
            repeat(((w + h) / d).toInt()) {
                val x = body.left + random.nextFloat() * w
                val y = body.top + random.nextFloat() * h
                strand(x, if (it % 2 == 0) body.top + 2 * d else body.bottom - 3 * d)
                strand(if (it % 2 == 0) body.left + 2 * d else body.right - 2 * d, y)
            }
            return bitmap
}


class SettingsActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val d = resources.displayMetrics.density
        val prefs = getSharedPreferences("fluffy", Context.MODE_PRIVATE)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * d).toInt(), (48 * d).toInt(), (16 * d).toInt(), (48 * d).toInt())
        }
        fun title(t: String) = list.addView(TextView(this).apply {
            text = t
            textSize = 20f
            setPadding(0, (16 * d).toInt(), 0, (8 * d).toInt())
        })
        fun fur(t: String, color: Int, ink: Int, click: () -> Unit) =
            list.addView(Button(this).apply {
                text = t
                setTextColor(ink)
                background = BitmapDrawable(resources,
                    furBitmap(d, (300 * d).toInt(), (48 * d).toInt(), color))
                setOnClickListener { click() }
            }, LinearLayout.LayoutParams(-1, (60 * d).toInt()))
        val pink = c("#F4A6C0")
        val ink = c("#4A1F2E")

        title("Set up")
        fur("1. Turn on keyboard", pink, ink) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        fur("2. Choose Fluffy Keyboard", pink, ink) {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .showInputMethodPicker()
        }
        title("Themes")
        val names = listOf("Pink", "Purple", "Cream", "Green", "Navy", "Red", "Sky", "Black")
        themes.forEachIndexed { i, theme ->
            fur(names[i], theme.fur[0], theme.text) {
                prefs.edit().putInt("theme", i).apply()
                Toast.makeText(this, names[i] + " theme chosen", Toast.LENGTH_SHORT).show()
            }
        }
        title("Preferences")
        fun toggle(t: String, key: String) = list.addView(Switch(this).apply {
            text = t
            isChecked = prefs.getBoolean(key, true)
            setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean(key, on).apply() }
        })
        toggle("Number row", "numbers")
        toggle("Vibrate on key press", "vibrate")
        toggle("Word suggestions", "suggest")
        title("Key height")
        listOf("Short", "Medium", "Tall").forEachIndexed { i, name ->
            fur(name, c("#C9A7EE"), ink) {
                prefs.edit().putInt("size", i).apply()
                Toast.makeText(this, name + " keys chosen", Toast.LENGTH_SHORT).show()
            }
        }
        fur("Clear learned words", c("#FBE3EC"), ink) {
            val edit = prefs.edit()
            prefs.all.keys.filter { it.startsWith("w_") }.forEach { edit.remove(it) }
            edit.apply()
        }
        setContentView(ScrollView(this).apply { addView(list) })
    }
}
