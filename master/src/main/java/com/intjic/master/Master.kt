package com.intjic.master
import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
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
            card.addView(UI.pill(a, "Preview the popup").apply {
                setOnClickListener { startActivity(Intent(a, PopupActivity::class.java)) }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = UI.dp(a, 10) })
        })
    }
    override fun onResume() {
        super.onResume()
        perm?.text = if (Settings.canDrawOverlays(this)) "✓ Allowed" else "Not allowed yet (a full-screen notification is used instead)"
    }
}

class PopupActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val a = this
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        getSystemService(NotificationManager::class.java).cancel(1)

        val dim = FrameLayout(a).apply {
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
            background = UI.round(a, UI.CHIP, 16); requestFocus()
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
        val dismiss = UI.pill(a, "Dismiss", false).apply { setOnClickListener { finish() } }
        val send = UI.pill(a, "Send  ➤")
        send.setOnClickListener {
            val t = et.text.toString().trim()
            if (t.isEmpty()) { et.error = "Write something first"; return@setOnClickListener }
            if (Cfg.topic(a).isBlank()) { Toast.makeText(a, "Set the private link first", Toast.LENGTH_LONG).show(); return@setOnClickListener }
            send.text = "Sending…"; send.isEnabled = false
            Thread {
                val ok = Ntfy.post(Cfg.topic(a), "INTJic is doing: $t")
                runOnUiThread {
                    if (ok) { Toast.makeText(a, "Sent ✓", Toast.LENGTH_SHORT).show(); finish() }
                    else { send.text = "Retry"; send.isEnabled = true; Toast.makeText(a, "No internet, try again", Toast.LENGTH_SHORT).show() }
                }
            }.start()
        }
        buttons.addView(dismiss, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = UI.dp(a, 10) })
        buttons.addView(send, LinearLayout.LayoutParams(0, -2, 2f))
        card.addView(buttons)
        dim.addView(card, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        setContentView(dim)
    }
}

class AskReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Cfg.enabled(c)) Alarm.scheduleNext(c)
        if (!Cfg.active(c)) return
        val intent = Intent(c, PopupActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Settings.canDrawOverlays(c)) { c.startActivity(intent); return }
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
