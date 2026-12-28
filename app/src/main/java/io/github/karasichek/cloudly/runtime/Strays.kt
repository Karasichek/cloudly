package io.github.karasichek.cloudly.runtime

import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket

/**
 * What an earlier run of the app left behind (issue #56). Force Stop can take the app away and leave proot's processes
 * alive; one of them holds the port, and every new server went down at once with "code 1".
 * A process of ours is a leftover when it doesn't lead back to this app: by whoever traces it (proot traces everything
 * inside Ubuntu) or else by its parent.
 */
class Strays(private val me: Int, private val uid: Int, private val pkg: String, private val proc: File = File("/proc")) {
    class Proc(val pid: Int, val parent: Int, val tracer: Int, val args: List<String>)

    private fun read(pid: Int): Proc? = runCatching {
        val st = File(proc, "$pid/status").readLines().filter { ':' in it }.associate { it.substringBefore(':') to it.substringAfter(':').trim() }
        // a dead one that nobody collected yet holds nothing
        if (st["Uid"]?.split(Regex("\\s+"))?.first()?.toInt() != uid || st["State"]?.startsWith("Z") == true) return null // i18n-ignore
        Proc(pid, st["PPid"]?.toInt() ?: 0, st["TracerPid"]?.toInt() ?: 0, File(proc, "$pid/cmdline").readText().split('\u0000').filter { it.isNotEmpty() }) // i18n-ignore
    }.getOrNull()

    private fun app(p: Proc) = p.args.firstOrNull().let { it == pkg || it?.startsWith("$pkg:") == true }

    /** Leftovers, and a server on [port] whoever started it: only one can be there. */
    fun find(port: String): List<Proc> {
        val all = proc.listFiles().orEmpty().mapNotNull { it.name.toIntOrNull() }.mapNotNull(::read).associateBy { it.pid }
        fun ours(p: Proc): Boolean {
            var at = p
            repeat(64) {
                val up = if (at.tracer != 0) at.tracer else at.parent
                if (up == me) return true
                at = all[up] ?: return false
                if (app(at)) return true
            }
            return true
        }
        return all.values.filter { p ->
            // the app itself and its other processes; one without a command line is something of Android's
            if (p.pid == me || p.args.isEmpty() || app(p)) return@filter false
            serves(p.args, port) || !ours(p)
        }
    }

    companion object {
        fun serves(args: List<String>, port: String) =
            "serve" in args && "--hostname" in args && args.windowed(2).any { it[0] == "--port" && it[1] == port }

        fun free(port: Int): Boolean = runCatching {
            ServerSocket().use { it.reuseAddress = true; it.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), port)) }
        }.isSuccess

        /** The port itself when it is free, or the next free one: another app may sit on it for good. */
        fun pick(port: Int, free: (Int) -> Boolean = ::free): Int = (port..port + 50).firstOrNull(free) ?: port
    }
}
