package com.intjic.receiver
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.IBinder
import com.intjic.shared.*
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (android.os.Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        setContentView(settingsScreen(this, "INTJic Receiver", {
            val s = Intent(this, ListenService::class.java)
            stopService(s)
            if (Cfg.enabled(this) && Cfg.topic(this).isNotBlank()) startForegroundService(s)
        }))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Cfg.enabled(c)) c.startForegroundService(Intent(c, ListenService::class.java))
    }
}

class ListenService : Service() {
    @Volatile private var running = false
    @Volatile private var conn: HttpURLConnection? = null
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("bg", "Listening", NotificationManager.IMPORTANCE_MIN))
        nm.createNotificationChannel(NotificationChannel("msg", "Messages", NotificationManager.IMPORTANCE_HIGH))
        val n = Notification.Builder(this, "bg").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Listening for updates").build()
        if (android.os.Build.VERSION.SDK_INT >= 29)
            startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(2, n)
        if (!running) { running = true; Thread { loop(nm) }.start() }
        return START_STICKY
    }

    private fun loop(nm: NotificationManager) {
        while (running) {
            try {
                val t = Cfg.topic(this)
                if (t.isNotBlank()) {
                    val c = URL("https://ntfy.sh/$t/raw").openConnection() as HttpURLConnection
                    conn = c
                    c.connectTimeout = 15000; c.readTimeout = 120000
                    c.inputStream.bufferedReader().forEachLine { line ->
                        if (running && line.isNotBlank() && Cfg.active(this))
                            nm.notify(System.currentTimeMillis().toInt(), Notification.Builder(this, "msg")
                                .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("INTJic")
                                .setContentText(line).setStyle(Notification.BigTextStyle().bigText(line)).build())
                    }
                }
            } catch (e: Exception) { }
            try { Thread.sleep(5000) } catch (e: Exception) { }
        }
    }
    override fun onDestroy() { running = false; val c = conn; Thread { try { c?.disconnect() } catch (e: Exception) { } }.start(); super.onDestroy() }
}
