package io.github.karasichek.cloudly.ui.screens

import io.github.karasichek.cloudly.ui.theme.Mo

import io.github.karasichek.cloudly.ui.components.bottomBarPadding
import io.github.karasichek.cloudly.ui.components.tap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.height
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.api.arr
import io.github.karasichek.cloudly.api.long
import io.github.karasichek.cloudly.api.str
import io.github.karasichek.cloudly.data.ChatMessage
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.components.ComposerHost
import io.github.karasichek.cloudly.ui.components.DiffView
import io.github.karasichek.cloudly.ui.components.Ico
import io.github.karasichek.cloudly.ui.components.IconBtn
import io.github.karasichek.cloudly.ui.components.ImageViewer
import io.github.karasichek.cloudly.ui.components.OcDialog
import io.github.karasichek.cloudly.ui.components.OcSheet
import io.github.karasichek.cloudly.ui.components.OcTextField
import io.github.karasichek.cloudly.ui.components.PulsingLogo
import io.github.karasichek.cloudly.ui.components.Spinner
import io.github.karasichek.cloudly.ui.components.TopBar
import io.github.karasichek.cloudly.ui.components.Txt
import io.github.karasichek.cloudly.ui.components.rememberComposerState
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.lookBackdrop
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.scrollBy
import kotlinx.serialization.json.JsonObject

