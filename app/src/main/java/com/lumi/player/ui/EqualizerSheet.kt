@file:OptIn(ExperimentalMaterial3Api::class)

package com.lumi.player.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.LumiApp
import com.lumi.player.playback.AudioFx
import kotlin.math.roundToInt

@Composable
fun EqualizerSheet(fx: AudioFx, onDismiss: () -> Unit) {
    val store = LumiApp.instance.store
    val eq by store.eq.collectAsStateWithLifecycle()
    val info by fx.info.collectAsStateWithLifecycle()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Equalizer",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = eq.enabled,
                    onCheckedChange = { v -> store.updateEq { it.copy(enabled = v) } },
                    enabled = info != null
                )
            }

            val i = info
            if (i == null) {
                Spacer(Modifier.height(16.dp))
                Text(
                    "Hãy phát một bài hát hoặc video trước, equalizer sẽ sẵn sàng ngay sau đó. " +
                        "Nếu vẫn không dùng được, thiết bị của bạn không hỗ trợ hiệu ứng âm thanh này.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                return@Column
            }

            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = eq.preset == -1,
                    onClick = { store.updateEq { it.copy(preset = -1) } },
                    label = { Text("Tùy chỉnh") }
                )
                i.presets.forEachIndexed { idx, name ->
                    FilterChip(
                        selected = eq.preset == idx,
                        onClick = { store.updateEq { it.copy(preset = idx) } },
                        label = { Text(name) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                i.freqsHz.forEachIndexed { band, hz ->
                    val level = eq.levels.getOrNull(band) ?: 0
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            formatDb(level),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(Modifier.size(width = 48.dp, height = 190.dp)) {
                            Slider(
                                value = level.toFloat().coerceIn(i.minLevel.toFloat(), i.maxLevel.toFloat()),
                                onValueChange = { v ->
                                    store.updateEq { cur ->
                                        val list = cur.levels.toMutableList()
                                        while (list.size <= band) list.add(0)
                                        list[band] = v.roundToInt()
                                        cur.copy(preset = -1, levels = list)
                                    }
                                },
                                valueRange = i.minLevel.toFloat()..i.maxLevel.toFloat(),
                                enabled = eq.enabled,
                                modifier = Modifier.verticalSlider()
                            )
                        }
                        Text(formatHz(hz), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (i.bassSupported) {
                Spacer(Modifier.height(12.dp))
                Text("Tăng bass", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = eq.bass.toFloat(),
                    onValueChange = { v -> store.updateEq { it.copy(bass = v.roundToInt()) } },
                    valueRange = 0f..1000f,
                    enabled = eq.enabled
                )
            }
            if (i.virtualizerSupported) {
                Text("Âm thanh vòm", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = eq.virtualizer.toFloat(),
                    onValueChange = { v -> store.updateEq { it.copy(virtualizer = v.roundToInt()) } },
                    valueRange = 0f..1000f,
                    enabled = eq.enabled
                )
            }

            TextButton(
                onClick = {
                    store.updateEq {
                        it.copy(
                            preset = -1,
                            levels = List(i.freqsHz.size) { 0 },
                            bass = 0,
                            virtualizer = 0
                        )
                    }
                },
                modifier = Modifier.align(Alignment.End)
            ) { Text("Đặt lại") }
        }
    }
}

/** Xoay Slider ngang thành dọc: kéo lên là tăng. */
private fun Modifier.verticalSlider(): Modifier =
    this
        .graphicsLayer {
            rotationZ = 270f
            transformOrigin = TransformOrigin(0f, 0f)
        }
        .layout { measurable, constraints ->
            val placeable = measurable.measure(
                Constraints(
                    minWidth = constraints.maxHeight,
                    maxWidth = constraints.maxHeight,
                    minHeight = 0,
                    maxHeight = constraints.maxWidth
                )
            )
            layout(placeable.height, placeable.width) {
                placeable.place(-placeable.width, 0)
            }
        }

private fun formatDb(millibel: Int): String {
    val db = millibel / 100f
    return if (db > 0) "+%.0f".format(db) else "%.0f".format(db)
}

private fun formatHz(hz: Int): String =
    if (hz >= 1000) {
        val k = hz / 1000f
        if (k == k.toInt().toFloat()) "${k.toInt()}k" else "%.1fk".format(k)
    } else "$hz"
