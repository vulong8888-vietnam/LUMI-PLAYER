@file:OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)

package com.lumi.player.ui

import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.lumi.player.VideoPlayerActivity
import com.lumi.player.data.cleanTitleForSearch
import com.lumi.player.util.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private data class Indicator(val icon: ImageVector, val text: String, val fraction: Float?)

@Composable
fun VideoPlayerScreen(
    player: ExoPlayer,
    activity: VideoPlayerActivity,
    inPip: Boolean
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var isBuffering by remember { mutableStateOf(player.playbackState == Player.STATE_BUFFERING) }
    var title by remember { mutableStateOf(player.mediaMetadata.title?.toString().orEmpty()) }
    var position by remember { mutableLongStateOf(player.currentPosition) }
    var duration by remember { mutableLongStateOf(player.duration.coerceAtLeast(0L)) }
    var tracks by remember { mutableStateOf(player.currentTracks) }
    var repeatOne by remember { mutableStateOf(player.repeatMode == Player.REPEAT_MODE_ONE) }
    var hasNext by remember { mutableStateOf(player.hasNextMediaItem()) }
    var hasPrev by remember { mutableStateOf(player.hasPreviousMediaItem()) }
    var speed by remember { mutableFloatStateOf(1f) }
    var resizeMode by rememberSaveable { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var locked by remember { mutableStateOf(false) }
    var unlockVisible by remember { mutableStateOf(false) }
    var boosting by remember { mutableStateOf(false) }
    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var indicator by remember { mutableStateOf<Indicator?>(null) }
    var showSpeed by remember { mutableStateOf(false) }
    var showTracks by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showSubSearch by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(0f) }

    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var brightness by remember { mutableFloatStateOf(activity.currentBrightness()) }

    val subtitleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) activity.addExternalSubtitle(uri) }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                isPlaying = p.isPlaying
                isBuffering = p.playbackState == Player.STATE_BUFFERING
                title = p.mediaMetadata.title?.toString().orEmpty()
                duration = p.duration.coerceAtLeast(0L)
                repeatOne = p.repeatMode == Player.REPEAT_MODE_ONE
                hasNext = p.hasNextMediaItem()
                hasPrev = p.hasPreviousMediaItem()
            }

            override fun onTracksChanged(t: Tracks) {
                tracks = t
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }

    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition
            delay(250)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, interaction) {
        if (controlsVisible && isPlaying) {
            delay(3500)
            controlsVisible = false
        }
    }

    LaunchedEffect(indicator) {
        if (indicator != null) {
            delay(900)
            indicator = null
        }
    }

    LaunchedEffect(unlockVisible, interaction) {
        if (unlockVisible) {
            delay(2500)
            unlockVisible = false
        }
    }

    fun seekBy(deltaMs: Long) {
        val dur = player.duration
        val upper = if (dur > 0) dur else Long.MAX_VALUE
        player.seekTo((player.currentPosition + deltaMs).coerceIn(0L, upper))
        indicator = Indicator(
            if (deltaMs > 0) Icons.Rounded.Forward10 else Icons.Rounded.Replay10,
            (if (deltaMs > 0) "+" else "-") + (abs(deltaMs) / 1000) + " giây",
            null
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                PlayerView(c).also { pv ->
                    pv.useController = false
                    pv.player = player
                    pv.setShutterBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            update = { pv -> pv.resizeMode = resizeMode }
        )

        // Lớp cử chỉ: chạm, chạm đúp, giữ để tua nhanh 2x, vuốt để chỉnh sáng/âm lượng/tua
        if (!inPip) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(locked) {
                        detectTapGestures(
                            onTap = {
                                if (locked) unlockVisible = !unlockVisible
                                else controlsVisible = !controlsVisible
                            },
                            onDoubleTap = { off ->
                                if (!locked) {
                                    if (off.x < size.width / 2f) seekBy(-10_000) else seekBy(10_000)
                                }
                            },
                            onPress = {
                                if (!locked) {
                                    val job = scope.launch {
                                        delay(500)
                                        boosting = true
                                        player.setPlaybackSpeed(2f)
                                    }
                                    tryAwaitRelease()
                                    job.cancel()
                                    if (boosting) {
                                        boosting = false
                                        player.setPlaybackSpeed(speed)
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(locked) {
                        if (locked) return@pointerInput
                        var mode = 0 // 1 tua, 2 độ sáng, 3 âm lượng
                        var totalX = 0f
                        var totalY = 0f
                        var startPos = 0L
                        detectDragGestures(
                            onDragStart = {
                                mode = 0
                                totalX = 0f
                                totalY = 0f
                                startPos = player.currentPosition
                            },
                            onDragEnd = {
                                if (mode == 1) seekPreview?.let { player.seekTo(it) }
                                seekPreview = null
                                mode = 0
                            },
                            onDragCancel = {
                                seekPreview = null
                                mode = 0
                            },
                            onDrag = { change, drag ->
                                totalX += drag.x
                                totalY += drag.y
                                if (mode == 0 && (abs(totalX) > 30f || abs(totalY) > 30f)) {
                                    mode = when {
                                        abs(totalX) > abs(totalY) -> 1
                                        change.position.x < size.width / 2f -> 2
                                        else -> 3
                                    }
                                }
                                when (mode) {
                                    1 -> {
                                        val dur = player.duration.coerceAtLeast(0L)
                                        val delta = (totalX / size.width * 120_000f).toLong()
                                        seekPreview = (startPos + delta).coerceIn(0L, dur)
                                    }
                                    2 -> {
                                        brightness = (brightness - drag.y / size.height * 1.3f).coerceIn(0.02f, 1f)
                                        activity.setBrightness(brightness)
                                        indicator = Indicator(
                                            Icons.Rounded.BrightnessMedium,
                                            "${(brightness * 100).roundToInt()}%",
                                            brightness
                                        )
                                    }
                                    3 -> {
                                        volume = (volume - drag.y / size.height * 1.3f * maxVol)
                                            .coerceIn(0f, maxVol.toFloat())
                                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume.roundToInt(), 0)
                                        indicator = Indicator(
                                            Icons.AutoMirrored.Rounded.VolumeUp,
                                            "${(volume / maxVol * 100).roundToInt()}%",
                                            volume / maxVol
                                        )
                                    }
                                }
                                if (mode != 0) change.consume()
                            }
                        )
                    }
            )
        }

        // Vòng xoay đang tải
        if (isBuffering && !inPip && !controlsVisible) {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }

        // Chỉ báo sáng / âm lượng / tua
        indicator?.let { ind ->
            if (!inPip) CenterBadge(ind.icon, ind.text, ind.fraction)
        }
        seekPreview?.let { target ->
            if (!inPip) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC000000)
                ) {
                    Text(
                        "${formatDuration(target)} / ${formatDuration(duration)}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
            }
        }
        if (boosting && !inPip) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp),
                shape = CircleShape,
                color = Color(0xCC000000)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("2x", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Khóa màn hình điều khiển
        if (locked && unlockVisible && !inPip) {
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp),
                shape = CircleShape,
                color = Color(0x99000000)
            ) {
                IconButton(onClick = {
                    locked = false
                    controlsVisible = true
                    unlockVisible = false
                }) {
                    Icon(Icons.Rounded.LockOpen, "Mở khóa", tint = Color.White)
                }
            }
        }

        // Bảng điều khiển
        AnimatedVisibility(
            visible = controlsVisible && !locked && !inPip,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xB3000000), Color.Transparent, Color.Transparent, Color(0xCC000000))
                        )
                    )
            ) {
                // Thanh trên
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { activity.finish() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Quay lại", tint = Color.White)
                    }
                    Text(
                        title,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showTracks = true; interaction++ }) {
                        Icon(Icons.Rounded.Subtitles, "Âm thanh và phụ đề", tint = Color.White)
                    }
                    IconButton(onClick = { activity.enterPip() }) {
                        Icon(Icons.Rounded.PictureInPictureAlt, "Hình trong hình", tint = Color.White)
                    }
                }

                // Giữa
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControlIcon(Icons.Rounded.Replay10, true) { seekBy(-10_000); interaction++ }
                    ControlIcon(Icons.Rounded.SkipPrevious, hasPrev) {
                        player.seekToPreviousMediaItem(); interaction++
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0x33FFFFFF),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (player.isPlaying) player.pause() else {
                                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                                    player.play()
                                }
                                interaction++
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isBuffering) {
                                CircularProgressIndicator(Modifier.size(34.dp), color = Color.White)
                            } else {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    if (isPlaying) "Tạm dừng" else "Phát",
                                    tint = Color.White,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                    }
                    ControlIcon(Icons.Rounded.SkipNext, hasNext) {
                        player.seekToNextMediaItem(); interaction++
                    }
                    ControlIcon(Icons.Rounded.Forward10, true) { seekBy(10_000); interaction++ }
                }

                // Thanh dưới
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            formatDuration(if (dragging) dragPos.toLong() else position),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = if (dragging) dragPos else position.toFloat().coerceAtMost(maxOf(duration, 1L).toFloat()),
                            onValueChange = {
                                dragging = true
                                dragPos = it
                                interaction++
                            },
                            onValueChangeFinished = {
                                player.seekTo(dragPos.toLong())
                                dragging = false
                            },
                            valueRange = 0f..maxOf(duration, 1L).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color(0x55FFFFFF)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        )
                        Text(
                            formatDuration(duration),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillButton(Icons.Rounded.Lock, "Khóa") {
                            locked = true
                            controlsVisible = false
                            unlockVisible = true
                        }
                        PillButton(Icons.Rounded.Speed, speedLabel(speed)) {
                            showSpeed = true
                            interaction++
                        }
                        PillButton(
                            Icons.Rounded.AspectRatio,
                            when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Cắt đầy"
                                AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Kéo giãn"
                                else -> "Vừa khung"
                            }
                        ) {
                            resizeMode = when (resizeMode) {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                            interaction++
                        }
                        PillButton(Icons.Rounded.Equalizer, "Equalizer") {
                            showEq = true
                            interaction++
                        }
                        PillButton(Icons.Rounded.ScreenRotation, "Xoay") {
                            activity.toggleOrientation()
                            interaction++
                        }
                        PillButton(
                            if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            if (repeatOne) "Lặp 1 video" else "Không lặp"
                        ) {
                            player.repeatMode =
                                if (repeatOne) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
                            interaction++
                        }
                    }
                }
            }
        }
    }

    if (showSpeed) {
        SpeedDialog(
            current = speed,
            onSelect = {
                speed = it
                player.setPlaybackSpeed(it)
                showSpeed = false
            },
            onDismiss = { showSpeed = false }
        )
    }

    if (showTracks) {
        TracksDialog(
            player = player,
            tracks = tracks,
            onAddSubtitle = { subtitleLauncher.launch(arrayOf("*/*")) },
            onSearchOnline = {
                showTracks = false
                showSubSearch = true
            },
            onDismiss = { showTracks = false }
        )
    }

    if (showEq) EqualizerSheet(activity.fx) { showEq = false }

    if (showSubSearch) {
        SubtitleSearchDialog(
            initialQuery = cleanTitleForSearch(title),
            onPicked = { uri ->
                showSubSearch = false
                activity.addExternalSubtitle(uri)
            },
            onDismiss = { showSubSearch = false }
        )
    }
}

