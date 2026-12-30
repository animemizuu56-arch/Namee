package id.affmstudio.harianku

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.provider.Settings as AndroidSettings
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import dev.chrisbanes.haze.*
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

interface Platform {
    fun pickPhoto()
    fun exportBackup()
    fun importBackup()
    fun exportStats()
    fun askNotify()
    fun addToCalendar(t: Task)
}
val LocalPlatform = staticCompositionLocalOf<Platform> { error("platform") }

@Composable
fun rememberPhoto(data: String): ImageBitmap? = remember(data) {
    runCatching {
        val bytes = Base64.decode(data.substringAfter(','), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size).asImageBitmap()
    }.getOrNull()
}

class MainActivity : ComponentActivity(), Platform {
    private var pendingText = ""
    private var restore by mutableStateOf<AppData?>(null)

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { H.chime(); notifyUser(this, "Notifikasi aktif", "Kamu diingatkan 5 menit sebelum tugas berakhir.", "test"); H.reschedule() }
        else H.say("Notifikasi diblokir. Izinkan lewat pengaturan aplikasi di HP.")
    }
    private val photo = registerForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let(::usePhoto) }
    private val saveJson = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(::write) }
    private val saveCsv = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri -> uri?.let(::write) }
    private val open = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(::read) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        H.init(this)
        H.reschedule()
        pendingText = savedInstanceState?.getString("pending") ?: ""
        setContent {
            CompositionLocalProvider(LocalPlatform provides this) {
                Root()
                restore?.let { next ->
                    Confirm("Pulihkan cadangan ini? Data Harianku saat ini akan diganti. Simpan cadangan terbaru dulu jika masih dibutuhkan.",
                        { restore = null }) { restore = null; H.restore(next) }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null && !canNotify(this) && H.data.tasks.any { it.time.isNotEmpty() && it.done.isEmpty() })
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("pending", pendingText)
    }

    override fun pickPhoto() = photo.launch("image/*")

    override fun askNotify() {
        if (Build.VERSION.SDK_INT >= 33 && shouldAsk()) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else startActivity(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, packageName))
    }
    private fun shouldAsk(): Boolean {
        val store = getSharedPreferences("harianku", MODE_PRIVATE)
        val first = !store.getBoolean("asked", false)
        store.edit().putBoolean("asked", true).apply()
        return first || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun exportBackup() {
        pendingText = JSONObject().put("app", "Harianku").put("formatVersion", 2).put("exportedAt", Instant.now().toString())
            .put("data", H.data.toJson()).toString(2)
        saveJson.launch("Harianku-cadangan-${today()}.json")
    }
    override fun exportStats() {
        val rows = mutableListOf(listOf("Tanggal", "Tugas selesai", "Kebiasaan selesai", "Fokus (menit)"))
        for (i in 29 downTo 0) {
            val d = shift(today(), -i)
            val v = H.data.activityFor(d)
            rows.add(listOf(d, "${v.tasks}", "${v.habits}", jsNum(v.focus)))
        }
        pendingText = "\uFEFF" + rows.joinToString("\r\n") { row -> row.joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" } }
        saveCsv.launch("Harianku-statistik-${today()}.csv")
    }
    override fun importBackup() = open.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))

    private fun write(uri: Uri) {
        runCatching { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(pendingText.toByteArray()) } }
            .onSuccess { H.say("File disimpan.") }.onFailure { H.say("Gagal menyimpan file.") }
    }
    private fun read(uri: Uri) {
        runCatching {
            val text = contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }.removePrefix("\uFEFF")
            val raw = JSONObject(text)
            val payload = if (raw.optString("app") == "Harianku" && raw.has("formatVersion")) raw.getJSONObject("data") else raw
            require(payload.optJSONArray("tasks") != null && payload.optJSONArray("notes") != null && payload.optJSONArray("habits") != null)
            parseData(payload)
        }.onSuccess { restore = it }.onFailure { H.say("File itu bukan cadangan Harianku.") }
    }

    /* shrink to a small square, same format as the web */
    private fun usePhoto(uri: Uri) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
            val opts = BitmapFactory.Options().apply { inSampleSize = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / 512) }
            val img = contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opts) }!!
            val s = minOf(img.width, img.height)
            val out = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
            AndroidCanvas(out).drawBitmap(img, Rect((img.width - s) / 2, (img.height - s) / 2, (img.width + s) / 2, (img.height + s) / 2),
                Rect(0, 0, 256, 256), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            val bytes = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray()
            H.update(H.data.copy(photo = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)))
        }.onFailure { H.say("Foto itu tidak bisa dibaca.") }
    }

    override fun addToCalendar(t: Task) {
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, t.title)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, t.end())
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, t.end() + 60_000)
        runCatching { startActivity(intent) }.onFailure { H.say("Aplikasi kalender tidak ditemukan.") }
    }
}

