package id.affmstudio.harianku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF182235)
private val Muted = Color(0xFF778196)
private val Accent = Color(0xFF6755D9)
private val Canvas = Color(0xFFF5F6FA)
private val Line = Color(0xFFE8EAF0)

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
            primary = Accent,
            onPrimary = Color.White,
            background = Canvas,
            surface = Color.White,
            onSurface = Ink,
            onBackground = Ink,
            secondary = Color(0xFF4F8B82)
        ),
        typography = Typography(),
        content = content
    )
}

private data class AppFeature(val title: String, val subtitle: String, val icon: ImageVector, val tint: Color, val route: String)

@Composable
private fun HariankuApp() {
    var selected by remember { mutableStateOf("Beranda") }
    val items = listOf(
        Triple("Beranda", Icons.Outlined.Home, "home"),
        Triple("Tugas", Icons.Outlined.CheckCircleOutline, "tasks"),
        Triple("Planner", Icons.Outlined.CalendarMonth, "planner"),
        Triple("Catatan", Icons.Outlined.EditNote, "notes")
    )
    Scaffold(
        containerColor = Canvas,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                items.forEach { (label, icon, _) ->
                    NavigationBarItem(
                        selected = selected == label,
                        onClick = { selected = label },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Accent,
                            selectedTextColor = Accent,
                            indicatorColor = Accent.copy(alpha = .10f),
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { padding ->
        when (selected) {
            "Beranda" -> HomeScreen(Modifier.padding(padding), onOpen = { selected = it })
            "Tugas" -> SimpleScreen("Tugas", "Semua tugasmu tersusun dalam satu daftar.", Icons.Outlined.CheckCircleOutline, Modifier.padding(padding))
            "Planner" -> SimpleScreen("Planner", "Atur agenda dan jadwal harian.", Icons.Outlined.CalendarMonth, Modifier.padding(padding))
            "Catatan" -> SimpleScreen("Catatan", "Simpan ide dan hal penting.", Icons.Outlined.EditNote, Modifier.padding(padding))
            else -> SimpleScreen(
                selected,
                when (selected) {
                    "Kebiasaan" -> "Bangun rutinitas yang ingin kamu jaga."
                    "Fokus" -> "Atur sesi fokus dan waktu istirahat."
                    "Pengingat Sholat" -> "Lihat jadwal sholat dan atur pengingat."
                    "Tanya Harianku" -> "Asisten untuk membantu mengelola aktivitas."
                    "Statistik" -> "Pantau perkembangan produktivitasmu."
                    "Trophy" -> "Lihat pencapaian yang sudah kamu kumpulkan."
                    "Profil" -> "Atur informasi dan preferensi akun."
                    else -> "Ruang fitur Harianku."
                },
                Icons.Outlined.Apps,
                Modifier.padding(padding)
            )
        }
    }
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier, onOpen: (String) -> Unit) {
    val features = listOf(
        AppFeature("Kebiasaan", "Bangun rutinitas", Icons.Outlined.Repeat, Color(0xFF398B78), "Kebiasaan"),
        AppFeature("Fokus", "Jaga konsentrasi", Icons.Outlined.Timer, Color(0xFF497BC7), "Fokus"),
        AppFeature("Pengingat Sholat", "Jadwal dan pengingat", Icons.Outlined.NotificationsNone, Color(0xFFB47B37), "Pengingat Sholat"),
        AppFeature("Tanya Harianku", "Asisten produktivitas", Icons.Outlined.AutoAwesome, Accent, "Tanya Harianku"),
        AppFeature("Statistik", "Lihat perkembangan", Icons.Outlined.Insights, Color(0xFF4F8B82), "Statistik"),
        AppFeature("Trophy", "Pencapaianmu", Icons.Outlined.EmojiEvents, Color(0xFFB47B37), "Trophy")
    )
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text("HARIANKU", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Beranda", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            }
            Surface(shape = CircleShape, color = Color.White, border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
                IconButton(onClick = { onOpen("Profil") }) { Icon(Icons.Outlined.PersonOutline, "Profil", tint = Ink) }
            }
        }
        Surface(shape = RoundedCornerShape(24.dp), color = Ink, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("RITME HARI INI", color = Color(0xFFBFC7D8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
                Text("Sedikit demi sedikit,\njadi lebih konsisten.", color = Color.White, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))) {
                        Box(Modifier.fillMaxWidth(.35f).fillMaxHeight().clip(CircleShape).background(Color(0xFFB9AEFF)))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("0 dari 0", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                TextButton(onClick = { onOpen("Tugas") }, contentPadding = PaddingValues(0.dp)) {
                    Text("Lihat tugas  →", color = Color(0xFFD8D2FF), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Ruang kerjamu", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text("Semua fitur", fontSize = 12.sp, color = Muted)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
            userScrollEnabled = false,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(features) { feature ->
                FeatureCard(feature) { onOpen(feature.route) }
            }
        }
        Surface(color = Color.White, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Row(Modifier.fillMaxWidth().clickable { onOpen("Planner") }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CalendarToday, null, tint = Accent)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Agenda berikutnya", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text("Belum ada agenda terjadwal", color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = Muted)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun FeatureCard(feature: AppFeature, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(112.dp).clickable(onClick = onClick),
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Line)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(feature.tint.copy(alpha = .11f)), contentAlignment = Alignment.Center) {
                Icon(feature.icon, null, tint = feature.tint, modifier = Modifier.size(19.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(feature.title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(feature.subtitle, color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun SimpleScreen(title: String, description: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("HARIANKU", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Text(title, color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Surface(color = Color.White, shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, null, tint = Accent, modifier = Modifier.size(28.dp))
                Text(description, color = Muted, fontSize = 14.sp)
                Text("Halaman native sedang disiapkan.", color = Ink, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            }
        }
    }
}
