package io.github.karasichek.cloudly.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.api.ModelInfo
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.Route
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc
import kotlinx.coroutines.launch

/*
 * cloudly chrome: outlined round buttons, the model picker card, the "+" panel with large tiles and
 * section rows, and the new-chat greeting with its pixel cloud.
 */

val LocalInTopBar = compositionLocalOf { false }

/** Round outlined button used in the top bar. */
@Composable
fun CloudCircleBtn(icon: ImageVector, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp = 48.dp, tint: Color = Oc.c.text, contentDescription: String? = io.github.karasichek.cloudly.ui.theme.iconLabel(icon)) {
    val c = Oc.c
    Surface(
        onClick = onClick,
        modifier = Modifier.size(size).semantics { if (contentDescription != null) this.contentDescription = contentDescription },
        shape = CircleShape,
        color = c.surfaceHigh,
        border = BorderStroke(1.dp, c.border),
    ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TopBarIcon(icon, tint, 22.dp) } }
}

/** Model pill in the header: just the model in grey, like "Kimi K2.8 Preview". */
@Composable
fun CloudModelPill(onClick: () -> Unit) {
    val c = Oc.c
    val prefs = Graph.prefs
    val providers by Graph.catalog.providers.collectAsState()
    val name = providers.firstOrNull { it.id == prefs.providerId }?.models?.get(prefs.modelId)?.name?.takeIf { it.isNotBlank() } ?: prefs.modelId.ifBlank { "Model" }
    Surface(
        onClick = onClick,
        modifier = Modifier.padding(start = 8.dp).height(48.dp).widthIn(max = 196.dp),
        shape = CircleShape,
        color = if (Oc.almost) Color.Transparent else c.surfaceHigh,
        border = BorderStroke(1.dp, c.border),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (prefs.megaArmed) {
                Txt("Deep research", size = 17.sp, maxLines = 1)
                Spacer(Modifier.width(7.dp))
                Txt("beta", size = 15.sp, color = c.textDim, maxLines = 1)
            } else {
                Txt(name.removeSuffix(" Free"), Modifier.weight(1f, fill = false), size = 17.sp, maxLines = 1)
            }
        }
    }
}

// ---------- model picker: a card drops from the top ----------

