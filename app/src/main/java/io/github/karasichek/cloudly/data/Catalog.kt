package io.github.karasichek.cloudly.data

import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.api.AgentInfo
import io.github.karasichek.cloudly.api.EventHub
import io.github.karasichek.cloudly.api.ModelInfo
import io.github.karasichek.cloudly.api.OpenCodeApi
import io.github.karasichek.cloudly.api.ProviderInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Connected providers, their models and agents: what model selection needs. */
class Catalog(private val api: OpenCodeApi, private val prefs: Prefs, private val events: EventHub) {
    val providers = MutableStateFlow<List<ProviderInfo>>(emptyList())
    val agents = MutableStateFlow<List<AgentInfo>>(emptyList())
    /** Commands and skills for the "/" menu in the input. */
    val commands = MutableStateFlow<List<io.github.karasichek.cloudly.api.NamedItem>>(emptyList())
    val loaded = MutableStateFlow(false)
    private var defaults: Map<String, String> = emptyMap()

    fun start() {
        Graph.scope.launch { events.generation.collect { if (it > 0) refresh() } }
    }

    suspend fun refresh() {
        runCatching {
            val r = api.connectedProviders()
            val list = r.providers.sortedWith(compareBy({ rank(it.id) }, { it.name }))
            // a server that has just started (or came back after Android killed it) can answer before its models
            // are loaded: an empty answer doesn't wipe the list, it is asked again a little later
            if (list.none { it.models.isNotEmpty() } && (providers.value.any { it.models.isNotEmpty() } || Graph.prefs.hasModel)) retryEmpty() else {
                providers.value = list
                defaults = r.default
                loaded.value = true
            }
        }.onFailure { retryEmpty() } // the server not answering yet: same, try again shortly
        runCatching { agents.value = api.agents().filter { !it.hidden && it.mode != "subagent" } }
        runCatching { commands.value = api.commands().sortedWith(compareBy({ if (it.source == "skill") 0 else 1 }, { it.name })) }
        ensureSelection()
    }

    /** After a config patch: OpenCode must drop its cache, then the catalogue re-reads providers, agents and commands. */
    suspend fun reloadAfterConfigChange() {
        runCatching { api.disposeAll() }
        runCatching { refresh() }
    }

    private var retrying: kotlinx.coroutines.Job? = null

    /** Asks again after 3, 6, 12, 24 and 48 seconds; when it is still empty after that, the list really is empty. */
    private fun retryEmpty() {
        if (retrying?.isActive == true) return
        retrying = Graph.scope.launch {
            for (wait in listOf(3_000L, 6_000L, 12_000L, 24_000L, 48_000L)) {
                kotlinx.coroutines.delay(wait)
                val r = runCatching { api.connectedProviders() }.getOrNull() ?: continue
                val list = r.providers.sortedWith(compareBy({ rank(it.id) }, { it.name }))
                if (list.any { it.models.isNotEmpty() }) { providers.value = list; defaults = r.default; loaded.value = true; ensureSelection(); return@launch }
            }
            runCatching { api.connectedProviders() }.getOrNull()?.let { providers.value = it.providers; defaults = it.default }; loaded.value = true
        }
    }

    private fun rank(id: String) = when (id) { "opencode-go" -> 0; "opencode" -> 1; "anthropic" -> 2; "openai" -> 3; else -> 5 }

    fun model(providerId: String, modelId: String): ModelInfo? =
        providers.value.firstOrNull { it.id == providerId }?.models?.get(modelId)

    fun provider(id: String): ProviderInfo? = providers.value.firstOrNull { it.id == id }

    /** If the selected model is gone (first launch or the provider was disconnected), take the best available one. */
    private fun ensureSelection() {
        val list = providers.value
        if (list.isEmpty()) return
        if (prefs.hasModel && model(prefs.providerId, prefs.modelId) != null) return
        for (p in list) {
            val m = defaults[p.id]?.let { p.models[it] } ?: p.models.values.firstOrNull() ?: continue
            prefs.providerId = p.id; prefs.modelId = m.id; prefs.variant = ""
            return
        }
    }

    /** After a provider is connected, select its model: prefer fast ("flash") ones and the server's recommended ones. */
    fun selectBestFor(providerId: String) {
        val p = provider(providerId) ?: return
        val m = defaults[providerId]?.let { p.models[it] }
            ?: p.models.values.filter { it.id.contains("flash", true) && !it.id.contains("lite", true) }.maxByOrNull { it.id }
            ?: p.models.values.firstOrNull() ?: return
        prefs.providerId = p.id; prefs.modelId = m.id; prefs.variant = ""
    }

    fun selectedLabel(): String {
        val m = model(prefs.providerId, prefs.modelId)
        return m?.name?.takeIf { it.isNotBlank() } ?: prefs.modelId.ifBlank { "Select model" }
    }
}
