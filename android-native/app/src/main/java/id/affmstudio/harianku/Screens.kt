package id.affmstudio.harianku

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

val APPS = listOf(
    listOf("tasks", "Tugas", "tasks", "4"), listOf("habits", "Kebiasaan", "habits", "1"), listOf("notes", "Catatan", "notes", "2"),
    listOf("focus", "Fokus", "focus", "3"), listOf("trophy", "Trophy", "trophy", "7"), listOf("today", "Hari ini", "today", "0"),
    listOf("profile", "Profil", "user", "5"), listOf("settings", "Pengaturan", "sliders", "6"), listOf("stats", "Statistik", "chart", "5")
)

@Composable
fun Screen(route: String) {
    H.day // recompose at midnight
    when (route) {
        "tasks" -> Tasks()
        "habits" -> Habits()
        "notes" -> Notes()
        "focus" -> Focus()
        "stats" -> StatsScreen()
        "trophy" -> Trophy()
        "profile" -> Profile()
        "settings" -> Settings()
        "today" -> Today()
        else -> Home()
    }
}

@Composable
fun TaskRow(t: Task) {
    val pal = LocalPal.current
    H.now / 30_000
    val info = listOfNotNull(
        if (t.due.isEmpty()) null else (if (t.due == today()) "Hari ini" else nice(t.due)) + (if (t.time.isNotEmpty()) " " + t.time else ""),
        if (t.repeat.isEmpty()) null else if (t.repeat == "daily") "tiap hari" else "tiap minggu",
        if (t.high) "penting" else null
    ).joinToString(", ")
    val done = t.done.isNotEmpty()
    Row(Modifier.fillMaxWidth().glass().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CheckBoxTile(done, t.locked()) { H.toggleTask(t.id) }
        Column(Modifier.weight(1f).press(.98f) { H.editTask = t.id }) {
            T(t.title, weight = 600, color = if (done) pal.muted else pal.ink, strike = done)
            Small(info.ifEmpty { "Tanpa tanggal" })
        }
        if (t.late()) T("Terlambat", 11.5f, 800, DANGER) else Pts("+${t.points()}")
    }
}

@Composable
fun Pts(text: String) = T(text, 11.84f, 800, if (LocalPal.current.dark) Color(0xFFFFCC55) else Color(0xFFA96A00), lines = 1)

@Composable
fun CheckBoxTile(on: Boolean, locked: Boolean = false, onClick: () -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(13.dp)
    Box(
        Modifier.press(.8f) { onClick() }.size(36.dp).clip(shape).background(if (on) pal.accent else Color.Transparent)
            .border(2.dp, if (locked) pal.line else pal.accent, shape),
        contentAlignment = Alignment.Center
    ) {
        if (locked) Ico("lock", 18.dp, pal.muted.copy(alpha = .7f), 2f)
        else if (on) Ico("check", 20.dp, Color.White, 3f)
    }
}

@Composable
fun AddTask(initialDue: String) {
    var title by remember { mutableStateOf("") }
    var due by remember { mutableStateOf(initialDue) }
    var time by remember { mutableStateOf("") }
    var high by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(title, { title = it }, "Tulis tugas baru", Modifier.weight(1f))
            Btn("Tambah", kind = Kind.Main) {
                if (H.addTask(title, due, time, high == "1", repeat)) { title = ""; due = initialDue; time = ""; high = ""; repeat = "" }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) { Small("Tanggal", modifier = Modifier.padding(start = 6.dp, bottom = 3.dp)); DateBox(due) { due = it } }
            Column(Modifier.weight(1f)) { Small("Jam berakhir", modifier = Modifier.padding(start = 6.dp, bottom = 3.dp)); TimeBox(time) { time = it } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Select(high, listOf("" to "Biasa (+30)", "1" to "Penting (+50)"), Modifier.weight(1f)) { high = it }
            Select(repeat, listOf("" to "Sekali", "daily" to "Tiap hari", "weekly" to "Tiap minggu"), Modifier.weight(1f)) { repeat = it }
        }
    }
}

