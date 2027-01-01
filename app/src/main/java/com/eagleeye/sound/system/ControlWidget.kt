package com.eagleeye.sound.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.eagleeye.sound.EagleApp
import com.eagleeye.sound.MainActivity
import com.eagleeye.sound.R
import com.eagleeye.sound.ble.HubState

class ControlWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        update(context, (context.applicationContext as EagleApp).ble.state.value)
    }

    companion object {
        fun update(context: Context, state: HubState) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, ControlWidget::class.java))
            if (ids.isEmpty()) return
            val connected = state.connected.isNotEmpty()
            val views = RemoteViews(context.packageName, R.layout.widget_control)
            views.setTextViewText(
                R.id.widget_title,
                if (connected) "${state.connected.first().name}  •  Vol ${state.setup.volume}"
                else "Tap to connect",
            )
            views.setImageViewResource(
                R.id.widget_play,
                if (state.playing) R.drawable.ic_pause else R.drawable.ic_play,
            )
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            fun button(id: Int, action: String, code: Int) {
                val click = if (connected) {
                    PendingIntent.getBroadcast(
                        context, code,
                        Intent(context, ControlReceiver::class.java).setAction(action),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                } else open
                views.setOnClickPendingIntent(id, click)
            }
            button(R.id.widget_down, ControlReceiver.DOWN, 1)
            button(R.id.widget_play, ControlReceiver.PLAY_PAUSE, 2)
            button(R.id.widget_up, ControlReceiver.UP, 3)
            views.setOnClickPendingIntent(R.id.widget_title, open)
            manager.updateAppWidget(ids, views)
        }
    }
}

class ControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ble = (context.applicationContext as EagleApp).ble
        when (intent.action) {
            PLAY_PAUSE -> ble.playPause()
            UP -> ble.stepVolume(2)
            DOWN -> ble.stepVolume(-2)
        }
    }

    companion object {
        const val PLAY_PAUSE = "com.eagleeye.sound.PLAY_PAUSE"
        const val UP = "com.eagleeye.sound.VOLUME_UP"
        const val DOWN = "com.eagleeye.sound.VOLUME_DOWN"
    }
}
