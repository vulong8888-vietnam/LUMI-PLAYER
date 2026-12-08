package com.lumi.player

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.ui.AppRoot
import com.lumi.player.ui.theme.LumiTheme
import com.lumi.player.util.displayName
import com.lumi.player.util.withoutExtension

class MainActivity : ComponentActivity() {

    private val vm: MediaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LumiApp.instance.music.connect()

        setContent {
            val settings by LumiApp.instance.store.settings.collectAsStateWithLifecycle()

            val launcher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { vm.onPermissionResult() }

            val request = {
                launcher.launch(MediaViewModel.requiredPermissions())
            }

            // Lần đầu mở app: xin quyền một lần
            LaunchedEffect(Unit) {
                val missing = MediaViewModel.requiredPermissions().any {
                    ContextCompat.checkSelfPermission(this@MainActivity, it) !=
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                }
                if (missing) request() else vm.refresh()
            }

            LumiTheme(settings.themeMode, settings.dynamicColor) {
                AppRoot(vm, request)
            }
        }

        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** Mở tệp nhạc từ trình quản lý tệp bằng "Mở bằng Lumi Player". */
    private fun handleIntent(i: Intent?) {
        val data = i?.data ?: return
        if (i.action != Intent.ACTION_VIEW) return
        LumiApp.instance.music.playUris(
            listOf(data),
            listOf(displayName(this, data).withoutExtension())
        )
        // Tránh phát lại khi xoay màn hình
        i.data = null
    }

    override fun onResume() {
        super.onResume()
        vm.refresh(debounce = true)
    }
}