@Composable
fun ChatScreen(id: String, nav: Nav, onMenu: () -> Unit) {
    val c = Oc.c
    val ctx = LocalContext.current
    val hub = Graph.chats
    val scope = rememberCoroutineScope()
    val chat = remember(id) { hub.chat(id) }
    val sessions by hub.sessions.collectAsState()
    val statuses by hub.statuses.collectAsState()
    val retries by hub.retries.collectAsState()
    val perms by hub.permissions.collectAsState()
    val questions by hub.questions.collectAsState()
    val session = sessions.firstOrNull { it.id == id } ?: hub.session(id)
    val incognito = hub.isIncognito(id)
    val busy = statuses[id] == "busy" || statuses[id] == "retry"
    // a Mega search: the planet and the page cards while it searches, the planet behind the report after
    val megaRun = if (io.github.karasichek.cloudly.data.MegaSearch.isMega(id)) io.github.karasichek.cloudly.data.MegaSearch.run(id) else null
    val megaLive = megaRun?.phase.let { it == io.github.karasichek.cloudly.data.MegaSearch.Phase.Search || it == io.github.karasichek.cloudly.data.MegaSearch.Phase.Paused }
    var megaBand by remember { mutableStateOf(0.dp) }
    val state = rememberComposerState()
    val listState = rememberLazyListState()
    // the room under a just-sent message (see the list below): its item and size, for the follow loop
    val roomAt = remember { androidx.compose.runtime.mutableIntStateOf(-1) }
    // an error card's "Change model" opens this chat's picker
    val pickReq = io.github.karasichek.cloudly.ui.components.UiRequests.pickModel
    val pickStart = remember(id) { pickReq }
    LaunchedEffect(pickReq) { if (pickReq > pickStart) state.showModel = true }
    var viewer by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    var menu by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showDiff by remember { mutableStateOf(false) }
    var showTimeline by remember { mutableStateOf(false) }
    var showChapters by remember { mutableStateOf(false) }
    var showGit by remember { mutableStateOf(false) }
    var showFiles by remember { mutableStateOf(false) }
    var chapterJump by remember { mutableStateOf<String?>(null) }
    var actionsFor by remember { mutableStateOf<ChatMessage?>(null) }
    var selectText by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<ChatMessage?>(null) }
    val pinned = Graph.prefs.pinnedSet()
    // a finished Mega search opens at its top: the planet, then the report rising over it as you scroll
    var stick by remember { mutableStateOf(!io.github.karasichek.cloudly.data.MegaSearch.isMega(id)) }
    // a finger on the list: the auto-follow waits, so a button doesn't slide away from under a tap
    var touching by remember { mutableStateOf(false) }
    var voice by remember { mutableStateOf(false) }
    var sendingNow by remember { mutableStateOf(false) }
    // this chat's own model in the picker while it is open, the last picked one again after
    androidx.compose.runtime.DisposableEffect(id) {
        io.github.karasichek.cloudly.data.ChatModels.enter(id)
        onDispose { io.github.karasichek.cloudly.data.ChatModels.leave(id) }
    }
    // an older chat with nothing saved yet: its model is read from the replies once they load
    val loaded = chat.messages.isNotEmpty()
    LaunchedEffect(id, loaded) { if (loaded) io.github.karasichek.cloudly.data.ChatModels.enter(id) }
    // what you were typing stays with the chat (across leaving it and closing the app) until you send or erase it
    LaunchedEffect(id) {
        (Graph.chats.drafts.remove(id) ?: Graph.prefs.draft(id).takeIf { it.isNotEmpty() })?.let { state.text = it }
        snapshotFlow { state.text }.collectLatest { t ->
            kotlinx.coroutines.delay(300)
            if (!incognito && editing == null) Graph.prefs.setDraft(id, t)
        }
    }
    DisposableEffect(id) { onDispose { if (!incognito && editing == null) Graph.prefs.setDraft(id, state.text) } }

    LaunchedEffect(id) {
        if (chat.directory == null) chat.directory = hub.session(id)?.directory
        chat.load()
    }

    // An incognito session disappears when the screen closes.
    DisposableEffect(id) {
        hub.viewing = id; hub.seen(id)
        hub.viewers[id] = (hub.viewers[id] ?: 0) + 1
        onDispose {
            if (hub.viewing == id) hub.viewing = null
            hub.viewers[id] = ((hub.viewers[id] ?: 1) - 1).coerceAtLeast(0)
            if (hub.isIncognito(id)) hub.leaveIncognito(id)
        }
    }

    // "Sticking" to the bottom: drag the list and it unsticks; reach the end (yourself or with the button) and it sticks again.
    // "At the bottom" is near it, not exactly at it: while a reply grows, the end moves away under
    // the finger, and an exact check left the chat unstuck after you had scrolled all the way down.
    // But only on the way down: a small pull up from the bottom stays where you left it.
    val density = androidx.compose.ui.platform.LocalDensity.current
    fun nearEnd(): Boolean {
        val i = listState.layoutInfo
        val last = i.visibleItemsInfo.lastOrNull() ?: return true
        if (last.index < i.totalItemsCount - 1) return false
        return last.offset + last.size - (i.viewportEndOffset - i.afterContentPadding) < with(density) { 160.dp.toPx() }
    }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            when (it) {
                is androidx.compose.foundation.interaction.DragInteraction.Start -> stick = false
                is androidx.compose.foundation.interaction.DragInteraction.Stop, is androidx.compose.foundation.interaction.DragInteraction.Cancel ->
                    if (listState.lastScrolledForward && nearEnd()) stick = true
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollForward }.collect { if (!it) stick = true }
    }
    // a fling that ends by the bottom sticks too
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { if (!it && !stick && listState.lastScrolledForward && nearEnd()) stick = true }
    }
    // While stuck, the bottom is caught up smoothly frame by frame, not with a jump on every incoming chunk.
    LaunchedEffect(listState) {
        var lastViewport = listState.layoutInfo.viewportEndOffset
        while (true) {
            snapshotFlow { stick && !touching && listState.canScrollForward }.first { it }
            androidx.compose.runtime.withFrameNanos { }
            val info = listState.layoutInfo
            // the keyboard is moving and the list got shorter: follow it in the same frame, not behind it
            val viewport = info.viewportEndOffset
            val resized = lastViewport != 0 && viewport != lastViewport
            lastViewport = viewport
            val seen = info.visibleItemsInfo.lastOrNull() ?: continue
            // room under a just-sent message: the reply grows into it, so hold that message at the top and don't
            // chase the end. The room is measured a frame late; chasing it moved the chat up and back on every line.
            info.visibleItemsInfo.firstOrNull { it.index == roomAt.intValue }?.let { top ->
                if (top.offset > 0) listState.scrollBy(if (resized) top.offset.toFloat() else maxOf(2f, top.offset * 0.4f).coerceAtMost(top.offset.toFloat()))
                continue
            }
            // a new message or two just came in below: glide down to them instead of jumping
            if (seen.index < info.totalItemsCount - 2 && seen.index >= info.totalItemsCount - 4) { runCatching { listState.animateScrollToItem(info.totalItemsCount - 1) }; continue }
            // the end is far away (opened an old chat, tapped "down"): go straight there
            if (seen.index < info.totalItemsCount - 2) { listState.scrollToItem(info.totalItemsCount - 1); continue }
            // the last chunk is still past the screen edge: catch up smoothly, not with a jump
            val gap = if (seen.index < info.totalItemsCount - 1) info.mainAxisItemSpacing + 1 else 0
            val rest = (seen.offset + seen.size + gap - (info.viewportEndOffset - info.afterContentPadding)).toFloat()
            if (rest > 0.5f) listState.scrollBy(if (resized) rest else maxOf(2f, rest * 0.4f))
        }
    }
    // first time the chat is shown: straight to the end, without scrolling through the whole history
    // opened from a search result: to that message instead (it lights up for a moment)
    val jumpTo = remember(id) { io.github.karasichek.cloudly.data.Search.jump?.takeIf { it.first == id }?.second.also { if (it != null) io.github.karasichek.cloudly.data.Search.jump = null } }
    var lit by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(chat.messages.isNotEmpty()) {
        if (chat.messages.isNotEmpty() && megaRun == null) {
            androidx.compose.runtime.withFrameNanos { }
            val total = listState.layoutInfo.totalItemsCount
            if (total > 0) listState.scrollToItem(total - 1)
        }
    }

    fun imageList(): List<String> = chat.messages.flatMap { m ->
        m.parts.flatMap { p ->
            buildList {
                if (isImagePart(p)) p.raw.str("url")?.let(::add)
                p.raw["state"]?.let { st -> (st as? JsonObject)?.arr("attachments")?.forEach { a ->
                    val o = a as? JsonObject; if (o?.str("mime")?.startsWith("image/") == true) o.str("url")?.let(::add)
                } }
            }
        }
    }

    // going back: the edit or undo waiting for "yes" after the warning of what is lost
    var rewindAsk by remember { mutableStateOf<Pair<ChatMessage, Boolean>?>(null) }
    fun startEdit(m: ChatMessage) { editing = m; state.attachments.clear(); state.text = userText(m) }
    fun beginEdit(m: ChatMessage) {
        // the last message: nothing after it to lose, edit right away
        if (io.github.karasichek.cloudly.data.Rewind.warning(io.github.karasichek.cloudly.data.Rewind.risk(chat.messages.toList(), m.id), editing = true).isEmpty()) startEdit(m)
        else rewindAsk = m to true
    }
    fun retry(m: ChatMessage) {
        val parent = chat.messages.firstOrNull { it.id == m.info.parentID } ?: return
        scope.launch { runCatching { hub.edit(ctx, id, parent, userText(parent), emptyList()) }.onFailure { hub.toasts.tryEmit(it.message ?: "Retry failed") } }
    }

    // links to environment files (/root/…) open as files, the rest as usual
    val sysUri = androidx.compose.ui.platform.LocalUriHandler.current
    val uris = remember(sysUri, id) {
        object : androidx.compose.ui.platform.UriHandler {
            override fun openUri(uri: String) {
                when {
                    uri.startsWith("/") && Graph.devices.isRemote -> io.github.karasichek.cloudly.ui.components.FileView.open(io.github.karasichek.cloudly.ui.components.ViewSrc.Remote(uri, hub.session(id)?.directory))
                    uri.startsWith("/") -> io.github.karasichek.cloudly.ui.components.OutFiles.host(uri)?.let { io.github.karasichek.cloudly.ui.components.FileView.open(io.github.karasichek.cloudly.ui.components.ViewSrc.Local(it)) } ?: hub.toasts.tryEmit("File not found: $uri")
                    // web pages open in the app's own browser, like in Claude
                    uri.startsWith("http://") || uri.startsWith("https://") -> nav.push(io.github.karasichek.cloudly.ui.Route.Preview(uri, null))
                    else -> runCatching { sysUri.openUri(uri) }
                }
            }
        }
    }
    val selBar = remember { io.github.karasichek.cloudly.ui.components.ChatTextToolbar() }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides uris) {
    // the messages run under the top bar and the input, which float over them half see-through:
    // no edge the text stops at, and the padding keeps the first and last lines clear of both
    val dens = androidx.compose.ui.platform.LocalDensity.current
    var topPad by remember { mutableStateOf(0.dp) }
    // the input's height: it changes on every frame while the input opens and folds, so the list and the
    // "to the end" button read it while laying out, not while composing (that rebuilt the whole chat each frame)
    val bottomPadState = remember { mutableStateOf(0.dp) }
    var bottomPad by bottomPadState
    Box(Modifier.fillMaxSize().lookBackdrop().imePadding()) {
        Box(Modifier.fillMaxSize()) {
            val skeleton = chat.loading && chat.messages.isEmpty()
            // the shape of a conversation while it loads, fading out as the messages fade in
            androidx.compose.animation.AnimatedVisibility(skeleton, enter = androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)), exit = androidx.compose.animation.fadeOut(tween(Mo.MEDIUM, easing = Mo.Out))) {
                // a short question on the right, a reply under it
                Column(Modifier.fillMaxSize().padding(top = topPad).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                    Row { Spacer(Modifier.weight(0.4f)); io.github.karasichek.cloudly.ui.components.Skeleton(Modifier.weight(0.6f), lines = 1, height = 40.dp) }
                    io.github.karasichek.cloudly.ui.components.Skeleton(lines = 4)
                    Row { Spacer(Modifier.weight(0.5f)); io.github.karasichek.cloudly.ui.components.Skeleton(Modifier.weight(0.5f), lines = 1, height = 40.dp) }
                    io.github.karasichek.cloudly.ui.components.Skeleton(lines = 3)
                }
            }
            if (skeleton) Unit
            else if (megaLive) {
                io.github.karasichek.cloudly.ui.mega.MegaScene(id, chat, topPad, bottomPad)
            } else {
                if (megaRun != null) io.github.karasichek.cloudly.ui.mega.MegaBackdrop(id, chat, topPad, bottomPad) { megaBand = it }
                // one reply's steps arrive as separate messages: merge them into one turn. Rebuilt only when
                // messages come or go, not on every chunk of text (the text is read inside each item)
                val turns by remember(chat) {
                    androidx.compose.runtime.derivedStateOf {
                        ArrayList<List<ChatMessage>>().apply {
                            chat.messages.forEach { m ->
                                val prev = lastOrNull()
                                if (prev != null && !m.info.isUser && !prev.last().info.isUser) set(lastIndex, prev + m) else add(listOf(m))
                            }
                        }
                    }
                }
                LaunchedEffect(jumpTo, turns.size) {
                    if (jumpTo == null || lit == jumpTo + "/done") return@LaunchedEffect
                    val at = turns.indexOfFirst { t -> t.any { it.id == jumpTo } }
                    if (at < 0) {
                        // older than the 400 loaded, or not here yet: wait for the load, then the end as usual
                        if (chat.live) { lit = jumpTo + "/done"; listState.scrollToItem(chat.messages.size) }
                        return@LaunchedEffect
                    }
                    stick = false
                    listState.scrollToItem(at, -with(dens) { 96.dp.roundToPx() })
                    lit = jumpTo
                    kotlinx.coroutines.delay(1600)
                    lit = jumpTo + "/done"
                }
                // Like in Claude: a message sent here goes to the top of the screen with room below for the reply,
                // instead of sitting at the bottom with nowhere to scroll; the room shrinks as the reply fills it.
                // Only for a message sent since the chat opened (or just before, from Home), so old chats end as they did.
                val openedAt = remember { System.currentTimeMillis() }
                val roomFrom by remember(chat) {
                    androidx.compose.runtime.derivedStateOf {
                        val first = turns.indexOfFirst { it.first().info.isUser }
                        val last = turns.indexOfLast { it.first().info.isUser }
                        if (first >= 0 && last > first && turns[last].first().info.time.created >= openedAt - 120_000) last else -1
                    }
                }
                val room by remember(listState) {
                    androidx.compose.runtime.derivedStateOf {
                        val from = roomFrom; val tail = turns.size
                        if (from < 0) 0 else {
                            val info = listState.layoutInfo
                            val seen = info.visibleItemsInfo.filter { it.index in from until tail }
                            // part of the turn is off screen: it already fills more than the screen
                            if (seen.size != tail - from) 0
                            else (info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding - seen.sumOf { it.size } - info.mainAxisItemSpacing * (tail - from)).coerceAtLeast(0)
                        }
                    }
                }
                androidx.compose.runtime.SideEffect { roomAt.intValue = if (room > 0) roomFrom else -1 }
                // the messages read at Kimi's size (measured off their chat: ~17.5 sp text, 29 dp lines),
                // a step above the rest of the app; the app's text size setting still scales it
                val dens = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalTextToolbar provides selBar,
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(dens.density, dens.fontScale * CHAT_TEXT),
                    io.github.karasichek.cloudly.ui.components.LocalChatText provides true,
                ) {
                LaunchedEffect(chapterJump) {
                    val target = chapterJump ?: return@LaunchedEffect
                    val at = turns.indexOfFirst { t -> t.any { it.id == target } }
                    if (at >= 0) { stick = false; listState.animateScrollToItem(at) }
                    chapterJump = null
                }
                LazyColumn(Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            touching = e.changes.any { it.pressed }
                        }
                    }
                }, state = listState, verticalArrangement = Arrangement.spacedBy(when (Graph.prefs.chatDensity) { "compact" -> 8.dp; "roomy" -> 30.dp; else -> 18.dp }), contentPadding = remember(topPad, megaRun != null, megaBand) { LivePadding(topPad + 8.dp + (if (megaRun != null) megaBand else 0.dp)) { bottomPadState.value + 12.dp } }) {
                    items(turns, key = { it.first().key }) { turn ->
                        val m = turn.last()
                        val head = turn.first()
                        val open = { u: String -> val l = imageList(); viewer = l to l.indexOf(u).coerceAtLeast(0) }
                        // our own bubble already appeared as a draft (zzzz-local-…); the real one from the server replaces it without appearing twice
                        Appear(animate = chat.live && head.id !in chat.initialIds && !(m.info.isUser && !m.id.startsWith("zzzz-local")), modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)) {
                            val found by androidx.compose.animation.core.animateFloatAsState(if (lit != null && turn.any { it.id == lit }) 1f else 0f, tween(if (lit != null) 150 else 600), label = "found")
                            Column(if (found > 0f) Modifier.background(Oc.c.accent.copy(alpha = 0.12f * found), Oc.round(16.dp)) else Modifier) {
                            ChapterLine(id, head.id)
                            if (head !== m) ChapterLine(id, m.id)
                            if (m.info.isUser) {
                                UserBubble(m, open, onSelect = { selectText = userText(m) }, onEdit = { beginEdit(m) })
                                // sent while the agent works: the server hands it over at the next step, until then it says so
                                if (busy && m === chat.messages.lastOrNull { it.info.isUser } && chat.messages.none { it.info.parentID == m.id } &&
                                    chat.messages.any { !it.info.isUser && it.info.time.completed == null && it.info.time.created <= m.info.time.created })
                                    Txt("It reads this after the current step", Modifier.fillMaxWidth().padding(start = 16.dp, end = 22.dp, top = 6.dp), size = 13.sp, color = Oc.c.textDim, align = androidx.compose.ui.text.style.TextAlign.End)
                            } else AssistantBlock(
                                m, m === chat.messages.lastOrNull(), open, onLong = { actionsFor = m },
                                parts = if (turn.size == 1) m.parts else turn.flatMap { it.parts },
                                onRetry = if (m === chat.messages.lastOrNull() && !busy && m.info.time.completed != null) ({ retry(m) }) else null,
                            )
                            }
                        }
                    }
                    item(key = "tail") {
                        // "Thinking…" fades in and out: without it the chat tail jumped in height
                        // the room is a minimum outside the size animation: it gives way as the reply grows, without lagging behind it
                        Column(Modifier.fillMaxWidth().heightIn(min = with(dens) { room.toDp() }).animateContentSize(tween(Mo.SMALL, easing = Mo.Out)).padding(horizontal = 20.dp)) {
                            chat.loadError?.let { Txt(it, size = 14.sp, color = c.danger) }
                            // right after a reply ends the mascot reacts for a moment, by its eyes
                            val outcome = io.github.karasichek.cloudly.ui.components.MascotSignals.outcome
                            var reacting by remember { mutableStateOf(false) }
                            LaunchedEffect(outcome) { if (outcome != null && System.currentTimeMillis() - outcome.at < 1000) { reacting = true; kotlinx.coroutines.delay(1800); reacting = false } }
                            if (!busy && reacting && outcome != null && outcome.sessionId == id) Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                io.github.karasichek.cloudly.ui.components.CloudOutcomeGlyph(outcome.ok, 32.dp)
                                Spacer(Modifier.width(10.dp))
                                Txt(if (outcome.ok) "Done" else "That didn't work", size = 15.sp, color = c.textDim)
                            }
                            if (busy) io.github.karasichek.cloudly.ui.components.ThinkingIndicator(
                                if (statuses[id] == "retry") io.github.karasichek.cloudly.ui.components.Work.Wait else workKind(chat.messages.lastOrNull()),
                                Modifier.padding(vertical = 4.dp),
                            )
                            // while the agent works you can go play with the mascot
                            if (busy) Txt(
                                "Play with cloudly while you wait ›", size = 13.sp, color = c.textDim,
                                modifier = Modifier.clip(Oc.round(8.dp)).clickable { nav.push(io.github.karasichek.cloudly.ui.Route.Mascot) }.padding(vertical = 4.dp),
                            )
                            retries[id]?.let { RetryCard(it, nav, onStop = { scope.launch { runCatching { Graph.chats.stop(id) } } }) }
                            val stall = Graph.chats.stalled.collectAsState().value[id]
                            if (stall != null && !busy && !sendingNow) StallCard(stall, onAgain = {
                                Graph.chats.stalled.value = Graph.chats.stalled.value - id
                                stick = true
                                scope.launch { runCatching { hub.send(ctx, id, stall.text, stall.atts) }.onFailure { hub.toasts.tryEmit(it.message ?: "Send failed") } }
                            }, onHide = { Graph.chats.stalled.value = Graph.chats.stalled.value - id })
                        }
                    }
                }
                }
            }
            // "down": by the right edge so it doesn't cover the text, a 48 dp target around a 40 dp circle
            // only when there is something below: the empty room under a just-sent message is not "more chat"
            val endSeen by remember(listState) { androidx.compose.runtime.derivedStateOf {
                val info = listState.layoutInfo
                info.totalItemsCount == 0 || info.visibleItemsInfo.lastOrNull()?.index == info.totalItemsCount - 1
            } }
            androidx.compose.animation.AnimatedVisibility(
                !stick && !endSeen, Modifier.align(Alignment.BottomEnd).padding(end = 12.dp).offset { androidx.compose.ui.unit.IntOffset(0, -(bottomPadState.value + 8.dp).roundToPx()) },
                enter = androidx.compose.animation.fadeIn(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.scaleIn(tween(Mo.SMALL, easing = Mo.Out), initialScale = 0.8f),
                exit = androidx.compose.animation.fadeOut(tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.scaleOut(tween(Mo.SMALL, easing = Mo.Out), targetScale = 0.8f),
            ) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = io.github.karasichek.cloudly.data.I18n.t("Scroll down")) { stick = true; scope.launch { listState.animateScrollToItem(chat.messages.size) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(c.surfaceHigh).border(1.dp, c.border, CircleShape), contentAlignment = Alignment.Center) {
                        Ico(Ic.ChevronDown, size = 22.dp, contentDescription = io.github.karasichek.cloudly.data.I18n.t("Scroll down"))
                    }
                }
            }
        }
        // the top darkens the messages that go under it, fading out a little below the bar instead of a hard edge
        val shade = c.bg
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().onSizeChanged { topPad = with(dens) { it.height.toDp() } }
                .drawBehind {
                    val h = size.height + 36.dp.toPx()
                    drawRect(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to shade.copy(alpha = 0.92f), 0.55f to shade.copy(alpha = 0.75f), 1f to shade.copy(alpha = 0f), endY = h,
                        ),
                        size = androidx.compose.ui.geometry.Size(size.width, h),
                    )
                },
        ) {
            TopBar(
                title = null,
                left = { Row(verticalAlignment = Alignment.CenterVertically) { if (incognito) IconBtn(Ic.Close, { nav.pop() }) else io.github.karasichek.cloudly.ui.components.MenuBtn(onMenu); io.github.karasichek.cloudly.ui.components.TopModelPill(state) } },
                right = {
                    if (megaLive) io.github.karasichek.cloudly.ui.mega.MegaPauseButton(id) else io.github.karasichek.cloudly.ui.components.UsageRing(chat, nav)
                    if (!incognito) {
                        // no title over the chat: rename, pin, memory, changes, fork, compact, archive and delete live here
                        Box {
                            // the same round button as the usage ring next to it, so the two sit as a pair
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).background(c.surfaceHigh).border(1.dp, c.border, CircleShape).tap { menu = true },
                                contentAlignment = Alignment.Center,
                            ) { Ico(Ic.More, size = 22.dp) }
                            if (menu) ChatMenu(
                                onDismiss = { menu = false },
                                items = listOfNotNull(
                                    // asked for by people: a fresh chat in one tap, set apart at the top
                                    MenuItem("New chat", Ic.Plus, lead = true) { nav.root(io.github.karasichek.cloudly.ui.Route.Home) },
                                    MenuItem("Rename", Ic.Edit) { rename = true },
                                    MenuItem(if (id in pinned) "Unpin" else "Pin", Ic.Pin) { Graph.prefs.togglePin(id) },
                                    if (!Graph.prefs.memoryEnabled) null else Graph.prefs.memoryOn(id).let { on ->
                                        MenuItem(if (on) "Turn off memory here" else "Turn on memory here", Ic.Sparkle) {
                                            hub.setChatMemory(id, !on)
                                            hub.toasts.tryEmit(if (!on) "Memory is on in this chat" else "This chat won't read or save memory")
                                        }
                                    },
                                    if (Chapters.of(id).none { ch -> chat.messages.any { it.id == ch.messageId } }) null else MenuItem("Chapters", Ic.Menu) { showChapters = true },
                                    MenuItem(if (Graph.prefs.replyCards) "Replies without sections" else "Split replies into sections", Ic.Sections) { Graph.prefs.replyCards = !Graph.prefs.replyCards },
                                    MenuItem("Timeline", Ic.Clock) { showTimeline = true },
                                    if (Graph.devices.isRemote || chat.directory.isNullOrBlank()) null else MenuItem("Git", Ic.Branch) { showGit = true },
                                    MenuItem("Changes", Ic.Diff) { showDiff = true },
                                    MenuItem("Files", Ic.File) { showFiles = true },
                                    MenuItem("Fork", Ic.Branch) { scope.launch { runCatching { Graph.api.forkSession(id, chat.directory, null) }.getOrNull()?.let { nav.openChat(it.id) } } },
                                    MenuItem("Compact context", Ic.Scroll) { scope.launch { runCatching { Graph.api.summarize(id, chat.directory, Graph.prefs.providerId, Graph.prefs.modelId) } } },
                                    MenuItem("Archive", Ic.Archive) { scope.launch { runCatching { Graph.api.archiveSession(id, chat.directory) }; nav.pop() } },
                                    MenuItem("Delete", Ic.Trash, danger = true) { confirmDelete = true },
                                ),
                            )
                        }
                    }
                },
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { bottomPad = with(dens) { it.height.toDp() } }) {
            // the chat's own requests first, then its helpers' (they would wait unseen otherwise)
            val allS by hub.allSessions.collectAsState()
            val myPerm = perms.firstOrNull { it.sessionID == id } ?: perms.firstOrNull { p -> allS[p.sessionID]?.parentID == id }
            val myQuestion = questions.firstOrNull { it.sessionID == id }
            if (io.github.karasichek.cloudly.data.Rewind.undone[id] == true && editing == null) Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(Oc.round(20.dp)).background(c.surface).padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Ico(Ic.Refresh, tint = c.textDim, size = 18.dp); Spacer(Modifier.width(10.dp))
                Txt("Undone. Your next message makes it final.", size = 14.sp, color = c.textDim, modifier = Modifier.weight(1f))
                io.github.karasichek.cloudly.ui.components.SmallButton("Restore", { scope.launch { runCatching { hub.restoreUndone(id) }.onFailure { hub.toasts.tryEmit(it.message ?: "Couldn't restore") } } })
            }
            editing?.let {
                Row(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(Oc.round(20.dp)).background(c.surface).padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ico(Ic.Edit, tint = c.textDim, size = 18.dp); Spacer(Modifier.width(10.dp))
                    Txt("Editing a message: the chat goes back to it", size = 14.sp, color = c.textDim, modifier = Modifier.weight(1f))
                    IconBtn(Ic.Close, { editing = null; state.clear() }, size = 40.dp, iconSize = 18.dp)
                }
            }
            io.github.karasichek.cloudly.ui.components.InterruptedCard(id)
            if (myQuestion == null && myPerm == null) io.github.karasichek.cloudly.ui.components.HelperClouds(id)
            // folder · branch of a code chat, a tap opens Git (Settings → Layout); the preview sits to their right, above the plan
            val dir = chat.directory
            if (myQuestion == null && myPerm == null) Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val showDir = Graph.prefs.composerChips && !dir.isNullOrBlank() && dir.trimEnd('/') != io.github.karasichek.cloudly.data.CHAT_DIR
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (showDir) ComposerChips(dir!!, git = !Graph.devices.isRemote, modifier = Modifier.padding(top = 4.dp)) { showGit = true }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    io.github.karasichek.cloudly.ui.components.PreviewChips(chat, id, nav)
                }
            }
            // the agent's plan, right over the input while it works
            // the plan was written after the last message of yours: it is this reply's, done or not
            val fresh = chat.messages.takeLastWhile { !it.info.isUser }.any { m -> m.parts.any { it.type == "tool" && it.raw.str("tool") == "todowrite" } }
            if (myQuestion == null && myPerm == null) io.github.karasichek.cloudly.ui.components.ProgressCard(chat.todos, busy, id, fresh)
            if (myQuestion != null || myPerm != null) Box(Modifier.bottomBarPadding().padding(bottom = 8.dp)) {
                androidx.compose.animation.AnimatedContent(myQuestion?.id ?: myPerm?.id, label = "ask", transitionSpec = {
                    (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(Mo.SMALL, easing = Mo.Out)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(Mo.SMALL, easing = Mo.Out)) { it / 4 }) togetherWith
                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(Mo.TAP, easing = Mo.Out))
                }) { _ ->
                    if (myQuestion != null) QuestionPanel(myQuestion, chat.directory)
                    else if (myPerm != null && myPerm.permission == "task") io.github.karasichek.cloudly.ui.components.TaskPermissionPanel(myPerm, chat.directory)
                    else if (myPerm != null) Column {
                        if (myPerm.sessionID != id) Txt(io.github.karasichek.cloudly.data.Team.display(allS[myPerm.sessionID]?.agent) + " " + io.github.karasichek.cloudly.data.I18n.t("asks"), Modifier.padding(start = 24.dp, bottom = 6.dp), size = 13.sp, color = Oc.c.accent, raw = true)
                        PermissionPanel(myPerm, chat.directory)
                    }
                }
            } else Box(Modifier.bottomBarPadding()) {
                ComposerHost(
                    state = state, nav = nav, busy = busy || sendingNow, sessionId = id,
                    placeholder = if (sendingNow) "Sending…" else if (editing != null) "Edit your message" else if (megaLive) "Add a hint while it searches" else if (busy) "Change something on the way" else "Reply to ${if (io.github.karasichek.cloudly.data.Persona.on) "cloudly" else "OpenCode"}…",
                    dashed = incognito, floating = true,
                    onSend = {
                        val text = state.text.trim()
                        val atts = state.attachments.toList()
                        val e = editing
                        state.clear(); stick = true; editing = null; sendingNow = true
                        scope.launch {
                            runCatching { if (e != null) hub.edit(ctx, id, e, text, atts) else hub.send(ctx, id, text, atts) }
                                .onFailure {
                                    // the risk notice was declined: the text comes back to the input
                                    if (it is io.github.karasichek.cloudly.data.MegaSearch.Cancelled) { state.text = text; state.attachments.addAll(atts) }
                                    else hub.toasts.tryEmit(it.message ?: "Send failed")
                                }
                            sendingNow = false
                        }
                    },
                    onStop = {
                        if (megaLive) io.github.karasichek.cloudly.data.MegaSearch.finish(id, "the user stopped it")
                        else scope.launch { runCatching { Graph.chats.stop(id) } }
                    },
                    onVoice = if (incognito) null else ({ voice = true }),
                )
            }
        }
    }

    io.github.karasichek.cloudly.ui.components.SelectionBarHost(
        selBar,
        onReply = { t -> state.text = t.trim().lines().joinToString("\n") { "> $it" } + "\n\n" + state.text },
        onRead = { t -> Speaker.toggle(ctx, t) },
    )
    }

    viewer?.let { (urls, i) -> ImageViewer(urls, i) { viewer = null } }
    if (voice) VoiceMode(id) { voice = false }

    actionsFor?.let { m ->
        MessageActionsSheet(
            m, onDismiss = { actionsFor = null },
            onSelect = { selectText = messageText(m) },
            onEdit = if (m.info.isUser) ({ beginEdit(m) }) else null,
            onRetry = if (!m.info.isUser) ({ retry(m) }) else null,
            onUndo = if (!m.info.isUser && !Graph.devices.isRemote) ({ rewindAsk = m to false }) else null,
            // the copy keeps everything up to and including this message
            onFork = {
                val next = chat.messages.getOrNull(chat.messages.indexOf(m) + 1)?.id
                scope.launch { runCatching { Graph.api.forkSession(id, chat.directory, next) }.getOrNull()?.let { nav.openChat(it.id) } }
            },
            onDelete = { scope.launch { runCatching { Graph.api.deleteMessage(id, chat.directory, m.id) }.onSuccess { chat.messages.remove(m) } } },
            sessionId = id,
            onQuote = { t -> state.text = t.trim().lines().joinToString("\n") { "> $it" } + "\n\n" + state.text },
        )
    }
    selectText?.let { SelectTextSheet(it) { selectText = null } }
    rewindAsk?.let { (m, isEdit) ->
        val lines = remember(m.id) { io.github.karasichek.cloudly.data.Rewind.warning(io.github.karasichek.cloudly.data.Rewind.risk(chat.messages.toList(), m.id), isEdit) }
        io.github.karasichek.cloudly.ui.components.OcDialog(if (isEdit) "Edit an earlier message?" else "Undo from here?", { rewindAsk = null }, if (isEdit) "Edit" else "Undo", {
            rewindAsk = null
            if (isEdit) startEdit(m)
            else scope.launch { runCatching { hub.undoFrom(id, m) }.onFailure { hub.toasts.tryEmit(it.message ?: "Couldn't undo") } }
        }, danger = !isEdit) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt(if (isEdit) "The chat goes back to this message and the agent answers your new text." else "The chat goes back to before this reply.", size = 15.sp, color = c.textDim, lineHeight = 21.sp)
                (lines.ifEmpty { listOf("Nothing after it is lost.") }).forEach { Txt("• $it", size = 15.sp, lineHeight = 21.sp) }
                if (!isEdit) Txt("Until you send the next message, Restore brings it all back.", size = 14.sp, color = c.textDim)
            }
        }
    }

    if (rename) {
        var t by remember { mutableStateOf(session?.title.orEmpty()) }
        OcDialog("Rename session", { rename = false }, "Save", {
            rename = false
            scope.launch { runCatching { Graph.api.renameSession(id, chat.directory, t) } }
        }) { OcTextField(t, { t = it }) }
    }
    // no "are you sure?": leave the chat, it disappears, and "Undo" at the bottom brings it back
    if (confirmDelete) LaunchedEffect(Unit) { confirmDelete = false; nav.pop(); hub.deleteWithUndo(listOf(id)) }
    val touched = remember(id, chat.messages.size, showDiff, showGit, showFiles) { chat.messages.flatMap { changedFiles(it.parts) }.distinct() }
    val workDir = remember(chat.directory, touched) { io.github.karasichek.cloudly.data.Git.projectDir(chat.directory, touched) }
    if (showDiff) DiffSheet(id, workDir, touched) { showDiff = false }
    if (showTimeline) TimelineSheet(chat) { showTimeline = false }
    if (showGit) GitSheet(workDir) { showGit = false }
    if (showFiles) FilesSheet("Files in this chat", touched, workDir) { showFiles = false }
    if (showChapters) io.github.karasichek.cloudly.ui.components.FloatMenu({ showChapters = false }, Chapters.of(id).filter { ch -> chat.messages.any { it.id == ch.messageId } }.map { ch ->
        io.github.karasichek.cloudly.ui.components.FloatItem(ch.title) { chapterJump = ch.messageId }
    }, "Chapters")
}

