package io.github.karasichek.cloudly.data

import io.github.karasichek.cloudly.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reviewing the agent's edits per file: "Keep" just marks the file as reviewed,
 * "Undo" returns the file to how it was before the edits. If the server gave the old content (before), write it,
 * otherwise revert the patch: each @@ block is found in the file and changed back. Only for the server on the phone.
 */
object Review {
    /** A file in Ubuntu by its path from the diff: absolute or relative to the session folder. */
    private fun target(directory: String?, file: String): File {
        val guest = if (file.startsWith("/")) file else (directory ?: "/root").trimEnd('/') + "/" + file
        // The path comes from the server diff: it must not point outside the guest rootfs.
        return Graph.paths.safeHost(guest) ?: error("Path is outside the guest: $file")
    }

    suspend fun undo(directory: String?, file: String, before: String?, patch: String?): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val f = target(directory, file)
            when {
                before != null -> if (before.isEmpty() && patchCreates(patch)) f.delete() else f.writeText(before)
                patch != null -> {
                    if (patchCreates(patch)) { f.delete(); return@runCatching }
                    f.writeText(reverse(f.readText(), patch))
                }
                else -> error("No change data for $file")
            }
        }
    }

    private fun patchCreates(patch: String?) = patch != null && patch.lineSequence().any { it.startsWith("--- /dev/null") } // i18n-ignore

    private class Hunk(val newStart: Int) {
        val now = mutableListOf<String>()
        val was = mutableListOf<String>()
    }

    /** Reverts a unified diff: finds each block (+ and context) in the "after" text and puts "before" (- and context) in its place. */
    fun reverse(after: String, patch: String): String {
        var lines = after.split("\n").toMutableList()
        val hunks = ArrayList<Hunk>()
        val header = Regex("@@ -(\\d+)(?:,(\\d+))? \\+(\\d+)(?:,(\\d+))? @@")
        var cur: Hunk? = null
        for (l in patch.lines()) {
            when {
                l.startsWith("@@") -> {
                    cur?.let { hunks += it }
                    cur = Hunk(header.find(l)?.groupValues?.getOrNull(3)?.toIntOrNull() ?: 1)
                }
                cur == null || l.startsWith("+++") || l.startsWith("---") || l.startsWith("\\") -> {}
                l.startsWith("+") -> cur!!.now += l.substring(1)
                l.startsWith("-") -> cur!!.was += l.substring(1)
                else -> { val t = if (l.startsWith(" ")) l.substring(1) else l; cur!!.now += t; cur!!.was += t }
            }
        }
        cur?.let { hunks += it }
        // from the end, so line numbers above don't shift
        for (h in hunks.reversed()) {
            val at = locate(lines, h)
            lines = (lines.subList(0, at) + h.was + lines.subList(at + h.now.size, lines.size)).toMutableList()
        }
        return lines.joinToString("\n")
    }

    private fun locate(lines: List<String>, h: Hunk): Int {
        val max = (lines.size - h.now.size).coerceAtLeast(0)
        val at = (h.newStart - 1).coerceIn(0, max)
        if (lines.subList(at, at + h.now.size) == h.now) return at
        // the hunk moved: only a single match anywhere is safe to undo
        val found = (0..max).filter { lines.subList(it, it + h.now.size) == h.now }
        if (found.size == 1) return found[0]
        error("The file changed since, can't undo safely")
    }
}
