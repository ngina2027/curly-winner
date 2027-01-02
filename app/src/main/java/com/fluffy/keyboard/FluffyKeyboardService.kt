package com.fluffy.keyboard

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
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
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class FluffyKeyboardService : InputMethodService() {
    private var view: FluffyView? = null

    private val clipboard by lazy { getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    private val copied = ClipboardManager.OnPrimaryClipChangedListener { saveClip() }

    override fun onCreate() {
        super.onCreate()
        clipboard.addPrimaryClipChangedListener(copied)
    }

    override fun onDestroy() {
        clipboard.removePrimaryClipChangedListener(copied)
        super.onDestroy()
    }

    private fun saveClip() {
        val clip = clipboard.primaryClip ?: return
        // skip anything marked private, such as copied passwords
        if (clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return
        if (clip.itemCount == 0) return
        val text = clip.getItemAt(0).text?.toString()?.take(2000) ?: return
        if (text.isBlank()) return
        val store = getSharedPreferences("clips", Context.MODE_PRIVATE)
        val all = (listOf(text) + readClips(this)).distinct().take(5)
        val edit = store.edit().clear().putLong("time", System.currentTimeMillis())
        all.forEachIndexed { i, t -> edit.putString("c$i", t) }
        edit.apply()
        view?.refresh()
    }
    override fun onCreateInputView(): View = FluffyView(this).also { view = it }
    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        view?.reload()
    }
    override fun onUpdateSelection(a: Int, b: Int, c: Int, e: Int, f: Int, g: Int) {
        super.onUpdateSelection(a, b, c, e, f, g)
        view?.suggestSoon()
    }
}

private class Theme(val back: Int, val fur: IntArray, val text: Int)

private fun c(hex: String) = Color.parseColor(hex)

private val common = ("the and you that for are with have this not but was can what all " +
    "your when there how will about good morning night thank thanks please hello okay " +
    "love today tomorrow school home come going want need know see time just like").split(" ")

private val emojiPages = listOf(
    "😀😂🤣😊😍🥰😘😎🤔😴😭😡🥳😇🙈🙏👍👎👏💪❤💕💔✨🔥🎉🌸🌻🌹🎂",
    "😃😄😁😆😅🙂😉😋😜🤪😝🤑🤭🤫🤨😐😑😶😏😒🙄😬😌😔😪🤤😷🤒🤕🤢",
    "🤮🥵🥶🥴😵🤯🤠🥳😕😟🙁😮😯😲😳🥺😦😧😨😰😥😢😱😖😣😞😓😩😫🥱",
    "👋🤚✋🖖👌🤏🤞🤟🤘🤙👈👉👆👇✊👊🤛🤜🙌👐🤲🤝💅🤳👀👄👶👧👦👩",
    "💘💝💖💗💓💞💕💟💔🧡💛💚💙💜🤎🖤🤍💯💢💥💫💦💨💬💭💤🎀🎁🎈🎊",
    "🍏🍐🍊🍋🍌🍈🍒🍑🥭🍍🥥🥝🍅🍆🌽🥕🍞🧀🍗🍔🍟🍕🌭🌮🍜🍝🍣🍦🍪🧁",
    "🐭🐹🐯🦁🐮🐷🐵🐔🐧🐤🦆🦅🦉🐺🐗🐴🦄🐛🐌🐞🐜🐙🦑🦀🐠🐬🐳🐘🦒🐑",
    "🚗🚕🚌🏎🚓🚑🚒🚲🛵🚂🚀🚁🚤🚢🏠🏡🏫🏥🏦⛪🕌🗼🗽🌋🏕🌅🌄🌃🌉🎡",
    "⚽🏀🏈⚾🎾🏐🏉🎱🏓🏸🥅⛳🏹🎣🥊🥋🎽🛹🎿🏆🥇🥈🥉🎮🎲🧩🎨🎬🎤🎧",
    "📱💻⌚📷📹📺📻⏰🔋🔌💡🔦💸💵💳💎🔧🔨🔑🚪🛏🛁🧼🧹🧺📚✏📌📎✅",
    "🌵🎄🌲🌳🌴🌱🌿🍀🎍🍃🍂🍁🍄🌾💐🌷🌹🥀🌺🌸🌼🌻🌞🌝🌚🌍💧🌊🔥🌈",
    "🐶🐱🐰🐻🐼🐨🦊🐸🐥🦋🐝🐢🍎🍓🍇🍉🥑🍰🍩🍫☕⚽🎵📚🚗✈🌈⭐🌙☀"
).map { page ->
    page.codePoints().toArray().map { String(Character.toChars(it)) }.chunked(10)
}

private val allEmojiPages = emojiPages + listOf(0x1F600..0x1F64F, 0x1F90C..0x1F9FF,
    0x1F400..0x1F4FF, 0x1F300..0x1F3F0, 0x1F680..0x1F6FF, 0x1FA70..0x1FAF8, 0x2600..0x26FF)
    .flatMap { range ->
        val paint = Paint()
        range.map { String(Character.toChars(it)) }.filter { paint.hasGlyph(it) }
            .chunked(10).chunked(3)
    }

private val emojiFor = ("love=❤ happy=😄 sad=😢 laugh=😂 haha=😂 lol=🤣 cry=😭 angry=😡 " +
    "hello=👋 hi=👋 bye=👋 thanks=🙏 thank=🙏 please=🙏 pray=🙏 good=👍 okay=👌 yes=✅ no=❌ " +
    "morning=🌞 night=🌙 sleep=😴 food=🍲 eat=🍽 tea=🍵 coffee=☕ cake=🍰 birthday=🎂 " +
    "party=🎉 school=🏫 book=📚 home=🏠 car=🚗 work=💼 money=💰 phone=📱 music=🎵 game=🎮 " +
    "rain=🌧 sun=☀ flower=🌸 dog=🐶 cat=🐱 baby=👶 fire=🔥 star=⭐ kiss=😘 hug=🤗 " +
    "sorry=😔 cool=😎 sick=🤒 tired=😩 wow=😮 god=🙏 christmas=🎄 year=🎆")
    .split(" ").associate { it.substringBefore("=") to it.substringAfter("=") }

private val fontNames = listOf("Elegant", "Handwriting", "Casual", "Classic", "Typewriter", "Bold", "System")
private val fonts = listOf(
    Typeface.create("serif", Typeface.ITALIC),
    Typeface.create("cursive", Typeface.BOLD),
    Typeface.create("casual", Typeface.NORMAL),
    Typeface.create("serif", Typeface.NORMAL),
    Typeface.create("serif-monospace", Typeface.NORMAL),
    Typeface.DEFAULT_BOLD,
    Typeface.DEFAULT
)

private val patternNames = listOf("Mixed", "Row stripes", "Column stripes", "Checker", "Two-tone", "One colour", "Gradient")

private fun whiteFur(context: Context): Bitmap? = try {
    val all = context.assets.open("furs.png").use { BitmapFactory.decodeStream(it) }
    Bitmap.createBitmap(all, all.width / 2, 0, all.width / 4, all.height / 4)
} catch (e: java.io.IOException) {
    null
}

private val baseThemes = listOf(
    Theme(c("#8E3F5F"), intArrayOf(c("#F4A6C0"), c("#FBE3EC"), c("#F3B49B")), c("#4A1F2E")),
    Theme(c("#6B3A86"), intArrayOf(c("#C9A7EE"), c("#F6EFFF"), c("#F2A9DA")), c("#35184A")),
    Theme(c("#9C8540"), intArrayOf(c("#FFF3C4"), c("#A9CBF5"), c("#FFFBEA")), c("#3B3418")),
    Theme(c("#5E8F3C"), intArrayOf(c("#CDEBAA"), c("#FAFFF2"), c("#F8D49A")), c("#2B401A")),
    Theme(c("#101433"), intArrayOf(c("#2E3F86"), c("#4B2A6E"), c("#27335F")), c("#FFFFFF")),
    Theme(c("#B23A48"), intArrayOf(c("#FFB3B8"), c("#FFF0F0"), c("#F47C86")), c("#4A0E15")),
    Theme(c("#2E7C8F"), intArrayOf(c("#A8E6EF"), c("#F0FDFF"), c("#BFD7FF")), c("#0E3640")),
    Theme(c("#000000"), intArrayOf(c("#0C0C0C"), c("#161616"), c("#050505")), c("#FFFFFF")),
    Theme(c("#8A5A5F"), intArrayOf(c("#F7C6B7"), c("#FBE6DA"), c("#E8A598")), c("#4A2326")),
    Theme(c("#3B2A22"), intArrayOf(c("#A8E8C8"), c("#8A5A44"), c("#D9F7E8")), c("#1E1410")),
    Theme(c("#D9705A"), intArrayOf(c("#FFD0B0"), c("#FFF0E0"), c("#FFAE8A")), c("#4A1C0E")),
    Theme(c("#0B0A2A"), intArrayOf(c("#6A4FD0"), c("#3B6FD8"), c("#B25BD0")), c("#FFFFFF")),
    Theme(c("#FF5FA2"), intArrayOf(c("#8FE3FF"), c("#FFC2E2"), c("#FFF27A")), c("#5A1140")),
    Theme(c("#7B6FB0"), intArrayOf(c("#FFD6E8"), c("#D6F0FF"), c("#E8FFD6")), c("#33284D")),
    Theme(c("#C9AD93"), intArrayOf(c("#6B3F26"), c("#F7F1EA"), c("#D9BFA0")), c("#3A1F10")),
    Theme(c("#7A1F4F"), intArrayOf(c("#F28DB2"), c("#FFF1EC"), c("#8E1F55")), c("#4A0E2C")),
    Theme(c("#05070C"), intArrayOf(c("#D5DEE4"), c("#1C2735"), c("#9C5A32")), c("#101820")),
    Theme(c("#0D0612"), intArrayOf(c("#121016"), c("#F1ECF0"), c("#8B45C4")), c("#1A0828")),
    Theme(c("#E8743B"), intArrayOf(c("#F37BB5"), c("#FFD23F"), c("#8FD3C1")), c("#4A1236")),
    Theme(c("#12225A"), intArrayOf(c("#FFE500"), c("#EC1E86"), c("#14509E")), c("#1B1030")),
    Theme(c("#6A1038"), intArrayOf(c("#14B8D8"), c("#FF1F8E"), c("#FFC400")), c("#260A18")),
    Theme(c("#8E1B0A"), intArrayOf(c("#2DBE91"), c("#F0461A"), c("#FFC2A6")), c("#2A0A04")),
    Theme(c("#B8370A"), intArrayOf(c("#FF7A1A"), c("#FFA24A"), c("#F2561D")), c("#3A1204")),
    Theme(c("#5B21A6"), intArrayOf(c("#22D3D8"), c("#C55AD8"), c("#7FE7E4")), c("#22063F")),
    Theme(c("#4B5BD6"), intArrayOf(c("#9B8CF5"), c("#72C9F7"), c("#E79AE8")), c("#1D1450")),
    Theme(c("#F2D27A"), intArrayOf(c("#FFEFB0"), c("#FFF6CF"), c("#FFE58F")), c("#6B4A10")),
    Theme(c("#A82A05"), intArrayOf(c("#FF7A10"), c("#FF9426"), c("#F55A0A")), c("#3A1000")),
    Theme(c("#E8334F"), intArrayOf(c("#FFD81A"), c("#1FB8E0"), c("#FF5C8F")), c("#3A0A20")),
    Theme(c("#3B1450"), intArrayOf(c("#FFD36E"), c("#FF6F91"), c("#8E5BD9")), c("#2A0C30"))
)

private fun hsv(h: Int, sat: Float, value: Float) =
    Color.HSVToColor(floatArrayOf(((h % 360 + 360) % 360).toFloat(), sat, value))

private val themes: List<Theme> = baseThemes + (0 until 200 - baseThemes.size).map { n ->
    val h = n * 47
    when (n % 6) {
        0 -> Theme(hsv(h, 0.5f, 0.6f), intArrayOf(hsv(h, 0.3f, 1f), hsv(h, 0.1f, 1f), hsv(h + 30, 0.35f, 1f)), hsv(h, 0.8f, 0.25f))
        1 -> Theme(hsv(h + 180, 0.7f, 0.3f), intArrayOf(hsv(h, 0.85f, 1f), hsv(h + 120, 0.8f, 0.95f), hsv(h + 240, 0.7f, 1f)), hsv(h, 0.6f, 0.15f))
        2 -> Theme(hsv(h, 0.8f, 0.15f), intArrayOf(hsv(h, 0.75f, 0.55f), hsv(h + 40, 0.7f, 0.45f), hsv(h - 40, 0.6f, 0.65f)), Color.WHITE)
        3 -> Theme(hsv(h, 0.65f, 0.45f), intArrayOf(hsv(h, 0.4f, 1f), hsv(h, 0.4f, 1f), hsv(h, 0.4f, 1f)), hsv(h, 0.9f, 0.2f))
        4 -> Theme(hsv(h, 0.2f, 0.95f), intArrayOf(hsv(h, 0.6f, 0.9f), hsv(h + 25, 0.45f, 1f), hsv(h + 50, 0.3f, 1f)), hsv(h, 0.9f, 0.2f))
        else -> Theme(hsv(h + 200, 0.5f, 0.7f), intArrayOf(hsv(h, 0.25f, 1f), hsv(h + 90, 0.25f, 1f), hsv(h + 180, 0.25f, 1f)), hsv(h, 0.7f, 0.25f))
    }
}

private fun readClips(context: Context): List<String> {
    val store = context.getSharedPreferences("clips", Context.MODE_PRIVATE)
    return (0..4).mapNotNull { store.getString("c$it", null) }
}

private fun short(t: String, n: Int) =
    t.replace('\n', ' ').let { if (it.length > n) it.take(n) + "…" else it }

private class Key(val label: String, val weight: Float = 1f, val word: Boolean = false,
                  val paste: String? = null) {
    val box = RectF()
    var color = 0
}

private class FluffyView(c: Context, store: String = "fluffy") : View(c) {
    private val service get() = context as InputMethodService
    private val preview get() = context !is InputMethodService
    private val d = resources.displayMetrics.density
    private val prefs = context.getSharedPreferences(store, Context.MODE_PRIVATE)
    private var themeIndex = prefs.getInt("theme", 0) % themes.size
    private val theme get() = themes[themeIndex]
    private var shift = false
    private var symbols = false
    private var emoji = -1
    private var panel = 0
    private var clipPage = false
    private var hint = listOf("😊", "😂", "💕")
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

    fun refresh() {
        themeIndex = prefs.getInt("theme", 0) % themes.size
        build()
        requestLayout()
    }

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

    private val later = Runnable { suggest() }

    fun suggestSoon() {
        handler.removeCallbacks(later)
        handler.postDelayed(later, 180)
    }

    fun suggest() {
        val start = if (secret()) "" else current()
        if (!prefs.getBoolean("suggest", true)) return
        val last = service.currentInputConnection?.getTextBeforeCursor(30, 0)?.toString()
            ?.trimEnd()?.takeLastWhile { it.isLetter() }?.lowercase() ?: ""
        val mood = mapOf("❤" to "❤😍🥰", "😄" to "😄😁🤗", "😢" to "😢😭🥺", "😂" to "😂🤣😆",
            "🙏" to "🙏🤲💛", "👋" to "👋🤗😊", "🌞" to "🌞🌻☕", "🌙" to "🌙😴💤", "🎂" to "🎂🎉🎁")
        val general = listOf("😊😂💕", "🥰👍✨", "😘🙌🌸", "😎🔥💯")
        val match = emojiFor[last]
        val set = if (match != null) mood[match] ?: (match + "✨😊") else general[last.length % 4]
        val icons = set.codePoints().toArray().map { String(Character.toChars(it)) }
        val before = service.currentInputConnection?.getTextBeforeCursor(60, 0)?.toString()
            ?.lowercase()?.split(Regex("[^a-z]+"))?.filter { it.isNotEmpty() } ?: listOf()
        val previous = if (start.isEmpty()) before.lastOrNull() else before.dropLast(1).lastOrNull()
        val next = if (secret() || previous == null || !prefs.getBoolean("predict", true)) listOf()
            else prefs.all.keys.filter { it.startsWith("n_${previous}_") }
                .sortedByDescending { prefs.getInt(it, 0) }.map { it.substringAfterLast("_") }
        val learned = prefs.all.keys.filter { it.startsWith("w_") }
            .sortedByDescending { prefs.getInt(it, 0) }.map { it.drop(2) }
        val found = (next + learned + common).distinct()
            .filter { it.startsWith(start, true) && it != start }.take(3)
        if (found != words || icons != hint) {
            hint = icons
            words = found
            build()
        }
    }

    private fun learn() {
        val word = current().lowercase()
        if (word.length < 3 || secret() || !prefs.getBoolean("suggest", true)) return
        prefs.edit().putInt("w_$word", prefs.getInt("w_$word", 0) + 1).apply()
        val previous = service.currentInputConnection?.getTextBeforeCursor(60, 0)?.toString()
            ?.lowercase()?.split(Regex("[^a-z]+"))?.filter { it.isNotEmpty() }
            ?.dropLast(1)?.lastOrNull() ?: return
        val pair = "n_${previous}_$word"
        prefs.edit().putInt(pair, prefs.getInt(pair, 0) + 1).apply()
    }

    // text copied in the last minute and not yet pasted
    private fun recent(): String? {
        if (preview || secret()) return null
        val time = context.getSharedPreferences("clips", Context.MODE_PRIVATE).getLong("time", 0)
        return if (System.currentTimeMillis() - time < 60_000) readClips(context).firstOrNull() else null
    }

    private fun strip(): List<Key> = when {
        panel == 1 -> listOf("◀", "Theme", "Pattern", "Font", "Paste▾", "Clips", "Size", "🌐", "⚙").map { Key(it) }
        panel == 2 -> listOf("◀", "Copy", "Cut", "Paste", "All").map { Key(it) }
        panel == 3 -> listOf("◀", "Lower", "Taller", "Middle", "Left", "Right", "Full", "Half", "Thirds").map { Key(it) }
        recent() != null -> recent()!!.let {
            listOf(Key("☰"), Key("📋 " + short(it, 18), 5f, true, it)) +
                words.take(2).map { w -> Key(w, 2.5f, true) }
        }
        prefs.getBoolean("suggest", true) ->
            listOf(Key("☰")) + words.map { Key(it, 3f, true) } +
                if (prefs.getBoolean("emojis", true)) hint.map { Key(it, 1.2f, true, it) }
                else listOf(Key("😊"))
        else -> listOf(Key("☰"), Key("😊"))
    }

    private fun edit(action: Int) {
        service.currentInputConnection?.performContextMenuAction(action)
    }

    private fun resize(name: String, value: Int) {
        prefs.edit().putInt(name, value).apply()
        place()
        requestLayout()
        invalidate()
    }

    private fun build() {
        text.typeface = fonts[prefs.getInt("font", 0)]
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
            Key("space", 4f), Key("."), Key("↵", 1.5f)
        )
        var all = middle + listOf(third, bottom)
        if (prefs.getBoolean("numbers", true) || symbols) all = listOf(top) + all
        if (emoji >= 0) all = allEmojiPages[emoji].map { row -> row.map { Key(it) } } +
            listOf(listOf(Key("ABC", 2f), Key("more", 2f), Key("space", 4f), Key("⌫", 2f)))
        else all = listOf(strip()) + all
        if (clipPage) {
            val clips = readClips(context)
            val items = if (clips.isEmpty()) listOf(listOf(Key("Nothing copied yet", 10f)))
                else clips.map { listOf(Key(short(it, 32), 10f, true, it)) }
            all = items + listOf(listOf(Key("ABC", 3f), Key("Clear", 4f), Key("⌫", 3f)))
        }
        rows = all
        rows.forEachIndexed { r, row ->
            row.forEachIndexed { i, key ->
                val special = key.label.length > 1 || key.label in listOf("⇧", "⌫", "↵")
                val n = when (prefs.getInt("pattern", 0)) {
                    1 -> r
                    2 -> i
                    3 -> (r + i) % 2
                    4 -> if (special) 2 else 1
                    5 -> 0
                    else -> r * 2 + i * i + i / 3
                }
                key.color = theme.fur[n % theme.fur.size]
                if (prefs.getInt("pattern", 0) == 6) {
                    val at = (i.toFloat() / maxOf(row.size - 1, 1) +
                        r.toFloat() / maxOf(rows.size - 1, 1)) / 2
                    key.color = if (at < 0.5f) mix(theme.fur[0], theme.fur[1], at * 2)
                        else mix(theme.fur[1], theme.fur[2], (at - 0.5f) * 2)
                }
            }
        }
        if (width > 0) place()
        invalidate()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        setMeasuredDimension(
            MeasureSpec.getSize(widthSpec),
            run {
                val column = (MeasureSpec.getSize(widthSpec) - 8 * d) / 10
                val scale = 0.94f + prefs.getInt("size", 1) * 0.06f
                val limit = resources.displayMetrics.heightPixels * (if (preview) 0.34f else 0.62f)
                minOf((rows.size * column * 1.12f * scale + 8 * d).toInt(), limit.toInt()) +
                    bottomInset
            }
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldW: Int, oldH: Int) {
        cache.clear()
        place()
    }

    private fun place() {
        val mode = prefs.getInt("mode", 0)
        val parts = when (mode) { 4 -> 2; 5 -> 3; else -> 1 }
        val space = width * (if (parts == 2) 0.16f else 0.08f)
        val span = when {
            parts > 1 -> width - space * (parts - 1)
            mode == 0 -> width.toFloat()
            else -> width * 0.82f
        }
        val left = when (mode) { 1 -> (width - span) / 2; 3 -> width - span; else -> 0f }
        val side = 0.1f + (2 - prefs.getInt("gap", 2)) * 0.02f
        val rowHeight = (height - bottomInset - 8 * d) / rows.size
        rows.forEachIndexed { r, row ->
            val total = row.sumOf { it.weight.toDouble() }.toFloat()
            val fit = (span - 8 * d) / maxOf(total, 10f)
            // never let a key become much wider than it is tall
            val unit = if (parts == 1) minOf(fit, rowHeight / 1.12f) else fit
            var x = left + (span - unit * total) / 2
            val y = 4 * d + r * rowHeight
            for (key in row) {
                key.box.set(
                    x + unit * side, y + rowHeight * (side + 0.01f),
                    x + unit * key.weight - unit * side,
                    y + rowHeight * (1 - side - 0.01f)
                )
                // move each key into its section; the space bar stretches across
                val strip = r == 0 && emoji < 0
                if (parts > 1 && !clipPage && !strip) {
                    fun shift(at: Float) =
                        (at / (span / parts)).toInt().coerceIn(0, parts - 1) * space
                    if (key.label == "space") {
                        key.box.left += shift(key.box.left)
                        key.box.right += shift(key.box.right)
                    } else key.box.offset(shift(key.box.centerX()), 0f)
                }
                x += unit * key.weight
            }
        }
    }

    // Draws one furry key once, then reuses the picture
    private val texture: Bitmap? by lazy { whiteFur(context) }
    private val plush: Bitmap? by lazy {
        try {
            context.assets.open("plush.png").use { BitmapFactory.decodeStream(it) }
        } catch (e: java.io.IOException) {
            null
        }
    }

    // tints the fur picture; wide keys stretch only their middle
    private fun pictureKey(fur: Bitmap, w: Int, h: Int, color: Int): Bitmap {
        val pad = 9 * d
        val out = Bitmap.createBitmap(
            (w + pad * 2).toInt(), (h + pad * 2).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = PorterDuffColorFilter(
            mix(color, Color.WHITE, 0.12f), PorterDuff.Mode.MULTIPLY)
        val mx = w * 0.095f
        val my = h * 0.095f
        val to = RectF(pad - mx, pad - my, pad + w + mx, pad + h + my)
        if (w <= h * 1.3f) canvas.drawBitmap(fur, null, to, paint)
        else {
            val cut = fur.width / 3
            val end = minOf(to.height() * fur.width / fur.height / 3, to.width() / 2)
            val xs = floatArrayOf(to.left, to.left + end, to.right - end, to.right)
            for (i in 0..2) canvas.drawBitmap(fur,
                Rect(cut * i, 0, cut * (i + 1), fur.height),
                RectF(xs[i], to.top, xs[i + 1], to.bottom), paint)
        }
        return out
    }

    private val sheet: Bitmap? by lazy {
        try {
            context.assets.open("furs.png").use { BitmapFactory.decodeStream(it) }
        } catch (e: java.io.IOException) {
            null
        }
    }

    // which picture fur a key wears; -1 means the theme colours
    private fun tileFor(b: RectF): Int {
        val style = prefs.getInt("fur", 0)
        return when {
            style == 0 || sheet == null -> -1
            style <= 16 -> style - 1
            style >= 18 -> style - 2
            else -> ((b.centerX() / b.width()).toInt() + (b.top / b.height()).toInt() * 5) % 16
        }
    }

    private fun tileKey(all: Bitmap, w: Int, h: Int, tile: Int): Bitmap {
        val pad = 9 * d
        val out = Bitmap.createBitmap(
            (w + pad * 2).toInt(), (h + pad * 2).toInt(), Bitmap.Config.ARGB_8888)
        val cw = all.width / 4
        val ch = all.height / 4
        val x = tile % 4 * cw
        val y = tile / 4 * ch
        val mx = w * 0.07f
        val my = h * 0.07f
        Canvas(out).drawBitmap(all, Rect(x, y, x + cw, y + ch),
            RectF(pad - mx, pad - my, pad + w + mx, pad + h + my),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private val namedFurs = listOf(
        listOf("#FF5A6E", "#D6203F"), listOf("#7FE0DA", "#1D9E9B"),
        listOf("#FFE89A", "#E0A526"), listOf("#E8D5FF", "#B99AF0"),
        listOf("#3A3F8F", "#7A3E9D", "#1B1F4B"), listOf("#8E1F45", "#3A0A1C"),
        listOf("#FFD36E", "#FF7E8A", "#A866C9"), listOf("#9BF0C8", "#6CC6F2", "#B79CF5"),
        listOf("#FF8FB8", "#FFFFFF"), listOf("#FFFFFF", "#FF7FB0"),
        listOf("#FFC1DE", "#BDE3FF"), listOf("#1FB5A8", "#2563C9", "#7B3FB5"),
        listOf("#7FD8FF", "#8A6CF5", "#F08BE8", "#6FA8FF", "#A98BFF")
    )

    private val extraFurs = namedFurs + (0 until 120).map { n ->
        val h = n * 53
        val sat = floatArrayOf(0.35f, 0.75f, 0.9f)[n / 40]
        val value = if (n % 5 == 4) 0.55f else 1f
        listOf(hsv(h, sat, value), hsv(h + 45 + n % 3 * 60, sat * 0.6f, value))
            .map { String.format("#%06X", it and 0xFFFFFF) }
    }

    fun furColours(extra: Int) = extraFurs[extra].map { c(it) }.toIntArray()

    private fun darkTile(tile: Int): Boolean {
        if (tile < 16) return tile == 3 || tile == 15
        val first = c(extraFurs[tile - 16][0])
        return Color.red(first) * 3 + Color.green(first) * 6 + Color.blue(first) < 1200
    }

    // colours the white fur with a gradient, stripes or dots
    private fun paintedKey(all: Bitmap, w: Int, h: Int, extra: Int): Bitmap {
        val out = tileKey(all, w, h, 2)
        val canvas = Canvas(out)
        val colours = extraFurs[extra].map { c(it) }.toIntArray()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        val kind = when {
            extra == 8 -> 1
            extra == 9 -> 2
            extra < 13 -> 0
            else -> extra % 4
        }
        paint.shader = when (kind) {
            1 -> LinearGradient(0f, 0f, 7 * d, 7 * d,
                intArrayOf(colours[0], colours[0], colours[1], colours[1]),
                floatArrayOf(0f, 0.5f, 0.5f, 1f), Shader.TileMode.REPEAT)
            3 -> RadialGradient(out.width / 2f, out.height / 2f, out.width * 0.6f,
                colours, null, Shader.TileMode.CLAMP)
            2 -> {
                val spot = (12 * d).toInt()
                val dots = Bitmap.createBitmap(spot, spot, Bitmap.Config.ARGB_8888)
                Canvas(dots).apply {
                    drawColor(colours[0])
                    drawCircle(spot / 2f, spot / 2f, spot * 0.3f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colours[1] })
                }
                BitmapShader(dots, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            }
            else -> LinearGradient(0f, 0f, out.width * 0.6f, out.height.toFloat(),
                colours, null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), paint)
        return out
    }

    // trims a picture key to the chosen button shape
    private fun shaped(key: Bitmap, w: Int, h: Int, shape: Int): Bitmap {
        if (shape == 0) return key
        val pad = 9 * d
        val mask = Bitmap.createBitmap(key.width, key.height, Bitmap.Config.ARGB_8888)
        val edge = Paint(Paint.ANTI_ALIAS_FLAG)
        edge.maskFilter = BlurMaskFilter(2 * d, BlurMaskFilter.Blur.NORMAL)
        val body = RectF(pad - d, pad - d, pad + w + d, pad + h + d)
        Canvas(mask).drawPath(keyShape(body, shape, d), edge)
        val trim = Paint()
        trim.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        Canvas(key).drawBitmap(mask, 0f, 0f, trim)
        return key
    }

    private fun furKey(w: Int, h: Int, color: Int, tile: Int): Bitmap {
        val cut = prefs.getInt("shape", 0)
        val all = sheet
        if (tile >= 0 && all != null)
            return cache.getOrPut("$w,$h,t$tile,$cut") {
                shaped(if (tile < 16) tileKey(all, w, h, tile) else paintedKey(all, w, h, tile - 16), w, h, cut)
            }
        val shape = prefs.getInt("shape", 0)
        return cache.getOrPut("$w,$h,$color,$shape") {
            val soft = plush
            val picture = if (soft == null) texture else Bitmap.createBitmap(
                soft, if (shape == 5) soft.width / 2 else 0, 0, soft.width / 2, soft.height)
            if (picture != null && soft != null && shape == 5) pictureKey(picture, w, h, color)
            else if (picture != null) shaped(pictureKey(picture, w, h, color), w, h, shape)
            else furBitmap(d, w, h, color, shape)
        }
    }

    private val petal = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun ring(canvas: Canvas, x: Float, y: Float, size: Float, count: Int,
                     colour: String, turn: Float) {
        petal.color = c(colour)
        for (i in 0 until count) {
            canvas.save()
            canvas.rotate(turn + i * 360f / count, x, y)
            canvas.drawOval(x - size * 0.2f, y - size, x + size * 0.2f, y, petal)
            canvas.restore()
        }
    }

    private fun leaves(canvas: Canvas, x: Float, y: Float, size: Float) {
        ring(canvas, x, y, size * 1.4f, 3, "#5E8F3C", 110f)
    }

    private fun sunflower(canvas: Canvas, x: Float, y: Float, size: Float) {
        leaves(canvas, x, y, size)
        ring(canvas, x, y, size * 1.15f, 14, "#F2A900", 0f)
        ring(canvas, x, y, size * 0.95f, 14, "#FFD43B", 13f)
        petal.color = c("#6B3F16")
        canvas.drawCircle(x, y, size * 0.42f, petal)
    }

    private fun rose(canvas: Canvas, x: Float, y: Float, size: Float) {
        leaves(canvas, x, y, size)
        listOf("#D94F7C", "#F07FA3", "#F8AFC5").forEachIndexed { i, colour ->
            petal.color = c(colour)
            val reach = size * (0.7f - i * 0.2f)
            for (p in 0..5) canvas.drawCircle(
                x + cos(p * 1.047f + i) * reach, y + sin(p * 1.047f + i) * reach,
                size * (0.48f - i * 0.08f), petal)
        }
        petal.color = c("#FFD54F")
        canvas.drawCircle(x, y, size * 0.22f, petal)
    }

    // one pair of decorations for each theme, in the same order as the themes
    private val styles = listOf(
        "🎀" to "💗", "🦋" to "💜", "🍰" to "🍓", "🍀" to "🐝",
        "🌙" to "⭐", "❤️" to "🌹", "☁️" to "🌈", "🎀" to "🤍", "💎" to "🌸", "🍫" to "🍃", "🍑" to "🧸", "🪐" to "💫", "🍭" to "🧁", "🦄" to "🌈", "🤎" to "🧸", "💗" to "🎀", "🤍" to "❄", "💜" to "✨", "🍬" to "🍭", "💛" to "💙", "🎈" to "🌈", "💚" to "🧡", "🧡" to "🍊", "💎" to "💜", "🦄" to "💫", "🎀" to "🤍", "🧡" to "🔥", "💛" to "💙", "🌅" to "💖")

    private fun emojiAt(canvas: Canvas, mark: String, x: Float, y: Float, size: Float, alpha: Int) {
        petal.color = Color.BLACK
        petal.alpha = alpha
        petal.textAlign = Paint.Align.CENTER
        petal.textSize = size * 2.1f
        canvas.drawText(mark, x, y + size * 0.75f, petal)
    }

    private fun decorate(canvas: Canvas, which: Int, x: Float, y: Float, size: Float) {
        val pair = styles[themeIndex % styles.size]
        emojiAt(canvas, if (which == 0) pair.first else pair.second, x, y, size, 255)
    }

    private var photoPath = ""
    private var photo: Bitmap? = null

    private fun drawExtra(canvas: Canvas, bg: Int) {
        if (bg == 12) {
            val path = prefs.getString("photo", "") ?: ""
            if (path != photoPath) {
                photoPath = path
                photo = BitmapFactory.decodeFile(path)
            }
            val picture = photo ?: return
            // fill the keyboard without stretching the picture
            val scale = maxOf(width.toFloat() / picture.width, height.toFloat() / picture.height)
            val w = picture.width * scale
            val h = picture.height * scale
            canvas.drawBitmap(picture, null,
                RectF((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2),
                Paint(Paint.FILTER_BITMAP_FLAG))
            return
        }
        if (bg >= 13) {
            val n = bg - 13
            val h = n * 41
            val deep = n % 3 == 2
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val shades = intArrayOf(hsv(h, if (deep) 0.8f else 0.35f, if (deep) 0.25f else 1f),
                hsv(h + 60, if (deep) 0.7f else 0.5f, if (deep) 0.5f else 1f), hsv(h + 130, 0.5f, 0.75f))
            paint.shader = LinearGradient(0f, 0f, if (n % 2 == 0) width.toFloat() else 0f,
                height.toFloat(), shades, null, Shader.TileMode.CLAMP)
            canvas.drawPaint(paint)
            paint.shader = null
            val marks = listOf("🌸", "⭐", "🤍", "🦋", "🎀", "✨", "🍓", "☁️", "🌙", "🐾")
            val random = Random(bg)
            repeat(36) {
                val x = random.nextFloat() * width
                val y = random.nextFloat() * height
                val size = (5 + random.nextFloat() * 14) * d
                if (n % 4 == 0) {
                    paint.color = Color.WHITE
                    paint.alpha = 40 + random.nextInt(70)
                    canvas.drawCircle(x, y, size * 1.6f, paint)
                } else emojiAt(canvas, marks[n % marks.size], x, y, size * 0.7f, 150)
            }
            return
        }
        val colours = when (bg) {
            7 -> listOf("#FFECD2", "#FCB69F", "#E8A87C")
            8 -> listOf("#E0FFF4", "#A8EDEA", "#FED6E3")
            9 -> listOf("#41295A", "#8E2D6B", "#2F0743")
            10 -> listOf("#FFD1DC", "#FF9BB8", "#E86A92")
            else -> listOf("#C3B1FF", "#9AD0F5", "#B5F0D0")
        }.map { c(it) }.toIntArray()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
            colours, null, Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        if (bg < 10) return
        val gap = 34 * d
        for (row in 0..(height / gap).toInt()) for (col in 0..(width / gap).toInt()) {
            val x = col * gap + (row % 2) * gap / 2
            val y = row * gap
            if (bg == 10) emojiAt(canvas, "🤍", x, y, 7 * d, 150)
            else {
                petal.color = Color.WHITE
                petal.alpha = 130
                canvas.drawCircle(x, y, 6 * d, petal)
            }
        }
    }

    private fun drawBackground(canvas: Canvas) {
        val bg = prefs.getInt("bg", 0)
        canvas.drawColor(theme.back)
        if (bg == 0) {
            listOf(0.12f to 0.3f, 0.62f to 0.52f, 0.35f to 0.9f, 0.9f to 0.75f).forEach {
                emojiAt(canvas, styles[themeIndex % styles.size].second,
                    it.first * width, it.second * height, 10 * d, 110)
            }
            return
        }
        if (bg >= 7) {
            drawExtra(canvas, bg)
            return
        }
        val colours = when (bg) {
            1 -> intArrayOf(c("#FF9A8B"), c("#FF6A88"), c("#B06AB3"))
            2 -> intArrayOf(c("#A18CD1"), c("#FBC2EB"), c("#A6C1EE"))
            3 -> intArrayOf(c("#43CEA2"), c("#2F80ED"), c("#185A9D"))
            4 -> intArrayOf(c("#D4FC79"), c("#96E6A1"), c("#5BB98C"))
            5 -> intArrayOf(c("#FFDEE9"), c("#FFB6D0"), c("#D97BA6"))
            else -> intArrayOf(c("#0F0C29"), c("#302B63"), c("#24243E"))
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
            colours, null, Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
        if (bg < 4) return
        val random = Random(bg)
        repeat(45) {
            val x = random.nextFloat() * width
            val y = random.nextFloat() * height
            val size = (4 + random.nextFloat() * 7) * d
            if (bg == 6) {
                paint.color = Color.WHITE
                canvas.drawCircle(x, y, size / 5, paint)
            } else {
                paint.color = if (it % 2 == 0) Color.WHITE else c("#FF8FB8")
                for (p in 0..4) canvas.drawCircle(
                    x + cos(p * 1.2566f) * size, y + sin(p * 1.2566f) * size, size * 0.7f, paint)
                paint.color = c("#FFD54F")
                canvas.drawCircle(x, y, size * 0.55f, paint)
            }
        }
    }

    private var backdrop: Bitmap? = null
    private var backdropTag = ""

    override fun onDraw(canvas: Canvas) {
        if (width == 0) return
        val tag = "${prefs.getInt("bg", 0)},$themeIndex,$width,$height,${prefs.getString("photo", "")}"
        if (backdrop == null || tag != backdropTag) {
            val fresh = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            drawBackground(Canvas(fresh))
            backdrop = fresh
            backdropTag = tag
        }
        canvas.drawBitmap(backdrop!!, 0f, 0f, null)
        for (row in rows) for (key in row) {
            val b = key.box
            canvas.drawBitmap(
                furKey(b.width().toInt(), b.height().toInt(), key.color, tileFor(b)),
                b.left - 9 * d, b.top - 9 * d, null
            )
            val label = when {
                key.label == "space" -> "English"
                key.label.length == 1 -> key.label.uppercase()
                key.label == "⇧" && shift -> "⬆"
                else -> key.label
            }
            text.textSize = (if (label.length > 1 && !key.word) 15 else 21) * d * (0.8f + prefs.getInt("fsize", 2) * 0.1f)
            // shrink letters so they stay inside the fur, whatever the shape
            val shape = prefs.getInt("shape", 0)
            val room = when (shape) { 2, 4 -> 0.62f; 5, 6, 7 -> 0.5f; 9, 10, 11, 12 -> 0.6f; else -> 0.7f }
            text.textSize = minOf(text.textSize, b.height() * if (shape == 5) 0.38f else 0.52f)
            val wide = text.measureText(label)
            if (wide > b.width() * room) text.textSize *= b.width() * room / wide
            // soft halo so letters stay readable on the fur
            text.setShadowLayer(4 * d, 0f, 0f, mix(key.color, theme.text, 0f))
            text.color = when {
                themeIndex != 0 || key.word -> theme.text
                key.label in "qweyuioasgkcm".map { it.toString() } -> c("#E8860C")
                key.label in listOf("2", "4", "6", "9", "0") -> c("#0E8C9C")
                else -> theme.text
            }
            val tile = tileFor(b)
            if (themeIndex >= 14 && tile < 0) {
                val bright = (Color.red(key.color) * 3 + Color.green(key.color) * 6 +
                    Color.blue(key.color)) / 10
                text.color = if (bright < 130) Color.WHITE else theme.text
                text.setShadowLayer(3 * d, 0f, 0f, if (bright < 130) Color.BLACK else Color.WHITE)
            }
            if (tile >= 0) {
                text.color = if (darkTile(tile)) Color.WHITE else c("#3A1830")
                text.setShadowLayer(4 * d, 0f, 0f,
                    if (darkTile(tile)) Color.BLACK else Color.WHITE)
            }
            if (tile >= 0) text.setShadowLayer(4 * d, 0f, 0f,
                if (darkTile(tile)) Color.BLACK else Color.WHITE)
            canvas.drawText(
                label, b.centerX(),
                b.centerY() - (text.ascent() + text.descent()) / 2 -
                    (if (shape == 5) b.height() * 0.06f else 0f), text
            )
            val u = minOf(b.height(), 48 * d)
            if (!symbols && !key.word) when (key.label) {
                "2", "j", "," -> decorate(canvas, 0, b.left + u * 0.2f, b.top + u * 0.1f, u * 0.23f)
                "9", "r" -> decorate(canvas, 1, b.right - u * 0.18f, b.bottom - u * 0.17f, u * 0.23f)
                "u", "d" -> decorate(canvas, 0, b.left + u * 0.18f, b.bottom - u * 0.15f, u * 0.2f)
                "space" -> {
                    decorate(canvas, 0, b.left + u * 0.5f, b.centerY(), u * 0.36f)
                    decorate(canvas, 1, b.right - u * 0.5f, b.centerY(), u * 0.36f)
                }
            }
        }
        drawEffects(canvas)
    }

    private class Spark(val x: Float, val y: Float, val mark: String, val drift: Float, val born: Long)

    private val sparks = mutableListOf<Spark>()
    private var bubble = ""
    private var bubbleBox = RectF()
    private var bubbleUntil = 0L
    private val effects = listOf(listOf(), listOf("🌸", "🌼", "🌺"), listOf("😘", "💋", "🥰"),
        listOf("💖", "💕", "❤️"), listOf("✨", "⭐", "🌟"), listOf("🌸", "😘", "💖", "✨", "🦋"),
        listOf("🦋"), listOf("❄️", "⛄"), listOf("🫧", "💧"), listOf("🎉", "🎊", "🎈"),
        listOf("🍓", "🍒", "🍑"), listOf("👑", "💎"), listOf("🎵", "🎶"), listOf("🐾", "🐱", "🐶"),
        listOf("🌈", "☁️", "🦄"), listOf("🔥"), listOf("🍭", "🧁", "🍩"), listOf("💸", "🤑"))

    private fun celebrate(key: Key) {
        val now = System.currentTimeMillis()
        if (prefs.getBoolean("popup", true) && key.label.length == 1 && !key.word && !secret()) {
            bubble = if (shift) key.label.uppercase() else key.label
            bubbleBox = RectF(key.box)
            bubbleUntil = now + 250
        }
        val chosen = prefs.getInt("effect", 6)
        val marks = if (!prefs.getBoolean("sparks", true)) listOf()
            else if (chosen < 6) effects[chosen]
            else if (chosen > 6) effects[chosen - 1]
            else listOf(styles[themeIndex % styles.size].first, styles[themeIndex % styles.size].second)
        if (marks.isNotEmpty()) {
            repeat(2) {
                sparks.add(Spark(key.box.centerX(), key.box.top, marks.random(),
                    (it * 2 - 1) * 12 * d, now))
            }
            while (sparks.size > 30) sparks.removeAt(0)
        }
        invalidate()
    }

    private fun drawEffects(canvas: Canvas) {
        val now = System.currentTimeMillis()
        sparks.removeAll { now - it.born > 380 }
        for (spark in sparks) {
            val t = (now - spark.born) / 380f
            emojiAt(canvas, spark.mark, spark.x + spark.drift * t, spark.y - 55 * d * t,
                (6 + 4 * t) * d, (255 * (1 - t)).toInt())
        }
        if (now < bubbleUntil) {
            val x = bubbleBox.centerX()
            val y = maxOf(bubbleBox.top - 26 * d, 28 * d)
            val pop = prefs.getInt("pop", 0)
            val big = RectF(x - 28 * d, y - 28 * d, x + 28 * d, y + 28 * d)
            petal.color = if (pop == 1) c("#FF6F9C") else Color.WHITE
            when (pop) {
                0 -> canvas.drawCircle(x, y, 27 * d, petal)
                1 -> canvas.drawPath(keyShape(big.apply { inset(-6 * d, -4 * d) }, 5, d), petal)
                2 -> canvas.drawRoundRect(big, 10 * d, 10 * d, petal)
                in 5..8 -> canvas.drawPath(keyShape(RectF(big).apply { inset(-7 * d, -7 * d) },
                    intArrayOf(6, 4, 9, 8)[pop - 5], d), petal)
                4 -> canvas.drawBitmap(furKey((56 * d).toInt(), (56 * d).toInt(),
                    theme.fur[0], -1), x - 37 * d, y - 37 * d, null)
            }
            petal.color = if (pop == 1 || pop == 3) Color.WHITE else c("#4A1F2E")
            petal.textSize = (if (pop == 3) 46 else 30) * d
            petal.textAlign = Paint.Align.CENTER
            if (pop == 3) petal.setShadowLayer(8 * d, 0f, 0f, Color.BLACK)
            canvas.drawText(bubble, x, y + 11 * d, petal)
            petal.clearShadowLayer()
        }
        if (sparks.isNotEmpty() || now < bubbleUntil) postInvalidateOnAnimation()
        else if (bubble.isNotEmpty()) {
            bubble = ""
            invalidate()
        }
    }

    private var downX = 0f
    private var downY = 0f
    private var held = false

    private fun tap(key: Key, pointer: Int) {
        if (prefs.getBoolean("vibrate", true)) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        celebrate(key)
        if (key.paste != null) {
            service.currentInputConnection?.commitText(key.paste, 1)
            context.getSharedPreferences("clips", Context.MODE_PRIVATE)
                .edit().putLong("time", 0).apply()
            build()
        } else if (key.word) {
            val input = service.currentInputConnection
            input?.deleteSurroundingText(current().length, 0)
            input?.commitText(key.label + " ", 1)
        } else {
            press(key.label, pointer)
            // a released key must not keep deleting
            if (pointer < 0) stopDelete()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (preview) return false
        val i = event.actionIndex
        // on other pages a key acts on release, so that a swipe types nothing
        val layered = emoji >= 0 || clipPage || symbols || panel > 0
        if (layered && event.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = event.x
            downY = event.y
            held = true
            return true
        }
        if (held) {
            if (event.actionMasked == MotionEvent.ACTION_CANCEL) held = false
            if (event.actionMasked != MotionEvent.ACTION_UP) return true
            held = false
            val dx = event.x - downX
            if (kotlin.math.abs(dx) > 60 * d && kotlin.math.abs(dx) > kotlin.math.abs(event.y - downY) * 1.5f) {
                if (dx < 0 && emoji >= 0) emoji = (emoji + 1) % allEmojiPages.size
                else {
                    emoji = -1
                    clipPage = false
                    symbols = false
                    panel = 0
                }
                build()
                requestLayout()
                return true
            }
            rows.flatten().firstOrNull { it.box.contains(downX, downY) }?.let { tap(it, -1) }
            return true
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(i)
                val y = event.getY(i)
                val key = rows.flatten().firstOrNull { it.box.contains(x, y) }
                if (key != null) tap(key, event.getPointerId(i))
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
                if (clipPage) clipPage = false
                else if (emoji >= 0) emoji = -1 else symbols = false
                build()
                requestLayout()
            }
            "😊" -> { emoji = 0; build(); requestLayout() }
            "more" -> { emoji = (emoji + 1) % allEmojiPages.size; build() }
            "☰" -> { panel = 1; build() }
            "◀" -> { panel = if (panel > 1) 1 else 0; build() }
            "Paste▾" -> { panel = 2; build() }
            "Clips" -> { clipPage = true; panel = 0; emoji = -1; build(); requestLayout() }
            "Clear" -> {
                context.getSharedPreferences("clips", Context.MODE_PRIVATE).edit().clear().apply()
                build()
                requestLayout()
            }
            "Nothing copied yet" -> {}
            "Pattern" -> {
                prefs.edit().putInt("pattern", (prefs.getInt("pattern", 0) + 1) % patternNames.size).apply()
                build()
            }
            "Lower" -> resize("size", maxOf(prefs.getInt("size", 1) - 1, 0))
            "Taller" -> resize("size", minOf(prefs.getInt("size", 1) + 1, 5))
            "Full" -> resize("mode", 0)
            "Middle" -> resize("mode", 1)
            "Left" -> resize("mode", 2)
            "Right" -> resize("mode", 3)
            "Half" -> resize("mode", 4)
            "Thirds" -> resize("mode", 5)
            "Theme" -> {
                themeIndex = (themeIndex + 1) % themes.size
                prefs.edit().putInt("theme", themeIndex).apply()
                build()
            }
            "Font" -> {
                prefs.edit().putInt("font", (prefs.getInt("font", 0) + 1) % fonts.size).apply()
                build()
            }
            "Size" -> { panel = 3; build() }
            "Copy" -> edit(android.R.id.copy)
            "Cut" -> edit(android.R.id.cut)
            "Paste" -> edit(android.R.id.paste)
            "All" -> edit(android.R.id.selectAll)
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

private fun keyShape(b: RectF, shape: Int, d: Float) = Path().apply {
    val x = b.centerX()
    val y = b.centerY()
    val w = b.width()
    val h = b.height()
    when (shape) {
        1 -> {
            // slim upright pill
            val slim = RectF(b)
            if (h > w && w < 80 * d) slim.inset(w * 0.04f, 0f)
            val round = minOf(slim.width(), slim.height()) * 0.46f
            addRoundRect(slim, round, round, Path.Direction.CW)
        }
        2 -> addOval(b, Path.Direction.CW)
        3 -> addRoundRect(b, 3 * d, 3 * d, Path.Direction.CW)
        4 -> {
            for (i in 0..72) {
                val a = i * 0.08727f
                val k = 0.93f + 0.09f * cos(a * 8)
                val px = x + cos(a) * w * 0.54f * k
                val py = y + sin(a) * h * 0.54f * k
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        5 -> {
            moveTo(x, b.bottom)
            cubicTo(b.left - w * 0.25f, y, b.left, b.top - h * 0.15f, x, b.top + h * 0.2f)
            cubicTo(b.right, b.top - h * 0.15f, b.right + w * 0.25f, y, x, b.bottom)
            close()
        }
        6, 7, 8 -> {
            val points = if (shape == 6) 10 else if (shape == 7) 4 else 6
            for (i in 0 until points) {
                val a = i * 6.2832f / points - 1.5708f
                val k = if (shape == 6 && i % 2 == 1) 0.43f else if (shape == 6) 0.62f
                    else if (shape == 7) 0.62f else 0.56f
                val px = x + cos(a) * w * k
                val py = y + sin(a) * h * k
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        9 -> {
            addOval(RectF(b.left - w * 0.06f, b.top + h * 0.28f, b.right + w * 0.06f, b.bottom), Path.Direction.CW)
            addCircle(x - w * 0.18f, y - h * 0.14f, w * 0.3f, Path.Direction.CW)
            addCircle(x + w * 0.2f, y - h * 0.1f, w * 0.28f, Path.Direction.CW)
        }
        10 -> {
            moveTo(x, b.top - h * 0.04f)
            cubicTo(b.right + w * 0.4f, b.top + h * 0.6f, b.right - w * 0.1f, b.bottom, x, b.bottom)
            cubicTo(b.left + w * 0.1f, b.bottom, b.left - w * 0.4f, b.top + h * 0.6f, x, b.top - h * 0.04f)
        }
        11 -> {
            addOval(RectF(b.left, b.top + h * 0.14f, b.right, b.bottom), Path.Direction.CW)
            for (side in listOf(-1f, 1f)) {
                moveTo(x + side * w * 0.46f, y - h * 0.05f)
                lineTo(x + side * w * 0.42f, b.top - h * 0.04f)
                lineTo(x + side * w * 0.08f, b.top + h * 0.2f)
                close()
            }
        }
        12 -> addRoundRect(b, floatArrayOf(w * 0.6f, w * 0.6f, 4 * d, 4 * d,
            w * 0.6f, w * 0.6f, 4 * d, 4 * d), Path.Direction.CW)
        13 -> addRoundRect(b, floatArrayOf(w / 2, w / 2, w / 2, w / 2,
            6 * d, 6 * d, 6 * d, 6 * d), Path.Direction.CW)
        else -> {
            // chunky upright rounded square
            val round = minOf(w, h) * 0.32f
            addRoundRect(b, round, round, Path.Direction.CW)
        }
    }
}

private fun furBitmap(d: Float, w: Int, h: Int, color: Int, shape: Int = 0): Bitmap {
    val pad = 9 * d
    val bitmap = Bitmap.createBitmap(
        (w + pad * 2).toInt(), (h + pad * 2).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val random = Random(color + w * 31 + h)
    val body = RectF(pad + d, pad + d, pad + w - d, pad + h - d)
    val outline = keyShape(body, shape, d)
    val white = Color.WHITE

    // soft shadow, then a puffy pillow base
    val base = Paint(Paint.ANTI_ALIAS_FLAG)
    base.maskFilter = BlurMaskFilter(4 * d, BlurMaskFilter.Blur.NORMAL)
    base.color = 0x60000000
    canvas.drawPath(Path(outline).apply { offset(0f, 2.5f * d) }, base)
    base.maskFilter = BlurMaskFilter(2 * d, BlurMaskFilter.Blur.NORMAL)
    base.color = color
    base.shader = RadialGradient(body.centerX(), body.top + body.height() * 0.35f,
        maxOf(body.width(), body.height()) * 0.7f,
        intArrayOf(mix(color, white, 0.65f), color, mix(color, Color.BLACK, 0.12f)),
        null, Shader.TileMode.CLAMP)
    canvas.drawPath(outline, base)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val path = Path()

    // a tuft is a few fine curly hairs growing from one spot
    fun tuft(x: Float, y: Float, angle: Float, length: Float, tint: Int) {
        repeat(6) {
            val a = angle + (random.nextFloat() - 0.5f) * 0.9f
            val curl = a + 0.9f + random.nextFloat() * 0.5f
            val l = length * (0.7f + random.nextFloat() * 0.5f)
            val sx = x + (random.nextFloat() - 0.5f) * 2 * d
            val sy = y + (random.nextFloat() - 0.5f) * 2 * d
            paint.color = tint
            paint.alpha = 120 + random.nextInt(100)
            paint.strokeWidth = (0.25f + random.nextFloat() * 0.35f) * d
            path.reset()
            path.moveTo(sx, sy)
            path.cubicTo(
                sx + cos(a) * l * 0.4f, sy + sin(a) * l * 0.4f,
                sx + cos(a) * l * 0.8f, sy + sin(a) * l * 0.8f,
                sx + cos(a) * l * 0.7f + cos(curl) * l * 0.4f,
                sy + sin(a) * l * 0.7f + sin(curl) * l * 0.4f)
            canvas.drawPath(path, paint)
        }
    }

    // fur over the whole face, lighter towards the top
    canvas.save()
    canvas.clipPath(keyShape(RectF(body).apply { inset(-2 * d, -2 * d) }, shape, d))
    repeat((w * h / (d * d) / 6).toInt()) {
        val x = body.left + random.nextFloat() * body.width()
        val y = body.top + random.nextFloat() * body.height()
        val light = 1f - (y - body.top) / body.height()
        val tint = when (it % 5) {
            0 -> mix(color, Color.BLACK, 0.12f)
            1 -> color
            else -> mix(color, white, 0.35f + light * 0.5f)
        }
        val angle = 0.9f + sin(x / (8 * d)) * 1.2f + cos(y / (10 * d))
        tuft(x, y, angle, (3 + random.nextFloat() * 3) * d, tint)
    }
    canvas.restore()

    // short fuzzy edge, so the outline looks soft and not cut out
    val edge = PathMeasure(outline, true)
    val point = FloatArray(2)
    val count = (edge.length / (2.2f * d)).toInt()
    repeat(count) {
        edge.getPosTan(edge.length * it / count, point, null)
        val out = atan2(point[1] - body.centerY(), point[0] - body.centerX())
        tuft(point[0] - cos(out) * d, point[1] - sin(out) * d, out - 0.3f,
            2.8f * d, mix(color, white, random.nextFloat() * 0.7f))
    }
    return bitmap
}

class SettingsActivity : Activity() {
    // kept here so the preview keeps listening for changes
    private var watcher: SharedPreferences.OnSharedPreferenceChangeListener? = null

    // keeps a smaller private copy of the chosen picture
    private fun keep(picture: Bitmap) {
            val inUse = getSharedPreferences("fluffy", Context.MODE_PRIVATE).getString("photo", "")
            filesDir.listFiles()?.filter { it.name.startsWith("bg_") && it.path != inUse }
                ?.forEach { it.delete() }
            val file = java.io.File(filesDir, "bg_${System.currentTimeMillis()}.jpg")
            file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            getSharedPreferences("draft", Context.MODE_PRIVATE).edit()
                .putString("photo", file.path).putInt("bg", 12).apply()
    }

    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        val uri = data?.data ?: return
        if (request != 7 || result != RESULT_OK) return
        try {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, size) }
            val options = BitmapFactory.Options()
            options.inSampleSize = maxOf(1, maxOf(size.outWidth, size.outHeight) / 1200)
            val picture = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return
            val crop = CropView(this, picture)
            android.app.AlertDialog.Builder(this)
                .setTitle("Drag and pinch to crop")
                .setView(crop)
                .setPositiveButton("Use picture") { _, _ -> keep(crop.result()) }
                .setNegativeButton("Cancel", null)
                .show()
        } catch (e: Exception) {
            Toast.makeText(this, "Could not open that picture", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val d = resources.displayMetrics.density
        val saved = getSharedPreferences("fluffy", Context.MODE_PRIVATE)
        // choices are held in a draft until Apply is tapped
        val prefs = getSharedPreferences("draft", Context.MODE_PRIVATE)
        fun copy(from: SharedPreferences, to: SharedPreferences) {
            val edit = to.edit()
            listOf("theme" to 0, "pattern" to 0, "font" to 0, "size" to 1,
                "fur" to 0, "bg" to 0, "shape" to 0, "gap" to 2, "fsize" to 2, "effect" to 6, "pop" to 0)
                .forEach { edit.putInt(it.first, from.getInt(it.first, it.second)) }
            listOf("numbers", "vibrate", "suggest", "popup", "emojis", "predict", "sparks")
                .forEach { edit.putBoolean(it, from.getBoolean(it, true)) }
            edit.putString("photo", from.getString("photo", ""))
            edit.apply()
        }
        copy(saved, prefs)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * d).toInt(), 0, (16 * d).toInt(), (48 * d).toInt())
        }
        fun title(t: String) = list.addView(TextView(this).apply {
            text = t
            textSize = 20f
            setPadding(0, (16 * d).toInt(), 0, (8 * d).toInt())
        })
        val white = whiteFur(this)
        fun fur(t: String, color: Int, ink: Int, click: () -> Unit) =
            list.addView(Button(this).apply {
                text = t
                setTextColor(ink)
                background = if (white == null) android.graphics.drawable.ColorDrawable(color)
                    else BitmapDrawable(resources, white).apply {
                        colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY)
                    }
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
        fun swatches(heading: String, name: String, ids: List<Int>, colours: (Int) -> IntArray) {
            title(heading)
            val grid = GridLayout(this).apply { columnCount = 5 }
            val cell = (resources.displayMetrics.widthPixels - (32 * d).toInt()) / 5
            ids.forEachIndexed { n, id ->
                grid.addView(TextView(this).apply {
                    text = (n + 1).toString()
                    gravity = android.view.Gravity.CENTER
                    setTextColor(Color.WHITE)
                    setShadowLayer(4f, 0f, 0f, Color.BLACK)
                    background = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TL_BR, colours(id)
                    ).apply {
                        cornerRadius = 18 * d
                        setStroke((4 * d).toInt(), Color.TRANSPARENT)
                    }
                    setOnClickListener { prefs.edit().putInt(name, id).apply() }
                }, ViewGroup.LayoutParams(cell, (52 * d).toInt()))
            }
            list.addView(grid)
        }
        swatches("Themes (200)", "theme", themes.indices.toList()) { themes[it].fur }
        title("Colour patterns")
        patternNames.forEachIndexed { i, name ->
            fur(name, c("#F3B49B"), ink) {
                prefs.edit().putInt("pattern", i).apply()
                Toast.makeText(this, name + " in preview", Toast.LENGTH_SHORT).show()
            }
        }
        title("Fonts")
        fontNames.forEachIndexed { i, name ->
            fur(name, c("#FBE3EC"), ink) {
                prefs.edit().putInt("font", i).apply()
                Toast.makeText(this, name + " font in preview", Toast.LENGTH_SHORT).show()
            }
            (list.getChildAt(list.childCount - 1) as Button).typeface = fonts[i]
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
        toggle("Predict the next word", "predict")
        toggle("Emoji suggestions", "emojis")
        fun choices(heading: String, name: String, options: List<String>) {
            title(heading)
            options.forEachIndexed { i, option ->
                fur(option, c("#C9A7EE"), ink) {
                    prefs.edit().putInt(name, i).apply()
                }
            }
        }
        val pictures = intArrayOf(0xF27BB5, 0xA974D6, 0xEDE8E8, 0x5A2A18, 0x7FB4EE, 0x7FD69A,
            0xF6E0BD, 0xFF9C86, 0xD084DA, 0xF76FAF, 0x8B8BE6, 0xD99A5C, 0xFF9A9A, 0xB9E6C0,
            0xF6A6CC, 0x8A5A3C)
        val furNames = listOf("Theme colours", "Mix of all pictures")
        title("Fur style")
        furNames.forEachIndexed { i, name ->
            fur(name, c("#C9A7EE"), ink) { prefs.edit().putInt("fur", if (i == 0) 0 else 17).apply() }
        }
        val looks = FluffyView(this, "draft")
        swatches("150 fur styles", "fur", (1..150).filter { it != 17 }) {
            if (it <= 16) {
                val colour = pictures[it - 1] or (0xFF shl 24)
                intArrayOf(colour, colour)
            } else looks.furColours(it - 18)
        }
        toggle("Tap effects on", "sparks")
        choices("Tap effect style", "effect",
            listOf("Off", "Flowers", "Kisses", "Hearts", "Sparkles", "Mix", "Match my theme", "Butterflies", "Snow", "Bubbles", "Party",
                "Fruits", "Royal", "Music", "Paws", "Rainbow", "Fire", "Sweets", "Money"))
        toggle("Show the letter when pressed", "popup")
        choices("Key popup style", "pop",
            listOf("Bubble", "Heart", "Card", "Big letter", "Fluffy ball", "Star", "Flower", "Cloud", "Hexagon"))
        choices("Backgrounds", "bg", listOf("Theme colour", "Sunset", "Lavender",
            "Ocean", "Flower garden", "Blossom", "Starry night", "Peach gold", "Mint dream", "Berry night",
            "Sweet hearts", "Pastel dots"))
        swatches("60 more backgrounds", "bg", (13..72).toList()) {
            val h = (it - 13) * 41
            intArrayOf(hsv(h, 0.4f, if ((it - 13) % 3 == 2) 0.4f else 1f), hsv(h + 60, 0.55f, 0.9f))
        }
        fur("🖼 Upload my picture", c("#FBE3EC"), ink) {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 7)
        }
        choices("Button shapes", "shape",
            listOf("Rounded", "Pill", "Oval", "Square", "Flower", "Heart", "Star", "Diamond", "Hexagon",
                "Cloud", "Drop", "Cat ears", "Leaf", "Arch"))
        fun slider(heading: String, name: String, top: Int, start: Int) {
            title(heading)
            list.addView(SeekBar(this).apply {
                max = top
                progress = prefs.getInt(name, start)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar, value: Int, user: Boolean) {
                        prefs.edit().putInt(name, value).apply()
                    }
                    override fun onStartTrackingTouch(bar: SeekBar) {}
                    override fun onStopTrackingTouch(bar: SeekBar) {}
                })
            })
        }
        slider("Keyboard height", "size", 5, 1)
        slider("Button size", "gap", 4, 2)
        slider("Letter size", "fsize", 6, 2)
        fur("Clear learned words", c("#FBE3EC"), ink) {
            val edit = saved.edit()
            saved.all.keys.filter { it.startsWith("w_") || it.startsWith("n_") }.forEach { edit.remove(it) }
            edit.apply()
        }
        val sample = FluffyView(this, "draft")
        watcher = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> sample.refresh() }
        prefs.registerOnSharedPreferenceChangeListener(watcher)
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (40 * d).toInt(), 0, 0)
            addView(sample, LinearLayout.LayoutParams(-1, -2))
            addView(Button(context).apply {
                text = "✔ Apply to my keyboard"
                setOnClickListener {
                    copy(prefs, saved)
                    Toast.makeText(context, "Applied", Toast.LENGTH_SHORT).show()
                }
            }, LinearLayout.LayoutParams(-1, -2))
            addView(ScrollView(context).apply { addView(list) },
                LinearLayout.LayoutParams(-1, 0, 1f))
        })
    }
}

private class CropView(context: Context, private val picture: Bitmap) : View(context) {
    private var zoom = 1f
    private var moveX = 0f
    private var moveY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pinch = android.view.ScaleGestureDetector(context,
        object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(g: android.view.ScaleGestureDetector): Boolean {
                zoom = (zoom * g.scaleFactor).coerceIn(1f, 5f)
                invalidate()
                return true
            }
        })

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        setMeasuredDimension(w, (w / 1.55f).toInt())
    }

    // the picture always covers the whole frame
    private fun place(): RectF {
        val scale = maxOf(width.toFloat() / picture.width, height.toFloat() / picture.height) * zoom
        val w = picture.width * scale
        val h = picture.height * scale
        moveX = moveX.coerceIn(-(w - width) / 2, (w - width) / 2)
        moveY = moveY.coerceIn(-(h - height) / 2, (h - height) / 2)
        val left = (width - w) / 2 + moveX
        val top = (height - h) / 2 + moveY
        return RectF(left, top, left + w, top + h)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawBitmap(picture, null, place(), paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent.requestDisallowInterceptTouchEvent(true)
        pinch.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_MOVE && event.pointerCount == 1 &&
            !pinch.isInProgress) {
            moveX += event.x - lastX
            moveY += event.y - lastY
            invalidate()
        }
        lastX = event.x
        lastY = event.y
        return true
    }

    fun result(): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(out))
        return out
    }
}
