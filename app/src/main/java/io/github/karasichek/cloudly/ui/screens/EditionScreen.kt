package io.github.karasichek.cloudly.ui.screens

import io.github.karasichek.cloudly.ui.theme.Mo

import io.github.karasichek.cloudly.ui.theme.screenBackdrop
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.components.IconBtn
import io.github.karasichek.cloudly.ui.components.TopBar
import io.github.karasichek.cloudly.ui.components.Txt
import io.github.karasichek.cloudly.ui.theme.DesktopDark
import io.github.karasichek.cloudly.ui.theme.DarkColors
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.GoogleSansFlex
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.OcColors
import io.github.karasichek.cloudly.ui.theme.TerminalDark
import io.github.karasichek.cloudly.ui.theme.Look
import io.github.karasichek.cloudly.ui.theme.Looks
import io.github.karasichek.cloudly.ui.theme.SerifDisplay
import io.github.karasichek.cloudly.ui.theme.SerifFamily

@Composable
fun EditionScreen(nav: Nav) {
    val c = Oc.c
    Column(Modifier.fillMaxSize().screenBackdrop("EditionScreen1")) {
        TopBar("Interface", left = { IconBtn(Ic.Back, { nav.pop() }) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // two columns: several looks side by side at once
            Looks.all.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { l ->
                        val on = Graph.prefs.edition == l.id
                        Column(
                            Modifier.weight(1f).clip(Oc.round(20.dp)).background(c.surface)
                                .border(if (on) 2.dp else 1.dp, if (on) c.link else c.border, Oc.round(20.dp))
                                .clickable { Graph.prefs.edition = l.id }.padding(10.dp),
                        ) {
                            LookPreview(Looks.of(l.id))
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Txt(l.title, Modifier.weight(1f), size = 15.sp, weight = FontWeight.Medium, maxLines = 1)
                                Box(Modifier.size(18.dp).clip(CircleShape).border(2.dp, if (on) c.link else c.border, CircleShape).padding(4.dp).then(if (on) Modifier.background(c.link, CircleShape) else Modifier))
                            }
                            Txt(l.sub, Modifier.padding(top = 3.dp), size = 12.sp, color = c.textDim, lineHeight = 16.sp, maxLines = 3)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            // cloudly has two designs under one look: the new paper one and the classic night sky with pixel clouds
            if (Graph.prefs.edition == "cloud") {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(1.dp, c.border, RoundedCornerShape(50)).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("new" to "New", "classic" to "Classic").forEach { (id, label) ->
                        val on = (Graph.prefs.cloudStyle == "classic") == (id == "classic")
                        val bg by androidx.compose.animation.animateColorAsState(if (on) c.text else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.animation.core.tween(Mo.SMALL, easing = Mo.Out), label = "style")
                        Box(
                            Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(50)).background(bg).clickable { Graph.prefs.cloudStyle = id },
                            contentAlignment = Alignment.Center,
                        ) { Txt(label, size = 15.sp, weight = FontWeight.Medium, color = if (on) c.bg else c.textDim) }
                    }
                }
            }
            Txt("Colors, fonts and corners switch right away. Light and dark mode work in every interface.", Modifier.padding(horizontal = 6.dp, vertical = 6.dp), size = 13.sp, color = c.textDim, lineHeight = 19.sp)
            // intro animation and icon for the chosen look
            var intro by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Graph.prefs.introEnabled) }
            io.github.karasichek.cloudly.ui.components.SettingsGroup(Modifier.padding(top = 4.dp)) {
                io.github.karasichek.cloudly.ui.components.SettingsRow("Launch animation", subtitle = "Plays when the app starts; tap to skip", icon = Ic.Play, trailing = {
                    io.github.karasichek.cloudly.ui.components.OcSwitch(intro) { intro = it; Graph.prefs.introEnabled = it }
                })
                io.github.karasichek.cloudly.ui.components.SettingsRow("Play it now", icon = Ic.Sparkle, onClick = { io.github.karasichek.cloudly.ui.components.Intro.replay.intValue++ })

            }
        }
    }
}

/** A small screen mockup in the look's own palette, fonts and style, independent of the current theme. */
@Composable
internal fun LookPreview(l: Look) {
    val p: OcColors = l.dark
    val font: FontFamily = when (l.id) { "terminal" -> FontFamily.Monospace; else -> GoogleSansFlex }
    val head: FontFamily = when (l.id) { "claude" -> SerifDisplay; else -> font }
    val r: (Dp) -> Shape = { d -> when (l.id) { "terminal" -> RoundedCornerShape(0.dp); "desktop" -> RoundedCornerShape(8.dp); else -> RoundedCornerShape((d * l.radius).let { x -> l.radiusMax?.let { x.coerceAtMost(it.dp) } ?: x }) } }
    val send = l.sendColor?.invoke(p) ?: p.text
    Box(Modifier.fillMaxWidth().height(132.dp).clip(r(14.dp)).background(p.bg).padding(9.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Txt(if (l.id == "terminal") "opencode" else "OpenCode", size = 14.sp, color = p.text, family = head, weight = if (l.id == "terminal") FontWeight.Bold else null)
                Spacer(Modifier.height(6.dp))
                val msg = "make it blue"
                when (l.user) {
                    "plain" -> Txt("You: $msg", size = 10.sp, color = p.textDim, family = font)
                    "line" -> Box(Modifier.align(Alignment.End).border(1.dp, p.border, r(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) { Txt(msg, size = 10.sp, color = p.text, family = font) }
                    "card" -> Box(Modifier.align(Alignment.End).clip(r(10.dp)).background(p.surface).border(1.dp, p.border, r(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) { Txt(msg, size = 10.sp, color = p.text, family = font) }
                    else -> if (l.id == "terminal") Row(Modifier.fillMaxWidth().height(22.dp).background(p.surface)) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(p.link)); Txt(msg, Modifier.padding(start = 6.dp).align(Alignment.CenterVertically), size = 10.sp, color = p.text, family = font)
                    } else Box(Modifier.align(Alignment.End).clip(r(12.dp)).background(p.userBubble).padding(horizontal = 8.dp, vertical = 4.dp)) { Txt(msg, size = 10.sp, color = p.text, family = font) }
                }
                Spacer(Modifier.height(5.dp))
                val ans = "Done, the button is blue."
                when (l.reply) {
                    "bubble" -> Box(Modifier.clip(r(12.dp)).background(p.surface).padding(horizontal = 8.dp, vertical = 4.dp)) { Txt(ans, size = 10.sp, color = p.text, family = font) }
                    "card" -> Box(Modifier.fillMaxWidth().clip(r(10.dp)).background(p.surface).border(1.dp, p.border, r(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) { Txt(ans, size = 10.sp, color = p.text, family = font) }
                    else -> Txt(ans, size = 10.sp, color = p.text, family = if (l.id == "claude") SerifFamily else font)
                }
            }
            Row(
                Modifier.fillMaxWidth().height(28.dp).clip(if (l.compact || l.id == "claude") RoundedCornerShape(50) else r(12.dp)).background(p.surface).border(1.dp, p.border, if (l.compact || l.id == "claude") RoundedCornerShape(50) else r(12.dp)).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt(if (l.id == "terminal") "Build · pickle" else "Ask anything", size = 10.sp, color = p.textDim, family = font, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(18.dp).clip(if (l.pill != null || l.frame != "claude") r(5.dp) else CircleShape).background(send))
            }
        }
    }
}
