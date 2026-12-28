package io.github.karasichek.cloudly

import io.github.karasichek.cloudly.runtime.Strays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket

/** Issue #56: what Force Stop leaves behind goes, and nothing else does. */
class StraysTest {
    private val proc = File.createTempFile("proc", "").apply { delete(); mkdirs(); deleteOnExit() }
    private fun p(pid: Int, parent: Int, tracer: Int, vararg args: String, uid: Int = 10_200, state: String = "S (sleeping)") {
        val d = File(proc, "$pid").apply { mkdirs() }
        File(d, "status").writeText("Name:\tx\nState:\t$state\nPid:\t$pid\nPPid:\t$parent\nTracerPid:\t$tracer\nUid:\t$uid\t$uid\t$uid\t$uid\n")
        File(d, "cmdline").writeText(args.joinToString("") { it + "\u0000" })
    }
    private val serve = arrayOf("/usr/local/bin/opencode", "serve", "--hostname", "127.0.0.1", "--port", "4096")
    private fun found() = Strays(100, 10_200, "app.x", proc).find("4096").map { it.pid }.sorted()

    @Test fun leftoversGoAndOursStay() {
        p(100, 5, 0, "app.x"); p(101, 5, 0, "app.x:other")
        // a server and a command from the run before: their app is gone
        p(200, 1, 0, "/data/lib/libproot.so", *serve); p(201, 200, 200, *serve); p(202, 201, 200, "node", "dev.js"); p(203, 1, 0, "node", "alone.js")
        // a connector of this run, with a daemon whose parent is gone: proot still traces it
        p(300, 100, 0, "/data/lib/libproot.so", "python3"); p(301, 300, 300, "python3", "bot.py"); p(302, 1, 300, "node", "daemon.js")
        p(400, 1, 0, "node", uid = 10_300); p(401, 1, 0, "node", state = "Z (zombie)"); p(402, 1, 0)
        assertEquals(listOf(200, 201, 202, 203), found())
    }

    @Test fun aServerOfThisRunOnThePortGoesToo() {
        p(100, 5, 0, "app.x"); p(200, 100, 0, "/data/lib/libproot.so", *serve); p(201, 200, 200, *serve)
        // the updater tries a new version on another port
        p(300, 100, 0, "/data/lib/libproot.so", "opencode", "serve", "--hostname", "127.0.0.1", "--port", "4999")
        assertEquals(listOf(200, 201), found())
    }

    @Test fun aTakenPortIsPassedOver() {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { s ->
            assertFalse(Strays.free(s.localPort))
            assertTrue(Strays.pick(s.localPort) > s.localPort)
        }
        assertEquals(4096, Strays.pick(4096) { true })
        assertEquals(4098, Strays.pick(4096) { it > 4097 })
        assertEquals(4096, Strays.pick(4096) { false })
    }
}
