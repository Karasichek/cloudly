package io.github.karasichek.sprout.runtime

import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.data.I18n
import io.github.karasichek.sprout.data.Integrations
import io.github.karasichek.sprout.data.Limits
import io.github.karasichek.sprout.data.Scheduler
import io.github.karasichek.sprout.data.Vault
import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import io.github.karasichek.sprout.api.OpenCodeApi
import io.github.karasichek.sprout.api.OcJson
import io.github.karasichek.sprout.api.bool
import io.github.karasichek.sprout.api.str
import io.github.karasichek.sprout.data.Attachments
import io.github.karasichek.sprout.data.CHAT_DIR
import io.github.karasichek.sprout.data.MEMORY_DIR
import io.github.karasichek.sprout.data.Prefs
import io.github.karasichek.sprout.data.Skills
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Guest directories the app expects from the first session. Memory, attachments, skills and integrations
 * write here, so the bootstrap creates all of them at once instead of relying on lazy mkdirs.
 */
val BOOTSTRAP_DIRS = listOf(
    CHAT_DIR,
    MEMORY_DIR,
    "/root/outbox",
    Attachments.UPLOADS,
    "/root/work",
    "/root/.config/opencode",
    Skills.DIR,
    "/root/.config/opencode/skill/sprout-integrations",
    "/root/.config/opencode/integrations",
    "/tmp",
)

/** Same as [RuntimePaths.host], but pure so the list can be checked without an Android context. */
fun createGuestDirs(rootfs: File) {
    for (d in BOOTSTRAP_DIRS) File(rootfs, d.trimStart('/')).mkdirs()
}

/**
 * Owns the local server: installs the Ubuntu rootfs and OpenCode, runs
 * `opencode serve` inside proot and keeps the process alive.
 */
