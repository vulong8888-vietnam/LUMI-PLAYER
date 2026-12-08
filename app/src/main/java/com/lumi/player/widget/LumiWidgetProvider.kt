package com.lumi.player.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.lumi.player.LumiApp

class LumiWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.update(context, LumiApp.instance.music.state.value)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val music = LumiApp.instance.music
        when (intent.action) {
            WidgetUpdater.ACTION_TOGGLE -> music.playPause()
            WidgetUpdater.ACTION_NEXT -> music.next()
            WidgetUpdater.ACTION_PREV -> music.previous()
        }
        super.onReceive(context, intent)
    }
}
