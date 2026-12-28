package io.github.karasichek.cloudly.ui.screens

import io.github.karasichek.cloudly.ui.theme.Mo

import io.github.karasichek.cloudly.ui.components.bottomBarPadding
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import io.github.karasichek.cloudly.data.CHAT_DIR
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.Route
import io.github.karasichek.cloudly.ui.components.ComposerHost
import io.github.karasichek.cloudly.ui.components.Heading
import io.github.karasichek.cloudly.ui.components.Ico
import io.github.karasichek.cloudly.ui.components.IconBtn
import io.github.karasichek.cloudly.ui.components.Logo
import io.github.karasichek.cloudly.ui.components.TopBar
import io.github.karasichek.cloudly.ui.components.Txt
import io.github.karasichek.cloudly.ui.components.rememberComposerState
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.lookBackdrop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * The home screen's top bar: the menu and the model pill on the left, usage and the anonymous chat on the right.
 * The pill takes what the buttons leave and ends with "…" on a narrow phone.
 */
@Composable
internal fun HomeTopBar(state: io.github.karasichek.cloudly.ui.components.ComposerState, nav: Nav, ghost: Boolean, onMenu: () -> Unit, onGhost: () -> Unit) {
    val c = Oc.c
    TopBar(
        left = { Row(verticalAlignment = Alignment.CenterVertically) { io.github.karasichek.cloudly.ui.components.MenuBtn(onMenu); io.github.karasichek.cloudly.ui.components.TopModelPill(state) } },
        right = {
            io.github.karasichek.cloudly.ui.components.UsageRing(null, nav)
            io.github.karasichek.cloudly.ui.components.GhostCloudButton(ghost, onGhost)
        },
    )
}

