package com.lumi.player

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.player.data.AlbumItem
import com.lumi.player.data.ArtistItem
import com.lumi.player.data.AudioItem
import com.lumi.player.data.VideoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MediaViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = LumiApp.instance.repo
    private val store = LumiApp.instance.store

    private val _videos = MutableStateFlow<List<VideoItem>>(emptyList())
    val videos: StateFlow<List<VideoItem>> = _videos.asStateFlow()

    private val _audios = MutableStateFlow<List<AudioItem>>(emptyList())
    val audios: StateFlow<List<AudioItem>> = _audios.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _canReadVideo = MutableStateFlow(checkPermission(videoPermission()))
    val canReadVideo: StateFlow<Boolean> = _canReadVideo.asStateFlow()

    private val _canReadAudio = MutableStateFlow(checkPermission(audioPermission()))
    val canReadAudio: StateFlow<Boolean> = _canReadAudio.asStateFlow()

    val albums: StateFlow<List<AlbumItem>> = _audios
        .map { list ->
            list.groupBy { it.albumId }.map { (albumId, songs) ->
                val sorted = songs.sortedWith(compareBy({ it.track }, { it.title.lowercase() }))
                AlbumItem(albumId, sorted.first().album, sorted.first().artist, sorted)
            }.sortedBy { it.name.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val artists: StateFlow<List<ArtistItem>> = _audios
        .map { list ->
            list.groupBy { it.artist }
                .map { (name, songs) -> ArtistItem(name, songs) }
                .sortedBy { it.name.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val folders: StateFlow<List<Pair<String, List<VideoItem>>>> = _videos
        .map { list ->
            list.groupBy { it.folder }
                .map { (name, items) -> name to items }
                .sortedBy { it.first.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var refreshJob: Job? = null

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refresh(debounce = true)
        }
    }

    init {
        val cr = app.contentResolver
        cr.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        cr.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)

        // Quét lại khi người dùng đổi cài đặt "ẩn âm thanh ngắn"
        viewModelScope.launch {
            store.settings.map { it.hideShortAudio }.distinctUntilChanged().collect { refresh() }
        }
    }

    fun onPermissionResult() {
        _canReadVideo.value = checkPermission(videoPermission())
        _canReadAudio.value = checkPermission(audioPermission())
        refresh()
    }

    fun refresh(debounce: Boolean = false) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (debounce) delay(800)
            _canReadVideo.value = checkPermission(videoPermission())
            _canReadAudio.value = checkPermission(audioPermission())
            _loading.value = true
            if (_canReadVideo.value) _videos.value = repo.loadVideos() else _videos.value = emptyList()
            if (_canReadAudio.value) {
                val min = if (store.settings.value.hideShortAudio) 30_000L else 1_000L
                _audios.value = repo.loadAudios(min)
            } else _audios.value = emptyList()
            _loading.value = false
        }
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(observer)
        super.onCleared()
    }

    private fun checkPermission(p: String) =
        ContextCompat.checkSelfPermission(getApplication(), p) == PackageManager.PERMISSION_GRANTED

    private fun videoPermission() =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private fun audioPermission() =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    companion object {
        fun requiredPermissions(): Array<String> =
            if (Build.VERSION.SDK_INT >= 33) arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS
            ) else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}
