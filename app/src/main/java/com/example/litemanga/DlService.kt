package com.example.litemanga

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.os.IBinder
import kotlinx.coroutines.*
import org.json.JSONArray

object Q {
    private fun p(c: Context) = c.getSharedPreferences("q", 0)
    @Synchronized fun get(c: Context): List<String> {
        val a = JSONArray(p(c).getString("q", "[]")); return (0 until a.length()).map { a.getString(it) }
    }
    @Synchronized private fun set(c: Context, l: List<String>) { p(c).edit().putString("q", JSONArray(l).toString()).apply() }
    @Synchronized fun add(c: Context, ids: List<String>) { val l = get(c).toMutableList(); ids.forEach { if (it !in l) l.add(it) }; set(c, l) }
    @Synchronized fun remove(c: Context, id: String) { set(c, get(c) - id) }
    @Synchronized fun clear(c: Context) { set(c, emptyList()) }
    fun wifiOnly(c: Context) = p(c).getBoolean("wifi", true)
    fun setWifi(c: Context, b: Boolean) { p(c).edit().putBoolean("wifi", b).apply() }
}

class DlService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "CANCEL") { Q.clear(this); job?.cancel(); finish("Downloads cancelled"); return START_NOT_STICKY }
        startForeground(1, note("Starting…", true))
        if (job?.isActive != true) job = scope.launch { run() }
        return START_NOT_STICKY
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    private fun note(text: String, ongoing: Boolean): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("dl", "Downloads", NotificationManager.IMPORTANCE_LOW))
        val b = Notification.Builder(this, "dl").setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("LiteManga").setContentText(text)
        if (ongoing) {
            val pi = PendingIntent.getService(this, 0, Intent(this, DlService::class.java).setAction("CANCEL"), PendingIntent.FLAG_IMMUTABLE)
            b.setOngoing(true).addAction(Notification.Action.Builder(0, "Cancel", pi).build())
        } else b.setAutoCancel(true)
        return b.build()
    }

    private fun update(text: String) = getSystemService(NotificationManager::class.java).notify(1, note(text, true))

    private fun finish(text: String?) {
        stopForeground(true)
        if (text != null) getSystemService(NotificationManager::class.java).notify(2, note(text, false))
        stopSelf()
    }

    private suspend fun run() {
        if (Q.get(this).isEmpty()) { finish(null); return }
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        var done = 0; var failed = 0
        while (true) {
            val q = Q.get(this); val id = q.firstOrNull() ?: break
            val total = done + failed + q.size
            if (Dl.has(this, id)) { Q.remove(this, id); continue }
            if (filesDir.usableSpace < 300L * 1024 * 1024) { Q.clear(this); finish("Stopped: phone storage is almost full"); return }
            while (cm.activeNetwork == null || (Q.wifiOnly(this) && cm.isActiveNetworkMetered)) {
                update("Waiting for Wi-Fi… ($done/$total)"); delay(15000)
            }
            update("Downloading ${done + 1} of $total")
            var ok = false
            repeat(3) { if (!ok) { ok = Dl.download(this, id); if (!ok) delay(4000) } }
            Q.remove(this, id)
            if (ok) done++ else failed++
        }
        finish("Finished: $done chapters saved" + if (failed > 0) ", $failed failed" else "")
    }
}
