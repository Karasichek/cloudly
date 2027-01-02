package io.github.karasichek.sprout.data

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.coroutines.resume

/**
 * Bridge between the agent and the phone. The OpenCode server lives in the environment on this same phone,
 * so the app runs a small HTTP server on 127.0.0.1:
 *  - /mcp: the "phone" MCP server (Streamable HTTP, JSON responses only): notifications, clipboard,
 *    camera, "Downloads", links, apps (list/open), share, previews;
 *  - /preview/<token>/<path>: serves project files for the site preview in the built-in browser;
 *  - /llm/<token>/<provider>/…: pass-through to Pollinations/Copilot that repairs their tool calls (ToolCallFix).
 * Other apps can see localhost too, so everything is locked with a random token.
 */
object PhoneBridge {
    // the debug build sits next to the release one, so it has its own ports
    val PORT = if (io.github.karasichek.sprout.BuildConfig.DEBUG) 4197 else 4097
    const val NAME = "phone"

    @Volatile private var server: ServerSocket? = null

    val token: String
        get() = Graph.prefs.phoneToken.ifBlank {
            val b = ByteArray(18).also { SecureRandom().nextBytes(it) }
            b.joinToString("") { "%02x".format(it) }.also { Graph.prefs.phoneToken = it }
        }

    /** A page that can see this token in its URL must not be able to call /mcp with it. */
    val previewToken: String
        get() {
            var p = Graph.prefs.previewToken
            if (p.isBlank() || p == token) {
                do {
                    val b = ByteArray(18).also { SecureRandom().nextBytes(it) }
                    p = b.joinToString("") { "%02x".format(it) }
                } while (p == token)
                Graph.prefs.previewToken = p
            }
            return p
        }

    fun previewUrl(guestPath: String) = "http://127.0.0.1:$PORT/preview/$previewToken/" + guestPath.trimStart('/')

    fun start() {
        if (server != null) return
        val s = runCatching { ServerSocket(PORT, 16, InetAddress.getByName("127.0.0.1")) }.getOrNull() ?: return
        server = s
        thread(name = "phone-bridge", isDaemon = true) {
            while (!s.isClosed) {
                val c = runCatching { s.accept() }.getOrNull() ?: continue
                thread(isDaemon = true) { runCatching { c.use { serve(it) } } }
            }
        }
    }

    // ---------- registration in OpenCode ----------

    /** Syncs the mcp.phone entry in the global config with the setting. Writes only if something changed. */
    suspend fun register() {
        if (Graph.devices.isRemote) return
        val on = Graph.prefs.phoneTools
        val url = "http://127.0.0.1:$PORT/mcp"
        val cfgFile = Graph.paths.host("/root/.config/opencode/opencode.jsonc")
        val cur = runCatching { org.json.JSONObject(cfgFile.readText()).optJSONObject("mcp")?.optJSONObject(NAME) }.getOrNull()
        val same = cur != null && cur.optString("url") == url && cur.optBoolean("enabled", true) == on &&
            cur.optJSONObject("headers")?.optString("Authorization") == "Bearer $token"
        FreeModels.routeThroughFix()
        runCatching { FreeModels.retirePollinations() }
        runCatching { CustomProviders.markThinking() }
        // the agent learns the integration format before anyone asks it for a bot
        Integrations.installSkill()
        if (same || (cur == null && !on)) return
        val block = buildJsonObject {
            put("type", "remote"); put("url", url); put("enabled", on)
            putJsonObject("headers") { put("Authorization", "Bearer $token") }
        }
        runCatching { Graph.api.patchGlobalConfig(buildJsonObject { putJsonObject("mcp") { put(NAME, block) } }) }
        runCatching { if (on) Graph.api.mcpConnect(NAME) else Graph.api.mcpDisconnect(NAME) }
    }

    // ---------- HTTP ----------

