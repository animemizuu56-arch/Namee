package id.affmstudio.harianku

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings as AndroidSettings
import android.util.Base64
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class HariankuUpdate(
    val versionName: String,
    val versionCode: Long,
    val notes: String,
    val url: String
)

private suspend fun fetchHariankuUpdate(): HariankuUpdate = withContext(Dispatchers.IO) {
    val endpoint = URL(
        "https://api.github.com/repos/animemizuu56-arch/Namee/contents/android/latest-native.json?ref=release%2Fandroid-stabilization"
    )
    val connection = endpoint.openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 12000
        connection.readTimeout = 12000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "Harianku-Android-Updater")
        if (connection.responseCode !in 200..299) error("Server pembaruan tidak bisa dihubungi (HTTP ${connection.responseCode}).")
        val envelope = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val manifestText = String(Base64.decode(envelope.getString("content"), Base64.DEFAULT), Charsets.UTF_8)
        val manifest = JSONObject(manifestText)
        val url = manifest.getString("url")
        require(Uri.parse(url).host == "github.com" && Uri.parse(url).path?.contains("/animemizuu56-arch/Namee/releases/") == true) {
            "Alamat APK pembaruan tidak valid."
        }
        HariankuUpdate(
            versionName = manifest.getString("versionName"),
            versionCode = manifest.getLong("versionCode"),
            notes = manifest.optString("notes"),
            url = url
        )
    } finally {
        connection.disconnect()
    }
}

@Composable
fun UpdateCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("harianku-updater", Context.MODE_PRIVATE) }
    val manager = remember { context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager }
    var update by remember { mutableStateOf<HariankuUpdate?>(null) }
    var checking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Periksa untuk mengetahui apakah versi terbaru tersedia.") }
    var downloadId by remember { mutableLongStateOf(prefs.getLong("download_id", 0L)) }
    var downloaded by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }

    LaunchedEffect(downloadId) {
        if (downloadId == 0L) return@LaunchedEffect
        while (true) {
            val state = withContext(Dispatchers.IO) {
                val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
                cursor.use {
                    if (!it.moveToFirst()) -1
                    else it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                }
            }
            when (state) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    downloaded = true
                    downloading = false
                    message = "Pembaruan selesai diunduh. Tekan Pasang untuk melanjutkan."
                    break
                }
                DownloadManager.STATUS_FAILED, -1 -> {
                    downloaded = false
                    downloading = false
                    message = "Unduhan gagal. Silakan coba lagi."
                    break
                }
                else -> {
                    downloading = true
                    message = "Sedang mengunduh pembaruan…"
                }
            }
            delay(1000)
        }
    }

    Card {
        H2("Pembaruan aplikasi")
        T("Versi terpasang: ${BuildConfig.VERSION_NAME}")
        T(message)
        update?.let { info ->
            if (info.versionCode > BuildConfig.VERSION_CODE) {
                T("Versi baru: ${info.versionName}", weight = 700)
                if (info.notes.isNotBlank()) Small(info.notes)
                if (downloaded) {
                    Btn("Pasang pembaruan", Modifier.fillMaxWidth(), Kind.Main) {
                        val uri = manager.getUriForDownloadedFile(downloadId)
                        if (uri == null) {
                            message = "File pembaruan tidak ditemukan. Unduh ulang."
                            downloaded = false
                        } else if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                            context.startActivity(
                                Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                            message = "Izinkan pemasangan aplikasi untuk Harianku, lalu kembali dan tekan Pasang."
                        } else {
                            val install = Intent(Intent.ACTION_VIEW)
                                .setDataAndType(uri, "application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(install)
                        }
                    }
                } else {
                    Btn(
                        if (downloading) "Mengunduh…" else "Unduh pembaruan",
                        Modifier.fillMaxWidth(),
                        Kind.Main
                    ) {
                        if (!downloading) {
                            runCatching {
                                val request = DownloadManager.Request(Uri.parse(info.url))
                                    .setTitle("Harianku ${info.versionName}")
                                    .setDescription("Mengunduh pembaruan Harianku")
                                    .setMimeType("application/vnd.android.package-archive")
                                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "Harianku-${info.versionName}.apk")
                                downloadId = manager.enqueue(request)
                                prefs.edit().putLong("download_id", downloadId).apply()
                                downloaded = false
                                downloading = true
                                message = "Unduhan dimulai."
                            }.onFailure { message = it.message ?: "Tidak bisa memulai unduhan." }
                        }
                    }
                }
            } else {
                T("Harianku sudah menggunakan versi terbaru.")
            }
        }
        Btn(
            if (checking) "Memeriksa…" else "Periksa pembaruan",
            Modifier.fillMaxWidth()
        ) {
            if (!checking) scope.launch {
                checking = true
                message = "Memeriksa versi terbaru…"
                runCatching { fetchHariankuUpdate() }
                    .onSuccess {
                        update = it
                        if (it.versionCode <= BuildConfig.VERSION_CODE) message = "Harianku sudah menggunakan versi terbaru."
                        else message = "Pembaruan tersedia."
                    }
                    .onFailure { message = it.message ?: "Gagal memeriksa pembaruan." }
                checking = false
            }
        }
    }
}
