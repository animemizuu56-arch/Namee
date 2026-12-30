package id.affmstudio.harianku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF182235)
private val Muted = Color(0xFF778196)
private val Accent = Color(0xFF6755D9)
private val Canvas = Color(0xFFF3F4F8)
private val GlassLine = Color.White.copy(alpha = .9f)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { HariankuTheme { HariankuApp() } }
    }
}

@Composable
private fun HariankuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Accent, onPrimary = Color.White,
            background = Canvas, surface = Color.White,
            onSurface = Ink, onBackground = Ink,
            secondary = Color(0xFF4F8B82)
        ),
        content = content
    )
}

private data class Feature(
    val title: String, val subtitle: String,
    val icon: ImageVector, val tint: Color, val route: String
)

@Composable
private fun HariankuApp() {
    val context = LocalContext.current
    val tasks = remember {
        mutableStateListOf<HariankuTask>().apply { addAll(TaskStore.load(context)) }
    }
    var page by remember { mutableStateOf("Beranda") }

    fun save() = TaskStore.save(context, tasks.toList())
    fun add(title: String) {
        if (title.isNotBlank()) {
            tasks.add(0, HariankuTask(System.currentTimeMillis(), title.trim()))
            save()
        }
    }
    fun toggle(task: HariankuTask) {
        val i = tasks.indexOfFirst { it.id == task.id }
        if (i >= 0) { tasks[i] = tasks[i].copy(completed = !tasks[i].completed); save() }
    }
    fun delete(task: HariankuTask) { tasks.removeAll { it.id == task.id }; save() }

    val nav = listOf(
        Triple("Beranda", Icons.Outlined.Home, 0),
        Triple("Tugas", Icons.Outlined.CheckCircleOutline, 1),
        Triple("Planner", Icons.Outlined.CalendarMonth, 2),
        Triple("Catatan", Icons.Outlined.EditNote, 3)
    )
    Scaffold(
        containerColor = Canvas,
        bottomBar = {
            NavigationBar(containerColor = Color.White.copy(alpha = .97f), tonalElevation = 0.dp) {
                nav.forEach { (name, icon, _) ->
                    NavigationBarItem(
                        selected = page == name, onClick = { page = name },
                        icon = { Icon(icon, name) }, label = { Text(name, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Accent, selectedTextColor = Accent,
                            indicatorColor = Accent.copy(alpha = .1f),
                            unselectedIconColor = Muted, unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { inset ->
        when (page) {
            "Beranda" -> HomeScreen(Modifier.padding(inset), tasks) { page = it }
            "Tugas" -> TaskScreen(Modifier.padding(inset), tasks, ::add, ::toggle, ::delete)
            "Planner" -> SimpleScreen("Planner", "Rencanakan agenda dan jadwal pentingmu.", Icons.Outlined.CalendarMonth, Modifier.padding(inset))
            "Catatan" -> SimpleScreen("Catatan", "Simpan ide dan hal penting di satu tempat.", Icons.Outlined.EditNote, Modifier.padding(inset))
            else -> SimpleScreen(
                page,
                when (page) {
                    "Kebiasaan" -> "Bangun rutinitas yang ingin kamu jaga."
                    "Fokus" -> "Atur sesi fokus dan waktu istirahat."
                    "Pengingat Sholat" -> "Jadwal sholat dan pengingat harian."
                    "Tanya Harianku" -> "Asisten untuk membantu mengatur aktivitasmu."
                    "Statistik" -> "Pantau perkembangan dan konsistensimu."
                    "Trophy" -> "Lihat pencapaian yang sudah kamu kumpulkan."
                    "Profil" -> "Atur informasi dan preferensi aplikasi."
                    else -> "Ruang fitur Harianku."
                }, Icons.Outlined.Apps, Modifier.padding(inset)
            )
        }
    }
}

@Composable
private fun HomeScreen(modifier: Modifier, tasks: List<HariankuTask>, open: (String) -> Unit) {
    val features = listOf(
        Feature("Kebiasaan", "Bangun rutinitas", Icons.Outlined.Repeat, Color(0xFF398B78), "Kebiasaan"),
        Feature("Fokus", "Jaga konsentrasi", Icons.Outlined.Timer, Color(0xFF497BC7), "Fokus"),
        Feature("Pengingat Sholat", "Jadwal dan pengingat", Icons.Outlined.NotificationsNone, Color(0xFFB47B37), "Pengingat Sholat"),
        Feature("Tanya Harianku", "Asisten produktivitas", Icons.Outlined.AutoAwesome, Accent, "Tanya Harianku"),
        Feature("Statistik", "Lihat perkembangan", Icons.Outlined.Insights, Color(0xFF4F8B82), "Statistik"),
        Feature("Trophy", "Pencapaianmu", Icons.Outlined.EmojiEvents, Color(0xFFB47B37), "Trophy")
    )
    val done = tasks.count { it.completed }
    val progress = if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size
    val date = SimpleDateFormat("EEEE, d MMMM", Locale("id", "ID")).format(Date())
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("HARIANKU", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Beranda", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text(date.replaceFirstChar { it.uppercase() }, color = Muted, fontSize = 12.sp)
            }
            Surface(shape = CircleShape, color = Color.White.copy(alpha = .75f), border = BorderStroke(1.dp, GlassLine)) {
                IconButton(onClick = { open("Profil") }) { Icon(Icons.Outlined.PersonOutline, "Profil", tint = Ink) }
            }
        }
        Surface(shape = RoundedCornerShape(26.dp), color = Ink, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(21.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Text("RITME HARI INI", color = Color(0xFFBFC7D8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
                Text("Sedikit demi sedikit,\njadi lebih konsisten.", color = Color.White, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(7.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))) {
                        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(Color(0xFFB9AEFF)))
                    }
                    Spacer(Modifier.width(11.dp))
                    Text("$done dari ${tasks.size}", color = Color.White, fontSize = 12.sp)
                }
                TextButton(onClick = { open("Tugas") }, contentPadding = PaddingValues(0.dp)) {
                    Text("Buka daftar tugas  →", color = Color(0xFFD8D2FF), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Ruang kerjamu", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text("6 fitur", fontSize = 12.sp, color = Muted)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2), modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
            userScrollEnabled = false, horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(features) { f -> GlassPanel(Modifier.fillMaxWidth().height(112.dp).clickable { open(f.route) }) {
                Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(f.tint.copy(alpha = .11f)), contentAlignment = Alignment.Center) {
                        Icon(f.icon, null, tint = f.tint, modifier = Modifier.size(19.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(f.title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(f.subtitle, color = Muted, fontSize = 10.sp)
                    }
                }
            } }
        }
        GlassPanel {
            Row(Modifier.fillMaxWidth().clickable { open("Planner") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CalendarToday, null, tint = Accent)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Agenda berikutnya", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("Buka planner untuk mengatur jadwal", color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = Muted)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun TaskScreen(
    modifier: Modifier, tasks: List<HariankuTask>,
    add: (String) -> Unit, toggle: (HariankuTask) -> Unit, delete: (HariankuTask) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Semua") }
    val shown = tasks.filter { when (filter) { "Belum" -> !it.completed; "Selesai" -> it.completed; else -> true } }
    val done = tasks.count { it.completed }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("HARIANKU", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Tugas", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Satu langkah kecil tetap sebuah kemajuan.", color = Muted, fontSize = 13.sp)
        }
        GlassPanel {
            Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Progres tugas", color = Ink, fontWeight = FontWeight.SemiBold)
                        Text("$done dari ${tasks.size} tugas selesai", color = Muted, fontSize = 12.sp)
                    }
                    Text(if (tasks.isEmpty()) "—" else "${done * 100 / tasks.size}%", color = Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(
                    progress = { if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    color = Accent, trackColor = Accent.copy(alpha = .1f)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f),
                placeholder = { Text("Tulis tugas baru", fontSize = 13.sp) },
                singleLine = true, shape = RoundedCornerShape(16.dp)
            )
            FilledIconButton(
                onClick = { add(draft); draft = "" }, enabled = draft.isNotBlank(),
                modifier = Modifier.size(52.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent)
            ) { Icon(Icons.Outlined.Add, "Tambah tugas") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Semua", "Belum", "Selesai").forEach { option ->
                FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option) }, shape = RoundedCornerShape(50.dp))
            }
        }
        if (shown.isEmpty()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Checklist, null, tint = Accent, modifier = Modifier.size(34.dp))
                    Text(if (tasks.isEmpty()) "Belum ada tugas" else "Tidak ada tugas di kategori ini", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text(if (tasks.isEmpty()) "Tambahkan satu hal yang ingin kamu selesaikan." else "Coba pilih kategori lainnya.", color = Muted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(shown, key = { it.id }) { task ->
                    GlassPanel {
                        Row(Modifier.fillMaxWidth().padding(start = 9.dp, end = 7.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = task.completed, onCheckedChange = { toggle(task) }, colors = CheckboxDefaults.colors(checkedColor = Accent))
                            Text(task.title, Modifier.weight(1f), color = if (task.completed) Muted else Ink, fontSize = 14.sp, textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None)
                            IconButton(onClick = { delete(task) }) { Icon(Icons.Outlined.DeleteOutline, "Hapus tugas", tint = Muted) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier, color = Color.White.copy(alpha = .78f),
        shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, GlassLine),
        shadowElevation = 2.dp
    ) {
        Column(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun SimpleScreen(title: String, description: String, icon: ImageVector, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("HARIANKU", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text(title, color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        GlassPanel {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, null, tint = Accent, modifier = Modifier.size(28.dp))
                Text(description, color = Muted, fontSize = 14.sp)
                Text("Bagian ini akan diaktifkan pada tahap berikutnya.", color = Ink, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            }
        }
    }
}
