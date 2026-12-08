package com.lumi.player.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.lumi.player.data.AudioItem
import com.lumi.player.data.LibraryStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class QueueEntry(
    val mediaId: String,
    val title: String,
    val artist: String,
    val artworkUri: Uri?
)

data class PlayerUiState(
    val hasItem: Boolean = false,
    val mediaId: String? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUri: Uri? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val durationMs: Long = 0L,
    val queue: List<QueueEntry> = emptyList(),
    val currentIndex: Int = 0,
    /** Mốc thời gian (SystemClock.elapsedRealtime) hẹn giờ tắt nhạc; 0 = tắt. */
    val sleepEndsAt: Long = 0L
)

fun AudioItem.toMediaItem(): MediaItem =
    MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(artUri)
                .build()
        )
        .build()

/**
 * Cầu nối giữa giao diện và PlaybackService (qua MediaController).
 * Mọi hàm gọi trên luồng chính.
 */
class MusicController(
    private val app: Context,
    private val store: LibraryStore
) {
    private var controller: MediaController? = null
    private var future: ListenableFuture<MediaController>? = null
    private val pending = ArrayList<(MediaController) -> Unit>()
    private val handler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val sleepRunnable = Runnable {
        controller?.pause()
        _state.update { it.copy(sleepEndsAt = 0L) }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                player.currentMediaItem?.mediaId?.toLongOrNull()?.let { store.addRecentAudio(it) }
            }
            sync(player, rebuildQueue = events.contains(Player.EVENT_TIMELINE_CHANGED))
        }
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val f = MediaController.Builder(app, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull() ?: run { future = null; return@addListener }
            controller = c
            c.addListener(listener)
            sync(c, rebuildQueue = true)
            pending.toList().forEach { it(c) }
            pending.clear()
        }, ContextCompat.getMainExecutor(app))
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else {
            pending.add(block)
            connect()
        }
    }

    private fun sync(p: Player, rebuildQueue: Boolean) {
        val item = p.currentMediaItem
        val md = item?.mediaMetadata
        val queue = if (rebuildQueue || _state.value.queue.size != p.mediaItemCount) {
            (0 until p.mediaItemCount).map { i ->
                val m = p.getMediaItemAt(i)
                QueueEntry(
                    mediaId = m.mediaId,
                    title = m.mediaMetadata.title?.toString().orEmpty(),
                    artist = m.mediaMetadata.artist?.toString().orEmpty(),
                    artworkUri = m.mediaMetadata.artworkUri
                )
            }
        } else _state.value.queue

        _state.update {
            it.copy(
                hasItem = item != null,
                mediaId = item?.mediaId,
                title = md?.title?.toString().orEmpty(),
                artist = md?.artist?.toString().orEmpty(),
                album = md?.albumTitle?.toString().orEmpty(),
                artworkUri = md?.artworkUri,
                isPlaying = p.isPlaying,
                isBuffering = p.playbackState == Player.STATE_BUFFERING,
                shuffle = p.shuffleModeEnabled,
                repeatMode = p.repeatMode,
                durationMs = p.duration.takeIf { d -> d != C.TIME_UNSET } ?: 0L,
                queue = queue,
                currentIndex = p.currentMediaItemIndex
            )
        }
    }

    // ---------- Phát ----------
    fun playAudios(list: List<AudioItem>, startIndex: Int, shuffle: Boolean = false) {
        if (list.isEmpty()) return
        withController { c ->
            c.setMediaItems(list.map { it.toMediaItem() }, startIndex.coerceIn(0, list.lastIndex), C.TIME_UNSET)
            c.shuffleModeEnabled = shuffle
            c.prepare()
            c.play()
        }
    }

    fun playShuffled(list: List<AudioItem>) {
        if (list.isEmpty()) return
        playAudios(list, list.indices.random(), shuffle = true)
    }

    /** Phát các tệp âm thanh được chọn bằng trình chọn tệp / mở từ ứng dụng khác. */
    fun playUris(uris: List<Uri>, titles: List<String>) {
        if (uris.isEmpty()) return
        withController { c ->
            val items = uris.mapIndexed { i, u ->
                MediaItem.Builder()
                    .setMediaId(u.toString())
                    .setUri(u)
                    .setMediaMetadata(
                        MediaMetadata.Builder().setTitle(titles.getOrNull(i) ?: u.lastPathSegment).build()
                    )
                    .build()
            }
            c.setMediaItems(items, 0, C.TIME_UNSET)
            c.shuffleModeEnabled = false
            c.prepare()
            c.play()
        }
    }

    fun playNext(audio: AudioItem) = withController { c ->
        if (c.mediaItemCount == 0) {
            c.setMediaItem(audio.toMediaItem())
            c.prepare()
            c.play()
        } else {
            c.addMediaItem(c.currentMediaItemIndex + 1, audio.toMediaItem())
        }
    }

    fun addToQueue(audio: AudioItem) = withController { c ->
        if (c.mediaItemCount == 0) {
            c.setMediaItem(audio.toMediaItem())
            c.prepare()
            c.play()
        } else {
            c.addMediaItem(audio.toMediaItem())
        }
    }

    // ---------- Điều khiển ----------
    fun playPause() = withController { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun pause() {
        controller?.pause()
    }

    fun next() = withController { it.seekToNextMediaItem() }

    fun previous() = withController { c ->
        // Nhấn "trước" khi đã phát quá 3 giây thì quay về đầu bài (hành vi mặc định của Media3)
        c.seekToPrevious()
    }

    fun seekTo(positionMs: Long) = withController { it.seekTo(positionMs) }

    fun skipTo(index: Int) = withController { c ->
        c.seekTo(index, C.TIME_UNSET)
        c.play()
    }

    fun removeAt(index: Int) = withController { c ->
        if (index in 0 until c.mediaItemCount) c.removeMediaItem(index)
    }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withController { c ->
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    /** Dừng hẳn và xóa hàng đợi (nút đóng trên mini player). */
    fun stopAndClear() {
        controller?.run {
            stop()
            clearMediaItems()
        }
        cancelSleepTimer()
    }

    fun position(): Long = controller?.currentPosition ?: 0L

    // ---------- Hẹn giờ tắt ----------
    fun setSleepTimer(minutes: Int) {
        handler.removeCallbacks(sleepRunnable)
        if (minutes <= 0) {
            _state.update { it.copy(sleepEndsAt = 0L) }
            return
        }
        val ms = minutes * 60_000L
        handler.postDelayed(sleepRunnable, ms)
        _state.update { it.copy(sleepEndsAt = SystemClock.elapsedRealtime() + ms) }
    }

    fun cancelSleepTimer() = setSleepTimer(0)
}
