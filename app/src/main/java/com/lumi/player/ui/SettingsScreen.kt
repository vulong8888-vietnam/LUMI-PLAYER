package com.lumi.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.LumiApp

@Composable
fun SettingsScreen() {
    val store = LumiApp.instance.store
    val st by store.settings.collectAsStateWithLifecycle()
    var themeDialog by remember { mutableStateOf(false) }
    var clearDialog by remember { mutableStateOf(false) }
    var formatsDialog by remember { mutableStateOf(false) }
    var eqSheet by remember { mutableStateOf(false) }
    var keyDialog by remember { mutableStateOf(false) }
    var langDialog by remember { mutableStateOf(false) }

    val ctx = LocalContext.current
    val versionText = remember {
        runCatching {
            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            @Suppress("DEPRECATION")
            "Phiên bản ${info.versionName} (mã ${info.versionCode})"
        }.getOrDefault("Phiên bản không rõ")
    }

    val themeLabel = when (st.themeMode) {
        1 -> "Sáng"
        2 -> "Tối"
        else -> "Theo hệ thống"
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            "Cài đặt",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp)
        )

        Group("Giao diện")
        SettingRow("Chủ đề", themeLabel) { themeDialog = true }
        SettingSwitch(
            "Màu động (Android 12+)",
            "Lấy màu theo hình nền điện thoại",
            st.dynamicColor
        ) { v -> store.updateSettings { it.copy(dynamicColor = v) } }

        Group("Video")
        SettingSwitch(
            "Xem tiếp video đang dở",
            "Tự tua đến vị trí đã xem lần trước",
            st.resumeVideo
        ) { v -> store.updateSettings { it.copy(resumeVideo = v) } }
        SettingSwitch(
            "Hình trong hình tự động",
            "Thu nhỏ video khi thoát ra màn hình chính",
            st.autoPip
        ) { v -> store.updateSettings { it.copy(autoPip = v) } }

        Group("Nhạc")
        SettingSwitch(
            "Ẩn âm thanh ngắn",
            "Bỏ qua các tệp dưới 30 giây (nhạc chuông, tin nhắn)",
            st.hideShortAudio
        ) { v -> store.updateSettings { it.copy(hideShortAudio = v) } }

        Group("Âm thanh")
        SettingRow("Equalizer", "Chỉnh âm sắc, tăng bass, âm thanh vòm") { eqSheet = true }

        Group("Phụ đề")
        SettingRow(
            "API key SubDL",
            if (st.subdlKey.isBlank()) "Chưa nhập (đăng ký miễn phí tại subdl.com)" else "Đã nhập"
        ) { keyDialog = true }
        SettingRow("Ngôn ngữ phụ đề", subtitleLanguageName(st.subLang)) { langDialog = true }

        Group("Dữ liệu")
        SettingRow("Xóa lịch sử", "Video và nhạc đã xem, vị trí xem dở") { clearDialog = true }

        Group("Thông tin")
        SettingRow("Định dạng hỗ trợ", "MP4, MKV, MOV, AVI, WebM, 3GP, TS, FLV...") { formatsDialog = true }
        SettingRow("Lumi Player", versionText) {}
    }

    if (eqSheet) EqualizerSheet(LumiApp.instance.musicFx) { eqSheet = false }

    if (keyDialog) {
        TextInputDialog(
            title = "API key SubDL",
            label = "Dán API key",
            initial = st.subdlKey,
            confirmText = "Lưu",
            onConfirm = { key ->
                store.updateSettings { it.copy(subdlKey = key) }
                keyDialog = false
            },
            onDismiss = { keyDialog = false }
        )
    }

    if (langDialog) {
        AlertDialog(
            onDismissRequest = { langDialog = false },
            title = { Text("Ngôn ngữ phụ đề") },
            confirmButton = { TextButton(onClick = { langDialog = false }) { Text("Đóng") } },
            text = {
                Column {
                    SUBTITLE_LANGUAGES.forEach { (code, label) ->
                        RadioRow(label, st.subLang == code) {
                            store.updateSettings { it.copy(subLang = code) }
                            langDialog = false
                        }
                    }
                }
            }
        )
    }

    if (themeDialog) {
        AlertDialog(
            onDismissRequest = { themeDialog = false },
            title = { Text("Chủ đề") },
            confirmButton = { TextButton(onClick = { themeDialog = false }) { Text("Đóng") } },
            text = {
                Column {
                    listOf("Theo hệ thống", "Sáng", "Tối").forEachIndexed { i, label ->
                        RadioRow(label, st.themeMode == i) {
                            store.updateSettings { it.copy(themeMode = i) }
                            themeDialog = false
                        }
                    }
                }
            }
        )
    }

    if (clearDialog) {
        AlertDialog(
            onDismissRequest = { clearDialog = false },
            title = { Text("Xóa lịch sử?") },
            text = { Text("Danh sách xem gần đây và vị trí xem dở sẽ bị xóa. Yêu thích và playlist được giữ nguyên.") },
            confirmButton = {
                TextButton(onClick = {
                    store.clearHistory()
                    clearDialog = false
                }) { Text("Xóa") }
            },
            dismissButton = { TextButton(onClick = { clearDialog = false }) { Text("Hủy") } }
        )
    }

    if (formatsDialog) {
        AlertDialog(
            onDismissRequest = { formatsDialog = false },
            title = { Text("Định dạng hỗ trợ") },
            confirmButton = { TextButton(onClick = { formatsDialog = false }) { Text("Đóng") } },
            text = {
                Text(
                    "Video (cả 4K và HDR nếu máy hỗ trợ): MP4, MKV, MOV, AVI, WebM, 3GP, MPEG-TS, MPEG-PS, FLV, OGV, HLS (.m3u8), DASH.\n\n" +
                        "Âm thanh: MP3, AAC/M4A, FLAC, OGG, OPUS, WAV, AMR.\n\n" +
                        "Phụ đề ngoài: SRT, VTT, ASS/SSA, TTML.\n\n" +
                        "AVI phát được với video H.264, MPEG-4 (DivX/Xvid) và MJPEG; âm thanh AC3/DTS trong AVI có thể không có tiếng. Một số codec (HEVC, AV1...) phụ thuộc phần cứng của điện thoại."
                )
            }
        )
    }
}

@Composable
private fun Group(title: String) {
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    )
}

@Composable
private fun SettingRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private val SUBTITLE_LANGUAGES = listOf(
    "vi" to "Tiếng Việt",
    "en" to "English",
    "ja" to "日本語",
    "ko" to "한국어",
    "zh" to "中文",
    "fr" to "Français",
    "es" to "Español"
)

private fun subtitleLanguageName(code: String): String =
    SUBTITLE_LANGUAGES.firstOrNull { it.first == code }?.second ?: code
