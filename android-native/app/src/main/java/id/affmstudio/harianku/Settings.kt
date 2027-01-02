package id.affmstudio.harianku

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import dev.chrisbanes.haze.*
import kotlin.math.roundToInt

private val ACCENTS = listOf("#7c5cff", "#3b82ff", "#a855f7", "#22d3ee", "#10b981", "#f43f8e", "#f97316", "#ef4444")

private fun setPrefs(change: Prefs.() -> Prefs) = H.update(H.data.copy(prefs = H.data.prefs.change()))

/** a range input like the browser's */
@Composable
fun Slider(value: Float, min: Float, max: Float, onChange: (Float) -> Unit, track: Brush? = null) {
    val pal = LocalPal.current
    val change by rememberUpdatedState(onChange)
    Canvas(
        Modifier.fillMaxWidth().height(36.dp).pointerInput(min, max) {
            val pad = 9.dp.toPx()
            fun at(x: Float) = min + ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f) * (max - min)
            awaitEachGesture {
                var c = awaitFirstDown()
                while (c.pressed) { change(at(c.position.x)); c.consume(); c = awaitPointerEvent().changes.first() }
            }
        }
    ) {
        val pad = 9.dp.toPx()
        val y = size.height / 2
        val x = pad + (value - min) / (max - min) * (size.width - 2 * pad)
        val w = 6.dp.toPx()
        if (track != null) drawLine(track, Offset(pad, y), Offset(size.width - pad, y), w, StrokeCap.Round)
        else {
            drawLine(pal.line, Offset(pad, y), Offset(size.width - pad, y), w, StrokeCap.Round)
            drawLine(pal.accent, Offset(pad, y), Offset(x, y), w, StrokeCap.Round)
        }
        drawCircle(if (track != null) Color.White else pal.accent, pad, Offset(x, y))
        if (track != null) drawCircle(pal.ink, pad, Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
    }
}

@Composable
private fun Playground() {
    val pal = LocalPal.current
    val haze = remember { HazeState() }
    var at by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(Modifier.fillMaxWidth().height(200.dp).clip(pal.glassShape).border(1.dp, pal.line, pal.glassShape)) {
        val width = maxWidth
        val density = LocalDensity.current
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            Canvas(Modifier.fillMaxSize()) {
                fun dot(x: Float, y: Float, d: Float, brush: Brush) =
                    drawCircle(brush, d / 2, Offset(x + d / 2, y + d / 2))
                val big = 120.dp.toPx()
                dot(size.width * .08f, -20.dp.toPx(), big, Brush.linearGradient(listOf(pal.accent, pal.accent2), Offset(size.width * .08f, 0f), Offset(size.width * .08f + big, big)))
                val x2 = size.width * .92f - big
                dot(x2, 90.dp.toPx(), big, Brush.linearGradient(listOf(Color(0xFFFF7AB6), pal.accent), Offset(x2, 90.dp.toPx()), Offset(x2 + big, 90.dp.toPx() + big)))
                dot(size.width * .3f, 130.dp.toPx(), 70.dp.toPx(), SolidColor(Color(0xFF22D3EE)))
            }
            T("Harianku", 48f, 700, modifier = Modifier.align(Alignment.Center), family = Grotesk)
        }
        val mx = with(density) { ((width - 140.dp) / 2).toPx() }
        val my = with(density) { 50.dp.toPx() }
        Box(
            Modifier.offset(x = (width - 140.dp) / 2, y = 50.dp)
                .offset { androidx.compose.ui.unit.IntOffset(at.x.roundToInt(), at.y.roundToInt()) }
                .size(140.dp, 100.dp).clip(pal.glassShape)
                .hazeEffect(haze, HazeStyle(backgroundColor = pal.paper, tints = listOf(HazeTint(Color.White.copy(alpha = .12f))), blurRadius = pal.blur.dp, noiseFactor = 0f))
                .border(1.dp, Color.White.copy(alpha = if (pal.dark) .14f else .5f), pal.glassShape)
                .topShine(Color.White.copy(alpha = pal.shine), pal.r)
                .pointerInput(mx, my) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        at = Offset((at.x + drag.x).coerceIn(-mx, mx), (at.y + drag.y).coerceIn(-my, my))
                    }
                },
            contentAlignment = Alignment.Center
        ) { T("Geser aku", 12f, 800) }
    }
}

@Composable
private fun ColorDialog(onClose: () -> Unit) {
    val pal = LocalPal.current
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(android.graphics.Color.parseColor(H.data.prefs.accent), it) } }
    var h by remember { mutableStateOf(start[0]) }
    var s by remember { mutableStateOf(start[1]) }
    var v by remember { mutableStateOf(start[2]) }
    fun color(a: Float, b: Float, c: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(a, b, c)))
    fun apply() {
        val rgb = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)) and 0xFFFFFF
        setPrefs { copy(accent = "#%06x".format(rgb)) }
    }
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().clip(pal.glassShape).background(pal.paper).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(16.dp)).background(color(h, s, v)))
            Slider(h, 0f, 360f, { h = it; apply() }, Brush.horizontalGradient((0..6).map { color(it * 60f, 1f, 1f) }))
            Slider(s, 0f, 1f, { s = it; apply() }, Brush.horizontalGradient(listOf(color(h, 0f, v), color(h, 1f, v))))
            Slider(v, 0f, 1f, { v = it; apply() }, Brush.horizontalGradient(listOf(Color.Black, color(h, s, 1f))))
            Btn("Selesai", Modifier.fillMaxWidth(), Kind.Main) { onClose() }
        }
    }
}

