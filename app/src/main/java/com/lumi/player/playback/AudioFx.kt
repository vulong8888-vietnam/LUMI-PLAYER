package com.lumi.player.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import androidx.media3.common.C
import com.lumi.player.data.EqSettings
import com.lumi.player.data.LibraryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Gắn Equalizer, Bass Boost và Virtualizer của Android vào audio session của một ExoPlayer.
 * Cài đặt nằm trong [LibraryStore.eq] nên bản dùng cho nhạc và bản dùng cho video luôn đồng bộ.
 */
class AudioFx(private val store: LibraryStore) {

    data class Info(
        val freqsHz: List<Int>,
        val minLevel: Int,
        val maxLevel: Int,
        val presets: List<String>,
        val bassSupported: Boolean,
        val virtualizerSupported: Boolean
    )

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var lastPreset = -2
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _info = MutableStateFlow<Info?>(null)

    /** null khi chưa gắn được vào bộ phát (chưa phát gì) hoặc thiết bị không hỗ trợ. */
    val info: StateFlow<Info?> = _info.asStateFlow()

    fun attach(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        releaseEffects()
        lastPreset = -2

        val eq = runCatching { Equalizer(0, sessionId) }.getOrNull()
        equalizer = eq
        bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()?.takeIf { it.strengthSupported }
        virtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()?.takeIf { it.strengthSupported }

        if (eq == null) {
            _info.value = null
            return
        }
        runCatching {
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            _info.value = Info(
                freqsHz = (0 until bands).map { eq.getCenterFreq(it.toShort()) / 1000 },
                minLevel = range[0].toInt(),
                maxLevel = range[1].toInt(),
                presets = (0 until eq.numberOfPresets.toInt()).map { eq.getPresetName(it.toShort()) },
                bassSupported = bassBoost != null,
                virtualizerSupported = virtualizer != null
            )
            // Lần đầu: khởi tạo danh sách mức băng tần theo thiết bị
            if (store.eq.value.levels.size != bands) {
                val device = (0 until bands).map { eq.getBandLevel(it.toShort()).toInt() }
                store.updateEq { it.copy(levels = device) }
            }
        }

        job?.cancel()
        job = scope.launch { store.eq.collect { apply(it) } }
    }

    private fun apply(s: EqSettings) {
        val eq = equalizer
        runCatching {
            if (eq != null) {
                eq.enabled = s.enabled
                val presetCount = eq.numberOfPresets.toInt()
                if (s.preset in 0 until presetCount) {
                    if (s.preset != lastPreset) {
                        eq.usePreset(s.preset.toShort())
                        lastPreset = s.preset
                        // Đọc lại mức băng tần mà preset đã đặt để giao diện hiển thị đúng
                        val levels = (0 until eq.numberOfBands.toInt()).map { eq.getBandLevel(it.toShort()).toInt() }
                        if (levels != s.levels) store.updateEq { it.copy(levels = levels) }
                    }
                } else {
                    lastPreset = -2
                    val bands = eq.numberOfBands.toInt()
                    s.levels.forEachIndexed { i, level ->
                        if (i < bands) eq.setBandLevel(i.toShort(), level.toShort())
                    }
                }
            }
            bassBoost?.let {
                it.setStrength(s.bass.coerceIn(0, 1000).toShort())
                it.enabled = s.enabled && s.bass > 0
            }
            virtualizer?.let {
                it.setStrength(s.virtualizer.coerceIn(0, 1000).toShort())
                it.enabled = s.enabled && s.virtualizer > 0
            }
        }
    }

    private fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
    }

    fun release() {
        job?.cancel()
        job = null
        releaseEffects()
        _info.value = null
    }
}
