@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package id.affmstudio.harianku

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.cos
import kotlin.math.sin

/* ---------- palette: the CSS variables ---------- */
data class Pal(
    val dark: Boolean, val paper: Color, val ink: Color, val muted: Color, val line: Color, val grid: Color,
    val accent: Color, val accent2: Color, val onAccent: Color, val glassA: Float, val shine: Float,
    val blur: Int, val r: Dp, val reduced: Boolean
) {
    val glass get() = Color.White.copy(alpha = glassA)
    val glassShape get() = RoundedCornerShape(r)
}
val LocalPal = staticCompositionLocalOf<Pal> { error("palette") }

fun hex(s: String) = Color(("ff" + s.removePrefix("#")).toLong(16))

fun palette(p: Prefs, systemDark: Boolean): Pal {
    val dark = if (p.theme == "system") systemDark else p.theme == "dark"
    val n = p.accent.drop(1).toInt(16)
    val r = n shr 16; val g = (n shr 8) and 255; val b = n and 255
    return Pal(
        dark = dark,
        paper = if (dark) Color(0xFF090C1C) else Color.White,
        ink = if (dark) Color(0xFFEEF1FF) else Color(0xFF151C36),
        muted = if (dark) Color(0xFFA2ABCC) else Color(0xFF59627F),
        line = if (dark) Color(205, 215, 255).copy(alpha = .14f) else Color(35, 45, 100).copy(alpha = .13f),
        grid = if (dark) Color(180, 195, 255).copy(alpha = .08f) else Color(40, 55, 120).copy(alpha = .09f),
        accent = Color(r, g, b),
        accent2 = Color(minOf(255, r + 80), Math.round(g * .9f), b),
        onAccent = if (r * .299 + g * .587 + b * .114 > 165) Color(0xFF10152B) else Color.White,
        glassA = if (dark) p.alpha / 100f else minOf(.92f, .42f + p.alpha * .035f),
        shine = p.shine / 100f, blur = p.blur, r = p.radius.dp, reduced = p.motion == "reduced"
    )
}

/* the .c0 - .c7 gradient classes */
val TILE = listOf(
    0xFF6FA8FF to 0xFF3B5BFF, 0xFF4FE3A8 to 0xFF0E9560, 0xFFFFD25E to 0xFFF08300, 0xFFFF8DA1 to 0xFFE8355F,
    0xFFC49BFF to 0xFF6A45F0, 0xFF62E0EE to 0xFF0A8FB0, 0xFF9AA6C4 to 0xFF4A5578, 0xFFFFE58A to 0xFFE59A00
).map { Color(it.first) to Color(it.second) }

val DANGER = Color(0xFFD92D4B)

