package io.github.karasichek.cloudly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.data.Integrations
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.components.Chip
import io.github.karasichek.cloudly.ui.components.IconBtn
import io.github.karasichek.cloudly.ui.components.OcSheet
import io.github.karasichek.cloudly.ui.components.OcTextField
import io.github.karasichek.cloudly.ui.components.Pill
import io.github.karasichek.cloudly.ui.components.SettingsGroup
import io.github.karasichek.cloudly.ui.components.SettingsRow
import io.github.karasichek.cloudly.ui.components.TopBar
import io.github.karasichek.cloudly.ui.components.Txt
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.screenBackdrop

/** Settings → Integrations (issue #7): bots and bridges in OpenCode's config, started and stopped here. */
@Composable
fun IntegrationsScreen(nav: Nav) {
    val c = Oc.c
    var list by remember { mutableStateOf(emptyList<Integrations.Integration>()) }
    var open by remember { mutableStateOf<Integrations.Integration?>(null) }
    LaunchedEffect(Unit) { Integrations.installSkill(); list = Integrations.all() }
    Column(Modifier.fillMaxSize().screenBackdrop("Integrations")) {
        TopBar("Integrations", left = { IconBtn(Ic.Back, { nav.pop() }) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
            Txt(
                "Bots and bridges: a Telegram or Discord bot that answers with your agent, a webhook, anything. Their chats show in the chat list with the history. Ask cloudly to \"make a Telegram bot integration\" and it appears here.",
                size = 15.sp, color = c.textDim, lineHeight = 21.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            if (list.isEmpty()) io.github.karasichek.cloudly.ui.components.EmptyState(io.github.karasichek.cloudly.ui.theme.Ic.Puzzle, "No integrations yet", "Ask cloudly in a chat to make one. They live in ~/.config/opencode/integrations inside the environment.", Modifier.padding(top = 24.dp))
            else SettingsGroup {
                list.forEach { i ->
                    SettingsRow(i.name, subtitle = i.description.ifBlank { i.command }, icon = Ic.Bot, chevron = true,
                        trailing = { if (Integrations.isRunning(i.id)) Chip("Running", color = c.ok) }, onClick = { open = i })
                }
            }
        }
    }
    open?.let { i -> IntegrationSheet(i) { open = null; list = Integrations.all() } }
}

@Composable
private fun IntegrationSheet(i: Integrations.Integration, onDone: () -> Unit) {
    val c = Oc.c
    val values = remember(i.id) { mutableStateMapOf<String, String>().apply { putAll(Integrations.values(i)) } }
    var log by remember { mutableStateOf(Integrations.log(i)) }
    val on = Integrations.isRunning(i.id)
    LaunchedEffect(on) { while (on) { kotlinx.coroutines.delay(1500); log = Integrations.log(i) } }
    OcSheet(onDone, i.name, skipHalf = false) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 28.dp).heightIn(max = 640.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (i.description.isNotBlank()) Txt(i.description, size = 15.sp, color = c.textDim)
            Txt(io.github.karasichek.cloudly.data.I18n.t("Runs:") + " " + i.command, size = 13.sp, color = c.textDim, family = Oc.mono, raw = true)
            i.settings.forEach { s ->
                Txt(s.label, size = 14.sp, color = c.textDim)
                OcTextField(values[s.key].orEmpty(), { values[s.key] = it }, placeholder = s.key, password = s.secret, mono = true)
            }
            Pill(if (on) "Stop" else "Save and start", {
                if (on) Integrations.stop(i.id)
                else {
                    Integrations.saveValues(i, values.toMap())
                    runCatching { Integrations.start(i) }.onFailure { Graph.chats.toasts.tryEmit(it.message ?: "Couldn't start it") }
                }
            }, modifier = Modifier.fillMaxWidth(), filled = !on)
            if (log.isNotBlank()) {
                Txt("Log", size = 14.sp, color = c.textDim)
                Txt(log.takeLast(2000), size = 12.sp, color = c.textDim, family = Oc.mono, raw = true)
            }
        }
    }
}
