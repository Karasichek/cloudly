package io.github.karasichek.cloudly.data

import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Memory as a graph, like Obsidian's: you in the middle, and each shelf with its own district around you,
 * a thin circle with the shelf in the middle and its facts inside. Districts are packed so they never overlap;
 * facts that share a rare word (or a [[link]]) are joined across districts, shown when one of them is lit.
 * A small force simulation keeps facts inside their district and apart from each other, and moves things
 * when you drag a node (a dragged shelf takes its district along). A fact saved since the last look rings once.
 * The same file is used by cloudly on the phone and on the computer.
 */

class MemNode(val id: String, val label: String, val kind: Int, val file: File?) {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    /** A fact: its shelf's index. A shelf: where its district sits and how big it is. */
    var shelf = -1
    var ax = 0f; var ay = 0f; var room = 0f
    var held = false
    /** When it first showed up as new (ms), 0 for an old one. */
    var born = 0L
    val r get() = when (kind) { 0 -> 15f; 1 -> 9f; else -> 4.5f }
}

class MemGraph(val nodes: List<MemNode>, val links: List<Pair<Int, Int>>) {
    private val near = Array(nodes.size) { mutableListOf<Int>() }.also { a -> links.forEach { (i, j) ->
        if (i in nodes.indices && j in nodes.indices) { a[i] += j; a[j] += i }
    } }
    fun neighbours(i: Int): List<Int> = near.getOrNull(i).orEmpty()

    /** One step of the layout; returns how much it moved, so the loop can rest once it's still. */
    /** 1 = moving freely, 0 = frozen. A drag or a new fact warms it up again. */
    var heat = 1f

    fun step(): Float {
        val n = nodes.size
        // facts push apart only inside their own district; districts keep each other off
        for (i in 0 until n) {
            val a = nodes[i]
            if (a.kind == 0) continue
            for (j in i + 1 until n) {
                val b = nodes[j]
                if (b.kind == 0) continue
                if (a.kind == 2 && b.kind == 2 && a.shelf != b.shelf) continue
                if (a.kind != b.kind && (if (a.kind == 1) b.shelf != i else a.shelf != j)) continue
                var dx = a.x - b.x; var dy = a.y - b.y
                var d2 = dx * dx + dy * dy
                if (d2 < 0.01f) { dx = (i - j).toFloat(); dy = 1f; d2 = dx * dx + 1f }
                val d = sqrt(d2)
                if (a.kind == 1 && b.kind == 1) {
                    // two districts overlap: push the shelves (their facts follow) apart
                    val over = a.room + b.room + 18f - d
                    if (over > 0f) { val f = over * 0.08f; a.vx += dx / d * f; a.vy += dy / d * f; b.vx -= dx / d * f; b.vy -= dy / d * f }
                    continue
                }
                if (d2 > 3600f) continue
                val f = 260f / d2
                a.vx += dx / d * f; a.vy += dy / d * f; b.vx -= dx / d * f; b.vy -= dy / d * f
            }
        }
        var moved = 0f
        for (a in nodes) {
            if (a.kind == 0) { a.x *= 0.9f; a.y *= 0.9f; a.vx = 0f; a.vy = 0f; continue }
            if (a.kind == 1) {
                // a shelf stays at its district's place; dragged, the place goes with it
                if (a.held) { a.ax = a.x; a.ay = a.y } else { a.vx += (a.ax - a.x) * 0.05f; a.vy += (a.ay - a.y) * 0.05f }
            } else {
                // a fact is held inside its district: a light pull to the shelf, a firm one past the edge
                val s = nodes[a.shelf]
                val dx = s.x - a.x; val dy = s.y - a.y
                val d = sqrt(dx * dx + dy * dy).coerceAtLeast(0.1f)
                val edge = s.room - 6f
                val f = 0.004f * d + (if (d > edge) (d - edge) * 0.12f else 0f)
                a.vx += dx / d * f; a.vy += dy / d * f
                // keep clear of the shelf's own dot and name
                if (d < 24f) { a.vx -= dx / d * (24f - d) * 0.1f; a.vy -= dy / d * (24f - d) * 0.1f }
            }
            if (a.held) { a.vx = 0f; a.vy = 0f; continue }
            a.vx *= 0.8f; a.vy *= 0.8f
            // the layout cools down: moves shrink every step until everything stands still, so it
            // settles instead of trembling forever (the trembling looked like flicker)
            a.x += a.vx * heat; a.y += a.vy * heat
            moved += (abs(a.vx) + abs(a.vy)) * heat
        }
        // a shelf moved by a drag (or pushed by a neighbour) carries its facts along
        for (a in nodes) if (a.kind == 2) { val s = nodes[a.shelf]; if (s.held) { a.x += s.vx; a.y += s.vy } }
        return moved
    }

