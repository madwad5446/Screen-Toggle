package com.example.screentimeouttoggle

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

class TimeoutWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        render(ctx, mgr, ids)
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        when (intent.action) {
            ACTION_TOGGLE -> {
                TimeoutManager.toggle(ctx)
                TimeoutManager.updateWidgets(ctx)
            }
            ACTION_SLEEP -> {
                SleepTimer.start(ctx, intent.getIntExtra(EXTRA_MINUTES, 25))
                TimeoutManager.updateWidgets(ctx)
            }
            ACTION_CANCEL -> {
                SleepTimer.cancel(ctx)
                TimeoutManager.updateWidgets(ctx)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.example.screentimeouttoggle.TOGGLE"
        const val ACTION_SLEEP = "com.example.screentimeouttoggle.SLEEP"
        const val ACTION_CANCEL = "com.example.screentimeouttoggle.CANCEL"
        const val EXTRA_MINUTES = "minutes"

        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        private fun broadcast(ctx: Context, code: Int, action: String, minutes: Int = 0): PendingIntent {
            val i = Intent(ctx, TimeoutWidget::class.java).setAction(action)
            if (minutes > 0) i.putExtra(EXTRA_MINUTES, minutes)
            return PendingIntent.getBroadcast(ctx, code, i, FLAGS)
        }

        fun render(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            val on = TimeoutManager.isKeepAwake(ctx)
            val ready = SleepTimer.isReady(ctx)
            val timerOn = SleepTimer.isActive(ctx)

            val views = RemoteViews(ctx.packageName, R.layout.widget_layout)

            views.setTextViewText(
                R.id.widget_status,
                when {
                    !ready -> ctx.getString(R.string.widget_setup)
                    on -> ctx.getString(R.string.widget_on)
                    else -> ctx.getString(R.string.widget_off)
                }
            )
            views.setInt(
                R.id.widget_root, "setBackgroundResource",
                if (on) R.drawable.widget_bg_on else R.drawable.widget_bg_off
            )

            if (ready && timerOn) {
                views.setViewVisibility(R.id.widget_countdown, View.VISIBLE)
                views.setViewVisibility(R.id.widget_timer_off, View.GONE)
                views.setChronometerCountDown(R.id.widget_countdown, true)
                views.setChronometer(R.id.widget_countdown, SleepTimer.chronoBase(ctx), null, true)
            } else {
                views.setViewVisibility(R.id.widget_countdown, View.GONE)
                views.setViewVisibility(R.id.widget_timer_off, View.VISIBLE)
                views.setChronometer(R.id.widget_countdown, 0L, null, false)
            }

            if (ready) {
                views.setOnClickPendingIntent(R.id.widget_toggle, broadcast(ctx, 0, ACTION_TOGGLE))
                views.setOnClickPendingIntent(R.id.widget_btn_25, broadcast(ctx, 25, ACTION_SLEEP, 25))
                views.setOnClickPendingIntent(R.id.widget_btn_50, broadcast(ctx, 50, ACTION_SLEEP, 50))
                views.setOnClickPendingIntent(R.id.widget_timer_area, broadcast(ctx, 99, ACTION_CANCEL))
            } else {
                // A permission is missing: every tap opens the app so it can be granted
                val open = PendingIntent.getActivity(
                    ctx, 1, Intent(ctx, MainActivity::class.java), FLAGS
                )
                views.setOnClickPendingIntent(R.id.widget_toggle, open)
                views.setOnClickPendingIntent(R.id.widget_btn_25, open)
                views.setOnClickPendingIntent(R.id.widget_btn_50, open)
                views.setOnClickPendingIntent(R.id.widget_timer_area, open)
            }

            mgr.updateAppWidget(ids, views)
        }
    }
}
