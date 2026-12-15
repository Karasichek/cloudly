package io.github.karasichek.cloudly.ui.screens

import io.github.karasichek.cloudly.ui.theme.screenBackdrop
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.runtime.DotEnv
import io.github.karasichek.cloudly.runtime.RuntimeState
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.components.IconBtn
import io.github.karasichek.cloudly.ui.components.OcTextField
import io.github.karasichek.cloudly.ui.components.Pill
import io.github.karasichek.cloudly.ui.components.Spinner
import io.github.karasichek.cloudly.ui.components.TopBar
import io.github.karasichek.cloudly.ui.components.Txt
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The user's .env, edited like opencode.json: plain KEY=value lines saved at /root/.env. */
@Composable
fun EnvEditorScreen(nav: Nav) {
    val c = Oc.c
    val scope = rememberCoroutineScope()
    val rt by Graph.runtime.state.collectAsState()
    var text by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val file = remember { DotEnv.file(Graph.runtime.paths) }
    suspend fun load() {
        text = withContext(Dispatchers.IO) { runCatching { if (file.exists()) file.readText() else "" }.getOrDefault("") }
        loaded = true
    }
    LaunchedEffect(Unit) { load() }

    Column(Modifier.fillMaxSize().screenBackdrop("EnvEditor")) {
        TopBar(".env", left = { IconBtn(Ic.Back, { nav.pop() }) }, right = { IconBtn(Ic.Refresh, { scope.launch { load() } }) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 32.dp)) {
            Txt(
                "One KEY=value per line. Lines starting with # are comments; quotes are optional. These variables go to OpenCode and to every command in Ubuntu.",
                size = 14.sp, color = c.textDim, lineHeight = 20.sp, modifier = Modifier.padding(bottom = 12.dp),
            )
            if (!loaded) Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Spinner(26.dp) }
            else OcTextField(text, { text = it; msg = null }, singleLine = false, minLines = 16, mono = true)
            Spacer(Modifier.height(14.dp))
            Pill("Save", {
                scope.launch {
                    msg = runCatching {
                        withContext(Dispatchers.IO) {
                            file.parentFile?.mkdirs()
                            file.writeText(text)
                        }
                        "Saved. Restart the local server to pass the variables to OpenCode."
                    }.getOrElse { "Couldn't save: ${it.message}" }
                }
            }, modifier = Modifier.fillMaxWidth())
            msg?.let {
                Txt(it, size = 15.sp, color = if (it.startsWith("Saved")) c.ok else c.danger, modifier = Modifier.padding(top = 12.dp), lineHeight = 21.sp)
            }
            if (rt is RuntimeState.Running || rt is RuntimeState.Starting) {
                Spacer(Modifier.height(12.dp))
                Pill("Restart the local server", {
                    Graph.runtime.stopServer()
                    scope.launch {
                        kotlinx.coroutines.delay(1200)
                        Graph.runtime.startServer()
                        msg = "Restarting…"
                    }
                }, modifier = Modifier.fillMaxWidth(), filled = false)
            }
            Spacer(Modifier.height(16.dp))
            Txt(
                "The file is /root/.env inside Ubuntu. Commands started by the app see changes right away; the running OpenCode server reads it on its next start.",
                size = 13.sp, color = c.textDim, lineHeight = 19.sp,
            )
        }
    }
}
