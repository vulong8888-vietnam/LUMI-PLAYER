@file:OptIn(ExperimentalMaterial3Api::class)

package com.lumi.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.LumiApp
import com.lumi.player.MediaViewModel
import com.lumi.player.VideoPlayerActivity
import com.lumi.player.data.VideoItem

private enum class VideoSort(val label: String) {
    NEWEST("Mới nhất"), NAME("Tên A-Z"), LONGEST("Dài nhất"), LARGEST("Dung lượng lớn nhất")
}

@Composable
fun VideoScreen(vm: MediaViewModel, requestPermission: () -> Unit) {
    val ctx = LocalContext.current
    val store = LumiApp.instance.store

    val videos by vm.videos.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val canRead by vm.canReadVideo.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val favs by store.favVideo.collectAsStateWithLifecycle()
    val progress by store.progress.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }       // 0 tất cả, 1 thư mục, 2 yêu thích
    var query by rememberSaveable { mutableStateOf("") }
    var sortIdx by rememberSaveable { mutableIntStateOf(0) }
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<VideoItem?>(null) }
    var sortMenu by remember { mutableStateOf(false) }

    BackHandler(folder != null) { folder = null }

    val sort = VideoSort.entries[sortIdx]

    val base: List<VideoItem> = when {
        folder != null -> folders.firstOrNull { it.first == folder }?.second.orEmpty()
        tab == 2 -> videos.filter { it.id in favs }
        else -> videos
    }
    val shown = remember(base, query, sortIdx) {
        val filtered = if (query.isBlank()) base
        else base.filter { it.title.contains(query.trim(), ignoreCase = true) }
        when (sort) {
            VideoSort.NEWEST -> filtered.sortedByDescending { it.dateAdded }
            VideoSort.NAME -> filtered.sortedBy { it.title.lowercase() }
            VideoSort.LONGEST -> filtered.sortedByDescending { it.durationMs }
            VideoSort.LARGEST -> filtered.sortedByDescending { it.sizeBytes }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Tiêu đề + tìm kiếm
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = if (folder != null) 4.dp else 16.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (folder != null) {
                IconButton(onClick = { folder = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Quay lại")
                }
            }
            Text(
                folder ?: "Video",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(onClick = { sortMenu = true }) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, "Sắp xếp")
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    VideoSort.entries.forEachIndexed { i, s ->
                        DropdownMenuItem(
                            text = { Text(s.label) },
                            onClick = {
                                sortIdx = i
                                sortMenu = false
                            },
                            trailingIcon = {
                                if (i == sortIdx) Text("✓", color = MaterialTheme.colorScheme.primary)
                            }
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Tìm video") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Xóa") }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        if (folder == null) {
            Row(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Tất cả", "Thư mục", "Yêu thích").forEachIndexed { i, label ->
                    FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(label) })
                }
            }
        }

        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))

        when {
            !canRead -> PermissionCard(
                "Cho phép Lumi Player truy cập video để hiển thị thư viện của bạn.",
                requestPermission
            )

            folder == null && tab == 1 -> {
                val list = folders.filter { query.isBlank() || it.first.contains(query, ignoreCase = true) }
                if (list.isEmpty()) {
                    EmptyState(Icons.Rounded.Folder, "Không có thư mục", "Chưa tìm thấy video nào trên máy.")
                } else LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(list, key = { it.first }) { (name, items) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { folder = name }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Folder, null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${items.size} video",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            shown.isEmpty() -> EmptyState(
                Icons.Rounded.VideoLibrary,
                if (query.isNotBlank()) "Không tìm thấy" else if (tab == 2) "Chưa có video yêu thích" else "Chưa có video",
                if (query.isNotBlank()) "Thử từ khóa khác." else if (tab == 2)
                    "Mở menu ba chấm của video và chọn Yêu thích."
                else "Video trên máy (MP4, MKV, MOV, AVI, WebM...) sẽ hiện ở đây."
            )

            else -> LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                items(shown, key = { it.id }) { v ->
                    val isFav = v.id in favs
                    VideoRow(
                        item = v,
                        progress = progress[v.uri.toString()],
                        favorite = isFav,
                        onClick = { VideoPlayerActivity.start(ctx, shown, shown.indexOf(v)) },
                        actions = listOf(
                            MenuAction("Phát") { VideoPlayerActivity.start(ctx, shown, shown.indexOf(v)) },
                            MenuAction(if (isFav) "Bỏ yêu thích" else "Yêu thích") { store.toggleFavVideo(v.id) },
                            MenuAction("Thông tin") { info = v }
                        )
                    )
                }
            }
        }
    }

    info?.let { VideoInfoDialog(it) { info = null } }
}