@Composable
private fun Root() {
    val pal = palette(H.data.prefs, isSystemInDarkTheme())
    val activity = androidx.compose.ui.platform.LocalContext.current as ComponentActivity
    SideEffect {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = !pal.dark
            isAppearanceLightNavigationBars = !pal.dark
        }
    }
    LaunchedEffect(Unit) { while (true) { H.beat(); delay(500) } }
    BackHandler(enabled = H.route != "home") { H.go("home") }
    CompositionLocalProvider(LocalPal provides pal) {
        val haze = remember { HazeState() }
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize().background(pal.paper)) {
            Box(Modifier.fillMaxSize().hazeSource(haze).background(pal.paper)) {
                Ambient()
                key(H.route) { Page(H.route, top, bottom) }
            }
            Bar(haze, Modifier.align(Alignment.TopCenter).padding(top = top + 8.dp, start = 10.dp, end = 10.dp))
            Dock(haze, Modifier.align(Alignment.BottomCenter).padding(start = 10.dp, end = 10.dp, bottom = bottom + 10.dp))
            ToastView(Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = bottom + 110.dp))
            H.pops.forEach { key(it.id) { PopView(it) } }
        }
        H.editNote?.let { key(it) { NoteSheet(it) } }
        H.editTask?.let { key(it) { TaskSheet(it) } }
    }
}

@Composable
private fun Ambient() {
    val pal = LocalPal.current
    val bg = H.data.prefs.bg
    Canvas(Modifier.fillMaxSize()) {
        if (bg == "grid") {
            val step = 32.dp.toPx()
            val w = 1.dp.toPx()
            var x = 0f
            while (x < size.width) { drawRect(pal.grid, Offset(x, 0f), androidx.compose.ui.geometry.Size(w, size.height)); x += step }
            var y = 0f
            while (y < size.height) { drawRect(pal.grid, Offset(0f, y), androidx.compose.ui.geometry.Size(size.width, w)); y += step }
        } else if (bg == "aurora") {
            val m = maxOf(size.width, size.height)
            fun blob(center: Offset, color: Color, stop: Float) =
                drawCircle(Brush.radialGradient(0f to color, stop to color.copy(alpha = 0f), center = center, radius = m * .707f), m / 2, center)
            blob(Offset(0f, -.05f * m), pal.accent.copy(alpha = .45f), .6f)
            blob(Offset(size.width + .15f * m, .5f * m), Color(255, 86, 160).copy(alpha = .32f), .58f)
            blob(Offset(.1f * m, size.height + .15f * m), Color(34, 211, 238).copy(alpha = .32f), .58f)
        }
    }
}

@Composable
private fun Page(route: String, top: Dp, bottom: Dp) {
    val pal = LocalPal.current
    val shown = remember { Animatable(if (pal.reduced) 1f else 0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(420, easing = CubicBezierEasing(.2f, .9f, .25f, 1.15f))) }
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .graphicsLayer {
                    val t = shown.value
                    alpha = t.coerceIn(0f, 1f); scaleX = .93f + .07f * t; scaleY = scaleX
                    translationY = 16.dp.toPx() * (1 - t)
                }
                .padding(start = 14.dp, end = 14.dp, top = top + 80.dp, bottom = bottom + 130.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) { Screen(route) }
    }
}

private fun frosted(pal: Pal, alpha: Float) = HazeStyle(
    backgroundColor = pal.paper, tints = listOf(HazeTint(Color.White.copy(alpha = alpha))),
    blurRadius = pal.blur.dp, noiseFactor = 0f,
    fallbackTint = HazeTint(pal.paper.copy(alpha = .93f))
)

@Composable
private fun Modifier.floating(haze: HazeState, lightAlpha: Float): Modifier {
    val pal = LocalPal.current
    return this
        .boxShadow(if (pal.dark) Color.Black.copy(alpha = .8f) else Color(20, 30, 80).copy(alpha = .4f), 18.dp, 36.dp, (-24).dp, 99.dp)
        .clip(CircleShape)
        .hazeEffect(haze, frosted(pal, if (pal.dark) .09f else lightAlpha))
        .border(1.dp, if (pal.dark) Color.White.copy(alpha = .14f) else pal.line, CircleShape)
        .topShine(Color.White.copy(alpha = pal.shine * (if (pal.dark) .5f else 1f)), 99.dp)
}

