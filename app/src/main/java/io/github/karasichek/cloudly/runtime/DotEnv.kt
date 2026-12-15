package io.github.karasichek.cloudly.runtime

import java.io.File

/**
 * The user's own environment file at /root/.env: KEY=value lines, optional `export`,
 * comments, single or double quotes. It is read for every command in Ubuntu and for
 * `opencode serve`, so variables reach both the agent and plain shell commands.
 */
object DotEnv {
    fun file(paths: RuntimePaths): File = File(paths.rootfs, "root/.env")

    fun read(paths: RuntimePaths): Map<String, String> =
        runCatching { parse(file(paths).readText()) }.getOrDefault(emptyMap())

    fun parse(text: String): Map<String, String> = buildMap {
        text.removePrefix("\uFEFF").lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isBlank() || line.startsWith("#")) return@forEach
            val body = if (line.startsWith("export ")) line.removePrefix("export ").trimStart() else line
            val eq = body.indexOf('=')
            if (eq <= 0) return@forEach
            val key = body.substring(0, eq).trim()
            if (!key.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) return@forEach
            put(key, value(body.substring(eq + 1).trim()))
        }
    }

    /** The value after `=`: quoted text (with an optional trailing comment) or plain text up to ` #`. */
    private fun value(raw: String): String {
        if (raw.startsWith("\"")) {
            val end = closingDoubleQuote(raw)
            if (end > 0) return raw.substring(1, end)
                .replace("\\n", "\n").replace("\\t", "\t")
                .replace("\\\"", "\"").replace("\\\\", "\\")
        }
        if (raw.startsWith("'")) {
            val end = raw.indexOf('\'', 1)
            if (end > 0) return raw.substring(1, end)
        }
        return raw.substringBefore(" #").trimEnd()
    }

    private fun closingDoubleQuote(raw: String): Int {
        var i = 1
        while (i < raw.length) {
            when (raw[i]) {
                '\\' -> i += 2
                '"' -> return i
                else -> i++
            }
        }
        return -1
    }
}