/** Soft appearance of a new message: opacity and a slide from below. */
@Composable
private fun Appear(animate: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // with animations off a new message is simply there
    val motion = io.github.karasichek.cloudly.ui.theme.rememberMotionEnabled()
    val p = remember { Animatable(if (animate && motion) 0f else 1f) }
    LaunchedEffect(Unit) { if (animate && motion) p.animateTo(1f, tween(Mo.MEDIUM, easing = Mo.Out)) }
    // a sent message rises a little from the input and settles; alpha runs ahead so it never looks half there
    Box(modifier.graphicsLayer {
        val k = p.value
        alpha = (k * 1.6f).coerceAtMost(1f); translationY = (1f - k) * 16.dp.toPx()
        scaleX = 0.97f + 0.03f * k; scaleY = scaleX; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f)
    }) { content() }
}

@Composable
private fun DiffSheet(id: String, directory: String?, touched: List<String>, onDismiss: () -> Unit) {
    val c = Oc.c
    var files by remember { mutableStateOf<List<JsonObject>?>(null) }
    LaunchedEffect(id, directory) { files = runCatching { Graph.api.diff(id, directory).mapNotNull { it as? JsonObject } }.getOrDefault(emptyList()) }
    val scope = rememberCoroutineScope()
    val kept = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }   // file → keep | undone
    var confirm by remember { mutableStateOf<JsonObject?>(null) }
    OcSheet(onDismiss, "Changes", skipHalf = false) {
        val list = files
        if (list == null) Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { Spinner(28.dp) }
        else if (list.isEmpty() && touched.isEmpty()) Txt("No file changes in this session yet.", color = c.textDim, modifier = Modifier.padding(24.dp))
        else if (list.isEmpty()) LazyColumn(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(touched, key = { it }) { f ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(Oc.round(16.dp)).background(c.surface)
                        .clickable { onDismiss(); io.github.karasichek.cloudly.ui.components.FileView.open(io.github.karasichek.cloudly.ui.components.ViewSrc.Remote(f, directory)) }
                        .padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Ico(Ic.File, tint = c.textDim, size = 20.dp); Spacer(Modifier.width(10.dp))
                    Txt(f, size = 14.sp, maxLines = 1, family = Oc.mono, raw = true)
                }
            }
        }
        else LazyColumn(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list, key = { it.str("file") ?: it.toString() }) { f ->
                var open by remember { mutableStateOf(false) }
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Row(Modifier.fillMaxWidth().clip(Oc.round(16.dp)).background(c.surface).clickable { open = !open }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Ico(Ic.File, tint = c.textDim, size = 20.dp); Spacer(Modifier.width(10.dp))
                        Txt(f.str("file") ?: "", size = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Txt("+${f.long("additions") ?: 0}", size = 14.sp, color = c.ok); Spacer(Modifier.width(8.dp))
                        Txt("−${f.long("deletions") ?: 0}", size = 14.sp, color = c.danger)
                    }
                    if (open) f.str("patch")?.let { Box(Modifier.padding(top = 8.dp)) { DiffView(it) } }
                    // review: keep or revert (only for the server on the phone, the files are here)
                    val name = f.str("file") ?: ""
                    when (kept[name]) {
                        "keep" -> Txt("Kept", size = 13.sp, color = c.ok, modifier = Modifier.padding(top = 6.dp, start = 6.dp))
                        "undone" -> Txt("Undone, the file is back as it was", size = 13.sp, color = c.textDim, modifier = Modifier.padding(top = 6.dp, start = 6.dp))
                        else -> if (!Graph.devices.isRemote) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            io.github.karasichek.cloudly.ui.components.SmallButton("Keep", { kept[name] = "keep" }, filled = true)
                            io.github.karasichek.cloudly.ui.components.SmallButton("Undo", { confirm = f })
                        }
                    }
                }
            }
        }
    }
    confirm?.let { f ->
        val name = f.str("file") ?: ""
        OcDialog("Undo changes to ${name.substringAfterLast('/')}?", { confirm = null }, "Undo", {
            confirm = null
            scope.launch {
                io.github.karasichek.cloudly.data.Review.undo(directory, name, f.str("before"), f.str("patch"))
                    .onSuccess { kept[name] = "undone" }
                    .onFailure { Graph.chats.toasts.tryEmit(it.message ?: "Couldn't undo") }
            }
        }, danger = true) {
            Txt("The file goes back to how it was before the agent changed it in this chat. The agent won't know unless you tell it.", size = 15.sp, color = c.textDim, lineHeight = 21.sp)
        }
    }
}

