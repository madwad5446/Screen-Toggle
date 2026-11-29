package com.example.screentimeouttoggle

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Alarms are lost on reboot, so re-arm (or clean up) a running sleep timer. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            SleepTimer.restoreAfterBoot(ctx)
            TimeoutManager.updateWidgets(ctx)
        }
    }
}
