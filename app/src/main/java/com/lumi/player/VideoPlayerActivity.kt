@file:OptIn(UnstableApi::class)

package com.lumi.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import com.lumi.player.data.VideoItem
import com.lumi.player.playback.AudioFx
import com.lumi.player.ui.VideoPlayerScreen
import com.lumi.player.ui.theme.LumiTheme
import com.lumi.player.util.displayName
import com.lumi.player.util.withoutExtension

/**
 * Màn hình phát video toàn màn hình: ExoPlayer (MP4, MKV, MOV, WebM, TS, FLV, 3GP, HLS, DASH...),
 * cử chỉ, phụ đề, nhiều luồng âm thanh, hình trong hình (PiP), nhớ vị trí xem.
 */
class VideoPlayerActivity : ComponentActivity() {

    private class PlayRequest(val uris: List<String>, val titles: List<String>, val index: Int)

    lateinit var player: ExoPlayer
        private set

    /** Equalizer gắn vào audio session của trình phát video, dùng chung cài đặt với nhạc. */
    val fx = AudioFx(LumiApp.instance.store)

    private val store get() = LumiApp.instance.store
    private val pipState = mutableStateOf(false)
    private val handler = Handler(Looper.getMainLooper())
    private var lastUri: String? = null
    private var audioDisabled = false
    val errorText = mutableStateOf<String?>(null)

    fun retryPlayback() {
        errorText.value = null
        player.prepare()
        player.play()
    }

    /** Đọc 48 byte đầu của tệp đang phát để biết tệp thật sự là định dạng gì. */
    private fun readHeader(): String {
        val uri = player.currentMediaItem?.localConfiguration?.uri ?: return "?"
        return try {
            contentResolver.openInputStream(uri)?.use { ins ->
                val buf = ByteArray(48)
                val n = ins.read(buf).coerceAtLeast(0)
                val txt = String(CharArray(n) { i ->
                    val b = buf[i].toInt() and 0xFF
                    if (b in 32..126) b.toChar() else '.'
                })
                val hex = (0 until minOf(n, 24)).joinToString(" ") { "%02X".format(buf[it]) }
                "$txt\n$hex"
            } ?: "không mở được"
        } catch (t: Throwable) {
            "lỗi đọc: ${t.javaClass.simpleName}"
        }
    }