    private fun serve(sock: Socket) {
        sock.soTimeout = 30_000
        val inp = BufferedInputStream(sock.getInputStream())
        val head = readHead(inp) ?: return
        val lines = head.split("\r\n")
        val (method, rawPath) = lines.first().split(" ").let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "/") }
        val headers = lines.drop(1).mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.substring(0, it).trim().lowercase() to l.substring(it + 1).trim() } }.toMap()
        val out = sock.getOutputStream()
        val maxLen = if (rawPath.startsWith("/llm/")) 32_000_000 else 8_000_000
        val len = headers["content-length"]?.let { it.toIntOrNull()?.takeIf { n -> n in 0..maxLen } ?: return respond(out, 413, "text/plain", ByteArray(0)) } ?: 0
        val body = ByteArray(len).also { var off = 0; while (off < len) { val n = inp.read(it, off, len - off); if (n < 0) break; off += n } }
        val path = rawPath.substringBefore('?')
        val pt = previewToken
        when {
            path == "/mcp" && method == "POST" -> {
                if (pt == token || headers["authorization"] != "Bearer $token") return respond(out, 401, "text/plain", "unauthorized".toByteArray())
                val reply = runCatching { handleRpc(String(body)) }.getOrElse { rpcError(JsonNull, -32700, it.message ?: "parse error") }
                if (reply == null) respond(out, 202, "text/plain", ByteArray(0))
                else respond(out, 200, "application/json", reply.toString().toByteArray())
            }
            path == "/mcp" -> respond(out, 405, "text/plain", ByteArray(0), "Allow: POST\r\n")
            path.startsWith("/llm/$token/") -> {
                val rest = rawPath.removePrefix("/llm/$token/")
                ToolCallFix.forward(out, method, rest.substringBefore('/'), "/" + rest.substringAfter('/', ""), headers, body)
            }
            path.startsWith("/preview/$pt/") && method == "GET" -> servePreview(out, Uri.decode(path.removePrefix("/preview/$pt")))
            else -> respond(out, 404, "text/plain", "not found".toByteArray())
        }
    }

    private fun readHead(inp: BufferedInputStream): String? {
        val buf = ByteArrayOutputStream()
        var last4 = 0
        while (true) {
            val b = inp.read(); if (b < 0) return null
            buf.write(b); last4 = (last4 shl 8) or b
            if (last4 == 0x0d0a0d0a) return buf.toString(Charsets.ISO_8859_1.name()).trimEnd()
            if (buf.size() > 32_000) return null
        }
    }

    private fun respond(out: OutputStream, code: Int, type: String, body: ByteArray, extra: String = "") =
        respond(out, code, type, body.size.toLong(), body.inputStream(), extra)

    private fun respond(out: OutputStream, code: Int, type: String, length: Long, body: InputStream, extra: String = "") {
        val reason = mapOf(200 to "OK", 202 to "Accepted", 401 to "Unauthorized", 404 to "Not Found", 405 to "Method Not Allowed", 413 to "Payload Too Large")[code] ?: "OK"
        out.write(("HTTP/1.1 $code $reason\r\nContent-Type: $type\r\nContent-Length: $length\r\nCache-Control: no-store\r\n${extra}Connection: close\r\n\r\n").toByteArray())
        body.use { it.copyTo(out) }; out.flush()
    }

    private val mime = mapOf(
        "html" to "text/html; charset=utf-8", "htm" to "text/html; charset=utf-8", "css" to "text/css; charset=utf-8",
        "js" to "text/javascript; charset=utf-8", "mjs" to "text/javascript; charset=utf-8", "json" to "application/json",
        "svg" to "image/svg+xml", "png" to "image/png", "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "gif" to "image/gif",
        "webp" to "image/webp", "ico" to "image/x-icon", "woff" to "font/woff", "woff2" to "font/woff2", "ttf" to "font/ttf",
        "txt" to "text/plain; charset=utf-8", "md" to "text/plain; charset=utf-8", "mp3" to "audio/mpeg", "mp4" to "video/mp4",
    )

    private fun servePreview(out: OutputStream, guest: String) {
        val full = "/" + guest.trimStart('/')
        val roots = listOf(Graph.prefs.currentDir, CHAT_DIR).mapNotNull { Graph.paths.safeHost(it)?.canonicalFile }
        val f = Graph.paths.safeHost(full)?.canonicalFile ?: return respond(out, 404, "text/plain", ByteArray(0))
        if (roots.none { f.path.startsWith(it.path + File.separator) }) return respond(out, 404, "text/plain", ByteArray(0))
        var file = f
        if (file.isDirectory) file = File(file, "index.html")
        if (!file.isFile) return respond(out, 404, "text/plain", "not found".toByteArray())
        respond(out, 200, mime[file.extension.lowercase()] ?: "application/octet-stream", file.length(), file.inputStream())
    }

    // ---------- MCP ----------

    private fun rpcResult(id: JsonElement, result: JsonObject) = buildJsonObject { put("jsonrpc", "2.0"); put("id", id); put("result", result) }
    private fun rpcError(id: JsonElement, code: Int, msg: String) = buildJsonObject {
        put("jsonrpc", "2.0"); put("id", id); putJsonObject("error") { put("code", code); put("message", msg) }
    }

    private fun handleRpc(text: String): JsonElement? {
        val el = io.github.karasichek.sprout.api.OcJson.parseToJsonElement(text)
        return if (el is JsonArray) el.mapNotNull { one(it.jsonObject) }.takeIf { it.isNotEmpty() }?.let(::JsonArray) else one(el.jsonObject)
    }

    private fun one(req: JsonObject): JsonObject? {
        val id = req["id"] ?: return null // notification: no response needed
        val params = req["params"] as? JsonObject ?: JsonObject(emptyMap())
        return when (req["method"]?.jsonPrimitive?.content) {
            "initialize" -> rpcResult(id, buildJsonObject {
                put("protocolVersion", params["protocolVersion"] ?: JsonPrimitive("2025-03-26"))
                putJsonObject("capabilities") { putJsonObject("tools") { put("listChanged", false) } }
                putJsonObject("serverInfo") { put("name", "opencode-mobile-phone"); put("version", "1.0") }
                put("instructions", "Tools that act on the user's Android phone, which also runs this OpenCode server. Use them when the user asks for something on the phone itself: notifications, the clipboard, photos, saving files to Downloads, opening links, opening other apps, previewing a site, driving the app's browser (browser_*) or seeing the screen the user shared with the assistant (assist_screenshot).")
            })
            "ping" -> rpcResult(id, JsonObject(emptyMap()))
            "tools/list" -> rpcResult(id, buildJsonObject {
                putJsonArray("tools") {
                    enabledTools().forEach { t -> add(buildJsonObject { put("name", t.name); put("description", t.desc); put("inputSchema", t.schema) }) }
                }
            })
            "tools/call" -> {
                val name = params["name"]?.jsonPrimitive?.content
                val t = enabledTools().firstOrNull { it.name == name } ?: return rpcError(id, -32602, "Unknown or disabled tool: $name")
                val args = params["arguments"] as? JsonObject ?: JsonObject(emptyMap())
                val res = runCatching { runBlocking { t.run(args) } }
                val value: Any = res.getOrElse { it.message ?: it.toString() }
                rpcResult(id, buildJsonObject {
                    putJsonArray("content") {
                        if (value is ByteArray) add(buildJsonObject {
                            put("type", "image"); put("mimeType", "image/png")
                            put("data", android.util.Base64.encodeToString(value, android.util.Base64.NO_WRAP))
                        }) else add(buildJsonObject { put("type", "text"); put("text", value.toString()) })
                    }
                    if (res.isFailure) put("isError", true)
                })
            }
            else -> rpcError(id, -32601, "Method not found")
        }
    }

    // ---------- tools ----------

    class Tool(val name: String, val title: String, val desc: String, val schema: JsonObject, val run: suspend (JsonObject) -> Any)

    private fun schema(required: List<String> = emptyList(), vararg props: Pair<String, Pair<String, String>>) = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { props.forEach { (k, v) -> putJsonObject(k) { put("type", v.first); put("description", v.second) } } }
        if (required.isNotEmpty()) putJsonArray("required") { required.forEach { add(JsonPrimitive(it)) } }
    }

    /** Dev servers often listen on 127.0.0.1 only; the WebView may resolve localhost to ::1 first. */
    private fun httpTarget(t: String) = t.replace("://localhost", "://127.0.0.1").replace("://0.0.0.0", "://127.0.0.1")

    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.takeIf { it.isString || it.content != "null" }?.content
    private fun JsonObject.i(k: String) = (this[k] as? JsonPrimitive)?.intOrNull ?: s(k)?.toDoubleOrNull()?.toInt()

    private val ctx: Context get() = Graph.app

    private fun needOpen() { if (!Graph.chats.foreground) error("Android only allows this while OpenCode is open on the screen. Ask the user to open the app and try again.") }

    val all: List<Tool> by lazy {
        listOf(
            Tool("notify", "Notification", "Show a notification on the phone right now.",
                schema(listOf("text"), "title" to ("string" to "Short title"), "text" to ("string" to "The message"))) { a ->
                notify(a.s("title") ?: "OpenCode", a.s("text").orEmpty(), (System.nanoTime() and 0xffffff).toInt())
                "Shown."
            },
            Tool("clipboard_read", "Read clipboard", "Read the text currently on the phone's clipboard.", schema()) {
                needOpen()
                withContext(Dispatchers.Main) {
                    ctx.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()
                }?.takeIf { it.isNotEmpty() } ?: "The clipboard is empty."
            },
            Tool("clipboard_write", "Copy to clipboard", "Put text on the phone's clipboard so the user can paste it anywhere.",
                schema(listOf("text"), "text" to ("string" to "Text to copy"))) { a ->
                withContext(Dispatchers.Main) { ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("OpenCode", a.s("text").orEmpty())) }
                "Copied."
            },
            Tool("take_photo", "Camera", "Open the camera so the user takes a photo; returns the path of the saved JPEG, which you can then read.",
                schema(emptyList(), "save_to" to ("string" to "Folder to save into (default /root/outbox/photos)"))) { a -> takePhoto(a.s("save_to") ?: "/root/outbox/photos") },
            Tool("save_to_downloads", "Downloads", "Copy a file from this environment into the phone's Downloads folder so the user can open or share it.",
                schema(listOf("path"), "path" to ("string" to "Absolute path of the file"))) { a -> saveToDownloads(a.s("path") ?: error("path is required")) },
            Tool("open_url", "Links", "Open a link for the user. Use it whenever they ask to open, show or visit a link or site. where=\"app\" (default for http/https) shows the page in the app's built-in browser; where=\"browser\" hands it to the phone's browser or the app that handles it (logins, payments, tel:, mailto:, geo:).",
                schema(listOf("url"), "url" to ("string" to "http(s), tel:, mailto:, geo: …"), "where" to ("string" to "\"app\" (in-app browser) or \"browser\" (system browser / matching app)"))) { a ->
                val raw = a.s("url") ?: error("url is required")
                val http = raw.startsWith("http://") || raw.startsWith("https://")
                if (http && a.s("where")?.lowercase() != "browser") {
                    Graph.chats.openRequest.value = "route:preview:" + httpTarget(raw)
                    "Opened in the app's browser."
                } else {
                    needOpen()
                    withContext(Dispatchers.Main) { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(raw)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    "Opened in the browser."
                }
            },
            Tool("list_apps", "Apps", "List the apps on the phone that can be opened, so you can find the package for launch_app. With query, only apps whose name or package contains it.",
                schema(emptyList(), "query" to ("string" to "Part of the app name or package, e.g. telegram (optional)"))) { a -> listApps(a.s("query").orEmpty()) },
            Tool("launch_app", "Open an app", "Open another app or one of its screens (an Android activity) on the phone, the same way the user opens it. Find the package with list_apps. activity is optional (default: the app's main screen) and may start with a dot, like .Settings; data opens that screen with a link.",
                schema(listOf("package"), "package" to ("string" to "Package name, e.g. org.telegram.messenger"), "activity" to ("string" to "Activity class, e.g. .Settings or com.android.settings.wifi.WifiSettings (optional)"), "data" to ("string" to "URI to open in that activity, e.g. https://… (optional)"))) { a ->
                launchApp(a.s("package") ?: error("package is required"), a.s("activity"), a.s("data"))
            },
            Tool("preview", "Preview", "Show a web page you built in the app's preview with live reload: give a local dev server URL (http://localhost:5173) or the absolute path of an .html file.",
                schema(listOf("target"), "target" to ("string" to "URL or absolute path to an .html file"))) { a ->
                val t = a.s("target") ?: error("target is required")
                val url = if (t.startsWith("http")) httpTarget(t) else previewUrl(t)
                Graph.chats.openRequest.value = "route:preview:$url"
                "The preview is open in the app."
            },
            Tool("share", "Share", "Open Android's share sheet with text so the user can send it to any app (Telegram, mail…).",
                schema(listOf("text"), "text" to ("string" to "Text to share"))) { a ->
                needOpen()
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, a.s("text").orEmpty())
                withContext(Dispatchers.Main) { ctx.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                "The share sheet is open."
            },
            Tool("browser_open", "Open in app browser", "Open a URL in the app's built-in browser. Then read the page with browser_snapshot and control it with browser_click, browser_type, browser_eval, browser_back, browser_reload and browser_screenshot. For a local dev server or .html file prefer preview, which live-reloads.",
                schema(listOf("url"), "url" to ("string" to "http(s) URL"))) { a -> BrowserBridge.open(a.s("url") ?: error("url is required")) },
            Tool("browser_snapshot", "Read browser page", "Get the current page of the app's browser: URL, title, visible text and numbered interactive elements (links, buttons, inputs) you can pass as index to browser_click or browser_type. The page is read live, so take a fresh snapshot after it changes.",
                schema()) { BrowserBridge.snapshot() },
            Tool("browser_click", "Click in browser", "Click an interactive element in the app's browser by its index from browser_snapshot.",
                schema(listOf("index"), "index" to ("integer" to "Element index from browser_snapshot"))) { a -> BrowserBridge.click(a.i("index") ?: error("index is required")) },
            Tool("browser_type", "Type in browser", "Fill a text field in the app's browser by its index from browser_snapshot. Set submit=true to press Enter and submit the form after typing.",
                schema(listOf("index", "text"), "index" to ("integer" to "Element index from browser_snapshot"), "text" to ("string" to "Text to enter"), "submit" to ("boolean" to "Press Enter and submit the form (default false)"))) { a ->
                BrowserBridge.type(a.i("index") ?: error("index is required"), a.s("text").orEmpty(), a.s("submit") == "true")
            },
            Tool("browser_eval", "Run JavaScript in browser", "Evaluate a JavaScript expression in the current page of the app's browser and return the result as text (objects and arrays come back as JSON). Use it for things snapshot does not cover, e.g. window.scrollBy(0, 600) or document.querySelector('#more').click().",
                schema(listOf("expression"), "expression" to ("string" to "JavaScript expression to evaluate in the page"))) { a ->
                BrowserBridge.evalJs(a.s("expression") ?: error("expression is required")).take(8000)
            },
            Tool("browser_screenshot", "Screenshot the browser", "Take a PNG screenshot of the page currently shown in the app's browser — what the user sees. Use it to check layout, images or anything the snapshot text misses.",
                schema()) { BrowserBridge.screenshot() },
            Tool("browser_back", "Browser back", "Go back to the previous page in the app's browser.",
                schema()) { BrowserBridge.back() },
            Tool("browser_reload", "Browser reload", "Reload the current page in the app's browser.",
                schema()) { BrowserBridge.reload() },
            Tool("assist_screenshot", "Assistant screen screenshot", "Get the PNG screenshot of the phone screen that the user shared when invoking sprout as the digital assistant (\"Use screenshot\"). Use it to see what the user is looking at.",
                schema()) { assistShot() },
        )
    }

    fun enabledTools(): List<Tool> {
        val off = Graph.prefs.phoneToolsOff.split(',').filter { it.isNotBlank() }.toSet()
        return all.filter { it.name !in off }
    }

    // ---------- implementations ----------

    private fun listApps(query: String): String {
        val pm = ctx.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .mapNotNull { ri -> ri.activityInfo?.let { AppLaunch.App(it.loadLabel(pm).toString(), it.packageName) } }
            .distinctBy { it.pkg }
            .filter { AppLaunch.matches(it.label, it.pkg, query) }
            .sortedBy { it.label.lowercase() }
        return if (apps.isEmpty()) "No app matches \"$query\"." else AppLaunch.listing(apps)
    }

    private suspend fun launchApp(pkg: String, activity: String?, data: String?): String {
        val pm = ctx.packageManager
        val cls = activity?.let { AppLaunch.className(pkg, it) }
        val intent = if (cls != null) Intent().setComponent(ComponentName(pkg, cls)) else
            pm.getLaunchIntentForPackage(pkg) ?: error("$pkg is not installed or has no main screen; give its activity class")
        data?.let { intent.action = Intent.ACTION_VIEW; intent.data = Uri.parse(it) }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        needOpen()
        try {
            withContext(Dispatchers.Main) { ctx.startActivity(intent) }
        } catch (_: ActivityNotFoundException) {
            error("Nothing on the phone opens $pkg${cls?.let { "/$it" }.orEmpty()}.")
        } catch (_: SecurityException) {
            error("$pkg does not allow other apps to open that screen.")
        }
        return "Opened ${appLabel(pkg)}."
    }

    private fun appLabel(pkg: String): String {
        val pm = ctx.packageManager
        return runCatching { pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString() }.getOrDefault(pkg)
    }

    fun notify(title: String, text: String, id: Int) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel("phone") == null) nm.createNotificationChannel(NotificationChannel("phone", I18n.t("From OpenCode"), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, io.github.karasichek.sprout.MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        nm.notify(id, Notification.Builder(ctx, "phone").setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build())
    }

    /** Waits for a photo from [PhotoActivity]. */
    @Volatile var photo: CompletableDeferred<File?>? = null

    private suspend fun takePhoto(dir: String): String {
        needOpen()
        val d = CompletableDeferred<File?>()
        photo = d
        withContext(Dispatchers.Main) { ctx.startActivity(Intent(ctx, PhotoActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        val shot = withTimeoutOrNull(180_000) { d.await() } ?: error("No photo was taken.")
        val name = "photo-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".jpg"
        val parent = Graph.paths.safeHost(dir) ?: error("Path is outside the sandbox: $dir")
        parent.mkdirs()
        val dest = File(parent, name)
        shot.copyTo(dest, overwrite = true); shot.delete()
        return "Saved ${dir.trimEnd('/')}/$name"
    }

    private fun assistShot(): ByteArray {
        val f = File(File(ctx.cacheDir, "assist"), "screen.png")
        if (!f.isFile || f.length() == 0L) error("No screen was shared yet. Ask the user to invoke sprout as the assistant with \"Use screenshot\".")
        return f.readBytes()
    }

    private fun saveToDownloads(guest: String): String {
        val f = Graph.paths.safeHost(guest) ?: error("Path is outside the sandbox: $guest")
        if (!f.isFile) error("No such file: $guest")
        val mt = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "application/octet-stream"
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply { put(MediaStore.Downloads.DISPLAY_NAME, f.name); put(MediaStore.Downloads.MIME_TYPE, mt); put(MediaStore.Downloads.RELATIVE_PATH, "Download/OpenCode") }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: error("Android refused to create the file")
            ctx.contentResolver.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "OpenCode").apply { mkdirs() }
            f.copyTo(File(dir, f.name), overwrite = true)
        }
        return "Saved to Downloads/OpenCode/${f.name}"
    }
}