@Composable
private fun Home() {
    val data = H.data
    val pal = LocalPal.current
    val p = data.progress()
    val open = data.tasks.count { it.done.isEmpty() }
    val top = data.habits.maxOfOrNull { it.streak() } ?: 0
    val next = data.todayTasks().filter { it.done.isEmpty() }.take(3)
    val hour = java.util.Calendar.getInstance().apply { timeInMillis = H.now }.get(java.util.Calendar.HOUR_OF_DAY)
    val hello = if (hour < 11) "Selamat pagi" else if (hour < 15) "Selamat siang" else if (hour < 18) "Selamat sore" else "Selamat malam"
    Column {
        T(hello + if (data.name.isNotEmpty()) ", ${data.name}" else "", color = pal.muted)
        H1(nice(today(), "EEEE, d MMMM"))
    }
    Stage(open, top)
    Card(padding = 0.dp) {
        Box(Modifier.padding(horizontal = 10.dp, vertical = 18.dp)) {
            Grid(APPS, 4, 8.dp, 14.dp) { app ->
                Column(Modifier.fillMaxWidth().press(.88f) { H.go(app[0]) }, horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Tile(app[2], app[3].toInt())
                    T(app[1], 11.84f, 700, lines = 1)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().press(.98f) { H.go("tasks") }.glass().padding(18.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Ring(p.pct.toFloat()) { T("${p.pct}%", weight = 800) }
        Column(Modifier.weight(1f)) {
            Big("Progres hari ini", 24f)
            Small(if (p.all > 0) "${p.done} dari ${p.all} selesai" else "Belum ada rencana hari ini")
        }
    }
    if (next.isNotEmpty()) {
        H2("Berikutnya", Modifier.padding(top = 10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { next.forEach { key(it.id) { TaskRow(it) } } }
    }
}

/** 0..1..0 forever, or still when motion is reduced */
@Composable
private fun wave(ms: Int, offset: Int = 0): State<Float> {
    if (LocalPal.current.reduced) return remember { mutableStateOf(0f) }
    return rememberInfiniteTransition(label = "float").animateFloat(
        0f, 1f, infiniteRepeatable(tween(ms, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(offset)), label = "float"
    )
}

@Composable
private fun Stage(open: Int, top: Int) {
    val pal = LocalPal.current
    val a by wave(7000)
    val b by wave(7000, 3500)
    val c by wave(3500)
    BoxWithConstraints(Modifier.fillMaxWidth().height(250.dp)) {
        val mid = maxWidth / 2
        Canvas(Modifier.offset(x = mid - 115.dp, y = 10.dp).size(230.dp)) {
            val w = size.width
            clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset.Zero, size)) }) {
                fun blob(x: Float, y: Float, color: Color, stop: Float) {
                    val center = Offset(w * x, w * y)
                    val far = maxOf(center.getDistance(), (center - Offset(w, 0f)).getDistance(), (center - Offset(0f, w)).getDistance(), (center - Offset(w, w)).getDistance())
                    drawRect(Brush.radialGradient(0f to color, stop to color.copy(alpha = 0f), center = center, radius = far), alpha = .75f)
                }
                blob(.46f, .78f, pal.accent, .62f)
                blob(.74f, .40f, Color(0xFFFF6FAE), .52f)
                blob(.30f, .28f, Color(0xFF6EE7F5), .48f)
            }
        }
        @Composable
        fun slab(x: Dp, y: Dp, h: Dp, ry: Float, rz: Float, t: Float, icon: String, value: Int, name: String, note: String, route: String) {
            val shape = RoundedCornerShape(28.dp)
            val fg = if (pal.dark) Color.White else Color(0xFF151C36)
            Column(
                Modifier.offset(x = x, y = y).graphicsLayer {
                    translationY = -14.dp.toPx() * t
                    rotationY = ry * (1f - .6f * t)
                    rotationZ = rz
                    cameraDistance = 14f
                }.size(150.dp, h).boxShadow(Color(30, 30, 90).copy(alpha = .5f), 24.dp, 36.dp, (-20).dp, 28.dp)
                    .clip(shape)
                    .background(cssGradient(150f, Color.White.copy(alpha = if (pal.dark) .22f else .88f), Color.White.copy(alpha = if (pal.dark) .07f else .5f)))
                    .border(1.dp, Color.White.copy(alpha = if (pal.dark) .26f else .8f), shape)
                    .press(.96f) { H.go(route) }.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Ico(icon, 26.dp, fg)
                Big("$value", 41.6f, fg)
                T(name, weight = 700, color = fg)
                Small(note, color = fg.copy(alpha = .75f))
            }
        }
        slab(mid - 152.dp, 14.dp, 200.dp, 18f, -7f, a, "tasks", open, "Tugas", "belum selesai", "tasks")
        slab(mid + 2.dp, 44.dp, 180.dp, -18f, 7f, b, "flame", top, "Beruntun", "hari terbaik saat ini", "habits")
        Box(Modifier.align(Alignment.BottomCenter).graphicsLayer { translationY = -10.dp.toPx() * c }) {
            Pill("${H.data.total()} trophy, level ${H.data.level()}") { H.go("trophy") }
        }
    }
}

@Composable
private fun Tasks() {
    val data = H.data
    val done = H.filter == "done"
    val list = if (done) data.tasks.filter { it.done.isNotEmpty() }.sortedByDescending { it.done }
    else data.ordered(data.tasks.filter { it.done.isEmpty() })
    Title("tasks", 4, "Tugas")
    AddTask("")
    Seg(listOf("open" to "Belum selesai", "done" to "Selesai"), H.filter) { H.filter = it }
    if (list.isEmpty()) Empty(if (done) "Belum ada tugas yang selesai." else "Daftar kosong. Tulis tugas di atas.")
    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { list.forEach { key(it.id) { TaskRow(it) } } }
}

@Composable
private fun Today() {
    val data = H.data
    val pal = LocalPal.current
    val tasks = data.todayTasks()
    val p = data.progress()
    Title("today", 0, "Hari ini")
    Row(Modifier.fillMaxWidth().glass().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Ring(p.pct.toFloat()) { T("${p.pct}%", weight = 800) }
        Column(Modifier.weight(1f)) {
            Big("${p.done} dari ${p.all}", 24f)
            Small(if (p.all > 0 && p.done == p.all) "Semua beres hari ini" else "selesai hari ini")
        }
    }
    AddTask(today())
    H2("Tugas", Modifier.padding(top = 10.dp))
    if (tasks.isEmpty()) Empty("Tidak ada tugas untuk hari ini.")
    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { tasks.forEach { key(it.id) { TaskRow(it) } } }
    H2("Kebiasaan", Modifier.padding(top = 10.dp))
    if (data.habits.isEmpty()) Empty("Belum ada kebiasaan.")
    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        data.habits.forEach { h ->
            val on = today() in h.log
            Row(Modifier.fillMaxWidth().glass().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CheckBoxTile(on) { H.toggleHabit(h.id) }
                Column(Modifier.weight(1f)) {
                    T(h.title, weight = 600, color = if (on) pal.muted else pal.ink, strike = on)
                    Small("${h.streak()} hari beruntun")
                }
                Pts("+30")
            }
        }
    }
}

@Composable
private fun Habits() {
    val data = H.data
    val pal = LocalPal.current
    val week = weekDays()
    val done = data.habits.count { today() in it.log }
    val pct = if (data.habits.isNotEmpty()) Math.round(done * 100f / data.habits.size) else 0
    var title by remember { mutableStateOf("") }
    Title("habits", 1, "Kebiasaan")
    Row(Modifier.fillMaxWidth().glass().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Ring(pct.toFloat()) { T("$pct%", weight = 800) }
        Column(Modifier.weight(1f)) { Big("$done dari ${data.habits.size}", 24f); Small("kebiasaan beres hari ini") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(title, { title = it }, "Kebiasaan baru, misalnya olahraga", Modifier.weight(1f), max = 80)
        Btn("Tambah", kind = Kind.Main) { if (H.addHabit(title)) title = "" }
    }
    if (data.habits.isEmpty()) Empty("Tambahkan satu kebiasaan kecil yang ingin kamu jaga.")
    data.habits.forEachIndexed { i, h ->
        key(h.id) {
            val (a, b) = TILE[(i + 1) % 6]
            val n = week.count { it in h.log }
            val on = today() in h.log
            Card(padding = 16.dp, gap = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Ring(Math.round(n * 100f / 7).toFloat(), 60.dp) { Small("$n/7", weight = 800, color = pal.muted) }
                    Column(Modifier.weight(1f)) { T(h.title, weight = 700); Small("${h.streak()} hari beruntun, total ${h.log.size}") }
                    Box(Modifier.size(40.dp).press { H.removeHabit(h.id) }, contentAlignment = Alignment.Center) { Ico("trash", color = pal.muted) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { d ->
                        val logged = d in h.log
                        val future = d > today()
                        val shape = RoundedCornerShape(14.dp)
                        Column(
                            Modifier.weight(1f).alpha(if (future) .5f else 1f).clip(shape)
                                .background(if (logged) cssGradient(160f, a, b) else SolidColor(Color.Transparent))
                                .then(if (logged) Modifier else Modifier.border(1.dp, pal.line, shape))
                                .press(enabled = d == today()) { H.toggleHabit(h.id) }.heightIn(min = 52.dp).padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                        ) {
                            T(nice(d, "EEE"), 10.9f, color = if (logged) Color.White else pal.muted, lines = 1)
                            T("${d.takeLast(2).toInt()}", 15.2f, 700, if (logged) Color.White else pal.ink)
                            if (future) Ico("lock", 11.dp, pal.muted)
                        }
                    }
                }
                Btn(if (on) "Sudah hari ini" else "Tandai hari ini, +30", Modifier.fillMaxWidth(), icon = if (on) "check" else null,
                    gradient = if (on) a to b else null) { H.toggleHabit(h.id) }
            }
        }
    }
}

@Composable
private fun Notes() {
    val data = H.data
    val pal = LocalPal.current
    Title("notes", 2, "Catatan")
    Seg(listOf("notes" to "Catatan", "money" to "Keuangan"), H.tab) { H.tab = it }
    if (H.tab == "money") { MoneyView(); return }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(H.query, { H.query = it }, "Cari catatan", Modifier.weight(1f))
        Btn("Tulis", kind = Kind.Main) { H.editNote = "" }
    }
    val q = H.query.lowercase()
    val notes = data.notes.filter { (it.title + "\n" + it.body).lowercase().contains(q) }
        .sortedWith(compareByDescending<Note> { it.pin }.thenByDescending { it.at })
    if (notes.isEmpty()) Empty(if (q.isNotEmpty()) "Tidak ada catatan yang cocok." else "Belum ada catatan. Ketuk Tulis untuk mulai.")
    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        notes.forEach { n ->
            Column(Modifier.fillMaxWidth().press(.98f) { H.editNote = n.id }.glass().padding(horizontal = 16.dp, vertical = 14.dp)) {
                T(n.title.ifEmpty { "Tanpa judul" }, weight = 700)
                if (n.body.isNotEmpty()) T(n.body.take(300), color = pal.muted, lines = 3)
                val date = java.time.Instant.ofEpochMilli(n.at).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
                Small((if (n.pin) "Disematkan, " else "") + nice(date))
            }
        }
    }
}

@Composable
private fun MonthSwitch(big: Boolean) {
    Row(Modifier.then(if (big) Modifier.fillMaxWidth() else Modifier), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (big) Arrangement.SpaceBetween else Arrangement.spacedBy(4.dp)) {
        val label = nice(H.month + "-01", "MMMM yyyy")
        if (big) {
            Btn("‹", size = 24f) { H.moveMonth(-1) }
            T(label, weight = 700)
            Btn("›", size = 24f) { H.moveMonth(1) }
        } else {
            Box(Modifier.size(30.dp).press { H.moveMonth(-1) }, contentAlignment = Alignment.Center) { T("‹", 20f, color = LocalPal.current.muted) }
            T(label, 12f, 700, lines = 1)
            Box(Modifier.size(30.dp).press { H.moveMonth(1) }, contentAlignment = Alignment.Center) { T("›", 20f, color = LocalPal.current.muted) }
        }
    }
}

@Composable
private fun MoneyView() {
    val data = H.data
    val pal = LocalPal.current
    val inMonth = data.money.filter { it.date.startsWith(H.month) }.sortedByDescending { it.date }
    fun sum(list: List<Money>, kind: String) = list.filter { it.kind == kind }.sumOf { it.amount }
    val green = if (pal.dark) Color(0xFF4FE3A8) else Color(0xFF0A8A55)
    val red = if (pal.dark) Color(0xFFFF8DA1) else DANGER
    Card(padding = 18.dp) {
        Small("Saldo sekarang")
        Big(rupiah(sum(data.money, "in") - sum(data.money, "out")), 36f)
    }
    var amount by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }
    var kind by remember { mutableStateOf("out") }
    var date by remember { mutableStateOf(today()) }
    var title by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MoneyField(amount, { amount = it }, Modifier.weight(1f))
            Btn("Simpan", kind = Kind.Main) {
                val value = amount.text.filter { it.isDigit() }.toLongOrNull() ?: 0L
                if (H.addMoney(value, kind, date, title)) { amount = androidx.compose.ui.text.input.TextFieldValue(""); title = ""; kind = "out"; date = today() }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Select(kind, listOf("out" to "Pengeluaran", "in" to "Pemasukan"), Modifier.weight(1f)) { kind = it }
            Box(Modifier.weight(1f)) { DateBox(date) { date = it } }
        }
        Field(title, { title = it }, "Keterangan, misalnya makan siang", Modifier.fillMaxWidth(), max = 100)
    }
    MonthSwitch(big = true)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(Modifier.weight(1f)) { Small("Pemasukan"); T(rupiah(sum(inMonth, "in")), weight = 700, color = green, lines = 1) }
        Card(Modifier.weight(1f)) { Small("Pengeluaran"); T(rupiah(sum(inMonth, "out")), weight = 700, color = red, lines = 1) }
    }
    if (inMonth.isEmpty()) Empty("Belum ada catatan uang di bulan ini.")
    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        inMonth.forEach { m ->
            Row(Modifier.fillMaxWidth().glass().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    T(m.title.ifEmpty { if (m.kind == "in") "Pemasukan" else "Pengeluaran" }, weight = 600)
                    Small(nice(m.date))
                }
                T((if (m.kind == "in") "+" else "-") + rupiah(m.amount), weight = 700, color = if (m.kind == "in") green else red, lines = 1)
                Box(Modifier.size(40.dp).press { H.removeMoney(m.id) }, contentAlignment = Alignment.Center) { Ico("trash", color = pal.muted) }
            }
        }
    }
}

