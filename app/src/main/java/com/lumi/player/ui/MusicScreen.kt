@file:OptIn(ExperimentalMaterial3Api::class)

package com.lumi.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.LumiApp
import com.lumi.player.MediaViewModel
import com.lumi.player.data.AudioItem

/** Màn hình con đang mở trong tab Nhạc. */
private sealed interface Detail {
    data class Album(val id: Long) : Detail
    data class Artist(val name: String) : Detail
    data class PlaylistD(val id: String) : Detail
}

@Composable
fun MusicScreen(vm: MediaViewModel, requestPermission: () -> Unit) {
    val store = LumiApp.instance.store
    val music = LumiApp.instance.music

    val audios by vm.audios.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val artists by vm.artists.collectAsStateWithLifecycle()
    val canRead by vm.canReadAudio.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val favs by store.favAudio.collectAsStateWithLifecycle()
    val playlists by store.playlists.collectAsStateWithLifecycle()
    val player by music.state.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var addTo by remember { mutableStateOf<List<Long>?>(null) }
    var newPlaylist by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }

    BackHandler(detail != null) { detail = null }

    val currentId = player.mediaId?.toLongOrNull()

    fun actionsFor(song: AudioItem, extra: List<MenuAction> = emptyList()): List<MenuAction> =
        listOf(
            MenuAction("Phát tiếp theo") { music.playNext(song) },
            MenuAction("Thêm vào hàng đợi") { music.addToQueue(song) },
            MenuAction("Thêm vào playlist") { addTo = listOf(song.id) },
            MenuAction(if (song.id in favs) "Bỏ yêu thích" else "Yêu thích") { store.toggleFavAudio(song.id) }
        ) + extra

    @Composable
    fun SongList(list: List<AudioItem>, extra: (AudioItem) -> List<MenuAction> = { emptyList() }) {
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { music.playAudios(list, 0) },
                        enabled = list.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Phát tất cả")
                    }
                    FilledTonalButton(
                        onClick = { music.playShuffled(list) },
                        enabled = list.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Shuffle, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Ngẫu nhiên")
                    }
                }
            }
            items(list, key = { it.id }) { s ->
                SongRow(
                    song = s,
                    current = s.id == currentId,
                    playing = player.isPlaying,
                    favorite = s.id in favs,
                    onClick = { music.playAudios(list, list.indexOf(s)) },
                    actions = actionsFor(s, extra(s))
                )
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        val d = detail
        if (d != null) {
            // ---------- Màn hình chi tiết ----------
            val title: String
            val subtitle: String
            val list: List<AudioItem>
            val removeFrom: String?
            when (d) {
                is Detail.Album -> {
                    val a = albums.firstOrNull { it.id == d.id }
                    title = a?.name ?: "Album"
                    subtitle = a?.artist.orEmpty()
                    list = a?.songs.orEmpty()
                    removeFrom = null
                }
                is Detail.Artist -> {
                    title = d.name
                    subtitle = ""
                    list = artists.firstOrNull { it.name == d.name }?.songs.orEmpty()
                    removeFrom = null
                }
                is Detail.PlaylistD -> {
                    val p = playlists.firstOrNull { it.id == d.id }
                    val byId = audios.associateBy { it.id }
                    title = p?.name ?: "Playlist"
                    subtitle = ""
                    list = p?.audioIds?.mapNotNull { byId[it] }.orEmpty()
                    removeFrom = p?.id
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { detail = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Quay lại")
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    val sub = listOf(subtitle, "${list.size} bài").filter { it.isNotBlank() }.joinToString(" · ")
                    Text(
                        sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (d is Detail.PlaylistD) {
                    ItemMenu(
                        listOf(
                            MenuAction("Đổi tên") { renaming = d.id },
                            MenuAction("Xóa playlist") {
                                store.deletePlaylist(d.id)
                                detail = null
                            }
                        )
                    )
                }
            }
            if (list.isEmpty()) {
                EmptyState(Icons.Rounded.MusicNote, "Trống", "Chưa có bài hát nào ở đây.")
            } else {
                SongList(list) { s ->
                    if (removeFrom != null) {
                        listOf(MenuAction("Xóa khỏi playlist") { store.removeFromPlaylist(removeFrom, s.id) })
                    } else emptyList()
                }
            }
        } else {
            // ---------- Màn hình chính của tab Nhạc ----------
            Text(
                "Nhạc",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Tìm bài hát, nghệ sĩ, album") },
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
            val tabs = listOf("Bài hát", "Album", "Nghệ sĩ", "Playlist", "Yêu thích")
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                tabs.forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                }
            }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())

            val q = query.trim()
            val matches: (AudioItem) -> Boolean = { s ->
                q.isEmpty() || s.title.contains(q, true) || s.artist.contains(q, true) || s.album.contains(q, true)
            }

            if (!canRead) {
                PermissionCard(
                    "Cho phép Lumi Player truy cập nhạc để hiển thị thư viện của bạn.",
                    requestPermission
                )
            } else when (tab) {
                0, 4 -> {
                    val base = if (tab == 4) audios.filter { it.id in favs } else audios
                    val list = remember(base, q) { base.filter(matches) }
                    if (list.isEmpty()) {
                        EmptyState(
                            Icons.Rounded.MusicNote,
                            if (q.isNotEmpty()) "Không tìm thấy" else if (tab == 4) "Chưa có bài yêu thích" else "Chưa có bài hát",
                            if (tab == 4) "Mở menu ba chấm của bài hát và chọn Yêu thích."
                            else "Nhạc trên máy (MP3, FLAC, AAC, OGG, WAV...) sẽ hiện ở đây."
                        )
                    } else SongList(list)
                }

                1 -> {
                    val list = albums.filter {
                        q.isEmpty() || it.name.contains(q, true) || it.artist.contains(q, true)
                    }
                    if (list.isEmpty()) EmptyState(Icons.Rounded.MusicNote, "Không có album", "")
                    else LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(list, key = { it.id }) { a ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { detail = Detail.Album(a.id) }
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AlbumArt(a.artUri, Modifier.size(60.dp), corner = 12)
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(a.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                                    Text(
                                        "${a.artist} · ${a.songs.size} bài",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val list = artists.filter { q.isEmpty() || it.name.contains(q, true) }
                    if (list.isEmpty()) EmptyState(Icons.Rounded.Person, "Không có nghệ sĩ", "")
                    else LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(list, key = { it.name }) { a ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { detail = Detail.Artist(a.name) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AlbumArt(a.songs.first().artUri, Modifier.size(52.dp), corner = 26)
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(a.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                                    Text(
                                        "${a.songs.size} bài",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        item {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { newPlaylist = true }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Add, null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    "Tạo playlist mới",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                        items(playlists.filter { q.isEmpty() || it.name.contains(q, true) }, key = { it.id }) { p ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { detail = Detail.PlaylistD(p.id) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.PlaylistPlay, null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(p.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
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
            }
        }
    }

    addTo?.let { ids -> AddToPlaylistDialog(ids) { addTo = null } }

    if (newPlaylist) {
        TextInputDialog(
            title = "Playlist mới",
            label = "Tên playlist",
            initial = "",
            confirmText = "Tạo",
            onConfirm = {
                store.createPlaylist(it)
                newPlaylist = false
            },
            onDismiss = { newPlaylist = false }
        )
    }
    renaming?.let { id ->
        TextInputDialog(
            title = "Đổi tên playlist",
            label = "Tên playlist",
            initial = playlists.firstOrNull { it.id == id }?.name.orEmpty(),
            confirmText = "Lưu",
            onConfirm = {
                store.renamePlaylist(id, it)
                renaming = null
            },
            onDismiss = { renaming = null }
        )
    }
}