@Composable
fun HomeScreen(nav: Nav, onMenu: () -> Unit, code: Boolean = false) {
    val c = Oc.c
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = rememberComposerState()
    var sending by remember { mutableStateOf(false) }
    var voiceHome by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    var ghost by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    val greetHint = remember { !Graph.prefs.welcomeHintShown }
    androidx.compose.runtime.LaunchedEffect(Unit) { shown = true; Graph.prefs.welcomeHintShown = true }
    val activeDevice by Graph.devices.activeId.collectAsState()
    val connected by Graph.events.connected.collectAsState()
    var dirRev by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(activeDevice, connected) {
        if (activeDevice.isNotEmpty() && connected && Graph.prefs.currentDir.isBlank()) {
            runCatching { Graph.api.serverDirectory() }.getOrNull()?.let { Graph.prefs.currentDir = it; dirRev++ }
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()

    // send animation: the text from the input "flies" to the bubble's place in the chat, the rest fades
    var flightText by remember { mutableStateOf<String?>(null) }
    var composerRect by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val prog = remember { androidx.compose.animation.core.Animatable(0f) }

    // "Share → Ask OpenCode": text and files go straight into the input
    // only the screen that's visible now takes it: "Share" may open a second instance on top of the old one
    val life = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.LaunchedEffect(life) {
        life.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) { io.github.karasichek.cloudly.data.ShareInbox.pending.collect { sh ->
            if (sh == null) return@collect
            state.text = if (state.text.isBlank()) sh.text else state.text.trimEnd() + "\n" + sh.text
            sh.uris.forEach { u -> state.attachments.add(io.github.karasichek.cloudly.data.Attachments.describe(ctx, u)) }
            io.github.karasichek.cloudly.data.ShareInbox.pending.value = null
        } }
    }
    Box(Modifier.fillMaxSize().lookBackdrop(home = true)) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Box(Modifier.graphicsLayer { alpha = 1f - prog.value }) {
            HomeTopBar(state, nav, ghost, onMenu) { ghost = !ghost }
        }
        io.github.karasichek.cloudly.ui.components.InterruptedBanner { nav.openChat(it) }
        io.github.karasichek.cloudly.ui.components.AccessBanner()
        Box(Modifier.weight(1f).fillMaxWidth()) {
        // winter: snow falls behind the greeting and settles into a drift right over the input
        if (!ghost) io.github.karasichek.cloudly.ui.components.SnowField(Modifier.matchParentSize().graphicsLayer { alpha = 1f - prog.value * 1.6f })
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - prog.value * 1.6f; translationY = -prog.value * 40f }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            androidx.compose.animation.AnimatedContent(ghost, label = "home-mode", transitionSpec = { fadeIn() togetherWith fadeOut() }) { g ->
                androidx.compose.animation.AnimatedVisibility(
                    shown, enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(Mo.SCREEN, easing = Mo.Out)) +
                        androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(Mo.SCREEN, easing = Mo.Out)) { it / 8 },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (g) {
                            // anonymous chat: a ghost cloud, nothing is saved
                            io.github.karasichek.cloudly.ui.components.GhostCloud(112.dp, eyesLook = state.text.isNotEmpty())
                            Spacer(Modifier.height(26.dp))
                            Txt("Anonymous chat", size = 24.sp, weight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            Spacer(Modifier.height(10.dp))
                            Txt("Nothing is kept: it stays out of your history and memory, and it's deleted as soon as you leave.", Modifier.padding(horizontal = 40.dp), size = 16.sp, color = c.textDim, align = TextAlign.Center, lineHeight = 23.sp)
                        } else {
                            io.github.karasichek.cloudly.ui.components.CloudHero(code, typing = state.text.isNotEmpty(), hint = greetHint)
                            androidx.compose.animation.AnimatedVisibility(state.text.isEmpty(), enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(140)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(100))) {
                                Column { Spacer(Modifier.height(22.dp)); io.github.karasichek.cloudly.ui.components.AskIdeas(code) { state.text = io.github.karasichek.cloudly.data.I18n.t(it).let { t -> if (it.endsWith(" ")) t + " " else t } } }
                            }
                        }
                    }
                }
            }
            // in December the countdown to midnight, on 1 January the greeting
            if (!ghost) io.github.karasichek.cloudly.ui.components.NewYearLine(Modifier.padding(top = 22.dp))
            Spacer(Modifier.height(80.dp))
        }
        }
        Column(
            Modifier.bottomBarPadding().onGloballyPositioned { composerRect = it.boundsInRoot() }
                .graphicsLayer { alpha = 1f - prog.value * 1.4f; translationY = prog.value * 90f },
        ) {
            // no quick chips above the field (New project, Code, Scheduled…): the home screen stays clean.
            // A code chat shows its folder and branch here, as in the chat; a tap picks another folder.
            if (code && Graph.prefs.composerChips) Box(Modifier.padding(bottom = 6.dp)) { ComposerChips(Graph.prefs.currentDir, git = !Graph.devices.isRemote) { picker = true } }
            ComposerHost(
                state = state, nav = nav, busy = sending, dashed = ghost,
                placeholder = if (code) "Describe a task" else "Ask anything",
                onStop = {},
                onVoice = if (code || ghost) null else ({ voiceHome = true }),
                onSend = {
                    val text = state.text.trim()
                    val atts = state.attachments.toList()
                    state.clear(); sending = true
                    scope.launch {
                        try {
                            val dir = if (code || Graph.devices.isRemote) Graph.prefs.currentDir else CHAT_DIR
                            if (!Graph.devices.isRemote) Graph.paths.host(dir).mkdirs()
                            // right after setup OpenCode may still be starting: the message waits on the home screen
                            // (the input shows it's busy) instead of flying off into an empty chat that hangs
                            if (!Graph.devices.isRemote && Graph.runtime.state.value !is io.github.karasichek.cloudly.runtime.RuntimeState.Running) {
                                kotlinx.coroutines.withTimeoutOrNull(90_000) { Graph.runtime.state.first { it is io.github.karasichek.cloudly.runtime.RuntimeState.Running } }
                                    ?: throw IllegalStateException(io.github.karasichek.cloudly.data.I18n.t("OpenCode is still starting, try again in a moment"))
                            }
                            if (!io.github.karasichek.cloudly.data.MegaSearch.ready(null)) throw io.github.karasichek.cloudly.data.MegaSearch.Cancelled()
                            val s = kotlinx.coroutines.withTimeoutOrNull(30_000) { Graph.chats.createSession(dir) }
                                ?: throw IllegalStateException(io.github.karasichek.cloudly.data.I18n.t("OpenCode didn't answer, try again in a moment"))
                            flightText = text
                            val flight = launch { prog.animateTo(1f, androidx.compose.animation.core.tween(Mo.SCREEN, easing = Mo.Out)) }
                            if (ghost) Graph.chats.markIncognito(s.id)
                            // the chat opens when the bubble lands, whatever the send does: with a model that doesn't
                            // answer, waiting for it here left the home screen faded out with the bubble stuck in the corner.
                            // A send that fails or hangs shows in the chat as "didn't go, send again".
                            Graph.scope.launch {
                                runCatching { kotlinx.coroutines.withTimeout(40_000) { Graph.chats.send(ctx, s.id, text, atts) } }.onFailure { e ->
                                    val msg = if (e is kotlinx.coroutines.TimeoutCancellationException) io.github.karasichek.cloudly.data.I18n.t("OpenCode didn't answer, try again in a moment") else e.message
                                    Graph.chats.stalled.update { it + (s.id to io.github.karasichek.cloudly.data.ChatHub.Stall(text, atts, msg)) }
                                }
                            }
                            flight.join()
                            nav.openChatInstant(s.id)
                        } catch (e: Exception) {
                            Graph.chats.toasts.tryEmit(e.message ?: "Could not start the chat")
                            state.text = text; state.attachments.addAll(atts)
                            flightText = null; prog.snapTo(0f)
                        } finally { sending = false }
                    }
                },
            )
        }
    }
    if (voiceHome) VoiceMode(null) { sid -> voiceHome = false; sid?.let { nav.openChatInstant(it) } }
    flightText?.let { text ->
        // bubble position and size: from the input to the top right corner, where it will be in the chat
        val bubbleMaxW = screenW * 0.88f
        val maxTextPx = with(density) { (bubbleMaxW - 36.dp).roundToPx() }
        val bodyFont = Oc.body
        val layout = remember(text, maxTextPx) {
            measurer.measure(text, androidx.compose.ui.text.TextStyle(fontSize = 16.sp, lineHeight = 23.sp, fontFamily = bodyFont), constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxTextPx))
        }
        val toW = with(density) { layout.size.width.toDp() } + 36.dp
        val toH = with(density) { layout.size.height.toDp() } + 24.dp
        val e = prog.value
        val fromW = with(density) { composerRect.width.toDp() }
        val fromH = 64.dp
        val fromX = with(density) { composerRect.left.toDp() }
        val fromY = with(density) { composerRect.top.toDp() }
        val toX = screenW - 16.dp - toW
        val toY = 168.dp
        fun lerpDp(a: androidx.compose.ui.unit.Dp, b: androidx.compose.ui.unit.Dp) = a + (b - a) * e
        Box(
            Modifier.offset(lerpDp(fromX, toX), lerpDp(fromY, toY)).size(lerpDp(fromW, toW), lerpDp(fromH, toH))
                .clip(Oc.round(lerpDp(32.dp, 22.dp)))
                .background(androidx.compose.ui.graphics.lerp(c.surface, c.userBubble, e)),
        ) {
            Text(
                text, color = c.text, fontSize = 16.sp, lineHeight = 23.sp, fontFamily = Oc.body,
                modifier = Modifier.padding(horizontal = lerpDp(24.dp, 18.dp), vertical = lerpDp(18.dp, 12.dp)),
            )
        }
    }
    }
    if (picker) ProjectPicker({ picker = false })
}

private val tips = listOf(
    "Say \"remember that…\" and OpenCode keeps it on a memory shelf.",
    "Hold a message to copy it, edit it or select text.",
    "Tap the ghost for a chat that leaves no trace.",
    "Scheduled runs a prompt every day at a time you pick.",
    "Switch the model right from the composer.",
    "Attach screenshots and photos: OpenCode can read them.",
)

private val codeTips = listOf(
    "Pick the project in the corner before you start.",
    "Code → Add device lets you steer OpenCode on your computer.",
    "Permissions decide what OpenCode may change without asking.",
    "Artifacts collects the files OpenCode wrote for you.",
)

internal fun tipList(code: Boolean): List<String> = if (code) codeTips else tips

internal fun nextTipIndex(i: Int, size: Int): Int = if (size <= 0) 0 else (i + 1) % size