    fun openWithOtherApp() {
        val uri = player.currentMediaItem?.localConfiguration?.uri ?: return
        try {
            val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(i, "Mở bằng"))
        } catch (_: Throwable) {
        }
    }

    private fun describeError(e: PlaybackException, fmt: androidx.media3.common.Format?): String {
        val reason = when (e.errorCode) {
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
                "Video vượt khả năng giải mã của điện thoại (độ phân giải, fps hoặc profile quá cao)."
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ->
                "Không khởi tạo được bộ giải mã (codec) của máy."
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                "Điện thoại không có bộ giải mã cho codec này."
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
                "Không nhận dạng được cấu trúc tệp."
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                "Tệp bị lỗi hoặc tải chưa xong (thiếu phần đầu/cuối tệp)."
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "Không tìm thấy tệp (đã bị xóa hoặc di chuyển)."
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "App không có quyền đọc tệp này."
            else -> "Không phát được video."
        }
        val sb = StringBuilder(reason)
        sb.append("\n\nMã lỗi: ").append(e.errorCodeName)
        if (fmt != null) {
            sb.append("\nCodec: ").append(fmt.sampleMimeType ?: "?")
            fmt.codecs?.let { sb.append(" (").append(it).append(")") }
            if (fmt.width > 0) sb.append("\nKích thước: ${fmt.width}x${fmt.height}")
        }
        if (e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED) {
            val h = readHeader()
            if (h.startsWith("\u0000") || h.contains("Mac OS X")) {
                sb.append("\n\nĐây là tệp rác do máy Mac tạo (tên bắt đầu bằng ._), không phải video. Hãy mở tệp cùng tên nhưng không có ._ ở đầu.")
            }
            sb.append("\n\nĐầu tệp: ").append(h)
        }
        var c: Throwable? = e.cause
        var depth = 0
        while (c != null && depth < 3) {
            sb.append("\n").append(c.javaClass.simpleName)
            c.message?.takeIf { it.isNotBlank() }?.let { sb.append(": ").append(it.take(400)) }
            c = c.cause; depth++
        }
        return sb.toString()
    }

    private val saveRunnable = object : Runnable {
        override fun run() {
            saveProgress()
            handler.postDelayed(this, 3_000)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // Hết video và tự chuyển bài: coi như đã xem xong, xóa vị trí xem dở
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                lastUri?.let { store.clearProgress(it) }
            }
            lastUri = mediaItem?.mediaId
            lastUri?.let { store.addRecentVideo(it) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) errorText.value = null
            if (playbackState == Player.STATE_ENDED) lastUri?.let { store.clearProgress(it) }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            fx.attach(audioSessionId)
        }

        override fun onPlayerError(error: PlaybackException) {
            val ex = error as? ExoPlaybackException
            val fmt = if (ex != null && ex.type == ExoPlaybackException.TYPE_RENDERER) ex.rendererFormat else null
            // Lỗi do codec âm thanh (AC3/DTS/EAC3...): bỏ tiếng và vẫn phát hình
            if (fmt != null && MimeTypes.isAudio(fmt.sampleMimeType) && !audioDisabled) {
                audioDisabled = true
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
                player.prepare()
                player.play()
                android.widget.Toast.makeText(
                    this@VideoPlayerActivity,
                    "Máy không giải mã được âm thanh (${fmt.sampleMimeType}), đang phát không tiếng",
                    android.widget.Toast.LENGTH_LONG
                ).show()
                return
            }
            errorText.value = describeError(error, fmt)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (pipState.value || videoSize.width <= 0 || videoSize.height <= 0) return
            requestedOrientation = if (videoSize.width >= videoSize.height)
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= 28) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }
        hideSystemBars()
        // Bật chế độ màu HDR/gam màu rộng (nếu màn hình hỗ trợ) để video HDR 4K hiển thị đúng màu
        if (Build.VERSION.SDK_INT >= 26) runCatching { window.colorMode = ActivityInfo.COLOR_MODE_HDR }

        // Đang nghe nhạc thì tạm dừng để xem video
        LumiApp.instance.music.pause()

        player = buildPlayer()
        fx.attach(player.audioSessionId)
        loadRequest(parseIntent(intent))

        setContent {
            val settings by store.settings.collectAsStateWithLifecycle()
            LumiTheme(settings.themeMode, settings.dynamicColor) {
                VideoPlayerScreen(
                    player = player,
                    activity = this@VideoPlayerActivity,
                    inPip = pipState.value,
                    errorText = errorText.value,
                    onRetry = { retryPlayback() },
                    onDismissError = { errorText.value = null }
                )
            }
        }
    }

    private fun buildPlayer(): ExoPlayer {
        val renderers = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
        return ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this, AviAwareExtractorsFactory()))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
            .also { p ->
                // Cho phép chọn 4K khi phát trực tuyến: mặc định ExoPlayer chặn ở độ phân giải của màn hình
                p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                    .setViewportSize(Int.MAX_VALUE, Int.MAX_VALUE, /* viewportOrientationMayChange= */ true)
                    .build()
                p.addListener(playerListener)
            }
    }

    private fun parseIntent(i: Intent?): PlayRequest? {
        if (i == null) return null
        val uris = i.getStringArrayListExtra(EXTRA_URIS)
        if (!uris.isNullOrEmpty()) {
            val titles = i.getStringArrayListExtra(EXTRA_TITLES) ?: arrayListOf()
            return PlayRequest(uris, titles, i.getIntExtra(EXTRA_INDEX, 0).coerceIn(0, uris.lastIndex))
        }
        val data = i.data ?: return null
        val title = displayName(this, data).withoutExtension()
        return PlayRequest(listOf(data.toString()), listOf(title), 0)
    }

    private fun loadRequest(req: PlayRequest?) {
        if (req == null) {
            finish()
            return
        }
        saveProgress()
        val items = req.uris.mapIndexed { i, u ->
            MediaItem.Builder()
                .setMediaId(u)
                .setUri(u)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(req.titles.getOrNull(i) ?: "").build())
                .build()
        }
        var startPos = C.TIME_UNSET
        if (store.settings.value.resumeVideo) {
            val p = store.progress.value[req.uris[req.index]]
            if (p != null && p.positionMs > 5_000 &&
                (p.durationMs <= 0 || p.positionMs < p.durationMs - 5_000)
            ) startPos = p.positionMs
        }
        lastUri = req.uris[req.index]
        store.addRecentVideo(req.uris[req.index])
        player.setMediaItems(items, req.index, startPos)
        player.prepare()
        player.playWhenReady = true
    }

    private fun saveProgress() {
        if (!::player.isInitialized) return
        val uri = player.currentMediaItem?.mediaId ?: return
        val dur = player.duration
        if (dur == C.TIME_UNSET || dur <= 0) return
        val pos = player.currentPosition
        if (pos >= dur - 3_000) store.clearProgress(uri)
        else if (pos > 2_000) store.saveProgress(uri, pos, dur)
    }

    // ---------- Tiện ích cho giao diện Compose ----------
    fun setBrightness(value: Float) {
        val lp = window.attributes
        lp.screenBrightness = value
        window.attributes = lp
    }

    fun currentBrightness(): Float {
        val b = window.attributes.screenBrightness
        if (b >= 0f) return b
        return runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.5f)
    }

    fun toggleOrientation() {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    fun enterPip() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val vs = player.videoSize
        val ratio = if (vs.width > 0 && vs.height > 0) {
            val r = vs.width.toFloat() / vs.height
            when {
                r > 2.39f -> Rational(239, 100)
                r < 0.42f -> Rational(42, 100)
                else -> Rational(vs.width, vs.height)
            }
        } else Rational(16, 9)
        runCatching {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(ratio).build())
        }
    }

    /** Nạp phụ đề ngoài (.srt, .vtt, .ass/.ssa, .ttml) cho video đang phát. */
    fun addExternalSubtitle(uri: Uri) {
        val name = displayName(this, uri)
        val mime = when {
            name.endsWith(".vtt", true) -> MimeTypes.TEXT_VTT
            name.endsWith(".ass", true) || name.endsWith(".ssa", true) -> MimeTypes.TEXT_SSA
            name.endsWith(".ttml", true) || name.endsWith(".xml", true) ||
                name.endsWith(".dfxp", true) -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        val idx = player.currentMediaItemIndex
        val current = player.currentMediaItem ?: return
        val sub = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mime)
            .setLabel(name.withoutExtension())
            .setLanguage("und")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val updated = current.buildUpon().setSubtitleConfigurations(listOf(sub)).build()
        val pos = player.currentPosition
        val items = (0 until player.mediaItemCount).map { if (it == idx) updated else player.getMediaItemAt(it) }
        player.setMediaItems(items, idx, pos)
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        player.prepare()
        player.play()
    }

    private fun hideSystemBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    // ---------- Vòng đời ----------
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        loadRequest(parseIntent(intent))
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        handler.removeCallbacks(saveRunnable)
        handler.postDelayed(saveRunnable, 3_000)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(saveRunnable)
        saveProgress()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (store.settings.value.autoPip && player.isPlaying) enterPip()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipState.value = isInPictureInPictureMode
        if (!isInPictureInPictureMode) hideSystemBars()
    }

    override fun onStop() {
        super.onStop()
        saveProgress()
        player.pause()
        // Người dùng đóng cửa sổ PiP: thoát hẳn
        if (isInPictureInPictureMode) finishAndRemoveTask()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onDestroy() {
        handler.removeCallbacks(saveRunnable)
        saveProgress()
        player.removeListener(playerListener)
        fx.release()
        player.release()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URIS = "lumi.uris"
        const val EXTRA_TITLES = "lumi.titles"
        const val EXTRA_INDEX = "lumi.index"

        /** Mở danh sách video; chỉ gửi tối đa 500 mục quanh vị trí chọn để tránh Intent quá lớn. */
        fun start(ctx: Context, items: List<VideoItem>, index: Int) {
            if (items.isEmpty()) return
            val from = (index - 250).coerceAtLeast(0)
            val window = items.subList(from, minOf(items.size, from + 500))
            startUris(ctx, window.map { it.uri.toString() }, window.map { it.title }, index - from)
        }

        fun startUris(ctx: Context, uris: List<String>, titles: List<String>, index: Int) {
            val i = Intent(ctx, VideoPlayerActivity::class.java)
                .putStringArrayListExtra(EXTRA_URIS, ArrayList(uris))
                .putStringArrayListExtra(EXTRA_TITLES, ArrayList(titles))
                .putExtra(EXTRA_INDEX, index)
            if (ctx !is android.app.Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
        }
    }
}

/**
 * Bộ đọc container mặc định của Media3 (MP4, MOV, MKV, WebM, TS, FLV...) cộng thêm AVI.
 * AVI được thử sau cùng nên không ảnh hưởng tốc độ mở các định dạng khác.
 * AviExtractor được tạo bằng reflection vì hàm khởi tạo của nó thay đổi giữa các bản Media3;
 * nếu không tạo được thì app vẫn chạy bình thường, chỉ không phát được AVI.
 */
@UnstableApi
private class AviAwareExtractorsFactory : ExtractorsFactory {
    private val base = DefaultExtractorsFactory()

    private fun avi(): Array<Extractor> {
        val extractor = runCatching {
            val cls = Class.forName("androidx.media3.extractor.avi.AviExtractor")
            val ctor = runCatching { cls.getConstructor() }.getOrNull()
            if (ctor != null) ctor.newInstance()
            else cls.getConstructor(Int::class.javaPrimitiveType).newInstance(0)
        }.getOrNull() as? Extractor
        return if (extractor != null) arrayOf(extractor) else emptyArray()
    }

    override fun createExtractors(): Array<Extractor> = base.createExtractors() + avi()

    override fun createExtractors(
        uri: Uri,
        responseHeaders: Map<String, List<String>>
    ): Array<Extractor> = base.createExtractors(uri, responseHeaders) + avi()
}
