package io.github.karasichek.cloudly.ui.screens

import androidx.compose.animation.core.tween
import io.github.karasichek.cloudly.ui.theme.Mo

import io.github.karasichek.cloudly.ui.theme.screenBackdrop
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.api.AllProvider
import io.github.karasichek.cloudly.api.AuthMethod
import io.github.karasichek.cloudly.api.str
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.components.Chip
import io.github.karasichek.cloudly.ui.components.IconBtn
import io.github.karasichek.cloudly.ui.components.OcDialog
import io.github.karasichek.cloudly.ui.components.OcSheet
import io.github.karasichek.cloudly.ui.components.OcTextField
import io.github.karasichek.cloudly.ui.components.Pill
import io.github.karasichek.cloudly.ui.components.SectionLabel
import io.github.karasichek.cloudly.ui.components.SettingsGroup
import io.github.karasichek.cloudly.ui.components.SettingsRow
import io.github.karasichek.cloudly.ui.components.SmallButton
import io.github.karasichek.cloudly.ui.components.Spinner
import io.github.karasichek.cloudly.ui.components.TopBar
import io.github.karasichek.cloudly.ui.components.Txt
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch

private val popular = listOf("opencode-go", "opencode", "anthropic", "openai", "github-copilot", "google", "openrouter", "xai", "deepseek", "groq", "mistral", "zai", "moonshotai")

@Composable
fun ProvidersScreen(nav: Nav) {
    val c = Oc.c
    val scope = rememberCoroutineScope()
    val connected by Graph.catalog.providers.collectAsState()
    var all by remember { mutableStateOf<List<AllProvider>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var connect by remember { mutableStateOf<AllProvider?>(null) }
    var disconnect by remember { mutableStateOf<String?>(null) }
    // "custom" for your own server, "pollinations" for its key
    var custom by remember { mutableStateOf<String?>(null) }
    var addTo by remember { mutableStateOf<Pair<String, String>?>(null) }

    suspend fun load() { all = runCatching { Graph.api.allProviders().all }.getOrDefault(emptyList()); loading = false }
    LaunchedEffect(Unit) { load() }

    val connectedIds = connected.map { it.id }.toSet()
    val available = all.filter { it.id !in connectedIds && (query.isBlank() || it.name.contains(query, true) || it.id.contains(query, true)) }
        .sortedWith(compareBy({ popular.indexOf(it.id).let { i -> if (i < 0) 999 else i } }, { it.name.lowercase() }))

    Column(Modifier.fillMaxSize().screenBackdrop("ProvidersScreen1")) {
        TopBar("Providers", left = { IconBtn(Ic.Back, { nav.pop() }) })
        LazyColumn(Modifier.weight(1f).navigationBarsPadding(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            item {
                Box(Modifier.padding(top = 4.dp)) {
                    SettingsGroup {
                        SettingsRow("Free models", subtitle = "Copilot and OpenCode's free ones", icon = Ic.Sparkle, chevron = true, onClick = { nav.push(io.github.karasichek.cloudly.ui.Route.Login) })
                        SettingsRow("Your own server", subtitle = "Ollama, vLLM, LM Studio, any OpenAI or Anthropic API", icon = Ic.Server, chevron = true, onClick = { custom = "custom" })
                        SettingsRow("Pollinations key", subtitle = "Pollinations works again with a key", icon = Ic.Key, chevron = true, onClick = { custom = "pollinations" })
                    }
                }
            }
            item { SectionLabel("Connected") }
            item {
                if (connected.isEmpty()) Txt("Nothing connected yet", Modifier.padding(horizontal = 20.dp), size = 16.sp, color = c.textDim)
                else SettingsGroup {
                    connected.forEach { p ->
                        SettingsRow(p.name.ifBlank { p.id }, subtitle = "${p.models.size} models", leading = { io.github.karasichek.cloudly.ui.components.Monogram(p.id, p.name.ifBlank { p.id }) }, onClick = { addTo = p.id to p.name.ifBlank { p.id } }, trailing = {
                            if (p.id == "opencode-go") Chip("Go", color = c.bg, bg = c.text)
                            // a quiet text button: the red is saved for the confirmation
                            Txt("Disconnect", Modifier.clip(Oc.pill).minimumInteractiveComponentSize().clickable { disconnect = p.id }.padding(horizontal = 10.dp, vertical = 12.dp), size = 14.sp, color = c.textDim)
                        })
                    }
                }
            }
            item {
                SectionLabel("Add provider")
                Box(Modifier.padding(horizontal = 16.dp)) { OcTextField(query, { query = it }, placeholder = "Search providers") }
                Spacer(Modifier.height(12.dp))
            }
            if (loading) item(key = "loading") { io.github.karasichek.cloudly.ui.components.Skeleton(Modifier.animateItem(fadeInSpec = tween(Mo.SMALL, easing = Mo.Out), placementSpec = null, fadeOutSpec = tween(Mo.TAP, easing = Mo.Out)).padding(horizontal = 20.dp, vertical = 8.dp), lines = 5, height = 44.dp) }
            item {
                SettingsGroup {
                    available.take(60).forEach { p ->
                        SettingsRow(p.name.ifBlank { p.id }, subtitle = p.id, leading = { io.github.karasichek.cloudly.ui.components.Monogram(p.id, p.name.ifBlank { p.id }) }, chevron = true, onClick = { connect = p })
                    }
                }
            }
        }
    }

    custom?.let { k -> CustomProviderSheet(k == "pollinations") { custom = null; scope.launch { load() } } }
    // a tap on a connected provider: add models to it by their id
    addTo?.let { (id, name) ->
        var ids by remember { mutableStateOf("") }
        var saving by remember { mutableStateOf(false) }
        OcDialog(name, { addTo = null }, if (saving) "Adding…" else "Add", if (ids.isBlank() || saving) null else ({
            saving = true
            scope.launch {
                val list = ids.split(',', '\n', ' ').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                runCatching { io.github.karasichek.cloudly.data.CustomProviders.addModels(id, list) }
                    .onSuccess { Graph.chats.toasts.tryEmit(io.github.karasichek.cloudly.data.I18n.t("Added to the model menu") + ": " + list.joinToString(", ")); addTo = null; load() }
                    .onFailure { Graph.chats.toasts.tryEmit(it.message ?: "Couldn't add") }
                saving = false
            }
        }), dismissText = "Cancel") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Txt("Add models by their ID, as the provider names them. Separate several with commas.", size = 15.sp, color = c.textDim, lineHeight = 21.sp)
                OcTextField(ids, { ids = it }, placeholder = "e.g. gpt-4.1-mini", mono = true)
            }
        }
    }
    connect?.let { p ->
        ConnectSheet(p, onDone = { connect = null; scope.launch { load() } })
    }
    disconnect?.let { id ->
        val name = connected.firstOrNull { it.id == id }?.name?.ifBlank { null } ?: id
        OcDialog("Disconnect $name?", { disconnect = null }, "Disconnect", {
            disconnect = null
            scope.launch {
                if (id == io.github.karasichek.cloudly.data.FreeModels.COPILOT_ID || id == io.github.karasichek.cloudly.data.FreeModels.POLLINATIONS_ID) io.github.karasichek.cloudly.data.FreeModels.disable(id)
                else if (io.github.karasichek.cloudly.data.CustomProviders.isCustom(id, runCatching { Graph.api.config() }.getOrNull())) io.github.karasichek.cloudly.data.CustomProviders.remove(id)
                else runCatching { Graph.api.removeAuth(id); Graph.api.disposeAll() }
                Graph.catalog.refresh(); load()
            }
        }, danger = true) { Txt("Its key or sign-in is removed from the phone, and its models leave the model list. Chats stay.", size = 16.sp, color = Oc.c.textDim) }
    }
}