/** The message went out but the agent never started on it. */
@Composable
private fun StallCard(s: io.github.karasichek.cloudly.data.ChatHub.Stall, onAgain: () -> Unit, onHide: () -> Unit) {
    io.github.karasichek.cloudly.ui.components.Notice(
        Ic.Warning, "The reply didn't start",
        "The message reached the server, but the agent never began on it. Send it again, or pick another model if it keeps happening.",
        io.github.karasichek.cloudly.ui.components.Tone.Wait, Modifier.padding(top = 12.dp),
        details = s.error,
        actions = {
            io.github.karasichek.cloudly.ui.components.NoticeButton("Send again", onAgain, primary = true)
            io.github.karasichek.cloudly.ui.components.NoticeButton("Hide", onHide)
        },
    )
}

@Composable
private fun RetryCard(r: io.github.karasichek.cloudly.data.RetryInfo, nav: Nav, onStop: () -> Unit) {
    val c = Oc.c
    val ctx = LocalContext.current
    val free = r.message.contains("Free usage", ignoreCase = true)
    val vpn = free && io.github.karasichek.cloudly.runtime.Dns.onVpn(ctx)
    val dns = !free && Regex("EAI_AGAIN|ENOTFOUND|getaddrinfo").containsMatchIn(r.message) // i18n-ignore
    io.github.karasichek.cloudly.ui.components.Notice(
        if (free) Ic.Clock else Ic.Warning,
        if (free) "The free limit is used up" else if (dns) "No connection to the provider" else r.title ?: "The provider is not answering",
        if (free) io.github.karasichek.cloudly.data.I18n.t("OpenCode's server caps the built-in free models, and waiting doesn't always help. Another free model or your own provider goes on right away.") +
            (if (vpn) " " + io.github.karasichek.cloudly.data.I18n.t("A VPN shares its address with other people, and the cap counts all of them. Add cloudly to your VPN's exceptions (split tunneling) and the free models go out from your own address while the VPN stays on.") else "")
        else if (dns) "The phone couldn't look up the provider's address. Check the internet, or turn off the VPN or Private DNS for a moment."
        else "OpenCode keeps trying by itself. Stop it to send your next message with another model.",
        io.github.karasichek.cloudly.ui.components.Tone.Wait, Modifier.padding(top = 12.dp),
        meta = r.nextAt?.let { at -> {
            var left by androidx.compose.runtime.remember(at) { androidx.compose.runtime.mutableLongStateOf(at - System.currentTimeMillis()) }
            androidx.compose.runtime.LaunchedEffect(at) { while (left > 0) { kotlinx.coroutines.delay(1000); left = at - System.currentTimeMillis() } }
            if (left > 0) {
                val m = left / 60000
                io.github.karasichek.cloudly.ui.components.NoticeMeta("Next attempt in " + (if (m >= 60) "${m / 60} h ${m % 60} min" else if (m >= 1) "$m min" else "${left / 1000} s"))
            }
        } },
        details = r.message,
        actions = {
            // the exceptions live in the VPN app; the phone's VPN page opens its settings with the gear
            if (vpn) io.github.karasichek.cloudly.ui.components.NoticeButton("VPN settings", { runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_VPN_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }, primary = true)
            if (free) io.github.karasichek.cloudly.ui.components.NoticeButton("Free options", { nav.push(io.github.karasichek.cloudly.ui.Route.Login) }, primary = !vpn)
            else io.github.karasichek.cloudly.ui.components.NoticeButton("Connect provider", { nav.push(io.github.karasichek.cloudly.ui.Route.Providers) }, primary = true)
            r.link?.let { l -> io.github.karasichek.cloudly.ui.components.NoticeButton(r.label?.replaceFirstChar { it.uppercase() } ?: "Open", { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(l)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }) }
            io.github.karasichek.cloudly.ui.components.NoticeButton("Stop", onStop, danger = true)
        },
    )
}