@Composable
private fun Label(text: String) = T(text, 12.8f, 700, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))

@Composable
fun Settings() {
    val p = H.data.prefs
    val pal = LocalPal.current
    val platform = LocalPlatform.current
    val context = LocalContext.current
    H.now / 2000
    Title("sliders", 6, "Pengaturan")
    UpdateCard()
    Playground()
    Card {
        H2("Notifikasi", Modifier.padding(bottom = 8.dp))
        val on = canNotify(context)
        Label(if (on) "Aktif. Pengingat 5 menit sebelum tugas berakhir tetap muncul walau aplikasi ditutup."
        else "Pengingat 5 menit sebelum tugas berakhir. Aktifkan agar muncul walau aplikasi ditutup.")
        if (on) Btn("Aktif. Coba bunyikan", Modifier.fillMaxWidth(), icon = "bell") {
            H.chime(); notifyUser(context, "Tes Harianku", "Notifikasi berjalan.", "test"); H.say("Notifikasi tes dikirim.")
        } else Btn("Aktifkan notifikasi", Modifier.fillMaxWidth(), Kind.Main, "bell") { platform.askNotify() }
    }
    Card {
        H2("Liquid Glass", Modifier.padding(bottom = 8.dp))
        val looks = listOf("Halus" to Triple(10, 4, 25), "Seimbang" to Triple(22, 7, 55), "Kuat" to Triple(34, 14, 90))
        Seg(looks.map { it.first to it.first }, looks.firstOrNull { it.second == Triple(p.blur, p.alpha, p.shine) }?.first ?: "") { name ->
            val (b, a, s) = looks.first { it.first == name }.second
            setPrefs { copy(blur = b, alpha = a, shine = s) }
        }
        @Composable
        fun range(label: String, value: Int, min: Int, max: Int, set: Prefs.(Int) -> Prefs) {
            Row(Modifier.padding(top = 14.dp)) {
                T(label, 12.8f, 700, modifier = Modifier.weight(1f)); T("$value", 12.8f, 700)
            }
            Slider(value.toFloat(), min.toFloat(), max.toFloat(), { v ->
                val n = v.roundToInt(); if (n != value) setPrefs { set(n) }
            })
        }
        range("Blur", p.blur, 0, 40) { copy(blur = it) }
        range("Ketebalan kaca", p.alpha, 2, 22) { copy(alpha = it) }
        range("Kilau", p.shine, 0, 100) { copy(shine = it) }
        range("Kelengkungan", p.radius, 8, 36) { copy(radius = it) }
    }
    var picking by remember { mutableStateOf(false) }
    if (picking) ColorDialog { picking = false }
    Card(gap = 10.dp) {
        H2("Warna")
        Grid(ACCENTS, 4, 12.dp, 12.dp) { c ->
            val on = p.accent == c
            val shape = RoundedCornerShape(if (on) 99.dp else 16.dp)
            Box(
                Modifier.fillMaxWidth().then(if (on) Modifier.border(3.dp, pal.ink, shape).padding(5.dp) else Modifier)
                    .press { setPrefs { copy(accent = c) } }.height(if (on) 34.dp else 44.dp).clip(shape).background(hex(c))
                    .topShine(Color.White.copy(alpha = .55f), 16.dp, 2.dp)
            )
        }
        var text by remember(p.accent) { mutableStateOf(p.accent) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp, 48.dp).clip(RoundedCornerShape(15.dp)).border(1.dp, pal.line, RoundedCornerShape(15.dp))
                .press { picking = true }.padding(6.dp).clip(RoundedCornerShape(8.dp)).background(hex(p.accent)))
            Field(text, { v ->
                text = v
                if (Regex("#[0-9a-fA-F]{6}").matches(v)) setPrefs { copy(accent = v.lowercase()) }
            }, "#7c5cff", Modifier.weight(1f), max = 7)
        }
    }
    Card {
        H2("Tema dan latar", Modifier.padding(bottom = 8.dp))
        Label("Tema"); Seg(listOf("light" to "Terang", "dark" to "Gelap", "system" to "Sistem"), p.theme) { v -> setPrefs { copy(theme = v) } }
        Label("Latar"); Seg(listOf("grid" to "Grid", "aurora" to "Aurora", "solid" to "Polos"), p.bg) { v -> setPrefs { copy(bg = v) } }
        Label("Animasi"); Seg(listOf("full" to "Penuh", "reduced" to "Minimal"), p.motion) { v -> setPrefs { copy(motion = v) } }
        Label("Label dock"); Seg(listOf("show" to "Tampil", "hide" to "Sembunyi"), p.labels) { v -> setPrefs { copy(labels = v) } }
    }
    Btn("Kembalikan ke bawaan", Modifier.fillMaxWidth()) { H.update(H.data.copy(prefs = Prefs())) }
}