@Composable
private fun ConnectSheet(p: AllProvider, onDone: () -> Unit) {
    val c = Oc.c
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var methods by remember { mutableStateOf<List<AuthMethod>?>(null) }
    var key by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var oauthIndex by remember { mutableStateOf<Int?>(null) }
    var oauthHint by remember { mutableStateOf<String?>(null) }
    var oauthMode by remember { mutableStateOf("code") }
    var code by remember { mutableStateOf("") }

    LaunchedEffect(p.id) {
        methods = runCatching { Graph.api.providerAuthMethods()[p.id] }.getOrNull().orEmpty().ifEmpty { listOf(AuthMethod("api", "API key")) }
    }

    fun finish() { scope.launch { runCatching { Graph.api.disposeAll() }; Graph.catalog.refresh(); Graph.chats.toasts.tryEmit("${p.name} connected"); onDone() } }

    OcSheet(onDone, p.name.ifBlank { p.id }, skipHalf = false) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (methods == null) Box(Modifier.fillMaxWidth().padding(24.dp)) { Spinner(26.dp) }
            methods?.forEachIndexed { i, m ->
                if (m.type == "api") {
                    Txt(m.label.ifBlank { "API key" }, size = 16.sp, color = c.textDim)
                    OcTextField(key, { key = it }, placeholder = "Paste key", password = true, mono = true)
                    if (p.id == "opencode-go" || p.id == "opencode") {
                        Txt("Get a key at opencode.ai/console (Go and Zen use the same console).", size = 14.sp, color = c.textDim)
                        SmallButton("Open console", { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://opencode.ai/console")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) })
                    }
                    Pill(if (busy) "Connecting…" else "Connect", {
                        busy = true; error = null
                        scope.launch {
                            runCatching { Graph.api.setApiKey(p.id, key.trim()) }.onSuccess { finish() }.onFailure { error = it.message }
                            busy = false
                        }
                    }, enabled = key.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth())
                } else {
                    Pill(m.label.ifBlank { "Sign in" }, {
                        busy = true; error = null
                        scope.launch {
                            runCatching { Graph.api.oauthAuthorize(p.id, i) }.onSuccess { r ->
                                oauthIndex = i
                                oauthMode = r.str("method") ?: "code"
                                oauthHint = r.str("instructions")
                                r.str("url")?.let { u -> ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                if (oauthMode == "auto") {
                                    runCatching { Graph.api.oauthCallback(p.id, i, null) }.onSuccess { finish() }.onFailure { error = it.message }
                                }
                            }.onFailure { error = it.message }
                            busy = false
                        }
                    }, filled = false, modifier = Modifier.fillMaxWidth(), enabled = !busy)
                }
            }
            oauthHint?.let { Txt(it, size = 15.sp, color = c.textDim) }
            if (oauthIndex != null && oauthMode == "code") {
                OcTextField(code, { code = it }, placeholder = "Paste the code from the browser", mono = true)
                Pill("Complete sign-in", {
                    busy = true
                    scope.launch {
                        runCatching { Graph.api.oauthCallback(p.id, oauthIndex!!, code.trim()) }.onSuccess { finish() }.onFailure { error = it.message }
                        busy = false
                    }
                }, enabled = code.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth())
            }
            error?.let { Txt(it, size = 15.sp, color = c.danger) }
        }
    }
}