    companion object {
        private val stop = setOf(
            "about", "after", "again", "always", "because", "before", "being", "could", "every", "never", "other", "should",
            "their", "there", "these", "thing", "things", "think", "which", "while", "would", "where", "with", "without",
            "который", "которые", "потому", "только", "сейчас", "всегда", "никогда", "можно", "нужно", "через", "после", "перед",
            "очень", "когда", "чтобы", "тоже", "также", "этого", "этой", "этот", "будет", "было", "были",
        )
        private fun words(s: String) = Regex("[\\p{L}\\p{N}]{5,}").findAll(s.lowercase()).map { it.value }.filter { it !in stop }.toSet()

        /** Reads the memory folder; nodes keep their places from [old], ids not in [seen] come in as new. */
        fun read(dir: File, old: MemGraph?, seen: MutableSet<String>, firstLook: Boolean): MemGraph {
            val nodes = ArrayList<MemNode>()
            val links = ArrayList<Pair<Int, Int>>()
            nodes += MemNode("you", "You", 0, File(dir, "MEMORY.md"))
            val shelves = dir.listFiles { f -> f.isFile && f.extension == "md" && f.name != "MEMORY.md" }?.sortedBy { it.name }.orEmpty()
            val factWords = ArrayList<Pair<Int, Set<String>>>()
            val shelfIndex = HashMap<String, Int>()
            shelves.forEach { f ->
                val si = nodes.size
                shelfIndex[f.nameWithoutExtension.lowercase()] = si
                nodes += MemNode("shelf:${f.name}", f.nameWithoutExtension.replace('-', ' ').replace('_', ' ').replaceFirstChar { it.uppercase() }, 1, f)
                links += 0 to si
                runCatching { f.readLines() }.getOrDefault(emptyList()).map { it.trim() }.filter { it.startsWith("- ") || it.startsWith("* ") }.forEach { line ->
                    val text = line.drop(2).trim()
                    if (text.isEmpty()) return@forEach
                    val fi = nodes.size
                    nodes += MemNode("fact:${f.name}:${text.hashCode()}", text, 2, f).also { it.shelf = si }
                    links += si to fi
                    factWords += fi to words(text)
                }
            }
            // [[links]] to a shelf by name
            factWords.forEach { (fi, _) ->
                Regex("\\[\\[([^\\]]+)]]").findAll(nodes[fi].label).forEach { m -> shelfIndex[m.groupValues[1].lowercase().replace(' ', '-')]?.let { links += fi to it } }
            }
            // facts sharing a rare word: the web between shelves (at most 3 per fact, so it stays readable)
            val count = HashMap<String, Int>()
            factWords.forEach { (_, w) -> w.forEach { count[it] = (count[it] ?: 0) + 1 } }
            val per = HashMap<Int, Int>()
            for (a in factWords.indices) for (b in a + 1 until factWords.size) {
                val (ia, wa) = factWords[a]; val (ib, wb) = factWords[b]
                if (nodes[ia].file == nodes[ib].file) continue
                if ((per[ia] ?: 0) >= 3 || (per[ib] ?: 0) >= 3) continue
                if (wa.any { it in wb && (count[it] ?: 0) in 2..4 }) { links += ia to ib; per[ia] = (per[ia] ?: 0) + 1; per[ib] = (per[ib] ?: 0) + 1 }
            }
            // districts: each shelf gets a circle sized by how many facts it holds, the biggest closest to you,
            // packed outward along a spiral so no two overlap
            val shelfIdx = nodes.indices.filter { nodes[it].kind == 1 }
            val facts = nodes.indices.filter { nodes[it].kind == 2 }.groupBy { nodes[it].shelf }
            shelfIdx.forEach { si -> nodes[si].room = 34f + 13f * sqrt((facts[si]?.size ?: 0).toFloat()) }
            val placed = ArrayList<MemNode>()
            shelfIdx.sortedByDescending { nodes[it].room }.forEach { si ->
                val s = nodes[si]
                var t = 0f
                while (true) {
                    val r = 70f + s.room + 9f * t
                    val x = cos(t * 0.55f) * r; val y = sin(t * 0.55f) * r
                    if (placed.none { hypot(it.ax - x, it.ay - y) < it.room + s.room + 22f }) { s.ax = x; s.ay = y; break }
                    t += 0.25f
                }
                placed += s
            }
            // places: kept from before; new ones in their district, a shelf in its middle, facts spread round it
            val was = old?.nodes?.associateBy { it.id }.orEmpty()
            val now = System.currentTimeMillis()
            nodes.forEachIndexed { i, n ->
                val o = was[n.id]
                if (o != null) { n.x = o.x; n.y = o.y; n.born = o.born; if (n.kind == 1) { n.ax = o.ax; n.ay = o.ay } }
                else if (n.kind == 1) { n.x = n.ax; n.y = n.ay }
                else if (n.kind == 2) {
                    val s = nodes[n.shelf]
                    val list = facts[n.shelf].orEmpty()
                    val k = list.indexOf(i)
                    val a = k * 2.39996f
                    val r = 26f + (s.room - 32f) * sqrt((k + 0.5f) / list.size)
                    n.x = s.ax + cos(a) * r; n.y = s.ay + sin(a) * r
                    if (!firstLook && n.id !in seen) n.born = now
                }
                seen += n.id
            }
            return MemGraph(nodes, links)
        }
    }
}
