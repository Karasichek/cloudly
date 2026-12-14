package io.github.karasichek.cl0udly.data

import io.github.karasichek.cl0udly.Graph
import org.json.JSONObject
import java.io.File

/**
 * A backup of what must not be lost: the account sign-in (auth.json), memory and rules.
 * Lives next to the rootfs but outside it: reinstalling the environment or "Reset runtime" doesn't touch it,
 * and Android Auto Backup brings it back after the app is reinstalled.
 */
object Vault {
    private val root get() = File(Graph.paths.rootfs.parentFile, "vault")
    private const val AUTH = "root/.local/share/opencode/auth.json"
    private const val RULES = "root/.config/opencode/AGENTS.md" // i18n-ignore
    private const val CONFIG = "root/.config/opencode/opencode.jsonc"
    private const val MEMORY = "root/memory"

    private fun copyIfNewer(from: File, to: File) {
        if (!from.isFile) return
        if (to.isFile && to.length() == from.length() && to.lastModified() >= from.lastModified()) return
        to.parentFile?.mkdirs()
        from.copyTo(to, overwrite = true)
        to.setLastModified(from.lastModified())
    }

    private fun memoryFiles(base: File): List<Pair<File, String>> =
        base.walkTopDown().filter { it.isFile }.map { it to "$MEMORY/${it.relativeTo(base).path}" }.toList()

    /** From the rootfs to the vault. An empty or broken auth.json doesn't overwrite a good copy. */
    fun save() {
        runCatching {
            val rf = Graph.paths.rootfs
            val auth = File(rf, AUTH)
            if (auth.isFile && auth.length() > 2 && runCatching { JSONObject(auth.readText()).length() > 0 }.getOrDefault(false)) copyIfNewer(auth, File(root, AUTH))
            copyIfNewer(File(rf, RULES), File(root, RULES))
            copyIfNewer(File(rf, CONFIG), File(root, CONFIG))
            memoryFiles(File(rf, MEMORY)).forEach { (f, rel) -> copyIfNewer(f, File(root, rel)) }
        }
    }

    /** From the vault to the rootfs: what is missing or older there (after reinstalling the environment). */
    fun restore() {
        runCatching {
            val rf = Graph.paths.rootfs
            fun back(rel: String) { copyIfNewer(File(root, rel), File(rf, rel)) }
            back(AUTH); back(RULES); back(CONFIG)
            memoryFiles(File(root, MEMORY)).forEach { (v, rel) -> back(rel) }
        }
    }

    /** Explicit sign-out: wipe the copy too, otherwise the sign-in would come back after a runtime reset. */
    fun forgetAccount() { runCatching { File(root, AUTH).delete() } }

    /** The "signed in" flag in settings comes from what's actually saved on the server; the flag itself is never reset. */
    fun reconcileAccount() {
        runCatching {
            if (Graph.prefs.signedIn.isNotBlank()) return
            val f = File(Graph.paths.rootfs, AUTH)
            if (!f.isFile) return
            val keys = JSONObject(f.readText()).keys().asSequence().toSet()
            val m = when {
                "github-copilot" in keys -> "github"
                keys.any { it == "opencode" || it == "opencode-go" || it == "google" || it == "groq" || it == "openrouter" } -> "key"
                else -> ""
            }
            if (m.isNotEmpty()) { Graph.prefs.signedIn = m; Graph.prefs.loginSeen = true }
        }
    }
}