/* ---------- fonts and text ---------- */
private fun variable(res: Int, weights: List<Int>) =
    FontFamily(weights.map { Font(res, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })
val Jakarta = variable(R.font.jakarta, listOf(200, 300, 400, 500, 600, 700, 800))
val Grotesk = variable(R.font.grotesk, listOf(300, 400, 500, 600, 700))

@Composable
fun T(
    text: String, size: Float = 16f, weight: Int = 400, color: Color = LocalPal.current.ink,
    modifier: Modifier = Modifier, family: FontFamily = Jakarta, align: TextAlign = TextAlign.Start,
    lines: Int = Int.MAX_VALUE, leading: Float = 1.5f, strike: Boolean = false, underline: Boolean = false
) = BasicText(
    text, modifier, maxLines = lines, overflow = TextOverflow.Ellipsis,
    style = TextStyle(
        color = color, fontSize = size.sp, fontWeight = FontWeight(weight), fontFamily = family, textAlign = align,
        lineHeight = (size * leading).sp,
        textDecoration = if (strike) TextDecoration.LineThrough else if (underline) TextDecoration.Underline else null
    )
)

@Composable fun H1(text: String) = T(text, 30.4f, 700, family = Grotesk, leading = 1.15f)
@Composable fun H2(text: String, modifier: Modifier = Modifier) = T(text, 17.6f, 700, modifier = modifier, family = Grotesk, leading = 1.15f)
@Composable fun Small(text: String, size: Float = 12.48f, color: Color = LocalPal.current.muted, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, weight: Int = 400) =
    T(text, size, weight, color, modifier, align = align)
@Composable fun Big(text: String, size: Float, color: Color = LocalPal.current.ink, weight: Int = 700) =
    T(text, size, weight, color, family = Grotesk, leading = 1.15f)

/* ---------- icons: the same SVG paths as the web ---------- */
val ICONS = mapOf(
    "home" to "M3 11 12 4l9 7M5 10v10h14V10", "tasks" to "M10 6h11M10 12h11M10 18h11M3 6l1.5 1.5L7 5M3 12l1.5 1.5L7 11M3 18l1.5 1.5L7 17",
    "habits" to "M4 12a8 8 0 0 1 14-5l2 2M20 4v5h-5M20 12a8 8 0 0 1-14 5l-2-2M4 20v-5h5", "notes" to "M6 3h9l4 4v14H6zM9 12h7M9 16h5",
    "focus" to "M12 6a7.5 7.5 0 1 0 0 15 7.5 7.5 0 0 0 0-15zM12 10v4M9 2h6", "user" to "M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM4 21c1-5 4-7 8-7s7 2 8 7",
    "trophy" to "M7 4h10v5a5 5 0 0 1-10 0zM7 6H4c0 3 1 4 3 4M17 6h3c0 3-1 4-3 4M12 14v4M8 21h8M9 21l1-3h4l1 3",
    "sliders" to "M4 7h10M18 7h2M4 17h2M10 17h10M16 4v6M8 14v6", "today" to "M4 6h16v15H4zM4 10h16M8 3v5M16 3v5M9 15l2 2 4-4",
    "lock" to "M6 11h12v9H6zM9 11V8a3 3 0 0 1 6 0v3", "download" to "M12 3v12m0 0 5-5m-5 5-5-5M5 17v3h14v-3", "chart" to "M4 19V5M4 19h17M8 15l3-4 3 2 5-7",
    "bell" to "M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4", "check" to "m5 12.5 4.5 4.5L19 7", "trash" to "M4 7h16M9 7V4h6v3M6 7l1 14h10l1-14",
    "flame" to "M12 3c1 4 6 5 6 11a6 6 0 0 1-12 0c0-3 2-4 2-6 2 1 3 2 3 4 1-2 1-6 1-9z", "down" to "m6 9 6 6 6-6"
)
private val paths = HashMap<String, Path>()

@Composable
fun Ico(name: String, size: Dp = 20.dp, color: Color = LocalPal.current.ink, width: Float = 1.9f) {
    val path = paths.getOrPut(name) { PathParser().parsePathString(ICONS.getValue(name)).toPath() }
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, Offset.Zero) {
            drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/* ---------- CSS-like painting ---------- */

/** CSS linear-gradient(deg, ...) */
fun cssGradient(deg: Float, first: Color, second: Color, third: Color? = null): Brush = object : ShaderBrush() {
    val colors = listOf(first, second) + listOfNotNull(third)
    override fun createShader(size: Size): Shader {
        val a = Math.toRadians(deg.toDouble())
        val dx = sin(a).toFloat(); val dy = -cos(a).toFloat()
        val half = (kotlin.math.abs(size.width * dx) + kotlin.math.abs(size.height * dy)) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        return LinearGradientShader(c - Offset(dx * half, dy * half), c + Offset(dx * half, dy * half), colors.toList())
    }
}

/** CSS box-shadow: 0 y blur spread color, painted only outside the box. */
fun Modifier.boxShadow(color: Color, y: Dp, blur: Dp, spread: Dp, radius: Dp): Modifier = drawWithCache {
    val rad = minOf(radius.toPx(), size.minDimension / 2f)
    val own = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, CornerRadius(rad))) }
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        if (blur > 0.dp) maskFilter = BlurMaskFilter(blur.toPx() * .6f, BlurMaskFilter.Blur.NORMAL)
    }
    val s = spread.toPx(); val dy = y.toPx()
    onDrawBehind {
        clipPath(own, ClipOp.Difference) {
            drawIntoCanvas {
                it.nativeCanvas.drawRoundRect(-s, -s + dy, size.width + s, size.height + s + dy,
                    maxOf(0f, rad + s), maxOf(0f, rad + s), paint)
            }
        }
    }
}

