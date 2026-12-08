package com.lumi.player.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.LumiApp
import com.lumi.player.MediaViewModel
import com.lumi.player.VideoPlayerActivity
import com.lumi.player.util.displayName
import com.lumi.player.util.withoutExtension

@Composable
fun HomeScreen(vm: MediaViewModel, onOpenVideoTab: () -> Unit) {
    val ctx = LocalContext.current
    val store = LumiApp.instance.store
    val music = LumiApp.instance.music

    val videos by vm.videos.collectAsStateWithLifecycle()
    val audios by vm.audios.collectAsStateWithLifecycle()
    val progress by store.progress.collectAsStateWithLifecycle()
    val recentVideoUris by store.recentVideos.collectAsStateWithLifecycle()
    val recentAudioIds by store.recentAudio.collectAsStateWithLifecycle()

    var showUrl by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            VideoPlayerActivity.startUris(
                ctx,
                uris.map { it.toString() },
                uris.map { displayName(ctx, it).withoutExtension() },
                0
            )
        }
    }

    val byUri = remember(videos) { videos.associateBy { it.uri.toString() } }
    val continueList = remember(videos, progress, recentVideoUris) {
        recentVideoUris.mapNotNull { u ->
            val v = byUri[u] ?: return@mapNotNull null
            val p = progress[u] ?: return@mapNotNull null
            if (p.fraction in 0.02f..0.97f) v else null
        }.take(12)
    }
    val recentVideoList = remember(videos, recentVideoUris) {
        recentVideoUris.mapNotNull { byUri[it] }.take(12)
    }
    val audioById = remember(audios) { audios.associateBy { it.id } }
    val recentAudioList = remember(audios, recentAudioIds) {
        recentAudioIds.mapNotNull { audioById[it] }.take(12)
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    "Lumi Player",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Xem video và nghe nhạc trong một ứng dụng",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickAction(
                    Icons.Rounded.FolderOpen, "Mở tệp video",
                    Modifier.weight(1f)
                ) { picker.launch(arrayOf("video/*", "application/x-matroska", "video/x-msvideo")) }
                QuickAction(
                    Icons.Rounded.Link, "Phát từ link",
                    Modifier.weight(1f)
                ) { showUrl = true }
                QuickAction(
                    Icons.Rounded.Shuffle, "Nhạc ngẫu nhiên",
                    Modifier.weight(1f)
                ) { music.playShuffled(audios) }
            }
        }

        if (continueList.isNotEmpty()) {
            item { SectionTitle("Xem tiếp", Modifier.padding(top = 12.dp)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(continueList, key = { it.id }) { v ->
                        Column(
                            Modifier
                                .width(190.dp)
                                .clickable {
                                    VideoPlayerActivity.start(ctx, continueList, continueList.indexOf(v))
                                }
                        ) {
                            VideoThumb(v, Modifier.size(width = 190.dp, height = 107.dp), progress[v.uri.toString()])
                            Spacer(Modifier.height(6.dp))
                            Text(
                                v.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        if (recentVideoList.isNotEmpty()) {
            item {
                SectionTitle("Video gần đây", Modifier.padding(top = 12.dp))
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recentVideoList, key = { it.id }) { v ->
                        Column(
                            Modifier
                                .width(150.dp)
                                .clickable {
                                    VideoPlayerActivity.start(ctx, recentVideoList, recentVideoList.indexOf(v))
                                }
                        ) {
                            VideoThumb(v, Modifier.size(width = 150.dp, height = 84.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                v.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        if (recentAudioList.isNotEmpty()) {
            item { SectionTitle("Nhạc nghe gần đây", Modifier.padding(top = 12.dp)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recentAudioList, key = { it.id }) { a ->
                        Column(
                            Modifier
                                .width(120.dp)
                                .clickable { music.playAudios(recentAudioList, recentAudioList.indexOf(a)) }
                        ) {
                            AlbumArt(a.artUri, Modifier.size(120.dp), corner = 16)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                a.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                a.artist,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (continueList.isEmpty() && recentVideoList.isEmpty() && recentAudioList.isEmpty()) {
            item {
                EmptyState(
                    Icons.Rounded.VideoLibrary,
                    "Chưa có gì ở đây",
                    "Video bạn xem và bài hát bạn nghe sẽ xuất hiện ở trang chủ để mở lại nhanh."
                )
            }
        }

        item {
            Text(
                "${videos.size} video · ${audios.size} bài hát trên máy",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .clickable(onClick = onOpenVideoTab)
            )
        }
    }

    if (showUrl) {
        UrlDialog(
            onPlay = { url ->
                showUrl = false
                val title = url.substringBefore('?').substringAfterLast('/').ifBlank { "Video trực tuyến" }
                VideoPlayerActivity.startUris(ctx, listOf(url), listOf(title.withoutExtension()), 0)
            },
            onDismiss = { showUrl = false }
        )
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
