package id.affmstudio.harianku

import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

// Port of the data layer in the web app.js. The JSON layout is identical, so web backups restore here.

val ID_LOCALE: Locale = Locale("id", "ID")

data class Task(
    val id: String, val title: String, val due: String = "", val high: Boolean = false, val time: String = "",
    val warned: String = "", val repeat: String = "", val done: String = "", val next: String = ""
)
data class Habit(val id: String, val title: String, val log: List<String> = emptyList())
data class Note(val id: String, val title: String, val body: String, val pin: Boolean, val at: Long)
data class FocusSession(val id: String, val date: String, val minutes: Int, val mode: String, val completedAt: Long)
data class Money(val id: String, val kind: String, val amount: Long, val title: String, val date: String)
data class Prefs(
    val theme: String = "light", val bg: String = "grid", val accent: String = "#7c5cff", val motion: String = "full",
    val labels: String = "show", val blur: Int = 22, val alpha: Int = 7, val shine: Int = 55, val radius: Int = 24
)
data class AppData(
    val name: String = "", val photo: String = "", val prefs: Prefs = Prefs(),
    val tasks: List<Task> = emptyList(), val habits: List<Habit> = emptyList(), val notes: List<Note> = emptyList(),
    val focus: Map<String, Double> = emptyMap(), val focusSessions: List<FocusSession> = emptyList(),
    val weeklyGoal: Int = 10, val money: List<Money> = emptyList(), val since: Long = System.currentTimeMillis(),
    val awards: Map<String, Int> = emptyMap()
)

/* ---------- dates ---------- */
fun today(): String = LocalDate.now().toString()
fun shift(key: String, n: Int): String = LocalDate.parse(key).plusDays(n.toLong()).toString()
fun nice(key: String, pattern: String = "d MMM"): String =
    LocalDate.parse(key).format(DateTimeFormatter.ofPattern(pattern, ID_LOCALE))
fun isDay(v: String) = Regex("\\d{4}-\\d{2}-\\d{2}").matches(v) && runCatching { LocalDate.parse(v) }.isSuccess
fun isTime(v: String) = Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(v)
fun uid(): String = System.currentTimeMillis().toString(36) + Random.nextLong(1_000_000, 50_000_000).toString(36)

