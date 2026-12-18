package io.github.karasichek.cloudly.ui.components

import io.github.karasichek.cloudly.ui.theme.Mo

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.data.Chat
import io.github.karasichek.cloudly.data.ContextInfo
import io.github.karasichek.cloudly.data.ContextUsage
import io.github.karasichek.cloudly.data.UsageWindow
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.Route
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.lookBackdrop

/*
 * Usage ring in the top bar, like in Claude Code: fills by the 5-hour limit.
 * Tap for a menu: 5 h / week / month limits, what fills the chat context and how much was spent.
 * Three rings side by side (5 h, week, month), then context and chat stats.
 */

@Composable
fun UsageRing(chat: Chat?, nav: Nav) {
    val c = Oc.c
    val snap by Graph.usage.snapshot.collectAsState()
    var open by remember { mutableStateOf(false) }
    val f = snap.fiveHour.fraction.toFloat()
    val col = levelColor(f, ringColor())
    val onClick = { Graph.usage.recompute(); open = true }
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(c.surfaceHigh).border(1.dp, c.border, CircleShape).tap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Ring(f, col, Modifier.size(22.dp), 3.dp) }
    if (open) UsagePanel(chat, nav) { open = false }
}

@Composable
private fun ringColor(): Color = Oc.c.accent

@Composable
private fun levelColor(f: Float, normal: Color) = when {
    f >= 0.9f -> Oc.c.danger
    f >= 0.7f -> Oc.c.warn
    else -> normal
}

/** Progress ring with a dot where the ring starts, so an empty ring still reads as a meter. */
@Composable
private fun Ring(target: Float, color: Color, modifier: Modifier, stroke: Dp) {
    val track = Oc.c.text.copy(alpha = 0.12f)
    val fa = androidx.compose.animation.core.animateFloatAsState(target, androidx.compose.animation.core.tween(400), label = "ring")
    Canvas(modifier) {
        val f = fa.value
        val w = stroke.toPx()
        drawCircle(track, size.minDimension / 2 - w / 2, style = Stroke(w))
        if (f <= 0.03f) drawCircle(color, w / 2, Offset(size.width / 2, w / 2))
        if (f > 0.004f) drawArc(color, -90f, 360f * f.coerceAtMost(1f), false, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
    }
}

// ---------- menu ----------

private fun k(n: Long) = Fmt.tokens(n)

private fun money(x: Double) = Fmt.money(x)

private fun resets(w: UsageWindow): String {
    val at = w.resetAt ?: return "No usage yet"
    if (at <= System.currentTimeMillis()) return "Resetting now"
    val soon = at - System.currentTimeMillis() < 24 * 3600_000L
    return "Resets " + java.text.SimpleDateFormat(if (soon) "'at' h:mm a" else "EEE h:mm a", java.util.Locale.ENGLISH).format(java.util.Date(at)) // i18n-ignore
}

/** Colors of the context slices: flat, no glow; every slice its own hue and brightness, so neighbors differ even without color vision. */
@Composable
private fun partColor(key: String): Color {
    val c = Oc.c
    return when (key) {
        "prompt" -> c.textDim
        "tools" -> if (c.isDark) Color(0xFF4F7CC2) else Color(0xFF5B8BD6)
        "mcp" -> if (c.isDark) Color(0xFF3FA796) else Color(0xFF2E9484)
        "skills" -> if (c.isDark) Color(0xFFE3B34C) else Color(0xFFC48A1C)
        "memory" -> if (c.isDark) Color(0xFFD9774E) else Color(0xFFC4552C)
        "messages" -> if (c.isDark) Color(0xFFC9D4E3) else Color(0xFF2E3E55)
        "buffer" -> c.textDim.copy(alpha = 0.35f)
        else -> c.textDim.copy(alpha = 0.5f)
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier, size: TextUnit = 15.sp, color: Color = Oc.c.text, weight: FontWeight? = null, align: TextAlign? = null) {
    Txt(text, modifier, size = size, color = color, weight = weight, maxLines = 1, align = align)
}

@Composable
private fun UsagePanel(chat: Chat?, nav: Nav, onDismiss: () -> Unit) {
    val c = Oc.c
    val prefs = Graph.prefs
    val snap by Graph.usage.snapshot.collectAsState()
    var ctx by remember { mutableStateOf<ContextInfo?>(null) }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(Mo.MEDIUM, easing = Mo.Out)) }
    LaunchedEffect(chat?.id, chat?.messages?.size) {
        if (chat == null) return@LaunchedEffect
        val lastA = chat.messages.lastOrNull { !it.info.isUser && it.info.providerName != null }?.info
        val pid = lastA?.providerName ?: prefs.providerId
        val mid = lastA?.modelName ?: prefs.modelId
        val window = Graph.catalog.model(pid, mid)?.limit?.context ?: 0L
        val tools = ContextUsage.tools(pid, mid, chat.directory)
        ctx = ContextUsage.compute(chat.messages.toList(), tools, window, chat.directory)
    }
    val plan = when {
        snap.officialAt != null -> "OpenCode Go, from opencode.ai"
        prefs.limitProviders.contains("opencode-go") -> "OpenCode Go, estimated"
        else -> "Your limits, estimated"
    }
    val windows = listOf(
        Triple("5-hour", "5-hour limit", snap.fiveHour),
        Triple("Weekly", "Weekly · all models", snap.week),
        Triple("Monthly", "Monthly", snap.month),
    )

    val shape: Shape = RoundedCornerShape(if (Oc.almost) 16.dp else 28.dp)
    // new cloudly design: a paper sheet with a 1px line, like the settings groups
    val bg = if (Oc.almost) c.surface else c.surfaceHigh

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f * enter.value)).clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)) {
            Column(
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 62.dp, start = 10.dp, end = 10.dp).widthIn(max = 440.dp).fillMaxWidth()
                    .graphicsLayer { alpha = enter.value; translationY = (1 - enter.value) * -16.dp.toPx() }
                    .clip(shape).background(bg)
                    .border(1.dp, c.border, shape)
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .heightIn(max = 660.dp).verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    // header
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Txt("Usage", Modifier.weight(1f), size = 20.sp, weight = FontWeight.SemiBold)
                        Label("See all →", Modifier.clip(CircleShape).tap { onDismiss(); nav.push(Route.Usage) }.padding(6.dp), size = 14.sp)
                    }
                    Label(plan, size = 13.sp, color = c.textDim)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        windows.forEach { (short, _, w) -> LimitRing(short, w, Modifier.weight(1f)) }
                    }
                }
                PanelDivider()
                Column(Modifier.fillMaxWidth()) { ContextBlock(chat, ctx) }
                if (chat != null) {
                    PanelDivider()
                    Column(Modifier.fillMaxWidth()) { ChatStats(ctx) }
                }
            }
        }
    }
}