/** What the agent is doing right now, from the last part of the last reply. */
private fun workKind(m: io.github.karasichek.cloudly.data.ChatMessage?): io.github.karasichek.cloudly.ui.components.Work {
    if (m == null || m.info.isUser) return io.github.karasichek.cloudly.ui.components.Work.Think
    val p = m.parts.lastOrNull() ?: return io.github.karasichek.cloudly.ui.components.Work.Think
    return when (p.type) {
        "reasoning" -> io.github.karasichek.cloudly.ui.components.Work.Think
        "text" -> io.github.karasichek.cloudly.ui.components.Work.Write
        "tool" -> when (p.raw.str("tool")) {
            "read" -> io.github.karasichek.cloudly.ui.components.Work.Read
            "edit", "write", "patch", "multiedit" -> io.github.karasichek.cloudly.ui.components.Work.Edit
            "bash" -> io.github.karasichek.cloudly.ui.components.Work.Run
            "grep", "glob", "list" -> io.github.karasichek.cloudly.ui.components.Work.Search
            "webfetch", "websearch" -> io.github.karasichek.cloudly.ui.components.Work.Web
            "todowrite", "todoread" -> io.github.karasichek.cloudly.ui.components.Work.Plan
            else -> io.github.karasichek.cloudly.ui.components.Work.Other
        }
        else -> io.github.karasichek.cloudly.ui.components.Work.Other
    }
}

