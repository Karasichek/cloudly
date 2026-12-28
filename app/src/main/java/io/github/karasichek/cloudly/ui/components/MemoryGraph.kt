package io.github.karasichek.cloudly.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.data.MemGraph
import io.github.karasichek.cloudly.data.MemNode
import java.io.File
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

class GraphColors(val line: Color, val text: Color, val dim: Color, val accent: Color, val node: Color, val bg: Color)

/**
 * The graph view. Drag the empty space to look around, pinch (or the mouse wheel) to zoom, drag a
 * node and its neighbours follow, tap a node to light it up with its links. [rev] re-reads the folder.
 */
@Composable
fun MemoryGraphView(
    dir: File,
    seenFile: File,
    rev: Int,
    colors: GraphColors,
    modifier: Modifier = Modifier,
    onSelect: (MemNode?) -> Unit = {},
    onNew: () -> Unit = {},
) {
    val measurer = rememberTextMeasurer()
    // the layout loop is running: a drag then just moves the node instead of restarting the loop
    val running = remember { booleanArrayOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var graph by remember { mutableStateOf<MemGraph?>(null) }
    // laid-out names, kept between frames: measuring hundreds of names every frame was what made it lag
    val labels = remember(graph) { HashMap<Long, androidx.compose.ui.text.TextLayoutResult>() }
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var selected by remember { mutableIntStateOf(-1) }
    var tick by remember { mutableIntStateOf(0) }
    var wake by remember { mutableIntStateOf(0) }
    // opening the page: the memory unfolds from you outwards, a wave that reaches the far shelves last
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    val motion = io.github.karasichek.cloudly.ui.theme.rememberMotionEnabled()
    LaunchedEffect(graph != null) {
        if (graph == null) return@LaunchedEffect
        if (motion) appear.animateTo(1f, androidx.compose.animation.core.tween(720, easing = androidx.compose.animation.core.LinearEasing)) else appear.snapTo(1f)
    }

    LaunchedEffect(rev) {
        val seen = runCatching { seenFile.readLines().toMutableSet() }.getOrDefault(mutableSetOf())
        val first = !seenFile.exists()
        val old = graph?.nodes?.getOrNull(selected)?.id
        val next = MemGraph.read(dir, graph, seen, first).also { it.heat = if (graph == null) 1f else 0.5f }
        // the memory changed under the page: the lit dot is another number now, or gone (#41, #42)
        selected = if (old == null) -1 else next.nodes.indexOfFirst { it.id == old }
        graph = next
        if (old != null && selected < 0) onSelect(null)
        if (graph!!.nodes.any { it.born > 0 && System.currentTimeMillis() - it.born < 1000 }) onNew()
        runCatching { seenFile.parentFile?.mkdirs(); seenFile.writeText(seen.joinToString("\n")) }
        wake++
    }
    // the layout runs while something moves and rests when it's still (no frames, no battery)
    LaunchedEffect(graph, wake) {
        val g = graph ?: return@LaunchedEffect
        g.heat = maxOf(g.heat, if (g.nodes.any { it.held }) 0.5f else 0.35f)
        running[0] = true
        try { while (true) {
            withFrameNanos { }
            g.step()
            val ringing = g.nodes.any { it.born > 0 && System.currentTimeMillis() - it.born < RING_MS }
            val held = g.nodes.any { it.held }
            g.heat = if (held) maxOf(g.heat, 0.5f) else g.heat * 0.965f
            tick++
            if (g.heat < 0.01f && !ringing && !held) break
        } } finally { running[0] = false }
    }

    fun toWorld(p: Offset) = Offset((p.x - size.width / 2f - pan.x) / scale, (p.y - size.height / 2f - pan.y) / scale)
    fun hit(p: Offset): Int {
        val g = graph ?: return -1
        val w = toWorld(p)
        var best = -1; var bd = Float.MAX_VALUE
        g.nodes.forEachIndexed { i, n ->
            val d = hypot(n.x - w.x, n.y - w.y)
            if (d < (n.r + 14f / scale) && d < bd) { best = i; bd = d }
        }
        return best
    }

    Box(
        // clipped: dragged far or zoomed in, the dots must not paint over the bar above
        modifier.fillMaxSize().clipToBounds().onSizeChanged { size = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var grab = -1; var start = Offset.Zero; var moved = false
                    var lastSpan = 0f; var lastCenter = Offset.Zero
                    while (true) {
                        val e = awaitPointerEvent()
                        val g = graph
                        if (e.type == PointerEventType.Scroll) {
                            // mouse wheel: zoom around the pointer
                            val ch = e.changes.first()
                            val f = if (ch.scrollDelta.y > 0) 0.9f else 1.1f
                            val c = ch.position - Offset(size.width / 2f, size.height / 2f)
                            val ns = (scale * f).coerceIn(0.3f, 4f)
                            pan = c - (c - pan) * (ns / scale); scale = ns
                            ch.consume(); continue
                        }
                        val down = e.changes.filter { it.pressed }
                        when {
                            down.size >= 2 -> {
                                val a = down[0].position; val b = down[1].position
                                val span = (a - b).getDistance(); val center = (a + b) / 2f
                                if (lastSpan > 0f) {
                                    val c = center - Offset(size.width / 2f, size.height / 2f)
                                    val ns = (scale * span / lastSpan).coerceIn(0.3f, 4f)
                                    pan = c - (c - pan) * (ns / scale) + (center - lastCenter); scale = ns
                                }
                                lastSpan = span; lastCenter = center; moved = true
                                if (grab >= 0) { g?.nodes?.getOrNull(grab)?.held = false; grab = -1 }
                                down.forEach { it.consume() }
                            }
                            down.size == 1 -> {
                                val ch = down[0]
                                lastSpan = 0f
                                if (ch.previousPressed.not()) {
                                    start = ch.position; moved = false
                                    grab = hit(ch.position)
                                    if (grab >= 0) { g?.nodes?.getOrNull(grab)?.held = true; if (!running[0]) wake++ }
                                } else if (ch.positionChanged()) {
                                    val d = ch.position - ch.previousPosition
                                    if ((ch.position - start).getDistance() > 8f) moved = true
                                    if (grab >= 0 && g != null && grab in g.nodes.indices) { val n = g.nodes[grab]; n.x += d.x / scale; n.y += d.y / scale; if (!running[0]) wake++ }
                                    else pan += d
                                    tick++
                                }
                                ch.consume()
                            }
                            else -> {
                                // all fingers up: a short touch without moving is a tap
                                if (e.changes.any { it.previousPressed } && !moved) {
                                    val i = hit(start)
                                    selected = if (i == selected) -1 else i
                                    onSelect(graph?.nodes?.getOrNull(selected))
                                }
                                if (grab >= 0) { g?.nodes?.getOrNull(grab)?.held = false; grab = -1; wake++ }
                                lastSpan = 0f
                            }
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            tick // redraw on every layout step
            val g = graph ?: return@Canvas
            val now = System.currentTimeMillis()
            val sel = if (selected in g.nodes.indices) selected else -1
            val lit = if (sel >= 0) (g.neighbours(sel) + sel).toSet() else emptySet()
            // how far each node has come out: the near ones start first, each eases out over 40% of the wave
            val a0 = appear.value
            val far = g.nodes.maxOfOrNull { hypot(it.x, it.y) }?.coerceAtLeast(1f) ?: 1f
            val ev = FloatArray(g.nodes.size) { i ->
                if (a0 >= 1f) 1f else {
                    val k = ((a0 - hypot(g.nodes[i].x, g.nodes[i].y) / far * 0.6f) / 0.4f).coerceIn(0f, 1f)
                    1f - (1f - k) * (1f - k) * (1f - k)
                }
            }
            // a node slides out from the middle of the way to its place
            fun px(i: Int) = g.nodes[i].x * (0.55f + 0.45f * ev[i])
            fun py(i: Int) = g.nodes[i].y * (0.55f + 0.45f * ev[i])
            withTransform({ translate(size.width / 2f + pan.x, size.height / 2f + pan.y); scale(scale, scale, Offset.Zero) }) {
                val w = 1f / scale
                // each shelf's district: a thin circle round it
                g.nodes.forEachIndexed { i, n ->
                    if (n.kind != 1) return@forEachIndexed
                    val on = sel >= 0 && (i == sel || g.nodes.getOrNull(sel)?.shelf == i)
                    drawCircle((if (on) colors.accent.copy(alpha = 0.6f) else colors.line.copy(alpha = 0.7f)).let { it.copy(alpha = it.alpha * ev[i]) }, n.room * (0.7f + 0.3f * ev[i]), Offset(px(i), py(i)), style = Stroke(w))
                }
                for ((i, j) in g.links) {
                    val a = g.nodes[i]; val b = g.nodes[j]
                    val on = sel >= 0 && (i == sel || j == sel)
                    val cross = a.kind == 2 && b.kind == 2 || (a.kind == 2 && a.shelf != j) || (b.kind == 2 && b.shelf != i)
                    // the web between districts only for the lit node, or it turns everything into a mesh
                    if (cross && !on) continue
                    // you to a shelf: only for the lit one (drawn for all, they cut through the other districts),
                    // from the edge of its district, not through it
                    if (a.kind == 0 || b.kind == 0) {
                        if (!on) continue
                        val si = if (a.kind == 1) i else j; val s = g.nodes[si]
                        val sx = px(si); val sy = py(si)
                        val d = hypot(sx, sy).coerceAtLeast(0.1f)
                        drawLine(colors.accent, Offset.Zero, Offset(sx - sx / d * s.room, sy - sy / d * s.room), strokeWidth = (if (on) 1.6f else 1f) * w)
                        continue
                    }
                    // a shelf to its own facts: the district says it already, the lines show for the lit one
                    if (!on) continue
                    drawLine(
                        colors.accent,
                        Offset(px(i), py(i)), Offset(px(j), py(j)), strokeWidth = (if (on) 1.6f else 1f) * w,
                    )
                }
                g.nodes.forEachIndexed { i, n ->
                    val dim = sel >= 0 && i !in lit
                    val col = when { i == sel || n.kind == 0 -> colors.accent; n.kind == 1 -> colors.node; else -> colors.dim }
                    // a new fact: pops in, then a thin ring goes out from it twice
                    val age = if (n.born > 0) now - n.born else Long.MAX_VALUE
                    val pop = if (age < 260) (age / 260f).let { 0.4f + 0.6f * it + 0.25f * sin(it * Math.PI.toFloat()) } else 1f
                    drawCircle(col.copy(alpha = (if (dim) 0.25f else 1f) * ev[i]), n.r * pop * ev[i], Offset(px(i), py(i)))
                    if (age < RING_MS) {
                        val k = (age % 1200) / 1200f
                        drawCircle(colors.accent.copy(alpha = (1f - k) * 0.9f), n.r + 4f + k * 26f, Offset(px(i), py(i)), style = Stroke(1.4f * w))
                    }
                }
            }
            // names, in screen space: you and the shelves always, facts when zoomed in or lit. Each name is
            // laid out once (per size step) and kept; ones off the screen aren't drawn at all
            val f = (scale / 0.6f).coerceAtMost(1f).let { (it * 10).roundToInt() / 10f }.coerceAtLeast(0.1f)
            val cx = size.width / 2f + pan.x; val cy = size.height / 2f + pan.y
            // names never pile up: the lit ones first, then you and the shelves, then facts; a name that would
            // cover one already drawn is left out (zoom in and there is room for it)
            val taken = ArrayList<androidx.compose.ui.geometry.Rect>()
            val order = g.nodes.indices.sortedBy { i -> when { i == sel -> 0; i in lit -> 1; g.nodes[i].kind < 2 -> 2; else -> 3 } }
            order.forEach { i ->
                val n = g.nodes[i]
                val show = n.kind < 2 || i in lit || scale > 1.4f || (n.born > 0 && now - n.born < RING_MS)
                if (!show) return@forEach
                if (ev[i] < 0.05f) return@forEach
                val sx = cx + px(i) * scale; val sy = cy + (py(i) + n.r) * scale + 3f * scale.coerceAtMost(1f)
                if (sx < -260 * density || sx > size.width + 260 * density || sy < -60 * density || sy > size.height) return@forEach
                val big = i == sel
                val key = (i.toLong() shl 8) or ((f * 10).toLong() shl 1) or (if (big) 1L else 0L)
                val t = labels.getOrPut(key) {
                    measurer.measure(
                        n.label, TextStyle(fontSize = (if (n.kind == 2) 11 else if (n.kind == 1) 13 else 14).sp * f),
                        maxLines = if (n.kind == 2 && !big) 1 else 3, overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = ((if (big) 260 else 170) * density * f).toInt().coerceAtLeast(10)),
                    )
                }
                val box = androidx.compose.ui.geometry.Rect(sx - t.size.width / 2f - 3f, sy - 1f, sx + t.size.width / 2f + 3f, sy + t.size.height + 1f)
                if (taken.any { it.overlaps(box) }) return@forEach
                taken += box
                drawText(t, color = if (n.kind == 2) colors.dim else colors.text, topLeft = Offset(sx - t.size.width / 2f, sy), alpha = (if (sel >= 0 && i !in lit) 0.3f else 1f) * ev[i])
            }
        }
    }
}

private const val RING_MS = 2400L