@Composable
private fun PanelDivider() {
    val c = Oc.c
    Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(1.dp).background(c.border))
}

/** Three rings side by side: 5 h, week, month. */
@Composable
private fun LimitRing(label: String, w: UsageWindow, modifier: Modifier) {
    val c = Oc.c
    val f = w.fraction.toFloat()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            Ring(f, levelColor(f, c.accent), Modifier.fillMaxSize(), 6.dp)
            Txt("${(f * 100).toInt()}%", size = 16.sp, weight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        Txt(label, size = 14.sp, weight = FontWeight.Medium, maxLines = 1)
        Txt(Fmt.spent(w, " / ") ?: resets(w).removePrefix("Resets "), size = 12.sp, color = c.textDim, maxLines = 1) // i18n-ignore
    }
}

/** Context: a 20×5 grid (one cell is 1 % of the window) and a legend by slice. */
@Composable
private fun ContextBlock(chat: Chat?, ctx: ContextInfo?) {
    val c = Oc.c
    Row(verticalAlignment = Alignment.CenterVertically) {
        Txt("Context", Modifier.weight(1f), size = 18.sp, weight = FontWeight.SemiBold)
        if (ctx != null && ctx.window > 0) Label("${k(ctx.used)} / ${k(ctx.window)} · ${(ctx.fraction * 100).toInt()}%", size = 13.sp, color = c.textDim)
    }
    Spacer(Modifier.height(12.dp))
    when {
        chat == null -> { Label("Open a chat to see what fills its context.", size = 14.sp, color = c.textDim); return }
        ctx == null -> { Label("Counting…", size = 14.sp, color = c.textDim); return }
        ctx.window <= 0 -> { Label("This model doesn't report its window size.", size = 14.sp, color = c.textDim); return }
    }
    ctx!!
    // slices in order: used, free, auto-compaction headroom (at the end, like in Claude Code)
    val shares = ctx.parts.filter { it.tokens > 0 }.map { it.key to it.tokens } + listOf("free" to ctx.free, "buffer" to ctx.buffer)
    val cells = ArrayList<String>(100)
    var acc = 0.0
    shares.forEach { (key, t) ->
        acc += t * 100.0 / ctx.window
        while (cells.size < kotlin.math.round(acc).toInt().coerceAtMost(100)) cells.add(key)
    }
    while (cells.size < 100) cells.add("buffer")
    val colors = (ctx.parts.map { it.key } + listOf("free", "buffer")).associateWith { partColor(it) }
    ContextGrid(cells, colors)
    Spacer(Modifier.height(14.dp))
    val rows = ctx.parts.map { Triple(it.key, it.label, it.tokens) } + listOf(Triple("free", "Free space", ctx.free), Triple("buffer", "Autocompact buffer", ctx.buffer))
    rows.forEach { (key, label, t) ->
        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Marker(colors.getValue(key), key == "free")
            Spacer(Modifier.width(10.dp))
            Label(label, Modifier.weight(1f), size = 14.sp)
            Label(k(t), size = 14.sp, color = c.textDim)
            Spacer(Modifier.width(10.dp))
            Label(Fmt.percent(t * 100.0 / ctx.window, 1), Modifier.width(52.dp), size = 13.sp, color = c.textDim, align = TextAlign.End)
        }
    }
    if (!ctx.measured) { Spacer(Modifier.height(6.dp)); Label("Estimated until the first reply comes in.", size = 12.sp, color = c.textDim) }
}

