package io.github.karasichek.sprout.api

import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.runtime.RuntimeController
import io.github.karasichek.sprout.runtime.RuntimeState
import io.github.karasichek.sprout.runtime.Sandbox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/** One global SSE connection to `/global/event`: events of all projects and sessions. */
class EventHub(private val api: OpenCodeApi, private val runtime: RuntimeController) {
    data class Event(val directory: String?, val type: String, val props: JsonObject)

    val events = MutableSharedFlow<Event>(extraBufferCapacity = 1024)
    val connected = MutableStateFlow(false)
    /** Why the event stream is not connected, if known. */
    val streamStatus = MutableStateFlow<String?>(null)
    /** Grows on every (re)connect, and once per burst of dropped events: subscribers must reload their state. */
    val generation = MutableStateFlow(0)
    /** A full buffer means missed state, but one reload signal is enough for the whole burst of drops. */
    @Volatile private var dropped = false

    companion object { private const val STABLE_MS = 1000L }

    fun start(scope: CoroutineScope) {
        scope.launch {
            // Connect to the local server when it runs, or to the selected remote device.
            combine(runtime.state, Graph.devices.activeId) { s, d -> if (d.isNotEmpty()) "remote:$d" else if (s is RuntimeState.Running) "local" else "" }
                .distinctUntilChanged()
                .collectLatest { target ->
                    if (target.isNotEmpty()) connectLoop(local = target == "local") else connected.value = false
                }
        }
    }

    private suspend fun connectLoop(local: Boolean) {
        var backoff = 500L
        // since when the stream hasn't opened; the server on this phone answering its health check but never letting
        // the stream open (seen right after a first install) is restarted once a minute at most, and each failure
        // goes to the server log, so Settings → OpenCode → Log shows why
        var failingSince = 0L
        var restarted = 0L
        while (currentCoroutineContext().isActive) {
            var refused = false
            try {
                withContext(Sandbox.dispatcher) { stream { backoff = 500L } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                streamStatus.value = e.message
                refused = e.code in 400..499
            } catch (_: Exception) { }
            connected.value = false
            if (refused) return
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(8000)
        }
    }

    private suspend fun stream(onOpen: () -> Unit) {
        val call = (if (Graph.devices.isRemote) api.streamHttp else api.localStreamHttp).newCall(api.request("/global/event").header("Accept", "text/event-stream").build()) // i18n-ignore
        val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { r ->
                if (!r.isSuccessful) {
                    val detail = runCatching { r.body.string() }.getOrNull()?.lineSequence()?.firstOrNull { it.isNotBlank() }.orEmpty().take(120)
                    throw ApiException(r.code, "Event stream HTTP ${r.code}" + if (detail.isBlank()) "" else ": $detail")
                }
                connected.value = true
                streamStatus.value = null
                val watcher = CoroutineScope(currentCoroutineContext()).launch {
                    delay(STABLE_MS)
                    if (isActive && connected.value) { onOpen(); generation.value++ }
                }
                try {
                    val src = r.body.source()
                    val data = StringBuilder()
                    while (true) {
                        val line = src.readUtf8Line() ?: break
                        if (line.isEmpty()) {
                            if (data.isNotEmpty()) { dispatch(data.toString()); data.setLength(0) }
                        } else if (line.startsWith("data:")) {
                            data.append(line.removePrefix("data:").removePrefix(" "))
                        }
                    }
                } finally { watcher.cancel() }
            }
        } finally { handle.dispose() }
    }

    private fun dispatch(json: String) {
        val o = runCatching { OcJson.parseToJsonElement(json) as? JsonObject }.getOrNull() ?: return
        val payload = o.obj("payload") ?: o
        val type = payload.str("type") ?: return
        val sent = events.tryEmit(Event(o.str("directory"), type, payload.obj("properties") ?: JsonObject(emptyMap())))
        if (sent) dropped = false else if (!dropped) { dropped = true; generation.value++ }
    }
}
