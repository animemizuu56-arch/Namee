package id.affmstudio.harianku

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.DialogInterface
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun DateBox(value: String, onChange: (String) -> Unit) {
    val context = LocalContext.current
    PickBox(if (value.isEmpty()) "Pilih" else nice(value, "d MMM yyyy"), icon = "today", dim = value.isEmpty()) {
        val d = if (value.isEmpty()) LocalDate.now() else LocalDate.parse(value)
        val dialog = DatePickerDialog(context, { _, y, m, day -> onChange(LocalDate.of(y, m + 1, day).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth)
        dialog.setButton(DialogInterface.BUTTON_NEUTRAL, "Hapus") { _, _ -> onChange("") }
        dialog.show()
    }
}

@Composable
fun TimeBox(value: String, onChange: (String) -> Unit) {
    val context = LocalContext.current
    PickBox(value.ifEmpty { "--:--" }, icon = "focus", dim = value.isEmpty()) {
        val t = if (value.isEmpty()) LocalTime.now() else LocalTime.parse(value)
        val dialog = TimePickerDialog(context, { _, h, m -> onChange("%02d:%02d".format(h, m)) }, t.hour, t.minute, true)
        dialog.setButton(DialogInterface.BUTTON_NEUTRAL, "Hapus") { _, _ -> onChange("") }
        dialog.show()
    }
}

@Composable
fun Select(value: String, options: List<Pair<String, String>>, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    val pal = LocalPal.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        PickBox(options.firstOrNull { it.first == value }?.second ?: "") { open = true }
        if (open) Popup(onDismissRequest = { open = false }, properties = PopupProperties(focusable = true)) {
            Column(Modifier.width(200.dp).boxShadow(Color.Black.copy(alpha = .3f), 8.dp, 24.dp, 0.dp, 12.dp)
                .clip(RoundedCornerShape(12.dp)).background(pal.paper).border(1.dp, pal.line, RoundedCornerShape(12.dp))) {
                options.forEach { (v, label) ->
                    Box(Modifier.fillMaxWidth().background(if (v == value) pal.accent.copy(alpha = .14f) else Color.Transparent)
                        .clickable { open = false; onChange(v) }.padding(horizontal = 16.dp, vertical = 14.dp)) { T(label) }
                }
            }
        }
    }
}

/** digits are grouped as you type, like the web money field */
@Composable
fun MoneyField(value: TextFieldValue, onChange: (TextFieldValue) -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    BasicTextField(
        value, { v ->
            val digits = v.text.filter { it.isDigit() }.take(13)
            val text = if (digits.isEmpty()) "" else number(digits.toLong())
            onChange(TextFieldValue(text, TextRange(text.length)))
        }, modifier,
        textStyle = TextStyle(color = pal.ink, fontSize = 16.sp, fontFamily = Jakarta),
        cursorBrush = SolidColor(pal.accent), singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(15.dp)).background(pal.glass)
                .border(1.dp, pal.line, RoundedCornerShape(15.dp)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (value.text.isEmpty()) T("Jumlah (Rp)", color = pal.muted.copy(alpha = .8f), lines = 1)
                inner()
            }
        }
    )
}