class RuntimeController(
    private val app: Application,
    val paths: RuntimePaths,
    private val prefs: Prefs,
    private val api: OpenCodeApi,
) {
    companion object {
        const val ROOTFS_URL = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.5-base-arm64.tar.gz"
        const val ROOTFS_SHA = "a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2"
        // Pin a tested version: the client is written against its API.
        const val OC_VERSION = "1.19.4"
        const val OC_SHA = "8568230ccd847dc93e95b9f6894379077d3e014a16b48040743573e77c23e85f"
        const val OC_BIN = "/usr/local/bin/opencode"
        fun ocUrl(v: String) = "https://github.com/anomalyco/opencode/releases/download/v$v/opencode-linux-arm64.tar.gz"
        /** Only what the guest needs to run OpenCode and its Git features; optional dev tools are installed on demand. */
        const val BOOTSTRAP_PKGS = "bash git ca-certificates tar gzip curl zip busybox-static" // i18n-ignore
        /** After apt: drop package archives and indexes, plus npm/bun download caches. */
        const val APT_CLEAN = "apt-get clean; rm -rf /var/lib/apt/lists/* /root/.npm/_cacache /root/.bun/install/cache" // i18n-ignore
    }

    val state = MutableStateFlow<RuntimeState>(
        if (!paths.localSupported || prefs.runtimeReady && paths.opencodeBin.exists()) RuntimeState.Stopped else RuntimeState.NotInstalled
    )
    val log = MutableStateFlow<List<String>>(emptyList())

    /** One supervise() run; its stop flag is not cleared by a newer run. */
    private class Generation {
        @Volatile var stop = false
        @Volatile var job: Job? = null
    }

    private val proot = ProotCommand(paths, prefs)
    @Volatile private var process: Process? = null
    private val busy = AtomicBoolean(false) // install() or resetRuntime() running
    private val generation = AtomicReference<Generation?>(null)
    @Volatile private var adoptedPids: List<Int> = emptyList()

    fun logLine(s: String) = log.update { (it + s).takeLast(600) }

    // ---------- install ----------

    suspend fun install() = withContext(Sandbox.dispatcher) {
        if (!paths.localSupported || !busy.compareAndSet(false, true)) return@withContext
        try {
            step("Preparing", null)
            paths.libDir.mkdirs()
            File(paths.nativeDir, "libtalloc.so").copyTo(File(paths.libDir, "libtalloc.so.2"), overwrite = true)

            if (!paths.rootfsReady) {
                val tgz = File(paths.downloads, "ubuntu-base.tar.gz")
                step("Downloading Ubuntu", 0f)
                Downloader.fetch(ROOTFS_URL, tgz, ROOTFS_SHA) { d, t -> step("Downloading Ubuntu", frac(d, t), mb(d, t)) }
                step("Unpacking Ubuntu", 0f)
                paths.rootfs.deleteRecursively()
                val r = TarExtractor.extract(tgz, paths.rootfs) { d, t -> step("Unpacking Ubuntu", frac(d, t)) }
                logLine("rootfs: ${r.files} files, skipped ${r.skipped}") // i18n-ignore
                configureRootfs()
                tgz.delete()
            } else {
                ensureRootDirs()
            }

            Vault.restore()
            installOpencode(OC_VERSION, OC_URL_OR(OC_VERSION), if (OC_VERSION == "1.19.4") OC_SHA else null)
            smokeTest()

            // the tools the agent needs from the first message: part of the setup, not a button
            step("Installing tools", null)
            val tools = installBootstrap { logLine(it) }
            if (tools != 0) error("Installing tools failed (exit $tools)")
            logLine("tools: exit $tools")
            tidy(force = true)

            prefs.runtimeReady = true
            state.value = RuntimeState.Stopped
        } catch (e: Throwable) {
            logLine("Install failed: ${e.message}") // i18n-ignore
            state.value = RuntimeState.InstallFailed(e.message ?: e.javaClass.simpleName)
        } finally {
            busy.set(false)
        }
    }

    /**
     * OpenCode broke (a damaged binary, an update cut off): download it again over the old one. Only the program
     * is replaced; Ubuntu and everything under /root (chats, projects, sign-ins, memory) stay as they are.
     */
    suspend fun reinstallOpencode() = withContext(Dispatchers.IO) {
        if (busy.get() || !paths.localSupported) return@withContext
        stopServer(byUser = false)
        kotlinx.coroutines.withTimeoutOrNull(15_000) { while (serverAlive) kotlinx.coroutines.delay(200) }
        logLine("Reinstalling OpenCode, chats and projects stay") // i18n-ignore
        install()
        if (state.value is RuntimeState.Stopped) startServer()
    }

    /** Stops the server, deletes the undo history (gigabytes after long tasks), starts it again. Chats stay. */
    suspend fun clearUndoHistory() = withContext(Dispatchers.IO) {
        val was = serverAlive
        stopServer(byUser = false)
        kotlinx.coroutines.withTimeoutOrNull(15_000) { while (serverAlive) kotlinx.coroutines.delay(200) }
        Storage.clearSnapshots(paths)
        logLine("Undo history cleared") // i18n-ignore
        if (was) startServer()
    }

    private fun OC_URL_OR(v: String) = ocUrl(v)

    private fun installOpencode(version: String, url: String, sha: String?) {
        val tgz = File(paths.downloads, "opencode-$version.tar.gz")
        step("Downloading OpenCode $version", 0f)
        Downloader.fetch(url, tgz, sha) { d, t -> step("Downloading OpenCode $version", frac(d, t), mb(d, t)) }
        step("Installing OpenCode", 0f)
        val tmp = File(paths.downloads, "oc-extract")
        tmp.deleteRecursively()
        TarExtractor.extract(tgz, tmp) { d, t -> step("Installing OpenCode", frac(d, t)) }
        val bin = tmp.walkTopDown().firstOrNull { it.isFile && it.name == "opencode" } ?: error("No opencode binary in the archive")
        paths.opencodeBin.parentFile?.mkdirs()
        paths.opencodeBin.delete()
        bin.copyTo(paths.opencodeBin, overwrite = true)
        paths.opencodeBin.setExecutable(true, false)
        tmp.deleteRecursively()
        tgz.delete()
        prefs.opencodeVersion = version
    }

    private suspend fun smokeTest() {
        step("Checking startup", null)
        suspend fun once(): Pair<Int, String> {
            val out = StringBuilder()
            val code = runGuest(listOf(OC_BIN, "--version"), timeoutSec = 120) { out.appendLine(it) }
            return code to out.toString()
        }
        var (code, out) = once()
        if (code != 0 || !Regex("\\d+\\.\\d+\\.\\d+").containsMatchIn(out)) {
            logLine("First launch failed (code $code), retrying with PROOT_NO_SECCOMP=1")
            prefs.noSeccomp = true
            val second = once()
            code = second.first; out = second.second
            if (code != 0 || !Regex("\\d+\\.\\d+\\.\\d+").containsMatchIn(out)) {
                prefs.noSeccomp = false
                error("opencode does not start in proot (code $code): ${out.trim().takeLast(400)}") // i18n-ignore
            }
        }
        logLine("opencode: ${out.trim()}")
    }

    /** Creates every directory from [BOOTSTRAP_DIRS]; safe to call again on an existing environment. */
    fun ensureRootDirs() = createGuestDirs(paths.rootfs)

    private fun configureRootfs() {
        fun w(guest: String, text: String) {
            val f = paths.host(guest)
            f.parentFile?.mkdirs()
            f.delete()
            f.writeText(text)
        }
        Dns.write(paths, Dns.servers(app))
        w("/etc/hosts", "127.0.0.1 localhost\n::1 localhost ip6-localhost\n")
        w("/etc/hostname", "opencode-mobile\n")
        // apt inside proot can't drop privileges to the _apt user. The rest keeps the image small:
        // no translated package descriptions, no recommends/suggests; Storage.slimApt drops .deb files.
        w(
            "/etc/apt/apt.conf.d/99proot",
            "APT::Sandbox::User \"root\";\n" +
                "Acquire::Retries \"3\";\n" +
                "Acquire::Languages \"none\";\n" +
                "APT::Install-Recommends \"false\";\n" +
                "APT::Install-Suggests \"false\";\n",
        )
        Storage.slimApt(paths)
        // The agent (or the user) can reclaim the space again after installing packages by hand.
        w("/usr/local/bin/cleanup-env", "#!/bin/sh\n" + APT_CLEAN.replace("; ", "\n") + "\n")
        paths.host("/usr/local/bin/cleanup-env").setExecutable(true, false)
        val pem = app.assets.open("cacert.pem").use { it.readBytes() }
        for (p in listOf("/etc/ssl/certs/ca-certificates.crt", "/etc/ssl/cert.pem")) {
            val f = paths.host(p); f.parentFile?.mkdirs(); f.delete(); f.writeBytes(pem)
        }
        ensureRootDirs()
        File(paths.rootfs, ".oc-configured").writeText("1")
    }

    private fun step(name: String, p: Float?, detail: String = "") {
        state.value = RuntimeState.Installing(name, p, detail)
    }
    private fun frac(d: Long, t: Long) = if (t > 0) (d.toFloat() / t).coerceIn(0f, 1f) else null
    private fun mb(d: Long, t: Long) = if (t > 0) "%.0f / %.0f MB".format(d / 1e6, t / 1e6) else "%.0f MB".format(d / 1e6)

    // ---------- run ----------

    /** Readiness and watchdog must probe the phone's own server, never a paired computer. */
    private val healthHttp by lazy {
        OkHttpClient.Builder().connectTimeout(2, TimeUnit.SECONDS).callTimeout(5, TimeUnit.SECONDS).build()
    }

    /** A busy or slow phone answers in seconds, not in five: watchdogs give it this long before calling it hung. */
    private val patientHealthHttp by lazy {
        OkHttpClient.Builder().connectTimeout(2, TimeUnit.SECONDS).callTimeout(10, TimeUnit.SECONDS).build()
    }

    /** null when the local server is not healthy yet or reports healthy:false. */
    private suspend fun localHealthVersion(patient: Boolean = false): String? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("http://127.0.0.1:${prefs.serverPort}/global/health")
            .header("Authorization", Credentials.basic("opencode", prefs.serverPassword))
            .build()
        (if (patient) patientHealthHttp else healthHttp).newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("health ${r.code}")
            val text = r.body?.string().orEmpty()
            val o = if (text.isBlank()) null else runCatching { OcJson.parseToJsonElement(text) as? JsonObject }.getOrNull()
            o?.takeIf { it.bool("healthy") == true }?.str("version")
        }
    }

    suspend fun supervise() = withContext(Sandbox.dispatcher) {
        val gen = Generation()
        gen.job = coroutineContext[Job]
        val previous = generation.getAndSet(gen)
        previous?.let { it.stop = true; it.job?.cancelAndJoin() }
        adoptedPids = emptyList()
        // the server may be started on an environment configured before this list existed
        ensureRootDirs()
        tidy()
        Storage.slimApt(paths)
        Dns.watch(app, paths)
        var failures = 0
        var windowStart = System.currentTimeMillis()
        while (isActive && !gen.stop) {
            // After an app update the previous server can still be alive on the same port. Adopt it
            // instead of spawning a second proot, which would exit with code 1 and restart forever.
            val existing = runCatching { localHealthVersion() }.getOrNull()
            if (existing != null) {
                process = null
                adoptedPids = runCatching { strays.find(prefs.serverPort).map { it.pid } }.getOrDefault(emptyList())
                state.value = RuntimeState.Running(existing)
                prefs.opencodeVersion = existing
                logLine("Attached to the server already running on port ${prefs.serverPort}")
                while (isActive && !gen.stop) {
                    delay(15_000)
                    if (runCatching { localHealthVersion() }.getOrNull() == null) break
                }
                adoptedPids = emptyList()
                if (gen.stop) break
            }
            state.value = RuntimeState.Starting
            runCatching { killStray() }
            freePort()
            if (gen.stop) break
            val cmd = proot.build(
                listOf(OC_BIN, "serve", "--hostname", "127.0.0.1", "--port", prefs.serverPort),
                cwd = "/root/work",
                extraEnv = mapOf(
                    "OPENCODE_SERVER_PASSWORD" to prefs.serverPassword,
                    "OPENCODE_DISABLE_AUTOUPDATE" to "true",
                ),
            )
            val pb = ProcessBuilder(cmd).redirectErrorStream(true)
            pb.environment().putAll(proot.env())
            val p = try { pb.start() } catch (e: Exception) {
                state.value = RuntimeState.Crashed("Could not start proot: ${e.message}")
                return@withContext
            }
            process = p
            if (gen.stop) { runCatching { p.destroy() }; if (process === p) process = null; break }
            val runLog = java.util.Collections.synchronizedList(mutableListOf<String>())
            val reader = launch {
                runCatching {
                    p.inputStream.bufferedReader().forEachLine {
                        logLine(it)
                        synchronized(runLog) { runLog.add(it); if (runLog.size > 200) runLog.removeAt(0) }
                    }
                }
            }
            try {
                var version: String? = null
                val deadline = System.currentTimeMillis() + 120_000
                while (isActive && p.isAlive && !gen.stop && System.currentTimeMillis() < deadline && version == null) {
                    val t0 = System.currentTimeMillis()
                    version = try { localHealthVersion() } catch (e: Exception) { android.util.Log.d("ocm-health", "err ${e.javaClass.simpleName} ${e.message}"); logLine("health: ${e.javaClass.simpleName} ${e.message}"); null }
                    android.util.Log.d("ocm-health", "version=$version in ${System.currentTimeMillis() - t0}ms")
                    if (version == null) delay(250)
                }
                if (version != null) {
                    state.value = RuntimeState.Running(version)
                    prefs.opencodeVersion = version
                    failures = 0
                }
                // Watchdog: the process is alive but not answering (hung), so restart it instead of waiting forever.
                val dog = launch {
                    var bad = 0
                    var busySince = 0L
                    val since = System.currentTimeMillis()
                    while (isActive && p.isAlive) {
                        val cpu = cpuTicks()
                        delay(15_000)
                        val ok = runCatching { kotlinx.coroutines.withTimeout(12_000) { localHealthVersion(patient = true) != null } }.getOrDefault(false)
                        // not answering but computing: it is chewing on something big (compacting a long chat, a huge file),
                        // and a restart would throw that away and start it over; ten minutes of that is a hang after all
                        val working = !ok && cpuTicks() - cpu > 100
                        busySince = if (!working) 0L else if (busySince == 0L) System.currentTimeMillis() else busySince
                        val patience = working && System.currentTimeMillis() - busySince < 600_000
                        if (patience && bad == 0) logLine("Server is busy, waiting for it") // i18n-ignore
                        bad = if (ok) 0 else if (patience) maxOf(bad, 1) else bad + 1
                        // never answered since this start: a weak phone can take minutes over its first request (reading from
                        // storage, little CPU), and killing it there started the same wait over and over (#43)
                        val loading = state.value !is RuntimeState.Running && System.currentTimeMillis() - since < 360_000
                        if (bad >= 4 && !loading) { logLine("Server stopped answering — restarting"); kill(p); break } // i18n-ignore
                    }
                }
                runInterruptible { p.waitFor() }
                dog.cancel()
            } finally {
                p.destroy()
                if (p.isAlive) { runCatching { p.waitFor(3, TimeUnit.SECONDS) }; if (p.isAlive) p.destroyForcibly() }
                // a new run may have started its own by now
                if (process === p) process = null
                // Let the reader drain the final lines before cancelling, so limit detection sees the real tail.
                runCatching { kotlinx.coroutines.withTimeoutOrNull(2_000) { reader.join() } }
                reader.cancel()
            }
            if (gen.stop) break
            val code = runCatching { p.exitValue() }.getOrDefault(-1)
            logLine("Server exited (code $code)") // i18n-ignore
            val now = System.currentTimeMillis()
            if (now - windowStart > 120_000) { failures = 0; windowStart = now }
            failures++
            val tail = synchronized(runLog) { runLog.takeLast(60).joinToString("\n") }
            if (Limits.isLimit(null, tail)) {
                val msg = "Free limit is used up. Open Settings → Providers and switch to another model."
                state.value = RuntimeState.Crashed(msg)
                runCatching { Graph.chats.toasts.tryEmit(I18n.t(msg)) }
                delay(60_000)
            } else {
                state.value = RuntimeState.Crashed("Server stopped (code $code). Restarting…")
                // don't give up: restart with a growing pause (up to 30 s) until the user stops the server
                delay((1500L * failures).coerceAtMost(30_000))
            }
        }
        if (generation.get() === gen) {
            adoptedPids = emptyList()
            state.value = RuntimeState.Stopped
        }
    }

    private val strays by lazy { Strays(android.os.Process.myPid(), android.os.Process.myUid(), app.packageName) }

    /**
     * Clears away what an earlier run left (see [Strays]) and waits until it is really gone: a server started a moment
     * too early found its port still taken.
     */
    private fun killStray() {
        repeat(20) { i ->
            val left = strays.find(prefs.serverPort)
            if (left.isEmpty()) return
            left.forEach {
                if (i == 0) logLine("Stopping what was left from before (pid ${it.pid}, ${it.args[0].substringAfterLast('/')})") // i18n-ignore
                android.os.Process.sendSignal(it.pid, 9)
            }
            Thread.sleep(100)
        }
    }

    /** The port is still taken after the cleanup: some other app has it, so the server moves to the next free one. */
    private suspend fun freePort() {
        val want = prefs.serverPort.toIntOrNull() ?: return
        repeat(10) { if (Strays.free(want)) return; delay(200) }
        val port = Strays.pick(want)
        if (port != want) { logLine("Port $want is taken by another app, using $port"); prefs.serverPort = port.toString() } // i18n-ignore
    }

    /** CPU ticks the local `opencode serve` process has burned so far. */
    private fun cpuTicks(): Long {
        val port = prefs.serverPort
        return File("/proc").listFiles()?.sumOf { d ->
            if (d.name.toIntOrNull() == null) return@sumOf 0L
            val args = runCatching { File(d, "cmdline").readText().split('\u0000') }.getOrNull() ?: return@sumOf 0L
            if ("serve" !in args || args.windowed(2).none { it[0] == "--port" && it[1] == port }) return@sumOf 0L
            // after the name in brackets: state is field 3, utime and stime are 14 and 15
            runCatching { File(d, "stat").readText().substringAfterLast(')').trim().split(' ').let { it[11].toLong() + it[12].toLong() } }.getOrDefault(0L)
        } ?: 0L
    }

    /** A hung proot may ignore the polite signal, and waiting for it would keep the server down for good. */
    private fun kill(p: Process) {
        p.destroy()
        if (!runCatching { p.waitFor(4, TimeUnit.SECONDS) }.getOrDefault(false)) p.destroyForcibly()
    }

    /**
     * Back in the app after hours away: the phone may have slept the server into a state where it is alive but
     * deaf. Ask it right away and restart it if it doesn't answer, instead of leaving the screen dead until
     * the watchdog's next minute.
     */
    fun checkNow() {
        if (userStopped || state.value !is RuntimeState.Running) return
        val p = process ?: return startServer()
        Graph.scope.launch(Dispatchers.IO) {
            // a server deep in a reply can be slow to answer: give it time, and never cut a reply that is
            // still running (that ended it with "All fibers interrupted"); the minute watchdog still catches a real hang
            repeat(3) { i ->
                if (runCatching { kotlinx.coroutines.withTimeout(12_000) { api.healthVersionOrThrow(patient = true) } }.isSuccess) return@launch
                if (Graph.chats.statuses.value.isNotEmpty()) return@launch
                if (i < 2) delay(2_000)
            }
            if (process === p && p.isAlive) { logLine("Server did not answer after the app came back, restarting"); kill(p) } // i18n-ignore
        }
    }

    /** The user stopped the server: then we don't start it when they come back to the app. */
    var userStopped: Boolean
        get() = prefs.serverStoppedByUser
        set(value) { prefs.serverStoppedByUser = value }

    /** The server process is still alive (after stopServer it doesn't exit right away). */
    val serverAlive get() = process != null || adoptedPids.isNotEmpty()

    /** A stop was requested and no newer supervise() run has taken over yet. */
    val stopPending get() = generation.get()?.stop == true

    fun requestStop() {
        generation.get()?.stop = true
        process?.destroy()
        killAdopted()
    }

    private fun killAdopted() {
        val pids = adoptedPids
        adoptedPids = emptyList()
        pids.forEach { runCatching { android.os.Process.sendSignal(it, 9) } }
    }

    /** Start the server through a foreground service, otherwise Android kills the process in the background. */
    fun startServer() {
        val s = state.value
        if (!paths.localSupported || busy.get()) return
        if (s is RuntimeState.NotInstalled || s is RuntimeState.Installing || s is RuntimeState.InstallFailed) return
        userStopped = false
        resting = false
        ContextCompat.startForegroundService(app, Intent(app, ServerService::class.java).setAction(ServerService.ACTION_START))
    }

    /**
     * [byUser] is true only when the user asked to stop (the Stop button, the notification): then reopening the
     * app keeps it stopped. Internal stops (backup, updater, .env) must not set that flag, otherwise a process
     * that dies in the middle leaves the app stuck on "Tap to start" instead of autostarting.
     */
    fun stopServer(byUser: Boolean = true) {
        if (byUser) userStopped = true
        requestStop()
        app.stopService(Intent(app, ServerService::class.java))
        if (state.value !is RuntimeState.NotInstalled) state.value = RuntimeState.Stopped
        Graph.scope.launch(Dispatchers.IO) { delay(3_000); if (userStopped && process == null) runCatching { killStray() } }
    }

    /** The server went to rest by itself: coming back to the app starts it, whatever "Start with the app" says. */
    @Volatile var resting = false
        private set

    /** Something still needs the server with the app closed: work in a chat, a connector, a task by the clock, a command. */
    fun needed(): Boolean = Graph.chats.statuses.value.isNotEmpty() || Graph.chats.stalled.value.isNotEmpty() || guests.get() > 0 ||
        Integrations.running.values.any { it.isAlive } ||
        Scheduler.tasks.value.any { it.enabled }

    /** The app was swiped away and nothing is left to do: the server stops until it is opened again. */
    fun rest() {
        logLine("Nothing to do and the app is closed, stopping the server") // i18n-ignore
        resting = true
        requestStop()
        app.stopService(Intent(app, ServerService::class.java))
        state.value = RuntimeState.Stopped
        Graph.scope.launch(Dispatchers.IO) { delay(3_000); if (process == null && state.value is RuntimeState.Stopped) runCatching { killStray() } }
    }

    /** Commands of the app's own running inside Ubuntu (a backup, a download, the Terminal screen). */
    private val guests = java.util.concurrent.atomic.AtomicInteger()

    /** Stop and start again from the app scope: leaving the screen that asked must not cancel the start. */
    fun restartServer() {
        stopServer(byUser = false)
        Graph.scope.launch { delay(1200); startServer() }
    }

    /** A long-running process inside Ubuntu (the updater's test server); the caller stops it. */
    fun startGuest(argv: List<String>, cwd: String, extraEnv: Map<String, String>, logTo: File): Process {
        val pb = ProcessBuilder(proot.build(argv, cwd, extraEnv)).redirectErrorStream(true).redirectOutput(logTo)
        pb.environment().putAll(proot.env())
        return pb.start()
    }

    /** Run a command inside Ubuntu (installing git and so on). */
    suspend fun runGuest(
        argv: List<String>,
        cwd: String = "/root",
        timeoutSec: Long = 900,
        extraEnv: Map<String, String> = emptyMap(),
        onLine: (String) -> Unit = {},
    ): Int = withContext(Sandbox.dispatcher) {
        val pb = ProcessBuilder(proot.build(argv, cwd, extraEnv)).redirectErrorStream(true)
        pb.environment().putAll(proot.env())
        val p = pb.start()
        guests.incrementAndGet()
        val rd = launch { runCatching { p.inputStream.bufferedReader().forEachLine { onLine(it); logLine(it) } } }
        val done = try { runInterruptible { p.waitFor(timeoutSec, TimeUnit.SECONDS) } } finally { guests.decrementAndGet(); if (p.isAlive) p.destroyForcibly() }
        if (!done) { rd.cancel(); return@withContext -1 }
        rd.join()
        p.exitValue()
    }

    /** The small bootstrap from tools/bootstrap.sh: bash, git for the Git panel and undo, TLS roots, curl, zip, BusyBox, archives. */
    suspend fun installBootstrap(onLine: (String) -> Unit): Int {
        val script = "apt-get update && apt-get install -y --no-install-recommends $BOOTSTRAP_PKGS"
        return runGuest(listOf("/bin/bash", "-lc", script), onLine = onLine)
    }

    /**
     * git, ripgrep and the like: without them the agent in Ubuntu is nearly useless. Compilers (gcc, g++, make,
     * about 250 MB) only when asked. Old uncompressed package lists go first, so the new ones are gzipped.
     */
    suspend fun installDevTools(compilers: Boolean = false, onLine: (String) -> Unit): Int {
        Storage.slimApt(paths)
        val pkgs = if (compilers) "build-essential" else "git ripgrep curl ca-certificates openssh-client unzip less nano python3" // i18n-ignore
        val script = "rm -rf /var/lib/apt/lists/* && apt-get update && apt-get install -y --no-install-recommends $pkgs; rc=\$?; apt-get clean; exit \$rc"
        return runGuest(listOf("/bin/bash", "-lc", script), onLine = onLine).also {
            Toolbox.forget()
            if (it == 0) { if (compilers) prefs.compilersUpdated = System.currentTimeMillis() else prefs.devToolsUpdated = System.currentTimeMillis() }
        }
    }

    /**
     * One-time cleanup for environments installed before the lean setup, and after apt work.
     * The marker keeps it from running on every server start; [force] skips it.
     */
    suspend fun tidy(force: Boolean = false): Unit = withContext(Sandbox.dispatcher) {
        if (!paths.rootfsReady) return@withContext
        val marker = File(paths.rootfs, ".oc-lean")
        if (!force && (busy.get() || marker.exists())) return@withContext
        runCatching {
            val rc = runGuest(listOf("/bin/bash", "-lc", APT_CLEAN), timeoutSec = 120) { logLine("cleanup: $it") }
            if (rc == 0) marker.writeText("1") else logLine("cleanup: exit $rc")
        }.onFailure { logLine("cleanup: ${it.message}") }
        Unit
    }

    /** Deletes the environment on the sandbox threads: the UI keeps drawing while the tree goes. */
    suspend fun resetRuntime() = withContext(Sandbox.dispatcher) {
        if (!busy.compareAndSet(false, true)) return@withContext
        try {
            stopServer(byUser = false)
            Vault.save()
            paths.rootfs.deleteRecursively()
            paths.downloads.deleteRecursively()
            prefs.runtimeReady = false
        } finally {
            state.value = RuntimeState.NotInstalled
            busy.set(false)
        }
    }
}
