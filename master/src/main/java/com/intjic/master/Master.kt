package com.intjic.master
import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.graphics.PixelFormat
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.KeyEvent
import android.view.View
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import com.intjic.shared.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Alarm {
    private fun pi(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, AskReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun am(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    fun scheduleNext(c: Context) {
        val cal = Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        am(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi(c))
    }
    fun cancel(c: Context) = am(c).cancel(pi(c))
}

class MainActivity : Activity() {
    private var perm: TextView? = null
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val a = this
        if (android.os.Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        if (Cfg.enabled(a)) Alarm.scheduleNext(a)
        setContentView(settingsScreen(a, "INTJic Master", {
            if (Cfg.enabled(a)) Alarm.scheduleNext(a) else Alarm.cancel(a)
        }) { body ->
            val card = UI.card(a, body, "Popup on screen", "Lets the question appear over any app")
            perm = UI.text(a, "", 14f, UI.SUB, true).apply { setPadding(0, UI.dp(a, 8), 0, UI.dp(a, 10)) }
            card.addView(perm)
            card.addView(UI.pill(a, "Allow display over other apps", false).apply {
                setOnClickListener {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
            })
            card.addView(UI.pill(a, "Test in 10 seconds (then go Home)").apply {
                setOnClickListener {
                    val pi = PendingIntent.getBroadcast(a, 9, Intent(a, AskReceiver::class.java).putExtra("test", true),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    (getSystemService(Context.ALARM_SERVICE) as AlarmManager)
                        .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 10000, pi)
                    Toast.makeText(a, "Press Home now. Popup in 10 s", Toast.LENGTH_LONG).show()
                }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = UI.dp(a, 10) })
        })
    }
    override fun onResume() {
        super.onResume()
        perm?.text = if (Settings.canDrawOverlays(this)) "✓ Allowed" else "Not allowed yet (a full-screen notification is used instead)"
    }
}

class BackFrame(c: Context, val onBack: () -> Unit) : FrameLayout(c) {
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) onBack(); return true }
        return super.dispatchKeyEvent(e)
    }
}

fun popupView(a: Context, onClose: () -> Unit): View {
    val ui = Handler(Looper.getMainLooper())
    val dim = BackFrame(a, onClose).apply {
        setBackgroundColor(Color.parseColor("#B3101020")); setPadding(UI.dp(a, 18), 0, UI.dp(a, 18), 0)
    }
    val card = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(UI.dp(a, 22), UI.dp(a, 22), UI.dp(a, 22), UI.dp(a, 20))
        background = UI.round(a, Color.WHITE, 26); elevation = UI.dp(a, 8).toFloat()
    }
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    card.addView(UI.text(a, "🕐  $time", 13f, UI.ACCENT, true))
    card.addView(UI.text(a, "What are you doing?", 26f, UI.TEXT, true).apply { setPadding(0, UI.dp(a, 6), 0, 0) })
    card.addView(UI.text(a, "A quick update for her", 14f, UI.SUB).apply { setPadding(0, UI.dp(a, 2), 0, UI.dp(a, 14)) })
    val et = EditText(a).apply {
        hint = "Type here…"; minLines = 3; gravity = Gravity.TOP; textSize = 16f
        setPadding(UI.dp(a, 14), UI.dp(a, 12), UI.dp(a, 14), UI.dp(a, 12))
        background = UI.round(a, UI.CHIP, 16)
    }
    card.addView(et, LinearLayout.LayoutParams(-1, -2))
    val scroll = HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false }
    val chipRow = LinearLayout(a).apply { setPadding(0, UI.dp(a, 12), 0, UI.dp(a, 16)) }
    listOf("💼" to "Working", "👥" to "In a meeting", "🍽" to "Eating", "🚗" to "Driving", "📚" to "Studying", "🛌" to "Resting")
        .forEach { (emoji, label) ->
            chipRow.addView(UI.text(a, "$emoji $label", 14f, UI.ACCENT, true).apply {
                setPadding(UI.dp(a, 14), UI.dp(a, 8), UI.dp(a, 14), UI.dp(a, 8))
                background = UI.round(a, UI.CHIP, 20); isClickable = true
                setOnClickListener { et.setText(label); et.setSelection(label.length) }
            }, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = UI.dp(a, 8) })
        }
    scroll.addView(chipRow); card.addView(scroll)
    val buttons = LinearLayout(a)
    val dismiss = UI.pill(a, "Dismiss", false).apply { setOnClickListener { onClose() } }
    val send = UI.pill(a, "Send  ➤")
    send.setOnClickListener {
        val t = et.text.toString().trim()
        if (t.isEmpty()) { Toast.makeText(a, "Write something first", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
        if (Cfg.topic(a).isBlank()) { Toast.makeText(a, "Set the private link first", Toast.LENGTH_LONG).show(); return@setOnClickListener }
        send.text = "Sending…"; send.isEnabled = false
        Thread {
            val ok = Ntfy.post(Cfg.topic(a), "INTJic is doing: $t")
            ui.post {
                if (ok) { Toast.makeText(a, "Sent ✓", Toast.LENGTH_SHORT).show(); onClose() }
                else { send.text = "Retry"; send.isEnabled = true; Toast.makeText(a, "No internet, try again", Toast.LENGTH_SHORT).show() }
            }
        }.start()
    }
    buttons.addView(dismiss, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = UI.dp(a, 10) })
    buttons.addView(send, LinearLayout.LayoutParams(0, -2, 2f))
    card.addView(buttons)
    dim.addView(card, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
    et.requestFocus()
    return dim
}

class PopupActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        getSystemService(NotificationManager::class.java).cancel(1)
        setContentView(popupView(this) { finish() })
    }
}

object Overlay {
    private var view: View? = null
    fun show(c: Context): Boolean {
        if (view != null) return true
        return try {
            val app = c.applicationContext
            val wm = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val v = popupView(app) { hide(app) }
            val lp = WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply {
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            }
            wm.addView(v, lp); view = v; true
        } catch (e: Exception) { false }
    }
    fun hide(c: Context) {
        view?.let { try { (c.getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it) } catch (e: Exception) { } }
        view = null
        c.getSystemService(NotificationManager::class.java).cancel(1)
    }
}

class AskReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val test = i.getBooleanExtra("test", false)
        if (!test && Cfg.enabled(c)) Alarm.scheduleNext(c)
        if (!test && !Cfg.active(c)) return
        val screenOn = c.getSystemService(PowerManager::class.java).isInteractive
        val locked = c.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        // 1) phone in use: draw the popup as a real overlay window (works from the background)
        if (screenOn && !locked && Settings.canDrawOverlays(c) && Overlay.show(c)) return
        // 2) screen off / locked / no permission: full-screen notification (wakes the screen)
        val intent = Intent(c, PopupActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("ask", "Questions", NotificationManager.IMPORTANCE_HIGH))
        val pi = PendingIntent.getActivity(c, 2, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        nm.notify(1, Notification.Builder(c, "ask").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("What are you doing?").setContentText("Tap to answer")
            .setCategory(Notification.CATEGORY_REMINDER).setFullScreenIntent(pi, true)
            .setContentIntent(pi).setAutoCancel(true).build())
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { if (Cfg.enabled(c)) Alarm.scheduleNext(c) }
}