@Composable
fun CloudModelPanel(onDismiss: () -> Unit, onMore: () -> Unit, onTeam: (() -> Unit)? = null) {
    val c = Oc.c
    val prefs = Graph.prefs
    val providers by Graph.catalog.providers.collectAsState()
    var page by remember { mutableStateOf("main") }
    // a short choice (reasoning level, mode) opens right in the panel as a sheet from below, like in Kimi
    var drop by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val agents by Graph.catalog.agents.collectAsState()
    LaunchedEffect(Unit) { if (agents.isEmpty()) runCatching { Graph.catalog.refresh() } }
    val current = Graph.catalog.model(prefs.providerId, prefs.modelId)
    val agentList = agents.filter { it.mode != "subagent" && !it.hidden }.map { it.name to it.description }
        .ifEmpty { listOf("build" to "Makes changes and runs commands", "plan" to "Reads and plans, doesn't change files") }
    fun pickAgent(name: String) {
        prefs.agent = name
        scope.launch { runCatching { Graph.api.patchConfig(kotlinx.serialization.json.buildJsonObject { put("default_agent", kotlinx.serialization.json.JsonPrimitive(name)) }) } }
    }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
    val featured = remember(providers, prefs.recentModels, prefs.providerId, prefs.modelId) {
        val out = LinkedHashMap<String, Pair<String, ModelInfo>>()
        fun add(pid: String, m: ModelInfo?) { if (m != null) out.putIfAbsent("$pid/${m.id}", pid to m) }
        // the order of the recent list, not "selected first": the picked model stays where it was
        prefs.recentModels.split(',').filter { it.contains('/') }.forEach { k -> add(k.substringBefore('/'), Graph.catalog.model(k.substringBefore('/'), k.substringAfter('/'))) }
        add(prefs.providerId, Graph.catalog.model(prefs.providerId, prefs.modelId))
        providers.firstOrNull { it.id == prefs.providerId }?.models?.values?.sortedByDescending { it.release_date ?: "" }?.forEach { add(prefs.providerId, it) }
        out.values.take(3).toList()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // a stray touch must not throw the panel away: taps outside count only after it has been open a moment,
        // and with a choice open below they close that choice first
        val openedAt = remember { System.currentTimeMillis() }
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {
            when {
                System.currentTimeMillis() - openedAt < 450 -> Unit
                drop != null -> drop = null
                page != "main" -> page = "main"
                else -> onDismiss()
            }
        }) {
            Column(
                Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth()
                    .graphicsLayer { alpha = enter.value; translationY = (1 - enter.value) * -24.dp.toPx(); scaleY = 0.96f + 0.04f * enter.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f) }
                    .clip(RoundedCornerShape(28.dp)).background(c.surfaceHigh).border(1.dp, c.border, RoundedCornerShape(28.dp))
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .animateContentSize(tween(240, easing = FastOutSlowInEasing))
                    .padding(vertical = 10.dp),
            ) {
                // panel pages switch with a slide: deeper goes right to left, back goes left to right
                androidx.compose.animation.AnimatedContent(page, label = "panel", transitionSpec = {
                    val fwd = targetState != "main"
                    val dir = if (fwd) 1 else -1
                    (androidx.compose.animation.slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 3 * dir } + androidx.compose.animation.fadeIn(tween(200))) togetherWith
                        (androidx.compose.animation.slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 3 * dir } + androidx.compose.animation.fadeOut(tween(140)))
                }) { pg ->
                    Column {
                        if (pg != "main") PanelBackRow(when (pg) { "effort" -> "Reasoning level"; "agent" -> "Mode"; "team" -> "Sub-agents"; else -> "More models" }) { page = "main" }
                        when (pg) {
                            "team" -> Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) { io.github.karasichek.cloudly.ui.screens.TeamPanel(onAll = onTeam, onCreated = onDismiss) }
                            "effort" -> Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                                EffortMenu(onPicked = { page = "main" }, pad = 28.dp) { if (Winter.flake) Flake(Modifier.size(26.dp)) else Moon(Modifier.size(26.dp)) }
                            }
                            "agent" -> Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                                // only primary agents; until the list comes from the server, Build and Plan
                                val list = agents.filter { it.mode != "subagent" && !it.hidden }.map { it.name to it.description }
                                    .ifEmpty { listOf("build" to "Makes changes and runs commands", "plan" to "Reads and plans, doesn't change files") }
                                list.forEach { (name, desc) ->
                                    PanelRow(name.replaceFirstChar { it.uppercase() }, desc, prefs.agent == name) {
                                        prefs.agent = name
                                        scope.launch { runCatching { Graph.api.patchConfig(kotlinx.serialization.json.buildJsonObject { put("default_agent", kotlinx.serialization.json.JsonPrimitive(name)) }) } }
                                        page = "main"
                                    }
                                }
                            }
                            "all" -> {
                                var query by remember { mutableStateOf("") }
                                PickSearch(query, { query = it }, "Search models")
                                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 480.dp)) {
                                    providers.filter { !prefs.providerHidden(it.id) || it.id == prefs.providerId }.forEach { p ->
                                        val ms = p.models.values.filter { query.isBlank() || it.name.contains(query, true) || it.id.contains(query, true) }
                                            .sortedWith(compareByDescending<ModelInfo> { it.release_date ?: "" }.thenBy { it.name })
                                        if (ms.isNotEmpty()) {
                                            item(key = "h-${p.id}") { ProviderHeader(p.id, p.name.ifBlank { p.id }, Modifier.padding(start = 12.dp)) }
                                            items(ms.size, key = { p.id + "/" + ms[it].id }) { k ->
                                                val m = ms[k]
                                                PanelRow(m.name.ifBlank { m.id }, describe(m), prefs.providerId == p.id && prefs.modelId == m.id) { pickModel(p.id, m); onDismiss() }
                                            }
                                        }
                                    }
                                        item { HiddenProvidersRow() }
                                }
                            }
                            else -> Box {
                            val dim by androidx.compose.animation.core.animateFloatAsState(if (drop != null) 0.35f else 1f, tween(160), label = "dim")
                            Column(Modifier.heightIn(max = 600.dp).graphicsLayer { alpha = dim }.verticalScroll(rememberScrollState())) {
                                if (featured.isEmpty()) Txt("No connected providers yet.", Modifier.padding(24.dp), color = c.textDim)
                                featured.forEach { (pid, m) ->
                                    PanelRow(m.name.ifBlank { m.id }, describe(m), prefs.providerId == pid && prefs.modelId == m.id) {
                                        pickModel(pid, m)
                                        onDismiss()
                                    }
                                }
                                // saved setups: one tap switches model, agent and permission mode together
                                io.github.karasichek.cloudly.data.Profiles.all().takeIf { it.isNotEmpty() }?.let { list ->
                                    PanelDivider()
                                    list.forEach { pr -> PanelRow(pr.name, "Profile: " + listOf(pr.agent, pr.perm).filter { it.isNotBlank() }.joinToString(", "), io.github.karasichek.cloudly.data.Profiles.isCurrent(pr)) { io.github.karasichek.cloudly.data.Profiles.apply(pr); onDismiss() } } // i18n-ignore
                                }
                                PanelDivider()
                                PanelNavRow("More models", null) { page = "all" }
                                PanelDivider()
                                PanelNavRow("Sub-agents", teamLabel()) { page = "team" }; PanelDivider()
                                if (current != null && (current.variantNames.isNotEmpty() || current.reasoning))
                                    PanelNavRow("Reasoning level", io.github.karasichek.cloudly.data.Levels.title(prefs.variant)) { drop = "effort" }
                                if (current != null && (current.variantNames.isNotEmpty() || current.reasoning)) PanelDivider()
                                PanelNavRow("Mode", prefs.agent.replaceFirstChar { it.uppercase() }) { drop = "agent" }
                            }
                            // a tap on the dimmed list closes the choice
                            if (drop != null) Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, null) { drop = null })
                            var shownDrop by remember { mutableStateOf("effort") }
                            drop?.let { shownDrop = it }
                            androidx.compose.animation.AnimatedVisibility(
                                drop != null, Modifier.align(Alignment.BottomCenter),
                                enter = androidx.compose.animation.slideInVertically(tween(180, easing = FastOutSlowInEasing)) { it / 3 } + androidx.compose.animation.fadeIn(tween(140)),
                                exit = androidx.compose.animation.slideOutVertically(tween(140)) { it / 3 } + androidx.compose.animation.fadeOut(tween(100)),
                            ) {
                                val effort = shownDrop == "effort"
                                Column(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(c.surfaceHigh)
                                        .border(1.dp, c.border, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                                        .clickable(remember { MutableInteractionSource() }, null) {}.padding(bottom = 6.dp),
                                ) {
                                    // the same row, now open: a tap folds it back
                                    Row(
                                        Modifier.fillMaxWidth().tap(scale = 1f) { drop = null }.padding(horizontal = 28.dp, vertical = 18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Txt(if (effort) "Reasoning level" else "Mode", Modifier.weight(1f), size = 17.sp, weight = FontWeight.Medium, maxLines = 1)
                                        Txt(if (effort) io.github.karasichek.cloudly.data.Levels.title(prefs.variant) else prefs.agent.replaceFirstChar { it.uppercase() }, size = 17.sp, color = c.textDim, maxLines = 1)
                                        Spacer(Modifier.width(10.dp)); Ico(Ic.ChevronDown, tint = c.textDim, size = 20.dp)
                                    }
                                    PanelDivider()
                                    // the choices scroll: with five levels and Auto they ran past the panel and the last
                                    // ones (xhigh, max) were cut off
                                    Column(Modifier.heightIn(max = if (effort) 460.dp else 300.dp).verticalScroll(rememberScrollState())) {
                                        if (effort) {
                                            EffortMenu(onPicked = { drop = null }, pad = 28.dp) { if (Winter.flake) Flake(Modifier.size(26.dp)) else Moon(Modifier.size(26.dp)) }
                                        } else {
                                            agentList.forEach { (name, desc) ->
                                                PanelRow(name.replaceFirstChar { it.uppercase() }, desc, prefs.agent == name) { pickAgent(name); drop = null }
                                            }
                                            PanelDivider()
                                            Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Txt("Deep research", size = 19.sp, weight = FontWeight.Medium, maxLines = 1)
                                                    Txt("Searches the web for a long time, up to your limits", Modifier.padding(top = 4.dp), size = 15.sp, color = c.textDim, lineHeight = 21.sp, maxLines = 2)
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                OcSwitch(prefs.megaArmed) { prefs.megaArmed = it }
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "Back" row on a nested panel page. */
@Composable
private fun PanelBackRow(title: String, onBack: () -> Unit) {
    val c = Oc.c
    Row(Modifier.fillMaxWidth().tap(scale = 1f, onClick = onBack).padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Ico(Ic.Back, tint = c.text, size = 22.dp)
        Spacer(Modifier.width(14.dp))
        Txt(title, size = 19.sp, weight = FontWeight.SemiBold, maxLines = 1)
    }
}

private fun describe(m: ModelInfo): String = buildList {
    if (m.id.contains("free") || m.name.contains("Free", true)) add(io.github.karasichek.cloudly.data.I18n.t("Free"))
    m.limit?.context?.takeIf { it > 0 }?.let {
        val n = if (it >= 1_000_000) "${it / 1_000_000}M" else "${it / 1000}k"
        add(if (io.github.karasichek.cloudly.data.I18n.ru) io.github.karasichek.cloudly.data.I18n.t("context") + " " + n else "$n context")
    }
    if (m.reasoning) add(io.github.karasichek.cloudly.data.I18n.t("thinks before answering"))
    if (m.supportsImages) add(io.github.karasichek.cloudly.data.I18n.t("sees images"))
}.joinToString(" · ").replaceFirstChar { it.uppercase() }

@Composable
private fun PanelRow(title: String, sub: String?, selected: Boolean, onClick: () -> Unit) {
    val c = Oc.c
    Row(Modifier.fillMaxWidth().tap(scale = 1f, onClick = onClick).padding(horizontal = 28.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(title, size = 19.sp, weight = FontWeight.Medium, maxLines = 1)
            if (!sub.isNullOrBlank()) Txt(sub, Modifier.padding(top = 4.dp), size = 15.sp, color = c.textDim, lineHeight = 21.sp, maxLines = 2)
        }
        if (selected) { Spacer(Modifier.width(12.dp)); if (Winter.flake) Flake(Modifier.size(26.dp)) else Moon(Modifier.size(26.dp)) }
    }
}

/** Selected mark: a small "moon", the lit half. */
@Composable
private fun Moon(modifier: Modifier) {
    val c = Oc.c
    val motion = io.github.karasichek.cloudly.ui.theme.rememberMotionEnabled()
    // spins very slowly: one turn every 12 seconds; a still frame when motion is off
    val spin by if (motion) androidx.compose.animation.core.rememberInfiniteTransition(label = "moon").animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(tween(12000, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
    else androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    Canvas(modifier.graphicsLayer { rotationZ = spin }) {
        val r = size.minDimension / 2
        drawCircle(Color(0xFF3A3A3A), r)
        drawArc(Color(0xFFD8D8D8), -90f, 180f, true)
        drawOval(Color(0xFFD8D8D8), Offset(size.width / 2 - r * 0.35f, 0f), androidx.compose.ui.geometry.Size(r * 0.7f, size.height))
    }
}

/**
 * The selected mark in winter: the moon's twin as a snowflake, turning a full 360° in 3D round its upright axis
 * like a coin, not flat on the screen, one way and then back. It has thickness (a dark back face shows beside the front as it turns), and
 * the front is lit like the moon: a light part and a dark part, the edge between them sweeping across as it turns.
 */
@Composable
private fun Flake(modifier: Modifier) {
    val motion = io.github.karasichek.cloudly.ui.theme.rememberMotionEnabled()
    // a full turn one way, a breath, then a full turn back, easing in and out like a hand turning it; still when motion is off
    val turn by if (motion) androidx.compose.animation.core.rememberInfiniteTransition(label = "flake").animateFloat(
        0f, (Math.PI * 2).toFloat(),
        androidx.compose.animation.core.infiniteRepeatable(tween(3600, delayMillis = 700, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "turn",
    ) else androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    Canvas(modifier) {
        val r = size.minDimension / 2
        val o = center
        val shape = androidx.compose.ui.graphics.Path()
        for (i in 0 until 6) {
            val a = -Math.PI / 2 + i * Math.PI / 3
            fun at(d: Float) = Offset(o.x + kotlin.math.cos(a).toFloat() * d, o.y + kotlin.math.sin(a).toFloat() * d)
            val tip = at(r * 0.84f); shape.moveTo(o.x, o.y); shape.lineTo(tip.x, tip.y)
            val f = at(r * 0.52f)
            for (side in listOf(-1, 1)) {
                val t = Offset(f.x + kotlin.math.cos(a + side * Math.PI / 4).toFloat() * r * 0.3f, f.y + kotlin.math.sin(a + side * Math.PI / 4).toFloat() * r * 0.3f)
                shape.moveTo(f.x, f.y); shape.lineTo(t.x, t.y)
            }
        }
        val arm = androidx.compose.ui.graphics.drawscope.Stroke(r * 0.24f, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        val cosA = kotlin.math.cos(turn); val sinA = kotlin.math.sin(turn)
        val squeeze = kotlin.math.abs(cosA).coerceAtLeast(0.07f)
        val thick = r * 0.2f
        val dark = Color(0xFF3A3A3A); val light = Color(0xFFD8D8D8)
        fun flake(col: Color) { drawPath(shape, col, style = arm); drawCircle(col, r * 0.19f, o) }
        // the back face, pushed aside by the turn: the flake's edge seen in depth
        withTransform({ translate(left = sinA * thick); scale(squeeze, 1f, o) }) { flake(Color(0xFF242424)) }
        withTransform({ scale(squeeze, 1f, o) }) {
            flake(dark)
            // the moon's light on the front face: lit from the terminator to the right, which sweeps as it turns
            val edge = o.x - r + r * 2f * ((1f - cosA * (if (cosA >= 0) 1f else -1f) * 0.6f - sinA * 0.4f) / 2f).coerceIn(0f, 1f)
            clipRect(left = edge) { flake(light) }
        }
    }
}

@Composable
private fun PanelNavRow(title: String, value: String?, onClick: () -> Unit) {
    val c = Oc.c
    Row(Modifier.fillMaxWidth().tap(scale = 1f, onClick = onClick).padding(horizontal = 28.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(title, Modifier.weight(1f), size = 19.sp, weight = FontWeight.Medium, maxLines = 1)
        // a gap the long Russian titles ("Уровень рассуждений") used to run into the value without
        if (value != null) { Spacer(Modifier.width(14.dp)); Txt(value, size = 18.sp, color = c.textDim, maxLines = 1); Spacer(Modifier.width(10.dp)) }
        Ico(Ic.ChevronRight, tint = c.textDim, size = 22.dp)
    }
}

@Composable
private fun PanelDivider() = Box(Modifier.padding(horizontal = 28.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(Oc.c.text.copy(alpha = 0.1f)))

@Composable
fun CloudHero(code: Boolean, typing: Boolean = false, hint: Boolean = false) {
    val c = Oc.c
    val name = Graph.prefs.userName.trim().substringBefore(' ')
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (Graph.prefs.mascotOn) PixelCloud(Modifier.size(width = 124.dp, height = 84.dp), watching = typing)
        Spacer(Modifier.height(22.dp))
        // a new greeting every time
        val hello = remember(code) { Greetings.pick(name, code) }
        Txt(
            hello, raw = true,
            size = 26.sp, weight = FontWeight.Bold, spacing = (-0.3).sp, align = TextAlign.Center, lineHeight = 34.sp,
        )
        // once: the greeting says nothing about the product, so the first launch adds one line (#52)
        if (hint) {
            Spacer(Modifier.height(10.dp))
            Txt("A coding agent in your pocket: OpenCode runs on the phone or connects to your computer.", Modifier.padding(horizontal = 12.dp), size = 15.sp, color = c.textDim, align = TextAlign.Center, lineHeight = 21.sp)
        }
        Spacer(Modifier.height(18.dp))
    }
}

/**
 * "Add to session": the same floating panel as the model picker, only rising from the input instead
 * of dropping from the top bar, with the same pages sliding in and out.
 */
@Composable
fun CloudAddPanel(
    onDismiss: () -> Unit,
    sessionId: String?,
    nav: Nav?,
    onCamera: () -> Unit,
    onPhotos: () -> Unit,
    onFiles: () -> Unit,
    onVoice: (() -> Unit)?,
    /** Opened from the + menu's More: what that menu already has (attach, Connectors, Skills) isn't repeated. */
    fromMenu: Boolean = false,
) {
    val c = Oc.c
    val prefs = Graph.prefs
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf("main") }
    val agents by Graph.catalog.agents.collectAsState()
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
    var memHere by remember { mutableStateOf(prefs.memoryOn(sessionId)) }
    fun go(to: () -> Unit) { onDismiss(); to() }
    val permLabel = mapOf("ask" to "Ask", "edits" to "Auto-edit", "auto" to "Auto")
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
            Column(
                Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth()
                    .graphicsLayer { alpha = enter.value; translationY = (1 - enter.value) * 24.dp.toPx(); scaleY = 0.96f + 0.04f * enter.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) }
                    .clip(RoundedCornerShape(28.dp)).background(c.surfaceHigh).border(1.dp, c.border, RoundedCornerShape(28.dp))
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .animateContentSize(tween(240, easing = FastOutSlowInEasing))
                    .padding(vertical = 10.dp),
            ) {
                androidx.compose.animation.AnimatedContent(page, label = "add", transitionSpec = {
                    val dir = if (targetState != "main") 1 else -1
                    (androidx.compose.animation.slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 3 * dir } + androidx.compose.animation.fadeIn(tween(200))) togetherWith
                        (androidx.compose.animation.slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 3 * dir } + androidx.compose.animation.fadeOut(tween(140)))
                }) { pg ->
                    Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState())) {
                        when (pg) {
                            "perm" -> {
                                PanelBackRow("Permission") { page = "main" }
                                listOf(
                                    Triple("ask", "Ask", "Confirm every file edit and command"),
                                    Triple("edits", "Auto-edit", "Edit files freely, ask before commands and web"),
                                    Triple("auto", "Auto", "Run everything without asking"),
                                ).forEach { (k, l, d) ->
                                    PanelRow(l, d, prefs.permissionMode == k) {
                                        prefs.permissionMode = k
                                        if (sessionId != null) scope.launch {
                                            runCatching {
                                                Graph.api.setSessionPermission(sessionId, Graph.chats.session(sessionId)?.directory,
                                                    Graph.chats.permissionRules(k, sessionId) ?: kotlinx.serialization.json.JsonArray(emptyList()))
                                            }
                                        }
                                        page = "main"
                                    }
                                }
                            }
                            "agent" -> {
                                PanelBackRow("Agent") { page = "main" }
                                agents.filter { it.mode != "subagent" && !it.hidden }.ifEmpty { agents }.forEach { a ->
                                    PanelRow(a.name.replaceFirstChar { it.uppercase() }, a.description, prefs.agent == a.name) { prefs.agent = a.name; page = "main" }
                                }
                            }
                            else -> {
                                // what to attach: three round buttons, like the input's own (the + menu already has them)
                                if (!fromMenu) {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        AddTile("Camera", Ic.Camera, Modifier.weight(1f)) { go(onCamera) }
                                        AddTile("Photos", Ic.Image, Modifier.weight(1f)) { go(onPhotos) }
                                        AddTile("Files", Ic.FileUp, Modifier.weight(1f)) { go(onFiles) }
                                    }
                                    PanelDivider()
                                }
                                // no Agent and Plan mode rows: build and plan switch from the top of the chat
                                PanelNavRow("Permission", permLabel[prefs.permissionMode]) { page = "perm" }
                                PanelDivider()
                                PanelNavRow("Sub-agents", teamLabel()) { go { nav?.push(Route.Team) } }
                                if (!fromMenu) {
                                    PanelNavRow("Connectors", null) { go { nav?.push(Route.Connectors) } }
                                    PanelNavRow("Skills", null) { go { nav?.push(Route.Skills) } }
                                }
                                PanelNavRow("Scheduled", null) { go { nav?.root(Route.Scheduled) } }
                                PanelNavRow("Devices", null) { go { nav?.push(Route.Code) } }
                                if (onVoice != null) PanelNavRow("Call", null) { go(onVoice) }
                                PanelDivider()
                                PanelToggleRow("Memory", prefs.memoryEnabled) { prefs.memoryEnabled = it; memHere = prefs.memoryOn(sessionId); io.github.karasichek.cloudly.data.Memory.sync() }
                                if (sessionId != null && prefs.memoryEnabled) PanelToggleRow("Memory in this chat", memHere) { memHere = it; Graph.chats.setChatMemory(sessionId, it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val c = Oc.c
    Column(
        modifier.clip(RoundedCornerShape(28.dp)).background(c.surfaceHigh).tap(scale = 0.95f, onClick = onClick).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(c.surface), contentAlignment = Alignment.Center) { Ico(icon, size = 24.dp) }
        Spacer(Modifier.height(8.dp))
        Txt(label, size = 16.sp)
    }
}

@Composable
private fun PanelToggleRow(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().tap(scale = 1f) { onChange(!on) }.padding(horizontal = 28.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(title, Modifier.weight(1f), size = 19.sp, weight = FontWeight.Medium, maxLines = 1)
        OcSwitch(on, onChange)
    }
}

/** Three things to ask, under the greeting of a new chat; a different three every time. Tapping one puts it in the input. */
@Composable
fun AskIdeas(code: Boolean, onPick: (String) -> Unit) {
    val c = Oc.c
    val ideas = remember(code) { (if (code) CODE_IDEAS else CHAT_IDEAS).shuffled().take(3) }
    Column(Modifier.padding(horizontal = 32.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ideas.forEach { t ->
            Box(Modifier.clip(RoundedCornerShape(16.dp)).minimumInteractiveComponentSize().background(c.surfaceHigh).tap(scale = 0.97f) { onPick(t) }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Txt(t, size = 15.sp, color = c.textDim, maxLines = 1)
            }
        }
    }
}

private val CHAT_IDEAS = listOf(
    "Plan my week from a messy list", "Explain something like I'm new to it", "Write a short message for me",
    "Help me choose between two options", "Sum up a long text I paste", "Make a packing list for a trip",
    "Turn my notes into a clear plan", "Ask me questions to find a gift idea",
)

private val CODE_IDEAS = listOf(
    "Make a small web page with a button", "Find and fix a bug in my project", "Explain what this repo does",
    "Write a script that renames my photos", "Add tests to a file", "Set up a new project for me",
    "Make a tiny game I can play here", "Clean up messy code without changing it",
)
