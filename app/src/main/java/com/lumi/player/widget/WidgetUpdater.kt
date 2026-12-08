package com.lumi.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.RemoteViews
import com.lumi.player.MainActivity
import com.lumi.player.R
import com.lumi.player.playback.PlayerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetUpdater {

    const val ACTION_TOGGLE = "com.lumi.player.widget.TOGGLE"
    const val ACTION_NEXT = "com.lumi.player.widget.NEXT"
    const val ACTION_PREV = "com.lumi.player.widget.PREV"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun update(ctx: Context, state: PlayerUiState) {
        val app = ctx.applicationContext
        val mgr = AppWidgetManager.getInstance(app)
        val ids = mgr.getAppWidgetIds(ComponentName(app, LumiWidgetProvider::class.java))
        if (ids.isEmpty()) return
        scope.launch {
            val art = if (state.hasItem) state.artworkUri?.let { loadArt(app, it) } else null
            runCatching { mgr.updateAppWidget(ids, build(app, state, art)) }
        }
    }

    private fun build(ctx: Context, s: PlayerUiState, art: Bitmap?): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_player)
        if (s.hasItem) {
            rv.setTextViewText(R.id.w_title, s.title)
            rv.setTextViewText(R.id.w_artist, s.artist)
        } else {
            rv.setTextViewText(R.id.w_title, "Lumi Player")
            rv.setTextViewText(R.id.w_artist, "Chạm để chọn bài hát")
        }
        if (art != null) rv.setImageViewBitmap(R.id.w_art, art)
        else rv.setImageViewResource(R.id.w_art, R.drawable.ic_widget_music)

        rv.setImageViewResource(R.id.w_play, if (s.isPlaying) R.drawable.ic_w_pause else R.drawable.ic_w_play)
        rv.setOnClickPendingIntent(R.id.w_play, broadcast(ctx, ACTION_TOGGLE, 1))
        rv.setOnClickPendingIntent(R.id.w_next, broadcast(ctx, ACTION_NEXT, 2))
        rv.setOnClickPendingIntent(R.id.w_prev, broadcast(ctx, ACTION_PREV, 3))

        val open = PendingIntent.getActivity(
            ctx, 10, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        rv.setOnClickPendingIntent(R.id.w_root, open)
        rv.setOnClickPendingIntent(R.id.w_art, open)
        return rv
    }

    private fun broadcast(ctx: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code,
            Intent(ctx, LumiWidgetProvider::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** Ảnh bìa nhỏ gọn, tránh vượt giới hạn bộ nhớ của RemoteViews. */
    private fun loadArt(ctx: Context, uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 200 && bounds.outHeight / (sample * 2) >= 200) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()
}