fun deadline(due: String, time: String): Long {
    if (due.isEmpty()) return 0
    val t = if (time.isEmpty()) LocalTime.of(23, 59, 59) else LocalTime.parse(time)
    return LocalDate.parse(due).atTime(t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
fun Task.end() = deadline(due, time)
fun Task.late() = done.isEmpty() && due.isNotEmpty() && end() <= System.currentTimeMillis()
fun Task.locked() = done.isEmpty() && repeat.isNotEmpty() && due > today()
fun Task.points() = if (high) 50 else 30

fun number(n: Long): String = NumberFormat.getIntegerInstance(ID_LOCALE).format(n)
fun rupiah(n: Long) = (if (n < 0) "-" else "") + "Rp" + number(abs(n))
fun jsNum(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

/* ---------- trophies and derived values ---------- */
val RANKS = listOf("Pemula", "Rajin", "Konsisten", "Disiplin", "Juara", "Legenda")
fun AppData.total() = maxOf(0, awards.values.sum())
fun AppData.level() = total() / 300 + 1
fun AppData.rank() = RANKS[minOf(RANKS.size - 1, (level() - 1) / 2)]

fun AppData.ordered(list: List<Task>) = list.sortedWith(
    compareBy<Task> { it.done.isNotEmpty() }.thenByDescending { it.high }.thenBy { if (it.due.isEmpty()) Long.MAX_VALUE else it.end() }
)
fun AppData.todayTasks() = ordered(tasks.filter { (it.done.isEmpty() && it.due.isNotEmpty() && it.due <= today()) || it.done == today() })

data class Progress(val all: Int, val done: Int, val pct: Int)
fun AppData.progress(): Progress {
    val t = todayTasks()
    val all = t.size + habits.size
    val done = t.count { it.done.isNotEmpty() } + habits.count { today() in it.log }
    return Progress(all, done, if (all > 0) Math.round(done * 100f / all) else 0)
}
fun Habit.streak(): Int {
    val set = log.toHashSet()
    var d = if (today() in set) today() else shift(today(), -1)
    var n = 0
    while (d in set) { n++; d = shift(d, -1) }
    return n
}
fun bestRun(log: List<String>): Int {
    var best = 0; var run = 0; var prev = ""
    for (d in log.toSortedSet()) {
        run = if (prev.isNotEmpty() && shift(prev, 1) == d) run + 1 else 1
        best = maxOf(best, run); prev = d
    }
    return best
}
data class Stats(val tasks: Int, val best: Int, val focus: Int)
fun AppData.stats() = Stats(
    awards.keys.count { it.startsWith("t") },
    habits.maxOfOrNull { bestRun(it.log) } ?: 0,
    awards.keys.count { it.startsWith("f") }
)
fun mondayOf(key: String = today()): String {
    val d = LocalDate.parse(key)
    return d.minusDays((d.dayOfWeek.value - 1).toLong()).toString()
}
fun weekDays(start: String = mondayOf()) = (0..6).map { shift(start, it) }
data class Activity(val tasks: Int, val habits: Int, val focus: Double)
fun AppData.activityFor(key: String) = Activity(tasks.count { it.done == key }, habits.count { key in it.log }, focus[key] ?: 0.0)
fun AppData.weeklyTaskCount() = tasks.count { it.done.isNotEmpty() && it.done >= mondayOf() && it.done <= today() }
fun monthCells(month: String): List<String> {
    val ym = YearMonth.parse(month)
    val offset = ym.atDay(1).dayOfWeek.value - 1
    return List(offset) { "" } + (1..ym.lengthOfMonth()).map { ym.atDay(it).toString() }
}

fun nextRepeat(t: Task): Task {
    val step = if (t.repeat == "daily") 1 else 7
    var due = shift(t.due.ifEmpty { today() }, step)
    while (deadline(due, t.time) <= System.currentTimeMillis() || due <= today()) due = shift(due, step)
    return t.copy(id = uid(), due = due, done = "", next = "", warned = "")
}

/* ---------- JSON ---------- */
private fun JSONObject.str(k: String, max: Int = 10_000): String =
    if (isNull(k)) "" else opt(k)?.toString()?.take(max) ?: ""
private fun JSONObject.objects(k: String): List<JSONObject> {
    val a = optJSONArray(k) ?: return emptyList()
    return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.take(3000)
}
private fun cleanId(v: String) = if (Regex("[a-z0-9]{1,24}").matches(v)) v else uid()

fun parseData(raw: JSONObject): AppData {
    val p = raw.optJSONObject("prefs") ?: JSONObject()
    val def = Prefs()
    fun pick(k: String, ok: List<String>, d: String) = p.str(k).let { if (it in ok) it else d }
    fun range(k: String, lo: Int, hi: Int, d: Int): Int {
        val v = p.opt(k) as? Number ?: return d
        return if (v.toDouble() >= lo && v.toDouble() <= hi) v.toInt() else d
    }
    val accent = p.str("accent")
    val prefs = Prefs(
        theme = pick("theme", listOf("light", "dark", "system"), if (raw.str("theme") == "dark") "dark" else def.theme),
        bg = pick("bg", listOf("aurora", "grid", "solid"), def.bg),
        accent = if (Regex("#[0-9a-fA-F]{6}").matches(accent)) accent.lowercase() else def.accent,
        motion = pick("motion", listOf("full", "reduced"), def.motion),
        labels = pick("labels", listOf("show", "hide"), def.labels),
        blur = range("blur", 0, 40, def.blur), alpha = range("alpha", 2, 22, def.alpha),
        shine = range("shine", 0, 100, def.shine), radius = range("radius", 8, 36, def.radius)
    )
    val tasks = raw.objects("tasks").map { t ->
        Task(
            cleanId(t.str("id")), t.str("title", 200), t.str("due").takeIf(::isDay) ?: "", t.optBoolean("high"),
            t.str("time").takeIf(::isTime) ?: "", t.str("warned", 20),
            t.str("repeat").takeIf { it == "daily" || it == "weekly" } ?: "",
            t.str("done").takeIf(::isDay) ?: "", t.str("next", 24)
        )
    }
    val habits = raw.objects("habits").map { h ->
        val log = h.optJSONArray("log") ?: JSONArray()
        Habit(cleanId(h.str("id")), h.str("title", 80), (0 until log.length()).map { log.optString(it) }.filter(::isDay))
    }
    val notes = raw.objects("notes").map { n ->
        Note(cleanId(n.str("id")), n.str("title", 120), n.str("body", 20000), n.optBoolean("pin"), n.optLong("at"))
    }
    val focus = mutableMapOf<String, Double>()
    raw.optJSONObject("focus")?.let { f ->
        f.keys().forEach { k -> val v = f.optDouble(k, 0.0); if (isDay(k) && v > 0) focus[k] = v }
    }
    val sessions = raw.objects("focusSessions").map { x ->
        FocusSession(
            cleanId(x.str("id")), x.str("date").takeIf(::isDay) ?: today(),
            x.optInt("minutes", 25).coerceIn(1, 180), if (x.str("mode") == "custom") "custom" else "focus", x.optLong("completedAt")
        )
    }.takeLast(1000)
    val money = raw.objects("money").map { m ->
        Money(
            cleanId(m.str("id")), if (m.str("kind") == "in") "in" else "out",
            m.optLong("amount").coerceIn(0L, 1_000_000_000_000L), m.str("title", 100), m.str("date").takeIf(::isDay) ?: today()
        )
    }
    val awards = linkedMapOf<String, Int>()
    val a = raw.optJSONObject("awards")
    if (a != null) {
        a.keys().forEach { k ->
            val v = a.optDouble(k, 0.0)
            val ok = Regex("[thfxg]:[a-z0-9:-]{1,48}").matches(k) && (if (k[0] == 'x') v < 0 && v >= -10 else v > 0 && v <= 200)
            if (ok) awards[k] = Math.round(v).toInt()
        }
    } else {
        tasks.forEach { if (it.done.isNotEmpty()) awards["t:" + it.id] = it.points() }
        habits.forEach { h -> h.log.forEach { awards["h:${h.id}:$it"] = 30 } }
    }
    val photo = raw.str("photo", 200_000)
    return AppData(
        name = raw.str("name", 24),
        photo = if (photo.length < 200_000 && photo.startsWith("data:image/jpeg;base64,")) photo else "",
        prefs = prefs, tasks = tasks, habits = habits, notes = notes, focus = focus, focusSessions = sessions,
        weeklyGoal = raw.optInt("weeklyGoal", 10).coerceIn(1, 100), money = money,
        since = raw.optLong("since").takeIf { it > 0 } ?: System.currentTimeMillis(), awards = awards
    )
}

private fun arr(list: List<JSONObject>) = JSONArray().apply { list.forEach { put(it) } }

fun AppData.toJson(): JSONObject = JSONObject()
    .put("name", name).put("photo", photo)
    .put("prefs", JSONObject().put("theme", prefs.theme).put("bg", prefs.bg).put("accent", prefs.accent).put("motion", prefs.motion)
        .put("labels", prefs.labels).put("blur", prefs.blur).put("alpha", prefs.alpha).put("shine", prefs.shine).put("radius", prefs.radius))
    .put("tasks", arr(tasks.map { JSONObject().put("id", it.id).put("title", it.title).put("due", it.due).put("high", it.high)
        .put("time", it.time).put("warned", it.warned).put("repeat", it.repeat).put("done", it.done).put("next", it.next) }))
    .put("habits", arr(habits.map { JSONObject().put("id", it.id).put("title", it.title).put("log", JSONArray(it.log)) }))
    .put("notes", arr(notes.map { JSONObject().put("id", it.id).put("title", it.title).put("body", it.body).put("pin", it.pin).put("at", it.at) }))
    .put("focus", JSONObject().apply { focus.forEach { (k, v) -> put(k, v) } })
    .put("focusSessions", arr(focusSessions.map { JSONObject().put("id", it.id).put("date", it.date).put("minutes", it.minutes)
        .put("mode", it.mode).put("completedAt", it.completedAt) }))
    .put("weeklyGoal", weeklyGoal)
    .put("money", arr(money.map { JSONObject().put("id", it.id).put("kind", it.kind).put("amount", it.amount).put("title", it.title).put("date", it.date) }))
    .put("since", since)
    .put("awards", JSONObject().apply { awards.forEach { (k, v) -> put(k, v) } })
