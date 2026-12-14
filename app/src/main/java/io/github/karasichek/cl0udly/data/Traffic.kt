package io.github.karasichek.cl0udly.data

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Process
import java.util.Calendar

/**
 * How much data this app used, from Android's per-uid counters.
 *
 * Android only hands these numbers to apps the user allows under "Usage access"
 * (PACKAGE_USAGE_STATS). The OpenCode server runs as the same uid, so its traffic is included.
 */
object Traffic {
    data class Slice(val rx: Long, val tx: Long) { val total get() = rx + tx }

    /** null means Android could not answer for that network (or there was none). */
    data class Period(val mobile: Slice?, val wifi: Slice?) {
        val total get() = (mobile?.total ?: 0) + (wifi?.total ?: 0)
        val hasAny get() = mobile != null || wifi != null
    }

    data class Report(val today: Period, val week: Period, val access: Boolean, val available: Boolean)

    fun hasAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = try {
            if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
            else @Suppress("DEPRECATION") ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } catch (_: Throwable) { AppOpsManager.MODE_ERRORED }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openAccessSettings(ctx: Context) {
        val flag = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
        val direct = android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
            .addFlags(flag)
        val plain = android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(flag)
        runCatching { ctx.startActivity(direct) }
            .recoverCatching { ctx.startActivity(plain) }
            .recoverCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(flag)) }
    }

    fun measure(ctx: Context, days: Int = 7): Report {
        val access = hasAccess(ctx)
        val empty = Period(null, null)
        if (!access) return Report(empty, empty, access = false, available = false)

        val mgr = try {
            ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
        } catch (_: Throwable) { null } ?: return Report(empty, empty, access = true, available = false)

        val now = System.currentTimeMillis()
        val dayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val weekStart = now - days * 86_400_000L

        val today = period(mgr, dayStart, now)
        if (!today.hasAny) return Report(today, empty, access = true, available = false)
        return Report(today, period(mgr, weekStart, now), access = true, available = true)
    }

    private fun period(mgr: NetworkStatsManager, from: Long, to: Long): Period =
        Period(slice(mgr, NetworkCapabilities.TRANSPORT_CELLULAR, from, to), slice(mgr, NetworkCapabilities.TRANSPORT_WIFI, from, to))

    private fun slice(mgr: NetworkStatsManager, transport: Int, from: Long, to: Long): Slice? = try {
        val stats = mgr.queryDetailsForUid(transportType(transport), null, from, to, Process.myUid())
        try {
            val bucket = NetworkStats.Bucket()
            var rx = 0L
            var tx = 0L
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                if (bucket.rxBytes > 0) rx += bucket.rxBytes
                if (bucket.txBytes > 0) tx += bucket.txBytes
            }
            Slice(rx, tx)
        } finally {
            stats.close()
        }
    } catch (_: Throwable) {
        null
    }

    private fun transportType(transport: Int) = when (transport) {
        NetworkCapabilities.TRANSPORT_WIFI -> ConnectivityManager.TYPE_WIFI
        else -> ConnectivityManager.TYPE_MOBILE
    }
}