/** Slice icon in the legend: a round cell. */
@Composable
private fun Marker(color: Color, free: Boolean) {
    Canvas(Modifier.size(12.dp)) {
        if (free) drawCircle(color, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.dp.toPx()))
        else drawCircle(color)
    }
}

@Composable
private fun ContextGrid(cells: List<String>, colors: Map<String, Color>) {
    Canvas(Modifier.fillMaxWidth().aspectRatio(3.9f)) {
        // 20 × 5: one cell is 1 % of the window
        val gap = 4.dp.toPx()
        val cell = minOf((size.width - gap * 19) / 20, (size.height - gap * 4) / 5)
        val left = (size.width - (cell * 20 + gap * 19)) / 2
        cells.forEachIndexed { i, key ->
            val x = left + (i % 20) * (cell + gap); val y = (i / 20) * (cell + gap)
            val col = colors.getValue(key)
            val free = key == "free"
            if (free) drawCircle(col, cell / 2 - 0.75f.dp.toPx(), Offset(x + cell / 2, y + cell / 2), style = Stroke(1.dp.toPx()))
            else drawCircle(col, cell / 2, Offset(x + cell / 2, y + cell / 2))
        }
    }
}

/** This chat: messages, spending and tokens. */
@Composable
private fun ChatStats(ctx: ContextInfo?) {
    val c = Oc.c
    val stats = listOf(
        "Messages" to (ctx?.let { "${it.messages}" } ?: "–"),
        "Spent" to (ctx?.let { money(it.cost) } ?: "–"),
        "Tokens in" to (ctx?.let { k(it.tokensIn) } ?: "–"),
        "Tokens out" to (ctx?.let { k(it.tokensOut) } ?: "–"),
    )
    Label("This chat", size = 14.sp, color = c.textDim)
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.forEach { (l, v) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                    .background(c.text.copy(alpha = 0.06f)).padding(vertical = 10.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Label(v, size = 16.sp, weight = FontWeight.SemiBold)
                Label(l, size = 11.sp, color = c.textDim)
            }
        }
    }
    if (ctx != null && ctx.yours > 0) { Spacer(Modifier.height(8.dp)); Label("${ctx.yours} from you, ${ctx.messages - ctx.yours} from OpenCode", size = 12.sp, color = c.textDim) }
}
