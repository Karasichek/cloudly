package io.github.karasichek.sprout.api

import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.data.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class ApiException(val code: Int, message: String) : IOException(message)

private val StrictJson = Json(from = OcJson) { isLenient = false }

/** A 2xx with a non-JSON body is a server/proxy error, not an empty result. */
fun parseApiResponse(text: String, code: Int): JsonElement? {
    if (text.isBlank()) return null
    val el = runCatching { StrictJson.parseToJsonElement(text) }.getOrNull() ?: throw ApiException(code, "Invalid response: ${text.take(200)}")
    // an object or array, or the bare boolean abort and dispose answer with; lenient parsing took "OK" for a string
    if (el is JsonObject || el is JsonArray || (el as? JsonPrimitive)?.booleanOrNull != null) return el
    throw ApiException(code, "Invalid response: ${text.take(200)}")
}

/** A 200 with `healthy:false` (a server after sleep) is not usable: the caller must see a failure and restart it. */
fun parseHealth(text: String, code: Int): String? {
    val o = runCatching { OcJson.parseToJsonElement(text) as? JsonObject }.getOrNull()
    if (o?.bool("healthy") != true) throw ApiException(code, "unhealthy")
    return o.str("version")
}

/** Free-text MCP names must be encoded before becoming part of a request path. */
fun mcpActionUrl(baseUrl: String, name: String, action: String): String =
    baseUrl.trimEnd('/').toHttpUrl().newBuilder()
        .addPathSegment("mcp").addPathSegment(name).addPathSegment(action).build().toString()

/** REST API client for the local `opencode serve` (OpenCode 1.x). */
class OpenCodeApi(private val prefs: Prefs) {
    val baseUrl get() = Graph.devices.active()?.url ?: "http://127.0.0.1:${prefs.serverPort}"
    private val password get() = Graph.devices.active()?.password ?: prefs.serverPassword
    private val jsonType = "application/json".toMediaType()

