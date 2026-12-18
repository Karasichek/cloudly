package io.github.karasichek.cloudly.ui.components


import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.Route
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc

/**
 * Tabs at the bottom of the main screens, as in the new Claude app, but yours: which ones and in what
 * order is picked in Settings → Layout, a chat can keep them or take the whole screen, and the whole bar
 * can be turned off (the side menu still opens every section).
 */
object Tabs {
    class Tab(val key: String, val label: String, val icon: ImageVector, val route: Route)

    val all get() = listOf(
        Tab("chats", "Chats", Ic.Chat, Route.Home),
        Tab("projects", "Projects", Ic.Folder, Route.Projects),
        Tab("code", "Code", Ic.Code, Route.Code),
        Tab("files", "Files", Ic.Puzzle, Route.Artifacts),
        Tab("search", "Search", Ic.Search, Route.Recents),
        Tab("scheduled", "Scheduled", Ic.Clock2, Route.Scheduled),
        Tab("memory", "Memory", Ic.Sparkle, Route.Memory),
    )

    private fun order() = Graph.prefs.tabs.split(',').filter { k -> all.any { it.key == k } }
    fun shown(): List<Tab> { val byKey = all.associateBy { it.key }; return order().mapNotNull { byKey[it] } }
    fun toggle(key: String) { val o = order(); Graph.prefs.tabs = (if (key in o) o - key else o + key).joinToString(",") }
    fun move(key: String, by: Int) {
        val o = order().toMutableList(); val i = o.indexOf(key); val j = i + by
        if (i < 0 || j !in o.indices) return
        o.removeAt(i); o.add(j, key); Graph.prefs.tabs = o.joinToString(",")
    }

    /** The tab this screen belongs to: a chat and a new code chat count as Chats and Code. */
    fun of(r: Route): Tab? = shown().firstOrNull { it.route == r } ?: when (r) {
        is Route.Chat -> shown().firstOrNull { it.key == "chats" }
        Route.NewCode -> shown().firstOrNull { it.key == "code" }
        else -> null
    }

    fun showOn(r: Route): Boolean {
        val p = Graph.prefs
        if (!p.tabBar || shown().size < 2) return false
        if (r is Route.Chat) return p.tabsInChat
        return of(r) != null
    }
}

/** How much room the floating tabs take over the navigation bar: screens lift their input by it. */
val FLOAT_TABS = 64.dp
val LocalFloatBar = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** The navigation bar's padding plus the floating tabs, for whatever sits at the bottom of a screen. */
@Composable
fun Modifier.bottomBarPadding(): Modifier = navigationBarsPadding().padding(bottom = LocalFloatBar.current)

@Composable
fun TabBar(nav: Nav, floating: Boolean = false) {
    val c = Oc.c
    val haptic = rememberHaptic()
    val active = Tabs.of(nav.current)?.key
    val tabs: @Composable () -> Unit = {
        Tabs.shown().forEach { t ->
            val on = t.key == active
            Surface(
                selected = on,
                onClick = { haptic(); if (!on || nav.current != t.route) nav.root(t.route) },
                modifier = Modifier.width(64.dp).height(44.dp),
                shape = Oc.pill,
                color = if (on) c.surfaceHigh else Color.Transparent,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Ico(t.icon, tint = if (on) c.text else c.textDim, size = 22.dp, contentDescription = io.github.karasichek.cloudly.data.I18n.t(t.label))
                }
            }
        }
    }
    // floating: a pill like the input, a little see-through, the chat showing round it; standing: a band
    if (floating) Surface(
        modifier = Modifier.navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 8.dp).fillMaxWidth().height(FLOAT_TABS - 8.dp),
        shape = Oc.round(28.dp),
        color = androidx.compose.ui.graphics.lerp(c.surface, c.surfaceHigh, 0.5f).copy(alpha = 0.95f),
        border = BorderStroke(1.dp, c.border),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            tabs()
        }
    } else Surface(modifier = Modifier.fillMaxWidth().navigationBarsPadding(), color = c.bg) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            tabs()
        }
    }
}
