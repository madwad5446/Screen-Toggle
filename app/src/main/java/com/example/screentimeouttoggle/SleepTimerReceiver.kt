package com.example.screentimeouttoggle

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SleepTimerReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            SleepTimer.ACTION_FIRE -> SleepTimer.onFired(ctx)
            SleepTimer.ACTION_SET ->
                SleepTimer.start(ctx, intent.getIntExtra(SleepTimer.EXTRA_MINUTES, 25))
            SleepTimer.ACTION_STOP -> SleepTimer.cancel(ctx)
        }
    }
}