@Composable
private fun Bar(haze: HazeState, modifier: Modifier) {
    val pal = LocalPal.current
    val clock = remember(H.now / 1000) { LocalTime.now().format(DateTimeFormatter.ofPattern("HH.mm")) }
    Box(modifier.widthIn(max = 720.dp).fillMaxWidth().floating(haze, pal.glassA).padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)) {
        T(clock, 16.8f, 700, modifier = Modifier.align(Alignment.CenterStart), family = Grotesk)
        T("Harianku", 16.8f, 700, modifier = Modifier.align(Alignment.Center).press { H.go("home") }, family = Grotesk)
        Pill("${H.data.total()}", Modifier.align(Alignment.CenterEnd)) { H.go("trophy") }
    }
}

private val DOCK = listOf(Triple("home", "Beranda", "home"), Triple("tasks", "Tugas", "tasks"), Triple("habits", "Kebiasaan", "habits"),
    Triple("notes", "Catatan", "notes"), Triple("profile", "Profil", "user"))

/* slide a finger across the dock: the glass blob follows, release to open */
@Composable
private fun Dock(haze: HazeState, modifier: Modifier) {
    val pal = LocalPal.current
    val parent = mapOf("today" to "home", "focus" to "home", "trophy" to "profile", "settings" to "profile", "stats" to "profile")
    val current = DOCK.indexOfFirst { it.first == (parent[H.route] ?: H.route) }.coerceAtLeast(0)
    var drag by remember { mutableStateOf<Float?>(null) }
    val labels = H.data.prefs.labels == "show"
    BoxWithConstraints(modifier.widthIn(max = 480.dp).fillMaxWidth().floating(haze, .5f)
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val pad = 6.dp.toPx()
                val cell = (size.width - 2 * pad) / 5
                var x = down.position.x
                var dragging = false
                var change = down
                while (change.pressed) {
                    change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    x = change.position.x
                    if (dragging || kotlin.math.abs(x - down.position.x) > 10.dp.toPx()) {
                        dragging = true; drag = x; change.consume()
                    }
                }
                drag = null
                H.go(DOCK[((x - pad) / cell).toInt().coerceIn(0, 4)].first)
            }
        }.padding(6.dp)
    ) {
        val cell = maxWidth / 5
        val density = LocalDensity.current
        val rest by animateDpAsState(cell * current.toFloat(),
            if (pal.reduced) snap() else spring(dampingRatio = .65f, stiffness = 300f), label = "dock")
        val x = drag?.let { with(density) { it.toDp() } - 6.dp - cell / 2 }?.coerceIn(0.dp, cell * 4f) ?: rest
        val grow by animateFloatAsState(if (drag != null) 1f else 0f, label = "grow")
        Box(
            Modifier.offset(x = x).size(cell, 56.dp).graphicsLayer { scaleX = 1f + .14f * grow; scaleY = 1f + .2f * grow }
                .boxShadow(Color(20, 30, 80).copy(alpha = .4f), 8.dp, 16.dp, (-10).dp, 99.dp)
                .clip(CircleShape)
                .background(cssGradient(160f, Color.White.copy(alpha = if (pal.dark) .24f else .95f), Color.White.copy(alpha = if (pal.dark) .1f else .55f)))
                .border(1.dp, if (pal.dark) Color.Transparent else pal.line, CircleShape)
                .topShine(Color.White.copy(alpha = if (pal.dark) .4f else 1f), 99.dp)
        )
        Row {
            DOCK.forEachIndexed { i, (_, label, icon) ->
                val color = if (i == current) pal.ink else pal.muted
                Column(Modifier.width(cell).height(56.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                    Ico(icon, 22.dp, color)
                    if (labels) T(label, 10.6f, 700, color, lines = 1)
                }
            }
        }
    }
}

@Composable
private fun ToastView(modifier: Modifier) {
    val pal = LocalPal.current
    val t = H.toast ?: return
    Row(modifier.clip(RoundedCornerShape(99.dp)).background(pal.ink).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        T(t.text, 14.4f, 700, pal.paper, Modifier.weight(1f, fill = false))
        t.undo?.let { undo ->
            T("Urungkan", 14.4f, 800, pal.paper, Modifier.press { H.toast = null; undo() }.padding(vertical = 6.dp), underline = true)
        }
    }
}

