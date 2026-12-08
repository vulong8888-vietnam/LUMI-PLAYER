package com.lumi.player.data

import android.content.ContentUris
import android.net.Uri

private val ALBUM_ART_BASE: Uri = Uri.parse("content://media/external/audio/albumart")

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val fileName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val folder: String,
    val dateAdded: Long,
    val mime: String
) {
    val extension: String get() = fileName.substringAfterLast('.', "").uppercase()

    val quality: String
        get() {
            // dùng cạnh ngắn để phân loại 1080p/720p cho cả video dọc
            val h = minOf(width, height)
            return when {
                h >= 2160 -> "4K"
                h >= 1440 -> "2K"
                h >= 1080 -> "1080p"
                h >= 720 -> "720p"
                h >= 480 -> "480p"
                h > 0 -> "${h}p"
                else -> ""
            }
        }
}

data class AudioItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAdded: Long,
    val track: Int
) {
    val artUri: Uri get() = ContentUris.withAppendedId(ALBUM_ART_BASE, albumId)
}

data class AlbumItem(
    val id: Long,
    val name: String,
    val artist: String,
    val songs: List<AudioItem>
) {
    val artUri: Uri get() = ContentUris.withAppendedId(ALBUM_ART_BASE, id)
}

data class ArtistItem(
    val name: String,
    val songs: List<AudioItem>
)

data class Playlist(
    val id: String,
    val name: String,
    val audioIds: List<Long>
)

data class VideoProgress(
    val positionMs: Long,
    val durationMs: Long
) {
    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

data class AppSettings(
    val themeMode: Int = 0,          // 0 theo hệ thống, 1 sáng, 2 tối
    val dynamicColor: Boolean = true,
    val resumeVideo: Boolean = true,
    val autoPip: Boolean = true,
    val hideShortAudio: Boolean = true,
    val subdlKey: String = "",
    val subLang: String = "vi"
)

/** Cài đặt equalizer. Mức băng tần tính bằng millibel (1 dB = 100). */
data class EqSettings(
    val enabled: Boolean = false,
    val preset: Int = -1,              // -1 = tùy chỉnh
    val levels: List<Int> = emptyList(),
    val bass: Int = 0,                 // 0..1000
    val virtualizer: Int = 0           // 0..1000
)
