package com.lumi.player.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Lưu yêu thích, playlist, lịch sử, vị trí xem dở và cài đặt.
 * Dùng SharedPreferences + JSON cho gọn, không cần Room.
 */
class LibraryStore(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("lumi_store", Context.MODE_PRIVATE)

    private val _favAudio = MutableStateFlow(readLongSet("fav_audio"))
    val favAudio: StateFlow<Set<Long>> = _favAudio.asStateFlow()

    private val _favVideo = MutableStateFlow(readLongSet("fav_video"))
    val favVideo: StateFlow<Set<Long>> = _favVideo.asStateFlow()

    private val _playlists = MutableStateFlow(readPlaylists())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    /** Uri (dạng chuỗi) của video xem gần đây, mới nhất ở đầu. */
    private val _recentVideos = MutableStateFlow(readStringList("recent_videos"))
    val recentVideos: StateFlow<List<String>> = _recentVideos.asStateFlow()

    private val _recentAudio = MutableStateFlow(readLongList("recent_audio"))
    val recentAudio: StateFlow<List<Long>> = _recentAudio.asStateFlow()

    private val _progress = MutableStateFlow(readProgress())
    val progress: StateFlow<Map<String, VideoProgress>> = _progress.asStateFlow()

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _eq = MutableStateFlow(readEq())
    val eq: StateFlow<EqSettings> = _eq.asStateFlow()

    // ---------- Yêu thích ----------
    fun toggleFavAudio(id: Long) {
        val s = _favAudio.value.toMutableSet()
        if (!s.add(id)) s.remove(id)
        _favAudio.value = s
        sp.edit().putString("fav_audio", s.joinToString(",")).apply()
    }

    fun toggleFavVideo(id: Long) {
        val s = _favVideo.value.toMutableSet()
        if (!s.add(id)) s.remove(id)
        _favVideo.value = s
        sp.edit().putString("fav_video", s.joinToString(",")).apply()
    }

    // ---------- Playlist ----------
    fun createPlaylist(name: String, firstIds: List<Long> = emptyList()): String {
        val id = UUID.randomUUID().toString()
        val list = _playlists.value + Playlist(id, name.trim().ifBlank { "Playlist mới" }, firstIds.distinct())
        savePlaylists(list)
        return id
    }

    fun renamePlaylist(id: String, name: String) {
        savePlaylists(_playlists.value.map { if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it })
    }

    fun deletePlaylist(id: String) {
        savePlaylists(_playlists.value.filterNot { it.id == id })
    }

    fun addToPlaylist(id: String, audioIds: List<Long>) {
        savePlaylists(_playlists.value.map {
            if (it.id == id) it.copy(audioIds = (it.audioIds + audioIds).distinct()) else it
        })
    }

    fun removeFromPlaylist(id: String, audioId: Long) {
        savePlaylists(_playlists.value.map {
            if (it.id == id) it.copy(audioIds = it.audioIds - audioId) else it
        })
    }

    private fun savePlaylists(list: List<Playlist>) {
        _playlists.value = list
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("ids", JSONArray(p.audioIds))
            )
        }
        sp.edit().putString("playlists", arr.toString()).apply()
    }

    // ---------- Lịch sử & vị trí xem ----------
    fun addRecentVideo(uri: String) {
        val list = (listOf(uri) + _recentVideos.value.filterNot { it == uri }).take(40)
        _recentVideos.value = list
        sp.edit().putString("recent_videos", JSONArray(list).toString()).apply()
    }

    fun addRecentAudio(id: Long) {
        val list = (listOf(id) + _recentAudio.value.filterNot { it == id }).take(40)
        _recentAudio.value = list
        sp.edit().putString("recent_audio", list.joinToString(",")).apply()
    }

    fun saveProgress(uri: String, positionMs: Long, durationMs: Long) {
        val map = _progress.value.toMutableMap()
        map[uri] = VideoProgress(positionMs, durationMs)
        // tránh phình to: chỉ giữ tối đa 200 mục
        if (map.size > 200) {
            val keep = _recentVideos.value.toSet()
            map.keys.filter { it !in keep }.take(map.size - 200).forEach { map.remove(it) }
        }
        persistProgress(map)
    }

    fun clearProgress(uri: String) {
        if (uri !in _progress.value) return
        val map = _progress.value.toMutableMap()
        map.remove(uri)
        persistProgress(map)
    }

    private fun persistProgress(map: Map<String, VideoProgress>) {
        _progress.value = map
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, JSONArray().put(v.positionMs).put(v.durationMs)) }
        sp.edit().putString("progress", obj.toString()).apply()
    }

    fun clearHistory() {
        _recentVideos.value = emptyList()
        _recentAudio.value = emptyList()
        _progress.value = emptyMap()
        sp.edit().remove("recent_videos").remove("recent_audio").remove("progress").apply()
    }

    // ---------- Cài đặt ----------
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val s = transform(_settings.value)
        _settings.value = s
        sp.edit()
            .putInt("theme_mode", s.themeMode)
            .putBoolean("dynamic_color", s.dynamicColor)
            .putBoolean("resume_video", s.resumeVideo)
            .putBoolean("auto_pip", s.autoPip)
            .putBoolean("hide_short_audio", s.hideShortAudio)
            .putString("subdl_key", s.subdlKey)
            .putString("sub_lang", s.subLang)
            .apply()
    }

    // ---------- Equalizer ----------
    fun updateEq(transform: (EqSettings) -> EqSettings) {
        val e = transform(_eq.value)
        if (e == _eq.value) return
        _eq.value = e
        sp.edit().putString(
            "eq",
            JSONObject()
                .put("enabled", e.enabled)
                .put("preset", e.preset)
                .put("levels", JSONArray(e.levels))
                .put("bass", e.bass)
                .put("virt", e.virtualizer)
                .toString()
        ).apply()
    }

    private fun readEq(): EqSettings {
        val raw = sp.getString("eq", null) ?: return EqSettings()
        return runCatching {
            val o = JSONObject(raw)
            val arr = o.getJSONArray("levels")
            EqSettings(
                enabled = o.getBoolean("enabled"),
                preset = o.getInt("preset"),
                levels = (0 until arr.length()).map { arr.getInt(it) },
                bass = o.getInt("bass"),
                virtualizer = o.getInt("virt")
            )
        }.getOrDefault(EqSettings())
    }

    // ---------- Đọc dữ liệu ----------
    private fun readSettings() = AppSettings(
        themeMode = sp.getInt("theme_mode", 0),
        dynamicColor = sp.getBoolean("dynamic_color", true),
        resumeVideo = sp.getBoolean("resume_video", true),
        autoPip = sp.getBoolean("auto_pip", true),
        hideShortAudio = sp.getBoolean("hide_short_audio", true),
        subdlKey = sp.getString("subdl_key", "").orEmpty(),
        subLang = sp.getString("sub_lang", "vi").orEmpty().ifBlank { "vi" }
    )

    private fun readLongList(key: String): List<Long> =
        sp.getString(key, "").orEmpty().split(",").mapNotNull { it.trim().toLongOrNull() }

    private fun readLongSet(key: String): Set<Long> = readLongList(key).toSet()

    private fun readStringList(key: String): List<String> {
        val raw = sp.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    private fun readPlaylists(): List<Playlist> {
        val raw = sp.getString("playlists", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ids = o.getJSONArray("ids")
                Playlist(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    audioIds = (0 until ids.length()).map { ids.getLong(it) }
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun readProgress(): Map<String, VideoProgress> {
        val raw = sp.getString("progress", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = HashMap<String, VideoProgress>()
            obj.keys().forEach { k ->
                val a = obj.getJSONArray(k)
                out[k] = VideoProgress(a.getLong(0), a.getLong(1))
            }
            out as Map<String, VideoProgress>
        }.getOrDefault(emptyMap())
    }
}