/* the +30 trophy that flies up from the button */
@Composable
private fun PopView(p: Pop) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(1100, easing = LinearOutSlowInEasing)) }
    Box(
        Modifier.layout { measurable, constraints ->
            val c = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            layout(c.width, c.height) {
                val x = (p.at.x - c.width / 2).roundToInt().coerceIn(0, maxOf(0, constraints.maxWidth - c.width))
                c.place(x - 0, (p.at.y - c.height / 2).roundToInt())
            }
        }
    ) {
        Box(Modifier.graphicsLayer {
            val v = t.value
            val d = density
            alpha = if (v < .25f) v * 4 else 1 - (v - .25f) / .75f
            val s = if (v < .25f) .4f + 3.2f * v else 1.2f - .2f * (v - .25f) / .75f
            scaleX = s; scaleY = s
            translationY = -d * if (v < .25f) 104f * v else 26f + 64f * (v - .25f) / .75f
            rotationY = 360f * v
        }) { Pill("+${p.points}") {} }
    }
}

@Composable
private fun Sheet(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPal.current
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().imePadding().systemBarsPadding().pointerInput(Unit) {
            androidx.compose.foundation.gestures.detectTapGestures { onClose() }
        }, contentAlignment = Alignment.Center) {
            Column(
                Modifier.padding(12.dp).widthIn(max = 560.dp).fillMaxWidth().clip(pal.glassShape).background(pal.paper)
                    .border(1.dp, pal.line, pal.glassShape)
                    .pointerInput(Unit) { androidx.compose.foundation.gestures.detectTapGestures { } }
                    .verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp), content = content
            )
        }
    }
}

@Composable
private fun Confirm(text: String, onCancel: () -> Unit, onOk: () -> Unit) {
    CompositionLocalProvider(LocalPal provides palette(H.data.prefs, isSystemInDarkTheme())) {
        Sheet(onCancel) {
            T(text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Batal", Modifier.weight(1f)) { onCancel() }
                Btn("Oke", Modifier.weight(1f), Kind.Main) { onOk() }
            }
        }
    }
}

@Composable
private fun NoteSheet(id: String) {
    val start = remember { H.data.notes.find { it.id == id } ?: Note(uid(), "", "", false, System.currentTimeMillis()) }
    var note by remember { mutableStateOf(start) }
    fun keep(next: Note) { note = next.copy(at = System.currentTimeMillis()); H.putNote(note) }
    Sheet({ H.editNote = null }) {
        Field(note.title, { keep(note.copy(title = it)) }, "Judul", Modifier.fillMaxWidth(), max = 120)
        val screen = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
        Field(note.body, { keep(note.copy(body = it)) }, "Tulis di sini", Modifier.fillMaxWidth().heightIn(max = screen * .5f),
            lines = 99, minHeight = screen * .38f, max = 20000)
        Select(if (note.pin) "1" else "", listOf("" to "Tidak disematkan", "1" to "Sematkan di atas")) { keep(note.copy(pin = it == "1")) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Hapus", Modifier.weight(1f), Kind.Danger) { H.editNote = null; H.removeNote(note.id) }
            Btn("Selesai", Modifier.weight(1f), Kind.Main) { H.editNote = null }
        }
    }
}

@Composable
private fun TaskSheet(id: String) {
    val task = remember { H.data.tasks.find { it.id == id } } ?: return
    val platform = LocalPlatform.current
    var title by remember { mutableStateOf(task.title) }
    var due by remember { mutableStateOf(task.due) }
    var time by remember { mutableStateOf(task.time) }
    var high by remember { mutableStateOf(if (task.high) "1" else "") }
    var repeat by remember { mutableStateOf(task.repeat) }
    fun save(calendar: Boolean) {
        val current = H.data.tasks.find { it.id == id }
        H.editTask = null
        if (current == null) return
        val next = current.copy(title = title.trim().ifEmpty { current.title }, due = due.ifEmpty { if (time.isNotEmpty()) today() else "" },
            time = time, high = high == "1", repeat = repeat)
        if (!H.saveTask(next) || !calendar) return
        if (next.due.isNotEmpty()) platform.addToCalendar(next) else H.say("Isi tanggal atau jam dulu.")
    }
    Sheet({ H.editTask = null }) {
        Field(title, { title = it }, "Nama tugas", Modifier.fillMaxWidth())
        DateBox(due) { due = it }
        TimeBox(time) { time = it }
        Btn("Pasang alarm di kalender HP", Modifier.fillMaxWidth(), icon = "bell") { save(true) }
        Select(high, listOf("" to "Biasa", "1" to "Penting")) { high = it }
        Select(repeat, listOf("" to "Sekali", "daily" to "Tiap hari", "weekly" to "Tiap minggu")) { repeat = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Hapus", Modifier.weight(1f), Kind.Danger, pad = 8.dp) { H.editTask = null; H.removeTask(id) }
            Btn("Batal", Modifier.weight(1f), pad = 8.dp) { H.editTask = null }
            Btn("Simpan", Modifier.weight(1f), Kind.Main, pad = 8.dp) { save(false) }
        }
    }
}
