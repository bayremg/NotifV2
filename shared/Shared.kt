package com.intjic.shared
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

object Cfg {
    fun p(c: Context) = c.getSharedPreferences("cfg", 0)
    fun enabled(c: Context) = p(c).getBoolean("on", true)
    fun days(c: Context) = p(c).getInt("d", 127)          // bit0 = Monday ... bit6 = Sunday
    fun start(c: Context) = p(c).getInt("sm", 540)        // minutes since midnight
    fun end(c: Context) = p(c).getInt("em", 1320)
    fun topic(c: Context) = p(c).getString("t", "") ?: ""
    fun inWindow(c: Context): Boolean {
        val cal = Calendar.getInstance()
        val bit = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        if (((days(c) shr bit) and 1) == 0) return false
        val m = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val s = start(c); val e = end(c)
        return if (s <= e) m in s until e else (m >= s || m < e)
    }
    fun active(c: Context) = enabled(c) && topic(c).isNotBlank() && inWindow(c)
}

object Ntfy {
    fun post(topic: String, text: String): Boolean = try {
        val c = URL("https://ntfy.sh/$topic").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 10000
        c.outputStream.use { it.write(text.toByteArray()) }
        (c.responseCode in 200..299).also { c.disconnect() }
    } catch (e: Exception) { false }
}

object UI {
    val ACCENT = Color.parseColor("#5B5BD6")
    val ACCENT2 = Color.parseColor("#8B5CF6")
    val BG = Color.parseColor("#F4F5FA")
    val TEXT = Color.parseColor("#1B1B1F")
    val SUB = Color.parseColor("#6B7280")
    val CHIP = Color.parseColor("#EEF0F7")
    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()
    fun fmt(m: Int) = "%02d:%02d".format(m / 60, m % 60)
    fun round(c: Context, color: Int, r: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(c, r).toFloat()
        if (stroke != null) setStroke(dp(c, 1), stroke)
    }
    fun text(c: Context, s: String, sp: Float, color: Int = TEXT, bold: Boolean = false) = TextView(c).apply {
        text = s; textSize = sp; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    fun pill(c: Context, s: String, filled: Boolean = true) =
        text(c, s, 15f, if (filled) Color.WHITE else ACCENT, true).apply {
            gravity = Gravity.CENTER; isClickable = true
            setPadding(dp(c, 20), dp(c, 14), dp(c, 20), dp(c, 14))
            background = round(c, if (filled) ACCENT else CHIP, 14)
        }
    fun card(c: Context, parent: LinearLayout, title: String? = null, sub: String? = null): LinearLayout {
        val l = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 18))
            background = round(c, Color.WHITE, 20); elevation = dp(c, 2).toFloat()
        }
        parent.addView(l, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, dp(c, 14)) })
        if (title != null) l.addView(text(c, title, 16f, TEXT, true))
        if (sub != null) l.addView(text(c, sub, 13f, SUB).apply { setPadding(0, dp(c, 2), 0, 0) })
        return l
    }
}

