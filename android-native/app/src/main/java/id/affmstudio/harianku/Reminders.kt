package id.affmstudio.harianku

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import org.json.JSONObject

private const val CHANNEL = "reminders"

fun canNotify(c: Context) = c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

fun notifyUser(c: Context, title: String, body: String, tag: String) {
    val nm = c.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel(CHANNEL, "Pengingat tugas", NotificationManager.IMPORTANCE_HIGH))
    if (!nm.areNotificationsEnabled()) return
    val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val n = android.app.Notification.Builder(c, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(body)
        .setContentIntent(open).setAutoCancel(true).build()
    nm.notify(tag, 1, n)
}

private fun intentFor(c: Context, key: String) =
    Intent(c, ReminderReceiver::class.java).setData(Uri.parse("harianku://reminder/$key"))

/** One alarm 5 minutes before every upcoming deadline, so reminders arrive with the app closed. */
fun scheduleReminders(c: Context, data: AppData) {
    val am = c.getSystemService(AlarmManager::class.java)
    val store = c.getSharedPreferences("alarms", Context.MODE_PRIVATE)
    for (key in store.getStringSet("keys", emptySet()).orEmpty()) {
        PendingIntent.getBroadcast(c, 0, intentFor(c, key), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
            ?.let { am.cancel(it); it.cancel() }
    }
    val keys = mutableSetOf<String>()
    val now = System.currentTimeMillis()
    for (t in data.tasks) {
        if (t.done.isNotEmpty() || t.due.isEmpty()) continue
        val step = when (t.repeat) { "daily" -> 1; "weekly" -> 7; else -> 0 }
        for (i in 0 until (if (step > 0) 7 else 1)) {
            if (keys.size >= 200) break
            val end = deadline(shift(t.due, i * step), t.time)
            val at = end - 5 * 60_000
            if (at <= now) continue
            val key = "${t.id}.$i"
            val pi = PendingIntent.getBroadcast(c, 0, intentFor(c, key).putExtra("title", t.title),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            keys += key
        }
    }
    store.edit().putStringSet("keys", keys).apply()
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: return
        notifyUser(context, "5 menit lagi", title, intent.data?.lastPathSegment ?: title)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val raw = context.getSharedPreferences("harianku", Context.MODE_PRIVATE).getString("harianku.v1", null) ?: return
        runCatching { scheduleReminders(context, parseData(JSONObject(raw))) }
    }
}
