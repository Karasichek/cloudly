package io.github.karasichek.cloudly.runtime

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/** What the local Ubuntu takes on the phone, in bytes, split the way a person thinks about it. */
data class StorageUse(val opencode: Long, val previous: Long, val aptCache: Long, val home: Long, val system: Long, val snapshots: Long = 0, val caches: Long = 0) {
    val total get() = opencode + previous + aptCache + home + system + snapshots + caches
    /** What [Storage.clean] can give back without touching chats or files. */
    val freeable get() = previous + aptCache + caches
}

/**
 * Keeps the install small: apt drops downloaded packages and keeps its lists compressed, the previous
 * OpenCode goes after a few days of the new one working, and Server settings shows where the space went.
 */
object Storage {
    /** apt inside Ubuntu: no .deb kept after installing, package lists stay gzipped (about a fifth of the size). */
    const val APT_SLIM = "APT::Keep-Downloaded-Packages \"false\";\n" +
        "Binary::apt::APT::Keep-Downloaded-Packages \"false\";\n" +
        "APT::Install-Recommends \"false\";\n" +
        "APT::Install-Suggests \"false\";\n" +
        "Acquire::GzipIndexes \"true\";\n" +
        "Acquire::CompressionTypes::Order:: \"gz\";\n" +
        "DPkg::Post-Invoke { \"rm -f /var/cache/apt/archives/*.deb /var/cache/apt/archives/partial/*.deb /var/cache/apt/*.bin || true\"; };\n"

    /** Download caches inside Ubuntu that tools fill again by themselves (not OpenCode's own, its providers live there). */
    val CACHES = listOf("/root/.cache/pip", "/root/.npm/_cacache", "/root/.bun/install/cache", "/root/.cache/node-gyp", "/root/.cache/go-build")

    /** Where OpenCode keeps its per-project snapshots (git copies of the files, for undo). */
    const val SNAPSHOTS = "/root/.local/share/opencode/snapshot"

    /** Writes [APT_SLIM] when it is missing or older; cheap, so it runs on every server start. */
    fun slimApt(paths: RuntimePaths) {
        runCatching {
            val f = paths.host("/etc/apt/apt.conf.d/99cloudly-slim")
            if (f.isFile && f.readText() == APT_SLIM) return
            f.parentFile?.mkdirs(); f.writeText(APT_SLIM)
        }
    }

    fun measure(paths: RuntimePaths): StorageUse {
        val root = paths.rootfs
        val oc = size(paths.opencodeBin) + size(File(paths.opencodeBin.parentFile, "opencode.next"))
        val prev = size(File(paths.opencodeBin.parentFile, "opencode.prev"))
        val apt = size(paths.host("/var/cache/apt")) + size(paths.host("/var/lib/apt/lists"))
        // OpenCode's copies of the projects for undoing its edits: they grow with every task and can take gigabytes
        val snaps = size(paths.host(SNAPSHOTS))
        // download caches of pip, npm, bun and the app's own (opened files, shared pictures): all come back when needed
        val guestCaches = CACHES.sumOf { size(paths.host(it)) }
        val caches = guestCaches + size(io.github.karasichek.cloudly.Graph.app.cacheDir)
        val home = size(paths.host("/root")) - snaps - guestCaches
        val all = size(root) + size(paths.downloads)
        return StorageUse(oc, prev, apt, home, (all - oc - prev - apt - home - snaps - guestCaches).coerceAtLeast(0), snaps, caches)
    }

    /** Deletes OpenCode's undo history (its project snapshots). The server must be stopped: it writes there. */
    fun clearSnapshots(paths: RuntimePaths) { deleteTree(paths.host(SNAPSHOTS)) }

    /**
     * Deletes the previous OpenCode, apt's downloaded packages and lists (the next install fetches them
     * again), and what an interrupted update left behind. Chats, projects and settings stay.
     */
    fun clean(paths: RuntimePaths) {
        File(paths.opencodeBin.parentFile, "opencode.prev").delete()
        File(paths.opencodeBin.parentFile, "opencode.swap").delete()
        paths.host("/var/cache/apt").listFiles()?.forEach { if (it.isFile) it.delete() }
        paths.host("/var/cache/apt/archives").listFiles()?.forEach { if (it.isFile && it.name.endsWith(".deb")) it.delete() }
        paths.host("/var/cache/apt/archives/partial").listFiles()?.forEach { it.delete() }
        paths.host("/var/lib/apt/lists").listFiles()?.forEach { if (it.isFile && it.name != "lock") it.delete() }
        paths.host("/var/lib/apt/lists/partial").listFiles()?.forEach { it.delete() }
        paths.host("/root/.oc-smoke").deleteRecursively()
        paths.downloads.listFiles()?.forEach(::deleteTree)
        CACHES.forEach { deleteTree(paths.host(it)) }
        io.github.karasichek.cloudly.Graph.app.cacheDir.listFiles()?.forEach(::deleteTree)
    }

    /** Deletes a folder tree, leaving symlinks alone: the rootfs and the chat folders may link the user's files. */
    fun deleteTree(f: File) {
        if (runCatching { Files.isSymbolicLink(f.toPath()) }.getOrDefault(false)) { f.delete(); return }
        if (f.isDirectory) f.listFiles()?.forEach(::deleteTree)
        f.delete()
    }

    /** Bytes under [f] without following links: the rootfs is full of them, and proot's hard links are links too. */
    fun size(f: File): Long {
        if (!f.exists()) return 0
        var n = 0L
        runCatching {
            Files.walkFileTree(f.toPath(), object : SimpleFileVisitor<Path>() {
                override fun visitFile(file: Path, a: BasicFileAttributes): FileVisitResult { if (a.isRegularFile) n += a.size(); return FileVisitResult.CONTINUE }
                override fun visitFileFailed(file: Path, e: IOException) = FileVisitResult.CONTINUE
            })
        }
        return n
    }
}