@Composable
private fun Focus() {
    val data = H.data
    val pal = LocalPal.current
    val left = H.timerLeft
    Title("focus", 3, "Fokus")
    Seg(listOf("25" to "Fokus 25", "5" to "Rehat 5", "15" to "Rehat 15"), H.timerMins.toString()) { H.mode(it.toInt()) }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val size = minOf(250.dp, maxWidth * .75f)
        Ring(left * 100f / (H.timerMins * 60), size, 14.dp) {
            Big("%02d:%02d".format(left / 60, left % 60), 56f)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn(if (H.timerEnd != 0L) "Jeda" else "Mulai", Modifier.weight(1f), Kind.Main) { H.run() }
        Btn("Ulang", Modifier.weight(1f)) { H.reset() }
    }
    Card(gap = 8.dp) {
        T("${jsNum(data.focus[today()] ?: 0.0)} menit fokus hari ini", weight = 700)
        Small("${data.focusSessions.count { it.date == today() }} sesi selesai · 25 menit per sesi memberi 40 trophy", color = pal.muted)
        Btn("Lihat riwayat dan statistik") { H.go("stats") }
    }
}

@Composable
private fun SectionHead(title: String, note: String, end: String) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) { H2(title); Small(note) }
        T(end, 12.8f, 700, LocalPal.current.accent)
    }