    val http: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(okhttp3.Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = 32 })
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    /** SSE client: the server sends a heartbeat every 10 s, so 30 s of silence means a dropped connection and we reconnect. */
    val streamHttp: OkHttpClient = http.newBuilder().callTimeout(0, TimeUnit.MILLISECONDS).readTimeout(30, TimeUnit.SECONDS).pingInterval(20, TimeUnit.SECONDS).build()

    /**
     * The same for the server on this phone. There is no network to drop, a server that died closes the stream at once,
     * so silence only means it is busy. Hanging up after 30 s made the app connect and read its lists again, which
     * kept a slow phone's server busy: the next silence (#50). The watchdog looks after a real hang.
     */
    val localStreamHttp: OkHttpClient by lazy { streamHttp.newBuilder().readTimeout(3, TimeUnit.MINUTES).build() }

    fun request(path: String, query: Map<String, String?> = emptyMap()): Request.Builder {
        val url = (if (path.startsWith("http://") || path.startsWith("https://")) path else baseUrl + path).toHttpUrl().newBuilder().apply {
            query.forEach { (k, v) -> if (v != null) addQueryParameter(k, v) }
        }.build()
        return Request.Builder().url(url).header("Authorization", Credentials.basic("opencode", password))
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { c ->
        c.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { if (c.isActive) c.resumeWithException(e) }
            // closing may read what is left from the network, and whoever gave up is often the main thread: Android
            // closes the app for that (#46)
            override fun onResponse(call: Call, response: Response) { c.resume(response) { _, r, _ -> http.dispatcher.executorService.execute { runCatching { r.close() } } } }
        })
    }

    /** Waits for the answer and hands it to [block], both off the main thread, then closes it there too. */
    private suspend fun <T> Call.read(block: suspend (Response) -> T): T =
        withContext(Dispatchers.IO) { await().use { block(it) } }

    private suspend fun call(
        method: String,
        path: String,
        query: Map<String, String?> = emptyMap(),
        body: JsonElement? = null,
    ): JsonElement? {
        val rb = body?.let { OcJson.encodeToString(JsonElement.serializer(), it).toRequestBody(jsonType) }
            ?: if (method == "GET" || method == "DELETE" && body == null) null else "{}".toRequestBody(jsonType)
        val req = request(path, query).method(method, rb).build()
        return http.newCall(req).read { r ->
            val text = withContext(Dispatchers.IO) { r.body.string() }
            if (!r.isSuccessful) throw ApiException(r.code, errorText(text, r.code))
            parseApiResponse(text, r.code)
        }
    }

    private fun errorText(body: String, code: Int): String {
        val o = runCatching { OcJson.parseToJsonElement(body) as? JsonObject }.getOrNull()
        val msg = o?.str("message") ?: (o?.obj("data"))?.str("message") ?: (o?.arr("error")?.firstOrNull() as? JsonObject)?.str("message")
        return msg ?: "HTTP $code" + body.take(200).let { if (it.isBlank()) "" else ": $it" }
    }

    private fun dir(d: String?) = mapOf("directory" to d)

    // ---------- server ----------

    /** For readiness polling: a short timeout so a stuck request doesn't delay the next try. */
    private val healthHttp by lazy { http.newBuilder().callTimeout(2, TimeUnit.SECONDS).build() }

    /** A server that is busy (or a slow phone) answers in seconds, not in two: the watchdogs wait that long before calling it hung. */
    private val patientHealthHttp by lazy { http.newBuilder().callTimeout(10, TimeUnit.SECONDS).build() }

    suspend fun healthVersionOrThrow(patient: Boolean = false): String? = (if (patient) patientHealthHttp else healthHttp).newCall(request("/global/health").build()).read { r ->
        val text = withContext(Dispatchers.IO) { r.body.string() }
        if (!r.isSuccessful) throw ApiException(r.code, "health ${r.code}")
        parseHealth(text, r.code)
    }

    /** Checks another server before switching to it: does it answer and does the password fit. null means fine, otherwise the reason. */
    suspend fun reachable(url: String, password: String): String? = try {
        val req = Request.Builder().url("$url/global/health").header("Authorization", Credentials.basic("opencode", password)).build()
        healthHttp.newBuilder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(4, TimeUnit.SECONDS).build().newCall(req).read { r ->
            when {
                r.code == 401 -> "Wrong password"
                !r.isSuccessful -> "Server answered ${r.code}"
                else -> null
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        "Not reachable — is it on, on the same network, and is `opencode serve` running?"
    }

    /** The version a running server reports, or null when it stays silent (drops a stream from a silent server). */
    suspend fun healthVersion(): String? = try {
        (call("GET", "/global/health") as? JsonObject)?.takeIf { it.bool("healthy") == true }?.str("version")
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Checks a remote server's address and password before saving; returns the OpenCode version or throws with the reason. */
    suspend fun probe(url: String, password: String): String {
        val req = Request.Builder().url(url.trimEnd('/') + "/global/health").header("Authorization", Credentials.basic("opencode", password)).build()
        return http.newCall(req).read { r ->
            val text = withContext(Dispatchers.IO) { r.body.string() }
            when {
                r.code == 401 -> throw ApiException(401, "Wrong password")
                !r.isSuccessful -> throw ApiException(r.code, "Server answered ${r.code}")
                else -> (runCatching { OcJson.parseToJsonElement(text) as? JsonObject }.getOrNull())?.str("version") ?: "unknown"
            }
        }
    }

    // ---------- sessions ----------

    /** [roots]: chats only, without the helper sessions their agents started (those count toward [limit] otherwise). */
    suspend fun listSessions(directory: String? = null, limit: Int = 300, search: String? = null, roots: Boolean = false): List<Session> =
        OcJson.decodeFromJsonElement(
            ListSerializer(Session.serializer()),
            call("GET", "/session", dir(directory) + mapOf("limit" to limit.toString(), "search" to search, "roots" to if (roots) "true" else null)) ?: JsonArray(emptyList()),
        )

    suspend fun createSession(directory: String, title: String? = null, permission: JsonArray? = null): Session {
        val body = buildJsonObject {
            title?.let { put("title", it) }
            permission?.let { put("permission", it) }
        }
        return OcJson.decodeFromJsonElement(Session.serializer(), call("POST", "/session", dir(directory), body) ?: JsonObject(emptyMap()))
    }

    suspend fun getSession(id: String, directory: String?): Session =
        OcJson.decodeFromJsonElement(Session.serializer(), call("GET", "/session/$id", dir(directory)) ?: JsonObject(emptyMap()))

    suspend fun renameSession(id: String, directory: String?, title: String) {
        call("PATCH", "/session/$id", dir(directory), buildJsonObject { put("title", title) })
    }

    suspend fun archiveSession(id: String, directory: String?) {
        call("PATCH", "/session/$id", dir(directory), buildJsonObject { putJsonObject("time") { put("archived", System.currentTimeMillis()) } })
    }

    suspend fun setSessionPermission(id: String, directory: String?, rules: JsonArray) {
        call("PATCH", "/session/$id", dir(directory), buildJsonObject { put("permission", rules) })
    }

    suspend fun deleteSession(id: String, directory: String?) { call("DELETE", "/session/$id", dir(directory)) }

    suspend fun forkSession(id: String, directory: String?, messageID: String?): Session =
        OcJson.decodeFromJsonElement(
            Session.serializer(),
            call("POST", "/session/$id/fork", dir(directory), buildJsonObject { messageID?.let { put("messageID", it) } }) ?: JsonObject(emptyMap()),
        )

    suspend fun summarize(id: String, directory: String?, providerID: String, modelID: String) {
        call("POST", "/session/$id/summarize", dir(directory), buildJsonObject { put("providerID", providerID); put("modelID", modelID) })
    }

    suspend fun deleteMessage(id: String, directory: String?, messageID: String) { call("DELETE", "/session/$id/message/$messageID", dir(directory)) }

    suspend fun abort(id: String, directory: String?) { call("POST", "/session/$id/abort", dir(directory)) }

    suspend fun revert(id: String, directory: String?, messageID: String) {
        call("POST", "/session/$id/revert", dir(directory), buildJsonObject { put("messageID", messageID) })
    }

    suspend fun unrevert(id: String, directory: String?) { call("POST", "/session/$id/unrevert", dir(directory)) }

    suspend fun statuses(directory: String?): Map<String, JsonObject> =
        (call("GET", "/session/status", dir(directory)) as? JsonObject)?.mapNotNull { (k, v) -> (v as? JsonObject)?.let { k to it } }?.toMap().orEmpty()

    suspend fun messages(id: String, directory: String?, limit: Int = 300): List<MessageWithParts> =
        parseMessages(call("GET", "/session/$id/message", dir(directory) + mapOf("limit" to limit.toString())) ?: JsonArray(emptyList()))

    suspend fun todos(id: String, directory: String?): JsonArray =
        call("GET", "/session/$id/todo", dir(directory)) as? JsonArray ?: JsonArray(emptyList())

    suspend fun diff(id: String, directory: String?): JsonArray =
        call("GET", "/session/$id/diff", dir(directory)) as? JsonArray ?: JsonArray(emptyList())

    /** [parts] are ready-made parts: text and files (images as data: URLs). */
    suspend fun promptAsync(
        id: String,
        directory: String?,
        parts: JsonArray,
        providerID: String?,
        modelID: String?,
        agent: String?,
        variant: String?,
        system: String? = null,
    ) {
        val body = buildJsonObject {
            if (!providerID.isNullOrBlank() && !modelID.isNullOrBlank()) {
                putJsonObject("model") { put("providerID", providerID); put("modelID", modelID) }
            }
            if (!agent.isNullOrBlank()) put("agent", agent)
            if (!variant.isNullOrBlank()) put("variant", variant)
            if (!system.isNullOrBlank()) put("system", system)
            put("parts", JsonArray(parts.map { (it as? JsonObject)?.let(io.github.karasichek.sprout.data.Attachments::sendable) ?: it }))
        }
        call("POST", "/session/$id/prompt_async", dir(directory), body)
    }

    // ---------- permissions and questions ----------

    suspend fun permissions(directory: String?): List<PermissionReq> =
        (call("GET", "/permission", dir(directory)) as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(::parsePermission) }

    suspend fun replyPermission(requestId: String, directory: String?, reply: String) {
        call("POST", "/permission/$requestId/reply", dir(directory), buildJsonObject { put("reply", reply) })
    }

    suspend fun questions(directory: String?): List<QuestionReq> =
        (call("GET", "/question", dir(directory)) as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(::parseQuestion) }

    suspend fun replyQuestion(requestId: String, directory: String?, answers: List<List<String>>) {
        call("POST", "/question/$requestId/reply", dir(directory), buildJsonObject {
            putJsonArray("answers") { answers.forEach { a -> add(buildJsonArray { a.forEach { add(JsonPrimitive(it)) } }) } }
        })
    }

    suspend fun rejectQuestion(requestId: String, directory: String?) { call("POST", "/question/$requestId/reject", dir(directory)) }

    // ---------- providers and models ----------

    suspend fun connectedProviders(): ProvidersResponse =
        OcJson.decodeFromJsonElement(ProvidersResponse.serializer(), call("GET", "/config/providers") ?: JsonObject(emptyMap()))

    suspend fun allProviders(): AllProvidersResponse =
        OcJson.decodeFromJsonElement(AllProvidersResponse.serializer(), call("GET", "/provider") ?: JsonObject(emptyMap()))

    suspend fun providerAuthMethods(): Map<String, List<AuthMethod>> =
        OcJson.decodeFromJsonElement(
            MapSerializer(String.serializer(), ListSerializer(AuthMethod.serializer())),
            call("GET", "/provider/auth") ?: JsonObject(emptyMap()),
        )

    suspend fun setApiKey(providerId: String, key: String) {
        call("PUT", "/auth/$providerId", body = buildJsonObject { put("type", "api"); put("key", key) })
    }

    suspend fun removeAuth(providerId: String) { call("DELETE", "/auth/$providerId") }

    /** Returns the sign-in link and a hint; method is an index from [providerAuthMethods]. */
    suspend fun oauthAuthorize(providerId: String, method: Int, inputs: Map<String, String> = emptyMap()): JsonObject =
        call("POST", "/provider/$providerId/oauth/authorize", body = buildJsonObject {
            put("method", method)
            if (inputs.isNotEmpty()) putJsonObject("inputs") { inputs.forEach { (k, v) -> put(k, v) } }
        }) as? JsonObject ?: JsonObject(emptyMap())

    /** Device-code sign-in waits for the user to confirm in the browser, hence the long timeout. */
    private val longHttp by lazy { http.newBuilder().readTimeout(10, TimeUnit.MINUTES).callTimeout(0, TimeUnit.MILLISECONDS).build() }

    suspend fun oauthCallback(providerId: String, method: Int, code: String?) {
        val body = OcJson.encodeToString(JsonElement.serializer(), buildJsonObject { put("method", method); code?.let { put("code", it) } }).toRequestBody(jsonType)
        val req = request("/provider/$providerId/oauth/callback").post(body).build()
        longHttp.newCall(req).read { r ->
            val text = withContext(Dispatchers.IO) { r.body.string() }
            if (!r.isSuccessful) throw ApiException(r.code, errorText(text, r.code))
        }
    }

    /** After keys change, instances must be recreated to see the new providers. */
    suspend fun disposeAll() { call("POST", "/global/dispose") }

    // ---------- config, agents, MCP ----------

    suspend fun config(): JsonObject = call("GET", "/config") as? JsonObject ?: JsonObject(emptyMap())

    /** Global config (~/.config/opencode): the server writes the file itself and applies changes without a restart. */
    suspend fun patchGlobalConfig(patch: JsonObject): JsonObject = call("PATCH", "/global/config", body = patch) as? JsonObject ?: JsonObject(emptyMap())

    suspend fun patchConfig(patch: JsonObject): JsonObject = call("PATCH", "/config", body = patch) as? JsonObject ?: JsonObject(emptyMap())

    suspend fun agents(): List<AgentInfo> =
        OcJson.decodeFromJsonElement(ListSerializer(AgentInfo.serializer()), call("GET", "/agent") ?: JsonArray(emptyList()))

    suspend fun commands(): List<NamedItem> =
        OcJson.decodeFromJsonElement(ListSerializer(NamedItem.serializer()), call("GET", "/command") ?: JsonArray(emptyList()))

    suspend fun skills(): List<NamedItem> =
        OcJson.decodeFromJsonElement(ListSerializer(NamedItem.serializer()), call("GET", "/skill") ?: JsonArray(emptyList()))

    /** Tools the server gives the model (built-in and MCP), with descriptions and parameter schemas. */
    suspend fun tools(providerId: String, modelId: String, directory: String?): JsonArray =
        call("GET", "/experimental/tool", mapOf("provider" to providerId, "model" to modelId, "directory" to directory)) as? JsonArray ?: JsonArray(emptyList())

    suspend fun mcpStatus(): JsonObject = call("GET", "/mcp") as? JsonObject ?: JsonObject(emptyMap())

    suspend fun mcpConnect(name: String) { call("POST", mcpActionUrl(baseUrl, name, "connect")) }
    suspend fun mcpDisconnect(name: String) { call("POST", mcpActionUrl(baseUrl, name, "disconnect")) }

    suspend fun mcpAdd(name: String, config: JsonObject) {
        call("POST", "/mcp", body = buildJsonObject { put("name", name); put("config", config) })
    }

    /** The server's default working directory (for a remote device, where the app has no projects of its own). */
    suspend fun serverDirectory(): String? = (call("GET", "/path") as? JsonObject)?.str("directory")

    suspend fun projects(): JsonArray = call("GET", "/project") as? JsonArray ?: JsonArray(emptyList())

    suspend fun findFiles(query: String, directory: String?): List<String> =
        (call("GET", "/find/file", dir(directory) + mapOf("query" to query, "limit" to "20")) as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }

    /**
     * A file's contents from the server's computer (inside the project): text as is, anything else as
     * base64 with its type. For Remote Control, where the files are not on this phone.
     */
    suspend fun fileContent(path: String, directory: String?): JsonObject? =
        call("GET", "/file/content", dir(directory) + mapOf("path" to path)) as? JsonObject

    private fun JsonArray?.orEmpty() = this ?: JsonArray(emptyList())
}
