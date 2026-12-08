@file:OptIn(ExperimentalMaterial3Api::class)

package com.lumi.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.LumiApp
import com.lumi.player.data.VideoItem
import com.lumi.player.util.formatDuration
import com.lumi.player.util.formatSize

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) {
                Text(confirmText)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
fun AddToPlaylistDialog(audioIds: List<Long>, onDismiss: () -> Unit) {
    val store = LumiApp.instance.store
    val playlists by store.playlists.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    if (creating) {
        TextInputDialog(
            title = "Playlist mới",
            label = "Tên playlist",
            initial = "",
            confirmText = "Tạo",
            onConfirm = { name ->
                store.createPlaylist(name, audioIds)
                onDismiss()
            },
            onDismiss = { creating = false }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Thêm vào playlist") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { creating = true }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Tạo playlist mới", color = MaterialTheme.colorScheme.primary)
                    }
                    playlists.forEach { p ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    store.addToPlaylist(p.id, audioIds)
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(p.name)
                                Text(
                                    "${p.audioIds.size} bài",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun SleepTimerDialog(active: Boolean, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    val options = listOf(15, 30, 45, 60, 90)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hẹn giờ tắt nhạc") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
        text = {
            Column {
                options.forEach { m ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(m) }
                            .padding(vertical = 12.dp)
                    ) { Text("$m phút") }
                }
                if (active) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(0) }
                            .padding(vertical = 12.dp)
                    ) { Text("Tắt hẹn giờ", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    )
}

@Composable
fun VideoInfoDialog(item: VideoItem, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thông tin video") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoLine("Tên tệp", item.fileName)
                InfoLine("Thư mục", item.folder)
                InfoLine("Thời lượng", formatDuration(item.durationMs))
                if (item.width > 0) InfoLine("Độ phân giải", "${item.width} × ${item.height}")
                InfoLine("Dung lượng", formatSize(item.sizeBytes))
                InfoLine("Định dạng", item.mime)
            }
        }
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun UrlDialog(onPlay: (String) -> Unit, onDismiss: () -> Unit) {
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Phát từ đường dẫn") },
        text = {
            Column {
                Text(
                    "Dán link video (.mp4, .mkv, .m3u8...) để phát trực tuyến.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.padding(top = 8.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("https://...") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onPlay(url.trim()) },
                enabled = url.trim().startsWith("http", ignoreCase = true)
            ) { Text("Phát") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}