/** How much bigger the chat's text is than the rest of the app: 18 sp × 0.88 (the default text size) × 1.1 ≈ Kimi's 17.4 sp. */
private const val CHAT_TEXT = 1.1f

private class MenuItem(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val danger: Boolean = false, val lead: Boolean = false, val act: () -> Unit)

/** The chat's menu: a card floating under the three dots. */
@Composable
private fun ChatMenu(onDismiss: () -> Unit, items: List<MenuItem>) {
    val c = Oc.c
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val shown = remember { androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true } }
    val shape = RoundedCornerShape(28.dp)
    io.github.karasichek.cloudly.ui.components.Popup(
        alignment = Alignment.TopEnd,
        offset = with(dens) { androidx.compose.ui.unit.IntOffset(0, 56.dp.roundToPx()) },
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        androidx.compose.animation.AnimatedVisibility(
            shown,
            enter = androidx.compose.animation.fadeIn(tween(Mo.TAP, easing = Mo.Out)) +
                androidx.compose.animation.scaleIn(tween(Mo.SMALL, easing = Mo.Out), initialScale = 0.92f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)),
        ) {
            Column(
                Modifier.padding(end = 4.dp).width(260.dp).clip(shape).background(c.surface)
                    .border(1.dp, c.border, shape).padding(vertical = 8.dp),
            ) {
                items.forEach { item ->
                    if (item.lead) {
                        // the main action: set apart by a faint fill and a line under it, not by shouting
                        Row(
                            Modifier.padding(horizontal = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.text.copy(alpha = 0.06f))
                                .tap(scale = 0.98f) { onDismiss(); item.act() }.padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Ico(item.icon, tint = c.text, size = 22.dp)
                            Spacer(Modifier.width(20.dp))
                            Txt(item.label, size = 17.sp, color = c.text, weight = androidx.compose.ui.text.font.FontWeight.Medium, maxLines = 1)
                        }
                        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(1.dp).background(c.border))
                        return@forEach
                    }
                    val col = if (item.danger) c.danger else c.text
                    Row(
                        Modifier.fillMaxWidth().clickable { onDismiss(); item.act() }.padding(horizontal = 22.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Ico(item.icon, tint = col, size = 22.dp)
                        Spacer(Modifier.width(20.dp))
                        Txt(item.label, size = 17.sp, color = col, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Above the input in a code chat: the folder and, in a git repo, its branch. A tap opens the Git panel. */
@Composable
internal fun ComposerChips(dir: String, git: Boolean, modifier: Modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp), onGit: () -> Unit) {
    val c = Oc.c
    val branch by androidx.compose.runtime.produceState<String?>(null, dir, git) {
        value = if (git) runCatching { io.github.karasichek.cloudly.data.Git.status(dir).takeIf { it.repo }?.branch }.getOrNull() else null
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip(Ic.Folder, dir.trimEnd('/').substringAfterLast('/').ifBlank { "/" }, Modifier.weight(1f, fill = false), onGit)
        branch?.let { Chip(Ic.Branch, it, Modifier.weight(1f, fill = false), onGit) }
    }
}

@Composable
private fun Chip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, modifier: Modifier, onClick: () -> Unit) {
    val c = Oc.c
    Row(
        modifier.clip(Oc.round(20.dp)).background(c.surface).border(1.dp, c.border, Oc.round(20.dp)).tap(scale = 0.97f, onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(icon, tint = c.textDim, size = 15.dp); Spacer(Modifier.width(7.dp))
        Txt(text, size = 14.sp, maxLines = 1)
    }
}

/** Content padding whose bottom is read while the list lays out, so a moving input only moves the list. */
private class LivePadding(private val top: androidx.compose.ui.unit.Dp, private val bottom: () -> androidx.compose.ui.unit.Dp) : PaddingValues {
    override fun calculateTopPadding() = top
    override fun calculateBottomPadding() = bottom()
    override fun calculateLeftPadding(layoutDirection: androidx.compose.ui.unit.LayoutDirection) = 0.dp
    override fun calculateRightPadding(layoutDirection: androidx.compose.ui.unit.LayoutDirection) = 0.dp
}
