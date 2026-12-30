package id.affmstudio.harianku

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class Toast(val id: Long, val text: String, val undo: (() -> Unit)? = null)
data class Pop(val id: Long, val points: Int, val at: Offset)

/** Everything the screens read. Port of the behaviour in app.js. */
object H {
    private lateinit var app: Context
    var data by mutableStateOf(AppData()); private set
    var route by mutableStateOf("home")
    var filter by mutableStateOf("open")
    var tab by mutableStateOf("notes")
    var query by mutableStateOf("")
    var month by mutableStateOf(today().take(7))
    var toast by mutableStateOf<Toast?>(null)
    val pops = mutableStateListOf<Pop>()
    var editNote by mutableStateOf<String?>(null)
    var editTask by mutableStateOf<String?>(null)
    var now by mutableStateOf(System.currentTimeMillis()); private set
    var day by mutableStateOf(today()); private set
    var tap = Offset(500f, 900f)

    var timerMins by mutableStateOf(25); private set
    var timerLeft by mutableStateOf(1500); private set
    var timerEnd by mutableStateOf(0L); private set

    private val prefs get() = app.getSharedPreferences("harianku", Context.MODE_PRIVATE)
    private var loaded = false
    private var seq = 0L
    private val main = Handler(Looper.getMainLooper())

    fun init(context: Context) {
        if (loaded) return
        app = context.applicationContext
        data = prefs.getString("harianku.v1", null)?.let { runCatching { parseData(JSONObject(it)) }.getOrNull() } ?: AppData()
        timerMins = prefs.getInt("mins", 25)
        timerEnd = prefs.getLong("end", 0L)
        timerLeft = prefs.getInt("left", timerMins * 60)
        loaded = true
        save()
    }

    private fun save() {
        prefs.edit().putString("harianku.v1", data.toJson().toString()).apply()
    }
    private var scheduled: List<Task>? = null
    fun update(next: AppData) {
        data = next
        save()
        if (scheduled != next.tasks) { scheduled = next.tasks; runCatching { scheduleReminders(app, next) } }
    }
    fun reschedule() { runCatching { scheduleReminders(app, data) } }

    fun go(r: String) { if (route != r) route = r }

    fun say(text: String, undo: (() -> Unit)? = null) {
        val t = Toast(++seq, text, undo)
        toast = t
        main.postDelayed({ if (toast?.id == t.id) toast = null }, if (undo != null) 6000L else 3000L)
    }

    fun vibrate(vararg pattern: Long) {
        @Suppress("DEPRECATION")
        val v = app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        runCatching { v.vibrate(VibrationEffect.createWaveform(longArrayOf(0L) + pattern, -1)) }
    }