@Composable
private fun StatsScreen() {
    val data = H.data
    val pal = LocalPal.current
    val values = weekDays().map { it to data.activityFor(it) }
    val max = maxOf(1, values.maxOf { it.second.tasks + it.second.habits })
    val count = data.weeklyTaskCount()
    val goal = data.weeklyGoal
    val month = H.month
    val weekFocus = weekDays().sumOf { data.focus[it] ?: 0.0 }
    val monthTasks = data.tasks.count { it.done.isNotEmpty() && it.done.startsWith(month) }
    val monthHabits = data.habits.sumOf { h -> h.log.count { it.startsWith(month) } }
    val monthFocus = data.focus.filterKeys { it.startsWith(month) }.values.sum()
    val totalFocus = data.focus.values.sum()
    val platform = LocalPlatform.current
    Title("chart", 5, "Statistik")
    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            Triple("Tugas selesai minggu ini", "$count", "$goal target mingguan"),
            Triple("Fokus minggu ini", jsNum(weekFocus), "menit produktif"),
            Triple("Total sesi fokus", "${data.focusSessions.size}", "${jsNum(totalFocus)} menit tercatat")
        ).forEach { (label, value, note) ->
            Card(Modifier.weight(1f).fillMaxHeight(), padding = 10.dp, gap = 5.dp) {
                Small(label, 10.9f)
                Big(value, 26f, pal.accent)
                Small(note, 10.9f)
            }
        }
    }
    Card(gap = 12.dp) {
        SectionHead("Target mingguan", "Target tugas yang selesai dari Senin sampai Minggu", "${minOf(100, Math.round(count * 100f / goal))}%")
        Box(Modifier.fillMaxWidth().height(11.dp).clip(CircleShape).background(pal.line)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(minOf(1f, count.toFloat() / goal)).clip(CircleShape).background(cssGradient(90f, pal.accent, pal.accent2)))
        }
        T("$count dari $goal tugas selesai", color = pal.muted)
        var input by remember(goal) { mutableStateOf("$goal") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            T("Target tugas", 12.2f, 700, modifier = Modifier.weight(1f))
            Field(input, { input = it.filter { c -> c.isDigit() } }, "", Modifier.width(84.dp), KeyboardType.Number, max = 3)
        }
        Btn("Simpan target", Modifier.fillMaxWidth(), Kind.Main, height = 42.dp, size = 12.2f) { H.setGoal(input.toIntOrNull()) }
    }
    Card(gap = 12.dp) {
        H2("Aktivitas 7 hari")
        Small("Jumlah tugas dan kebiasaan yang diselesaikan")
        Row(Modifier.fillMaxWidth().height(145.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            values.forEach { (d, v) ->
                val n = v.tasks + v.habits
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    T("$n", 11.2f, 700, pal.muted)
                    Box(Modifier.weight(1f).fillMaxWidth(.7f).widthIn(max = 26.dp).clip(CircleShape).background(pal.accent.copy(alpha = .09f)).background(pal.line),
                        contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(if (n > 0) maxOf(.05f, n.toFloat() / max) else .02f).clip(CircleShape)
                            .background(cssGradient(180f, pal.accent2, pal.accent)))
                    }
                    Small(nice(d, "EEE"), 10.4f)
                }
            }
        }
    }
    Card(gap = 12.dp) {
        H2("Kalender aktivitas")
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { MonthSwitch(big = false) }
        Grid(listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"), 7, 5.dp, 0.dp) { Small(it, 10.6f, weight = 700) }
        Grid(monthCells(month), 7, 5.dp, 5.dp) { d ->
            if (d.isEmpty()) return@Grid
            val a = data.activityFor(d)
            val n = a.tasks + a.habits + if (a.focus > 0) 1 else 0
            val current = d == today()
            val shape = RoundedCornerShape(12.dp)
            Column(
                Modifier.fillMaxWidth().heightIn(min = 37.dp).clip(shape).background(if (n > 0) pal.accent.copy(alpha = .13f) else Color.Transparent)
                    .border(1.dp, if (current) pal.accent else Color.Transparent, shape),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                T("${d.takeLast(2).toInt()}", 12.2f, if (current) 800 else 400, if (current || n > 0) pal.ink else pal.muted)
                if (n > 0) Box(Modifier.size(5.dp).clip(CircleShape).background(pal.accent.copy(alpha = minOf(1f, .35f + n * .13f))))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("Ada aktivitas" to false, "Hari ini" to true).forEach { (label, ring) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(9.dp).border(1.dp, if (ring) pal.accent else Color.Transparent, CircleShape).padding(2.dp).clip(CircleShape).background(pal.accent))
                    Small(label, 10.9f)
                }
            }
        }
        Grid(listOf("$monthTasks tugas selesai", "$monthHabits kebiasaan tercatat", "${jsNum(monthFocus)} menit fokus"), 2, 6.dp, 6.dp) {
            Box(Modifier.fillMaxWidth().clip(CircleShape).background(pal.accent.copy(alpha = .09f)).padding(horizontal = 9.dp, vertical = 6.dp)) { T(it, 10.9f, 700) }
        }
    }
    Card(gap = 12.dp) {
        SectionHead("Riwayat fokus", "Sesi yang selesai sepenuhnya", "${data.focusSessions.size} sesi")
        if (data.focusSessions.isEmpty()) Empty("Belum ada sesi fokus yang tercatat. Selesaikan satu sesi untuk mulai membangun riwayat.")
        else data.focusSessions.takeLast(8).reversed().forEach { x ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(pal.accent.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                    Ico("focus", color = pal.accent)
                }
                Column(Modifier.weight(1f)) { T("${x.minutes} menit fokus", weight = 600); Small(nice(x.date, "d MMM yyyy")) }
                Pts("+40")
            }
        }
    }
    Btn("Ekspor statistik CSV", Modifier.fillMaxWidth()) { platform.exportStats() }
}

