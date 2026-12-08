package com.lumi.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.lumi.player.data.LibraryStore
import com.lumi.player.data.MediaRepository
import com.lumi.player.playback.AudioFx
import com.lumi.player.playback.MusicController
import com.lumi.player.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class LumiApp : Application(), ImageLoaderFactory {

    lateinit var store: LibraryStore
        private set
    lateinit var repo: MediaRepository
        private set
    lateinit var music: MusicController
        private set
    lateinit var musicFx: AudioFx
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = LibraryStore(this)
        repo = MediaRepository(this)
        music = MusicController(this, store)
        musicFx = AudioFx(store)

        // Giữ widget màn hình chính khớp với bài đang phát
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            music.state
                .distinctUntilChanged { a, b ->
                    a.hasItem == b.hasItem && a.title == b.title && a.artist == b.artist &&
                        a.isPlaying == b.isPlaying && a.artworkUri == b.artworkUri
                }
                .collect { WidgetUpdater.update(this@LumiApp, it) }
        }
    }

    /** Coil dùng chung: giải mã khung hình video để làm ảnh thu nhỏ. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()

    companion object {
        lateinit var instance: LumiApp
            private set
    }
}
