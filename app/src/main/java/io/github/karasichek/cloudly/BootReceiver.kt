package io.github.karasichek.cloudly

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.karasichek.cloudly.data.Scheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Scheduler.load(context.applicationContext)
    }
}