/** inset 0 1px 0 white: the lit top edge */
fun Modifier.topShine(color: Color, radius: Dp, width: Dp = 1.dp): Modifier = drawWithCache {
    val rad = minOf(radius.toPx(), size.minDimension / 2f)
    val w = width.toPx()
    fun rr(dy: Float) = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(w, w + dy, size.width - w, size.height - w + dy, CornerRadius(rad))) }
    val edge = Path().apply { op(rr(0f), rr(w), PathOperation.Difference) }
    onDrawWithContent { drawContent(); drawPath(edge, color) }
}

/** The .glass class */
fun Modifier.glass(radius: Dp? = null, fill: Color? = null, border: Color? = null): Modifier = composed {
    val pal = LocalPal.current
    val r = radius ?: pal.r
    val shape = RoundedCornerShape(r)
    var touch by remember { mutableStateOf<Offset?>(null) }
    this
        .boxShadow(if (pal.dark) Color.Black.copy(alpha = .8f) else Color(20, 30, 80).copy(alpha = .4f), 18.dp, 36.dp, (-24).dp, r)
        .clip(shape)
        .background(fill ?: pal.glass)
        .drawBehind {
            val at = touch ?: Offset(size.width * .3f, 0f)
            val rad = 220.dp.toPx()
            val light = Color.White.copy(alpha = pal.shine * .3f * (if (pal.dark) .35f else 1f))
            drawRect(Brush.radialGradient(0f to light, .65f to Color.Transparent, center = at, radius = rad))
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                touch = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
            }
        }
        .border(1.dp, border ?: if (pal.dark) Color.White.copy(alpha = .14f) else pal.line, shape)
        .topShine(Color.White.copy(alpha = pal.shine * (if (pal.dark) .5f else 1f)), r)
}

/** click with the web's :active shrink; remembers where it was tapped for the trophy pop */
fun Modifier.press(scale: Float = .95f, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (down && !LocalPal.current.reduced) scale else 1f, spring(dampingRatio = .5f, stiffness = 500f), label = "press")
    var at = remember { floatArrayOf(0f, 0f) }
    this
        .onGloballyPositioned { val b = it.boundsInRoot(); at[0] = b.center.x; at[1] = b.top }
        .graphicsLayer { scaleX = s; scaleY = s }
        .clickable(source, indication = null, enabled = enabled) { H.tap = Offset(at[0], at[1]); onClick() }
}

/* ---------- building blocks ---------- */
@Composable
fun Card(modifier: Modifier = Modifier, padding: Dp = 14.dp, gap: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().glass().padding(padding), verticalArrangement = Arrangement.spacedBy(gap), content = content)

@Composable
fun Tile(icon: String, c: Int, small: Boolean = false, grey: Boolean = false) {
    val size = if (small) 46.dp else 58.dp
    val r = if (small) 15.dp else 19.dp
    val (a, b) = if (grey) Color(0xFFB4B4B4) to Color(0xFF6E6E6E) else TILE[c]
    Box(
        Modifier.size(size).boxShadow(b.copy(alpha = .9f), 14.dp, 20.dp, (-10).dp, r)
            .clip(RoundedCornerShape(r)).background(cssGradient(150f, a, b))
            .background(Brush.verticalGradient(.8f to Color.Transparent, 1f to Color.Black.copy(alpha = .18f)))
            .topShine(Color.White.copy(alpha = .55f), r, 2.dp),
        contentAlignment = Alignment.Center
    ) { Ico(icon, if (small) 22.dp else 28.dp, Color.White, 2f) }
}