private data class Badge(val name: String, val note: String, val icon: String, val c: Int, val ok: Boolean)

@Composable
private fun Trophy() {
    val data = H.data
    val pal = LocalPal.current
    val t = data.total()
    val s = data.stats()
    var tilt by remember { mutableStateOf(Offset.Zero) }
    val tx by animateFloatAsState(tilt.x, tween(200), label = "tx")
    val ty by animateFloatAsState(tilt.y, tween(200), label = "ty")
    val ink = Color(0xFF3C2500)
    Title("trophy", 7, "Trophy")
    Column(
        Modifier.fillMaxWidth().graphicsLayer { rotationX = tx; rotationY = ty; cameraDistance = 14f }
            .boxShadow(Color(0xFFD07A00).copy(alpha = .8f), 22.dp, 34.dp, (-20).dp, pal.r)
            .clip(pal.glassShape).background(cssGradient(135f, Color(0xFFFFF0B0), Color(0xFFFFC13B), Color(0xFFFF9A3D)))
            .topShine(Color.White.copy(alpha = .7f), pal.r, 2.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    var change = awaitFirstDown(requireUnconsumed = false)
                    while (change.pressed) {
                        val x = change.position.x / size.width; val y = change.position.y / size.height
                        tilt = Offset((.5f - y) * 16f, (x - .5f) * 16f)
                        change = awaitPointerEvent().changes.first()
                    }
                    tilt = Offset.Zero
                }
            }.padding(20.dp)
    ) {
        T("${data.rank()}, level ${data.level()}", weight = 700, color = ink)
        Big(number(t.toLong()), 41.6f, ink)
        Small("total trophy", color = ink)
        Box(Modifier.padding(top = 10.dp, bottom = 6.dp).fillMaxWidth().height(10.dp).clip(CircleShape).background(Color(80, 45, 0).copy(alpha = .2f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(t % 300 / 300f).clip(CircleShape).background(Color(0xFF5A3800)))
        }
        Small("${300 - t % 300} trophy lagi ke level ${data.level() + 1}", color = ink)
    }
    H2("Lencana", Modifier.padding(top = 10.dp))
    val badges = listOf(
        Badge("Langkah awal", "1 tugas selesai", "tasks", 4, s.tasks >= 1), Badge("Si rajin", "10 tugas selesai", "tasks", 0, s.tasks >= 10),
        Badge("Mesin tugas", "50 tugas selesai", "tasks", 3, s.tasks >= 50), Badge("Mulai panas", "3 hari beruntun", "flame", 2, s.best >= 3),
        Badge("Seminggu penuh", "7 hari beruntun", "flame", 3, s.best >= 7), Badge("Tak terhentikan", "30 hari beruntun", "flame", 4, s.best >= 30),
        Badge("Fokus tajam", "5 sesi fokus", "focus", 5, s.focus >= 5), Badge("Kolektor", "1.000 trophy", "trophy", 7, t >= 1000),
        Badge("Target tercapai", "Selesaikan target mingguan", "chart", 5, data.awards.keys.any { it.startsWith("g:") })
    )
    BoxWithConstraints {
        val columns = maxOf(1, ((maxWidth + 10.dp) / 106.dp).toInt())
        Grid(badges, columns, 10.dp, 10.dp) { b ->
            Column(Modifier.fillMaxWidth().alpha(if (b.ok) 1f else .5f).glass().padding(horizontal = 6.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Tile(b.icon, b.c, small = true, grey = !b.ok)
                T(b.name, 11.84f, 700, align = TextAlign.Center)
                Small(if (b.ok) "Terbuka" else b.note, align = TextAlign.Center)
            }
        }
    }
    H2("Cara dapat trophy", Modifier.padding(top = 10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Tugas biasa" to "+30", "Tugas penting" to "+50", "Kebiasaan, per hari" to "+30", "Sesi fokus 25 menit" to "+40",
            "Target tugas mingguan tercapai" to "+50", "Tugas terlewat waktunya" to "-10").forEach { (label, value) ->
            Row(Modifier.fillMaxWidth().glass().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                T(label, modifier = Modifier.weight(1f))
                if (value.startsWith("-")) T(value, 11.5f, 800, DANGER) else Pts(value)
            }
        }
    }
}

@Composable
private fun Profile() {
    val data = H.data
    val pal = LocalPal.current
    val s = data.stats()
    val platform = LocalPlatform.current
    val photo = rememberPhoto(data.photo)
    Title("user", 5, "Profil")
    Row(Modifier.fillMaxWidth().glass().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val shape = RoundedCornerShape(30.dp)
        Box(Modifier.press { platform.pickPhoto() }.size(84.dp).boxShadow(pal.accent.copy(alpha = .9f), 16.dp, 24.dp, (-14).dp, 30.dp)
            .clip(shape).background(cssGradient(150f, pal.accent, pal.accent2)), contentAlignment = Alignment.Center) {
            if (photo != null) Image(photo, "Foto profil", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else T((data.name.trim().take(1).ifEmpty { "H" }).uppercase(), 32f, 700, pal.onAccent, family = Grotesk)
        }
        Column(Modifier.weight(1f)) {
            T(data.name.ifEmpty { "Tamu" }, weight = 700)
            Small("${data.rank()}, level ${data.level()}")
            Small("Ketuk foto untuk mengganti")
            if (data.photo.isNotEmpty()) Btn("Hapus foto") { H.update(H.data.copy(photo = "")) }
        }
    }
    Field(data.name, { H.update(H.data.copy(name = it)) }, "Tulis namamu", Modifier.fillMaxWidth(), max = 24)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(Triple("${data.total()}", "trophy", "trophy"), Triple("${s.tasks}", "tugas beres", "tasks"), Triple("${s.best}", "rekor beruntun", "habits"))
            .forEach { (value, label, route) ->
                Column(Modifier.weight(1f).press { H.go(route) }.glass().padding(horizontal = 6.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Big(value, 27.2f)
                    T(label, 11.84f, 700, align = TextAlign.Center)
                }
            }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn("Lihat statistik", Modifier.weight(1f), icon = "chart", pad = 10.dp, size = 14f) { H.go("stats") }
        Btn("Atur gaya web", Modifier.weight(1f), icon = "sliders", pad = 10.dp, size = 14f) { H.go("settings") }
    }
    H2("Cadangan data", Modifier.padding(top = 10.dp))
    T("Data hanya ada di HP ini. Simpan cadangan sesekali.", color = pal.muted)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn("Simpan cadangan", Modifier.weight(1f), pad = 10.dp) { platform.exportBackup() }
        Btn("Pulihkan", Modifier.weight(1f), pad = 10.dp) { platform.importBackup() }
    }
}
