package com.lumi.player.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.LumiApp
import com.lumi.player.data.SubtitleRepository
import com.lumi.player.data.SubtitleResult
import kotlinx.coroutines.launch

private val LANGUAGES = listOf(
    "vi" to "Tiếng Việt",
    "en" to "English",
    "ja" to "日本語",
    "ko" to "한국어",
    "zh" to "中文",
    "fr" to "Français",
    "es" to "Español"
)

@Composable
fun SubtitleSearchDialog(
    initialQuery: String,
    onPicked: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val store = LumiApp.instance.store
    val settings by store.settings.collectAsStateWithLifecycle()
    val repo = remember { SubtitleRepository(ctx.applicationContext) }
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf(initialQuery) }
    var keyInput by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SubtitleResult>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun search() {
        if (query.isBlank() || loading) return
        loading = true
        error = null
        results = null
        scope.launch {
            try {
                results = repo.search(settings.subdlKey, query.trim(), settings.subLang)
            } catch (e: Exception) {
                error = e.message ?: "Không tìm được phụ đề"
            } finally {
                loading = false
            }
        }
    }

    fun pick(r: SubtitleResult) {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            try {
                val file = repo.download(r, settings.subLang)
                onPicked(Uri.fromFile(file))
            } catch (e: Exception) {
                error = e.message ?: "Không tải được phụ đề"
                loading = false
            }
        }
    }

    // Đã có key thì tự tìm ngay theo tên video
    LaunchedEffect(Unit) {
        if (settings.subdlKey.isNotBlank() && query.isNotBlank()) search()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tải phụ đề tự động") },
        confirmButton = {
            if (settings.subdlKey.isBlank()) {
                TextButton(
                    onClick = { store.updateSettings { it.copy(subdlKey = keyInput.trim()) } },
                    enabled = keyInput.isNotBlank()
                ) { Text("Lưu key") }
            } else {
                TextButton(onClick = { search() }, enabled = query.isNotBlank() && !loading) { Text("Tìm") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
        text = {
            Column {
                if (settings.subdlKey.isBlank()) {
                    Text(
                        "Dịch vụ SubDL cần một API key miễn phí. Đăng ký tài khoản tại subdl.com, " +
                            "vào mục API để lấy key rồi dán vào đây (chỉ cần nhập một lần).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.padding(top = 8.dp))
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("API key SubDL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Tên phim") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LANGUAGES.forEach { (code, label) ->
                            FilterChip(
                                selected = settings.subLang == code,
                                onClick = { store.updateSettings { it.copy(subLang = code) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (loading) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center
                        ) { CircularProgressIndicator(Modifier.size(28.dp)) }
                    }
                    error?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    results?.let { list ->
                        if (list.isEmpty()) {
                            Text(
                                "Không có phụ đề phù hợp. Thử rút gọn tên phim hoặc đổi ngôn ngữ.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        } else {
                            Column(
                                Modifier
                                    .heightIn(max = 260.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(top = 8.dp)
                            ) {
                                list.forEach { r ->
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable { pick(r) }
                                            .padding(vertical = 8.dp)
                                    ) {
                                        Text(
                                            r.name,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        val sub = listOf(r.language, r.author).filter { it.isNotBlank() }.joinToString(" · ")
                                        if (sub.isNotBlank()) {
                                            Text(
                                                sub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}
