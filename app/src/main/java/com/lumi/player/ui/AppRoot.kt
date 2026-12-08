package com.lumi.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.LumiApp
import com.lumi.player.MediaViewModel

@Composable
fun AppRoot(vm: MediaViewModel, requestPermission: () -> Unit) {
    val music = LumiApp.instance.music
    val player by music.state.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showNow by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(player.hasItem) { if (!player.hasItem) showNow = false }
    BackHandler(showNow) { showNow = false }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                Column {
                    if (player.hasItem) MiniPlayer(player, music) { showNow = true }
                    NavigationBar {
                        val items = listOf(
                            "Trang chủ" to Icons.Rounded.Home,
                            "Video" to Icons.Rounded.VideoLibrary,
                            "Nhạc" to Icons.Rounded.MusicNote,
                            "Cài đặt" to Icons.Rounded.Settings
                        )
                        items.forEachIndexed { i, (label, icon) ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Icon(icon, label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        ) { pad ->
            Box(
                Modifier
                    .padding(pad)
                    .statusBarsPadding()
            ) {
                when (tab) {
                    0 -> HomeScreen(vm) { tab = 1 }
                    1 -> VideoScreen(vm, requestPermission)
                    2 -> MusicScreen(vm, requestPermission)
                    else -> SettingsScreen()
                }
            }
        }

        AnimatedVisibility(
            visible = showNow && player.hasItem,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            NowPlayingScreen(onClose = { showNow = false })
        }
    }
}