fun settingsScreen(a: Activity, title: String, onChange: () -> Unit, extra: (LinearLayout) -> Unit = {}): View {
    val root = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(UI.BG) }
    a.window.statusBarColor = UI.ACCENT
    val header = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(UI.dp(a, 22), UI.dp(a, 40), UI.dp(a, 22), UI.dp(a, 30))
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(UI.ACCENT, UI.ACCENT2))
    }
    header.addView(UI.text(a, title, 28f, Color.WHITE, true))
    val status = UI.text(a, "", 13f, Color.WHITE, true).apply {
        setPadding(UI.dp(a, 14), UI.dp(a, 6), UI.dp(a, 14), UI.dp(a, 6))
        background = UI.round(a, Color.parseColor("#33FFFFFF"), 20)
    }
    header.addView(status, LinearLayout.LayoutParams(-2, -2).apply { topMargin = UI.dp(a, 12) })
    root.addView(header, LinearLayout.LayoutParams(-1, -2))
    val body = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(UI.dp(a, 16), UI.dp(a, 16), UI.dp(a, 16), UI.dp(a, 24))
    }
    root.addView(body, LinearLayout.LayoutParams(-1, -2))

    fun refresh() {
        status.text = when {
            !Cfg.enabled(a) -> "●  Muted"
            Cfg.topic(a).isBlank() -> "●  Set your private link below"
            Cfg.inWindow(a) -> "●  Active now"
            else -> "●  Outside your schedule"
        }
    }
    fun save(block: (SharedPreferences.Editor) -> Unit) {
        val e = Cfg.p(a).edit(); block(e); e.apply(); refresh(); onChange()
    }

    // ---- Enabled
    val c1 = UI.card(a, body)
    val row = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL }
    val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
    col.addView(UI.text(a, "Enabled", 17f, UI.TEXT, true))
    col.addView(UI.text(a, "Turn off to mute everything", 13f, UI.SUB))
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    val sw = Switch(a).apply {
        isChecked = Cfg.enabled(a)
        thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, Color.parseColor("#9CA3AF")))
        trackTintList = ColorStateList(states, intArrayOf(UI.ACCENT, Color.parseColor("#D1D5DB")))
        setOnCheckedChangeListener { _, on -> save { it.putBoolean("on", on) } }
    }
    row.addView(col, LinearLayout.LayoutParams(0, -2, 1f)); row.addView(sw); c1.addView(row)

    // ---- Days
    val c2 = UI.card(a, body, "Days", "Only on the days you select")
    val chips = LinearLayout(a).apply { setPadding(0, UI.dp(a, 12), 0, 0) }
    val dayViews = listOf("M", "T", "W", "T", "F", "S", "S").map { n ->
        UI.text(a, n, 15f).apply { gravity = Gravity.CENTER }
    }
    fun paintDays() {
        dayViews.forEachIndexed { i, v ->
            val on = ((Cfg.days(a) shr i) and 1) == 1
            v.setTextColor(if (on) Color.WHITE else UI.SUB)
            v.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            v.background = UI.round(a, if (on) UI.ACCENT else UI.CHIP, 14)
        }
    }
    dayViews.forEachIndexed { i, v ->
        v.setOnClickListener { save { e -> e.putInt("d", Cfg.days(a) xor (1 shl i)) }; paintDays() }
        chips.addView(v, LinearLayout.LayoutParams(0, UI.dp(a, 44), 1f).apply { setMargins(UI.dp(a, 3), 0, UI.dp(a, 3), 0) })
    }
    paintDays(); c2.addView(chips)

    // ---- Hours
    val c3 = UI.card(a, body, "Active hours", "Tap a time to change it")
    val timeRow = LinearLayout(a).apply { setPadding(0, UI.dp(a, 12), 0, 0) }
    val timeViews = arrayOfNulls<TextView>(2)
    fun timeBox(idx: Int, label: String, key: String, get: () -> Int) {
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(0, UI.dp(a, 12), 0, UI.dp(a, 12)); background = UI.round(a, UI.CHIP, 16)
        }
        box.addView(UI.text(a, label, 11f, UI.SUB, true))
        val t = UI.text(a, UI.fmt(get()), 26f, UI.ACCENT, true)
        timeViews[idx] = t; box.addView(t)
        box.setOnClickListener {
            val m = get()
            TimePickerDialog(a, { _, h, mi ->
                save { e -> e.putInt(key, h * 60 + mi) }; t.text = UI.fmt(get())
            }, (m / 60) % 24, m % 60, true).show()
        }
        timeRow.addView(box, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(UI.dp(a, 3), 0, UI.dp(a, 3), 0) })
    }
    timeBox(0, "FROM", "sm") { Cfg.start(a) }
    timeBox(1, "TO", "em") { Cfg.end(a) }
    c3.addView(timeRow)
    val presets = LinearLayout(a).apply { setPadding(0, UI.dp(a, 10), 0, 0) }
    listOf("Work 9–17" to (540 to 1020), "Day 8–22" to (480 to 1320), "All day" to (0 to 1440)).forEach { (lbl, r) ->
        val p = UI.text(a, lbl, 13f, UI.ACCENT, true).apply {
            gravity = Gravity.CENTER; isClickable = true
            setPadding(0, UI.dp(a, 10), 0, UI.dp(a, 10))
            background = UI.round(a, Color.WHITE, 12, Color.parseColor("#D9DCEB"))
        }
        p.setOnClickListener {
            save { e -> e.putInt("sm", r.first).putInt("em", r.second) }
            timeViews[0]?.text = UI.fmt(Cfg.start(a)); timeViews[1]?.text = UI.fmt(Cfg.end(a))
        }
        presets.addView(p, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(UI.dp(a, 3), 0, UI.dp(a, 3), 0) })
    }
    c3.addView(presets)

    // ---- Private link
    val c4 = UI.card(a, body, "Private link", "Type the same secret word on both phones")
    val handler = Handler(Looper.getMainLooper()); val debounced = Runnable { onChange() }
    val et = EditText(a).apply {
        setText(Cfg.topic(a)); hint = "e.g. intjic-7f3k9x2q"; setSingleLine(); textSize = 15f
        setPadding(UI.dp(a, 14), UI.dp(a, 12), UI.dp(a, 14), UI.dp(a, 12))
        background = UI.round(a, UI.CHIP, 12)
        addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                Cfg.p(a).edit().putString("t", s.toString().trim()).apply(); refresh()
                handler.removeCallbacks(debounced); handler.postDelayed(debounced, 900)
            }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, af: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
    }
    c4.addView(et, LinearLayout.LayoutParams(-1, -2).apply { topMargin = UI.dp(a, 10) })
    c4.addView(UI.pill(a, "Generate a random one", false).apply {
        setOnClickListener { et.setText("intjic-" + (1..8).map { "abcdefghjkmnpqrstuvwxyz23456789".random() }.joinToString("")) }
    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = UI.dp(a, 10) })

    extra(body)

    // ---- Reliability
    val c5 = UI.card(a, body, "Reliability", "Stops Android from putting the app to sleep")
    c5.addView(UI.pill(a, "Keep running in background", false).apply {
        setOnClickListener { a.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = UI.dp(a, 10) })

    refresh()
    return ScrollView(a).apply { setBackgroundColor(UI.BG); isFillViewport = true; addView(root) }
}
