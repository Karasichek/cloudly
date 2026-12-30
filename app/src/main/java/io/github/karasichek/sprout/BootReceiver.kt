package io.github.karasichek.sprout

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.karasichek.sprout.data.Scheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Scheduler.load(context.applicationContext)
    }
}