@Composable
fun Title(icon: String, c: Int, text: String) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(icon, c, small = true); H1(text)
    }

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Row(
        modifier.press { onClick() }.clip(CircleShape).background(cssGradient(160f, Color(0xFFFFE58A), Color(0xFFFFB31F)))
            .heightIn(min = 40.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Ico("trophy", 18.dp, Color(0xFF4A2D00))
        T(text, 14.4f, 800, Color(0xFF4A2D00), lines = 1)
    }

enum class Kind { Plain, Main, Danger }

@Composable
fun Btn(
    text: String, modifier: Modifier = Modifier, kind: Kind = Kind.Plain, icon: String? = null,
    height: Dp = 48.dp, size: Float = 16f, pad: Dp = 18.dp, gradient: Pair<Color, Color>? = null, onClick: () -> Unit
) {
    val pal = LocalPal.current
    val colored = kind == Kind.Main || gradient != null
    val fg = when { gradient != null -> Color.White; kind == Kind.Main -> pal.onAccent; kind == Kind.Danger -> DANGER; else -> pal.ink }
    val brush = when {
        gradient != null -> cssGradient(100f, gradient.first, gradient.second)
        kind == Kind.Main -> cssGradient(100f, pal.accent, pal.accent2)
        else -> SolidColor(pal.glass)
    }
    Row(
        modifier.press { onClick() }
            .then(if (kind == Kind.Main) Modifier.boxShadow(pal.accent.copy(alpha = .9f), 14.dp, 22.dp, (-14).dp, 99.dp) else Modifier)
            .clip(CircleShape).background(brush)
            .then(if (colored) Modifier.topShine(Color.White.copy(alpha = .5f), 99.dp) else Modifier.border(1.dp, pal.line, CircleShape))
            .heightIn(min = height).padding(horizontal = pad, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (icon != null) Ico(icon, 20.dp, fg)
        T(text, size, 700, fg, align = TextAlign.Center)
    }
}

@Composable
fun Seg(options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    val pal = LocalPal.current
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(pal.glass).border(1.dp, pal.line, CircleShape).padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (v, label) ->
            val on = v == selected
            Box(
                Modifier.weight(1f).clip(CircleShape).background(if (on) pal.accent else Color.Transparent)
                    .press { onPick(v) }.heightIn(min = 40.dp),
                contentAlignment = Alignment.Center
            ) { T(label, 12.8f, 700, if (on) pal.onAccent else pal.muted, align = TextAlign.Center) }
        }
    }
}

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text, lines: Int = 1, minHeight: Dp = 48.dp, max: Int = 200
) {
    val pal = LocalPal.current
    BasicTextField(
        value, { onChange(it.take(max)) }, modifier,
        textStyle = TextStyle(color = pal.ink, fontSize = 16.sp, fontFamily = Jakarta, lineHeight = 24.sp),
        cursorBrush = SolidColor(pal.accent), singleLine = lines == 1,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = minHeight).clip(RoundedCornerShape(15.dp)).background(pal.glass)
                    .border(1.dp, pal.line, RoundedCornerShape(15.dp)).padding(horizontal = 14.dp, vertical = 11.dp),
                contentAlignment = if (lines == 1) Alignment.CenterStart else Alignment.TopStart
            ) {
                if (value.isEmpty()) T(hint, color = pal.muted.copy(alpha = .8f), lines = 1)
                inner()
            }
        }
    )
}

/** a box that looks like an input and opens a picker */
@Composable
fun PickBox(text: String, modifier: Modifier = Modifier, icon: String = "down", dim: Boolean = false, onClick: () -> Unit) {
    val pal = LocalPal.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(pal.glass).border(1.dp, pal.line, RoundedCornerShape(15.dp))
            .press(.98f) { onClick() }.heightIn(min = 48.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
    ) {
        T(text, color = if (dim) pal.muted else pal.ink, lines = 1, modifier = Modifier.weight(1f))
        Ico(icon, 16.dp, pal.muted)
    }
}

@Composable
fun Ring(pct: Float, size: Dp = 72.dp, inset: Dp = 8.dp, color: Color? = null, content: @Composable () -> Unit) {
    val pal = LocalPal.current
    val on = color ?: pal.accent
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(pal.line)
            drawArc(on, -90f, pct.coerceIn(0f, 100f) * 3.6f, useCenter = true)
            drawCircle(pal.paper, radius = this.size.minDimension / 2f - inset.toPx())
        }
        content()
    }
}

@Composable
fun Empty(text: String) {
    val pal = LocalPal.current
    Box(
        Modifier.fillMaxWidth().drawBehind {
            drawRoundRect(pal.line, cornerRadius = CornerRadius(pal.r.toPx()),
                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
        }.padding(22.dp),
        contentAlignment = Alignment.Center
    ) { T(text, color = pal.muted, align = TextAlign.Center) }
}

/** CSS grid with equal columns */
@Composable
fun <X> Grid(items: List<X>, columns: Int, hGap: Dp, vGap: Dp, cell: @Composable (X) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(vGap)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(hGap)) {
                row.forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { cell(it) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