private fun speedLabel(v: Float): String =
    if (v == v.toInt().toFloat()) "${v.toInt()}x" else "${v}x"

@Composable
private fun ControlIcon(icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(52.dp)) {
        Icon(
            icon, null,
            tint = if (enabled) Color.White else Color(0x55FFFFFF),
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
private fun PillButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0x33FFFFFF),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.CenterBadge(
    icon: ImageVector,
    text: String,
    fraction: Float?
) {
    Surface(
        modifier = Modifier.align(Alignment.Center),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xCC000000)
    ) {
        Column(
            Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(6.dp))
            Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
            if (fraction != null) {
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .width(110.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0x44FFFFFF))
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction.coerceIn(0f, 1f))
                            .background(Color.White)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedDialog(current: Float, onSelect: (Float) -> Unit, onDismiss: () -> Unit) {
    val options = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
        title = { Text("Tốc độ phát") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { v ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(v) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = v == current, onClick = { onSelect(v) })
                        Text(if (v == 1f) "Bình thường (1x)" else speedLabel(v))
                    }
                }
            }
        }
    )
}

@Composable
private fun TracksDialog(
    player: ExoPlayer,
    tracks: Tracks,
    onAddSubtitle: () -> Unit,
    onSearchOnline: () -> Unit,
    onDismiss: () -> Unit
) {
    val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
    val textOff = textGroups.none { it.isSelected }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Xong") } },
        title = { Text("Âm thanh và phụ đề") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SectionLabel("Âm thanh")
                var anyAudio = false
                audioGroups.forEach { g ->
                    for (i in 0 until g.length) {
                        if (!g.isTrackSupported(i)) continue
                        anyAudio = true
                        TrackRow(trackLabel(g.getTrackFormat(i), i, true), g.isTrackSelected(i)) {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                .build()
                        }
                    }
                }
                if (!anyAudio) Text("Không có luồng âm thanh", style = MaterialTheme.typography.bodyMedium)

                SectionLabel("Phụ đề")
                TrackRow("Tắt phụ đề", textOff) {
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                }
                textGroups.forEach { g ->
                    for (i in 0 until g.length) {
                        if (!g.isTrackSupported(i)) continue
                        TrackRow(trackLabel(g.getTrackFormat(i), i, false), !textOff && g.isTrackSelected(i)) {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                .build()
                        }
                    }
                }
                TextButton(onClick = onSearchOnline) { Text("Tìm và tải phụ đề tự động") }
                TextButton(onClick = onAddSubtitle) { Text("Thêm phụ đề từ tệp (.srt, .vtt, .ass)") }
            }
        }
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun TrackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
    }
}

private fun trackLabel(f: Format, index: Int, isAudio: Boolean): String {
    val lang = f.language
        ?.takeIf { it.isNotBlank() && it != "und" }
        ?.let { Locale(it).displayLanguage }
        ?.takeIf { it.isNotBlank() }
    val channels = if (isAudio) f.channelCount.takeIf { it > 0 }?.let { "${it}ch" } else null
    val codec = if (isAudio) f.sampleMimeType?.substringAfter('/')?.uppercase() else null
    val parts = listOfNotNull(f.label, lang, channels, codec).distinct()
    return if (parts.isEmpty()) "Luồng ${index + 1}" else parts.joinToString(" · ")
}
