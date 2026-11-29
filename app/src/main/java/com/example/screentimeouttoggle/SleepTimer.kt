package com.example.screentimeouttoggle

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.text.format.DateFormat
import java.util.Date

object SleepTimer {
    const val ACTION_FIRE = "com.example.screentimeouttoggle.SLEEP_FIRE"
    const val ACTION_SET = "com.example.screentimeouttoggle.SLEEP_SET"
    const val ACTION_STOP = "com.example.screentimeouttoggle.SLEEP_STOP"
    const val EXTRA_MINUTES = "minutes"

    private const val PREFS = "sleep_prefs"
    private const val KEY_END = "end_wall_ms"
    private const val CHANNEL_ID = "sleep_timer"
    private const val NOTIF_ID = 1

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun adminComponent(ctx: Context) = ComponentName(ctx, ScreenOffAdmin::class.java)

    private fun dpm(ctx: Context) =
        ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    fun isAdmin(ctx: Context) = dpm(ctx).isAdminActive(adminComponent(ctx))

    /** Both permissions (change settings + turn screen off) are granted. */
    fun isReady(ctx: Context) = TimeoutManager.canWrite(ctx) && isAdmin(ctx)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Wall-clock end time of the running timer, or 0 if none. */
    private fun endWall(ctx: Context): Long = prefs(ctx).getLong(KEY_END, 0L)

    fun isActive(ctx: Context) = endWall(ctx) > System.currentTimeMillis()

    /** Base for a countdown Chronometer (SystemClock.elapsedRealtime timebase). */
    fun chronoBase(ctx: Context): Long =
        SystemClock.elapsedRealtime() + (endWall(ctx) - System.currentTimeMillis())

    private fun firePending(ctx: Context): PendingIntent {
        val i = Intent(ctx, SleepTimerReceiver::class.java).setAction(ACTION_FIRE)
        return PendingIntent.getBroadcast(ctx, 100, i, FLAGS)
    }

    private fun schedule(ctx: Context, delayMs: Long) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = firePending(ctx)
        val at = SystemClock.elapsedRealtime() + delayMs
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exact) {
            am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
        }
    }

    // ---- Notification with 25 / 50 / Stop buttons ----

    private fun notifAction(ctx: Context, title: String, pi: PendingIntent) =
        Notification.Action.Builder(
            Icon.createWithResource(ctx, R.drawable.ic_stat_timer), title, pi
        ).build()

    private fun receiverPending(ctx: Context, code: Int, action: String, minutes: Int = 0): PendingIntent {
        val i = Intent(ctx, SleepTimerReceiver::class.java).setAction(action)
        if (minutes > 0) i.putExtra(EXTRA_MINUTES, minutes)
        return PendingIntent.getBroadcast(ctx, code, i, FLAGS)
    }

    /** Shows (or refreshes) the ongoing notification while a timer is running. */
    fun showNotification(ctx: Context) {
        val end = endWall(ctx)
        if (end <= System.currentTimeMillis()) return

        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID, ctx.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW
            )
        )

        val endText = DateFormat.getTimeFormat(ctx).format(Date(end))
        val open = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), FLAGS)

        val n = Notification.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(ctx.getString(R.string.notif_title))
            .setContentText(ctx.getString(R.string.notif_text, endText))
            .setWhen(end)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(notifAction(ctx, ctx.getString(R.string.btn_25),
                receiverPending(ctx, 125, ACTION_SET, 25)))
            .addAction(notifAction(ctx, ctx.getString(R.string.btn_50),
                receiverPending(ctx, 150, ACTION_SET, 50)))
            .addAction(notifAction(ctx, ctx.getString(R.string.notif_stop),
                receiverPending(ctx, 199, ACTION_STOP)))
            .build()
        nm.notify(NOTIF_ID, n)
    }

    private fun hideNotification(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
    }

    // ---- Timer control ----

    /** Starts the timer. Any timer already running is replaced with the new length. */
    fun start(ctx: Context, minutes: Int): Boolean {
        if (!isReady(ctx)) return false
        val ms = minutes * 60_000L
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(firePending(ctx))
        prefs(ctx).edit().putLong(KEY_END, System.currentTimeMillis() + ms).apply()

        // Keep the screen on while the timer runs so it cannot time out early.
        TimeoutManager.setKeepAwake(ctx, true)

        schedule(ctx, ms)
        showNotification(ctx)
        TimeoutManager.updateWidgets(ctx)
        return true
    }

    /** Cancels the timer and returns the screen to its normal timeout. */
    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(firePending(ctx))
        val wasRunning = endWall(ctx) != 0L
        prefs(ctx).edit().remove(KEY_END).apply()
        if (wasRunning) TimeoutManager.setKeepAwake(ctx, false)
        hideNotification(ctx)
        TimeoutManager.updateWidgets(ctx)
    }

    /** Timer finished: restore the normal timeout, then turn the screen off. */
    fun onFired(ctx: Context) {
        if (endWall(ctx) == 0L) return
        prefs(ctx).edit().remove(KEY_END).apply()
        TimeoutManager.setKeepAwake(ctx, false)
        hideNotification(ctx)
        try {
            dpm(ctx).lockNow()
        } catch (e: SecurityException) {
            // Screen-off permission was removed; nothing more we can do.
        }
        TimeoutManager.updateWidgets(ctx)
    }

    fun restoreAfterBoot(ctx: Context) {
        val end = endWall(ctx)
        if (end == 0L) return
        val remaining = end - System.currentTimeMillis()
        if (remaining > 0) {
            schedule(ctx, remaining)
            showNotification(ctx)
        } else {
            prefs(ctx).edit().remove(KEY_END).apply()
            TimeoutManager.setKeepAwake(ctx, false)
        }
    }

    fun removeAdmin(ctx: Context) {
        dpm(ctx).removeActiveAdmin(adminComponent(ctx))
    }
}
