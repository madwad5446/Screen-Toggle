package com.example.screentimeouttoggle

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.provider.Settings

object TimeoutManager {
    private const val PREFS = "timeout_prefs"
    private const val KEY_SAVED = "saved_timeout"
    private const val DEFAULT_TIMEOUT_MS = 60_000          // fallback if nothing saved
    private const val KEEP_AWAKE_THRESHOLD_MS = 1_800_000  // 30 min or more counts as "on"

    fun canWrite(ctx: Context) = Settings.System.canWrite(ctx)

    private fun current(ctx: Context): Int = try {
        Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT)
    } catch (e: Settings.SettingNotFoundException) {
        DEFAULT_TIMEOUT_MS
    }

    /** True when the screen is set to stay on (timeout disabled). */
    fun isKeepAwake(ctx: Context) = current(ctx) >= KEEP_AWAKE_THRESHOLD_MS

    fun setKeepAwake(ctx: Context, keepAwake: Boolean): Boolean {
        if (!canWrite(ctx)) return false
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (keepAwake) {
            val now = current(ctx)
            if (now < KEEP_AWAKE_THRESHOLD_MS) prefs.edit().putInt(KEY_SAVED, now).apply()
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, Int.MAX_VALUE)
        } else {
            val restore = prefs.getInt(KEY_SAVED, DEFAULT_TIMEOUT_MS)
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, restore)
        }
        updateWidgets(ctx)
        return true
    }

    fun toggle(ctx: Context) = setKeepAwake(ctx, !isKeepAwake(ctx))

    fun updateWidgets(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, TimeoutWidget::class.java))
        if (ids.isNotEmpty()) TimeoutWidget.render(ctx, mgr, ids)
    }
}