    fun chime() {
        runCatching {
            val rate = 44100
            val buf = ShortArray((rate * .44).toInt())
            for (i in buf.indices) {
                val t = i.toDouble() / rate
                val second = t >= .22
                val local = if (second) t - .22 else t
                if (local > .2) continue
                val f = if (second) 1175.0 else 880.0
                buf[i] = (sin(2 * PI * f * local) * .18 * exp(-local * 26) * Short.MAX_VALUE).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(buf.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
            track.write(buf, 0, buf.size)
            track.play()
            main.postDelayed({ track.release() }, 800)
        }
    }

    /* ---------- trophies ---------- */
    private fun AppData.award(key: String, points: Int): AppData {
        if (awards.containsKey(key)) return this
        val after = copy(awards = awards + (key to points))
        val p = Pop(++seq, points, tap)
        pops.add(p)
        main.postDelayed({ pops.remove(p) }, 1200)
        vibrate(30)
        if (after.level() > level()) say("Naik ke level ${after.level()}: ${after.rank()}")
        return after
    }
    private fun AppData.revoke(key: String) = copy(awards = awards - key)
    private fun AppData.syncWeekly(): AppData {
        val key = "g:" + mondayOf()
        return if (weeklyTaskCount() >= weeklyGoal) award(key, 50) else revoke(key)
    }

    /* ---------- tasks ---------- */
    fun toggleTask(id: String) {
        val t = data.tasks.find { it.id == id } ?: return
        if (t.locked()) return say("Terkunci. Baru bisa dicentang tanggal ${nice(t.due)}.")
        var d = data
        if (t.done.isNotEmpty()) {
            if (t.due.isNotEmpty() && t.end() <= System.currentTimeMillis() && t.end() >= d.since)
                return say("Waktunya sudah lewat, jadi tidak bisa dibatalkan.")
            d = d.copy(tasks = d.tasks.filter { it.id != t.next || it.done.isNotEmpty() }
                .map { if (it.id == id) it.copy(done = "", next = "") else it }).revoke("t:$id").syncWeekly()
        } else {
            val copy = if (t.repeat.isNotEmpty()) nextRepeat(t) else null
            d = d.copy(tasks = d.tasks.map { if (it.id == id) it.copy(done = today(), next = copy?.id ?: "") else it })
                .award("t:$id", t.points()).syncWeekly()
            if (copy != null) d = d.copy(tasks = d.tasks + copy)
        }
        update(d)
    }

    fun addTask(title: String, due: String, time: String, high: Boolean, repeat: String): Boolean {
        val name = title.trim()
        if (name.isEmpty()) return false
        val day = due.ifEmpty { if (repeat.isNotEmpty() || time.isNotEmpty()) today() else "" }
        if (day.isNotEmpty() && deadline(day, time) <= System.currentTimeMillis()) {
            say("Waktu itu sudah lewat. Pilih waktu yang akan datang."); return false
        }
        update(data.copy(tasks = data.tasks + Task(uid(), name.take(200), day, high, time, "", repeat)))
        if (route == "today" && due > today()) say("Disimpan untuk " + nice(due) + ". Lihat di Tugas.")
        watch()
        return true
    }

    fun saveTask(next: Task): Boolean {
        val old = data.tasks.find { it.id == next.id } ?: return false
        if (old.done.isEmpty() && next.due.isNotEmpty() && (next.due != old.due || next.time != old.time) && next.end() <= System.currentTimeMillis()) {
            say("Waktu itu sudah lewat. Pilih waktu yang akan datang."); return false
        }
        update(data.copy(tasks = data.tasks.map { if (it.id == next.id) next else it }))
        return true
    }

    fun removeTask(id: String) {
        val i = data.tasks.indexOfFirst { it.id == id }
        if (i < 0) return
        val gone = data.tasks[i]
        var d = data.copy(tasks = data.tasks - gone)
        if (gone.done.isNotEmpty()) d = d.syncWeekly()
        update(d)
        say("Dihapus.") { update(data.copy(tasks = data.tasks.toMutableList().apply { add(minOf(i, size), gone) }).syncWeekly()) }
    }

    /* ---------- habits ---------- */
    fun toggleHabit(id: String) {
        val h = data.habits.find { it.id == id } ?: return
        val d = today()
        val on = d in h.log
        val next = data.copy(habits = data.habits.map { if (it.id == id) it.copy(log = if (on) it.log - d else it.log + d) else it })
        update(if (on) next.revoke("h:$id:$d") else next.award("h:$id:$d", 30))
    }
    fun addHabit(title: String): Boolean {
        val name = title.trim()
        if (name.isEmpty()) return false
        update(data.copy(habits = data.habits + Habit(uid(), name.take(80))))
        return true
    }
    /* a deleted habit gives back today's trophy, so it cannot be farmed */
    fun removeHabit(id: String) {
        val i = data.habits.indexOfFirst { it.id == id }
        if (i < 0) return
        val gone = data.habits[i]
        val key = "h:$id:${today()}"
        val points = data.awards[key]
        update(data.copy(habits = data.habits - gone).revoke(key))
        say("Dihapus.") {
            val back = data.copy(habits = data.habits.toMutableList().apply { add(minOf(i, size), gone) })
            update(if (points != null) back.copy(awards = back.awards + (key to points)) else back)
        }
    }

    /* ---------- notes and money ---------- */
    fun putNote(n: Note) {
        val exists = data.notes.any { it.id == n.id }
        if (!exists && n.title.isBlank() && n.body.isBlank()) return
        update(data.copy(notes = if (exists) data.notes.map { if (it.id == n.id) n else it } else data.notes + n))
    }
    fun removeNote(id: String) {
        val i = data.notes.indexOfFirst { it.id == id }
        if (i < 0) return
        val gone = data.notes[i]
        update(data.copy(notes = data.notes - gone))
        say("Dihapus.") { update(data.copy(notes = data.notes.toMutableList().apply { add(minOf(i, size), gone) })) }
    }
    fun addMoney(amount: Long, kind: String, date: String, title: String): Boolean {
        if (amount <= 0) { say("Isi jumlah uangnya dulu."); return false }
        val d = date.ifEmpty { today() }
        update(data.copy(money = data.money + Money(uid(), kind, minOf(amount, 1_000_000_000_000L), title.trim().take(100), d)))
        month = d.take(7)
        return true
    }
    fun removeMoney(id: String) {
        val i = data.money.indexOfFirst { it.id == id }
        if (i < 0) return
        val gone = data.money[i]
        update(data.copy(money = data.money - gone))
        say("Dihapus.") { update(data.copy(money = data.money.toMutableList().apply { add(minOf(i, size), gone) })) }
    }
    fun moveMonth(n: Int) { month = YearMonth.parse(month).plusMonths(n.toLong()).toString() }

    fun setGoal(goal: Int?) {
        if (goal == null || goal < 1 || goal > 100) return say("Target harus antara 1 sampai 100 tugas.")
        update(data.copy(weeklyGoal = goal).syncWeekly())
        say("Target mingguan diperbarui.")
    }
    fun restore(next: AppData) {
        val before = data
        update(next)
        say("Cadangan dipulihkan.") { update(before) }
    }

    /* ---------- focus timer: based on the end time, so it stays right in the background ---------- */
    private fun saveTimer() { prefs.edit().putInt("mins", timerMins).putLong("end", timerEnd).putInt("left", timerLeft).apply() }
    fun mode(m: Int) { timerMins = m; timerLeft = m * 60; timerEnd = 0; saveTimer() }
    fun run() { timerEnd = if (timerEnd != 0L) 0L else System.currentTimeMillis() + timerLeft * 1000L; saveTimer() }
    fun reset() { timerLeft = timerMins * 60; timerEnd = 0; saveTimer() }

    /* warns 5 minutes ahead; removes tasks whose time ran out */
    private fun watch() {
        val nowMs = System.currentTimeMillis()
        var d = data
        val gone = mutableListOf<Pair<Task, Int>>()
        var changed = false
        for (t in data.tasks) {
            if (t.done.isNotEmpty() || t.due.isEmpty()) continue
            val end = t.end()
            val stamp = t.due + " " + t.time
            if (end <= nowMs) {
                if (end < d.since) continue
                d = d.copy(tasks = d.tasks.filter { it.id != t.id })
                val lose = minOf(10, d.total())
                if (lose > 0) d = d.copy(awards = d.awards + ("x:" + t.id to -lose))
                if (t.repeat.isNotEmpty()) d = d.copy(tasks = d.tasks + nextRepeat(t))
                gone += t to lose; changed = true
            } else if (end - nowMs <= 5 * 60_000 && t.warned != stamp) {
                d = d.copy(tasks = d.tasks.map { if (it.id == t.id) it.copy(warned = stamp) else it })
                changed = true
                val mins = maxOf(1L, (end - nowMs + 59_999) / 60_000)
                say("$mins menit lagi: ${t.title}"); chime(); vibrate(200, 100, 200)
            }
        }
        if (!changed) return
        if (gone.isNotEmpty()) {
            val lost = gone.sumOf { it.second }
            val text = if (gone.size == 1) "Waktu habis: ${gone[0].first.title}" else "${gone.size} tugas terlewat"
            say("$text. Dihapus, -$lost trophy.")
            notifyUser(app, "Tugas terlewat", "$text, -$lost trophy.", "late")
        }
        update(d)
    }

    fun beat() {
        now = System.currentTimeMillis()
        if (day != today()) day = today()
        watch()
        if (timerEnd == 0L) return
        timerLeft = maxOf(0L, Math.round((timerEnd - System.currentTimeMillis()) / 1000.0)).toInt()
        if (timerLeft > 0) return
        val focused = timerMins == 25
        timerEnd = 0; timerLeft = timerMins * 60; saveTimer()
        vibrate(300, 150, 300); chime()
        say(if (focused) "Sesi fokus selesai, +40 trophy. Waktunya rehat." else "Rehat selesai.")
        if (focused) {
            val d = LocalDate.now().toString()
            update(data.copy(
                focus = data.focus + (d to ((data.focus[d] ?: 0.0) + 25)),
                focusSessions = (data.focusSessions + FocusSession(uid(), d, 25, "focus", System.currentTimeMillis())).takeLast(1000)
            ).award("f:" + uid(), 40))
        }
    }
}
