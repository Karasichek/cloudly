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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.components.IconBtn
import io.github.karasichek.cloudly.ui.components.Intro
import io.github.karasichek.cloudly.ui.components.OcSwitch
import io.github.karasichek.cloudly.ui.components.SettingsGroup
import io.github.karasichek.cloudly.ui.components.SettingsRow
import io.github.karasichek.cloudly.ui.components.TopBar
import io.github.karasichek.cloudly.ui.components.Txt
import io.github.karasichek.cloudly.ui.theme.GoogleSansFlex
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Look
import io.github.karasichek.cloudly.ui.theme.Looks
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.OcColors

@Composable
fun EditionScreen(nav: Nav) {
    val c = Oc.c
    Column(Modifier.fillMaxSize().screenBackdrop("EditionScreen1")) {
        TopBar("Interface", left = { IconBtn(Ic.Back, { nav.pop() }) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val look = Looks.current
            Column(
                Modifier.fillMaxWidth().clip(Oc.round(20.dp)).background(c.surface)
                    .border(1.dp, c.border, Oc.round(20.dp)).padding(10.dp),
            ) {
                LookPreview(look)
                Spacer(Modifier.height(10.dp))
                Txt(look.title, Modifier.weight(1f), size = 15.sp, weight = FontWeight.Medium, maxLines = 1)
                Txt(look.sub, Modifier.padding(top = 3.dp), size = 12.sp, color = c.textDim, lineHeight = 16.sp, maxLines = 3)
            }
            // cloudly has two designs under one look: the new paper one and the classic night sky with pixel clouds
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(1.dp, c.border, RoundedCornerShape(50)).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("new" to "New", "classic" to "Classic").forEach { (id, label) ->
                    val on = (Graph.prefs.cloudStyle == "classic") == (id == "classic")
                    val bg by androidx.compose.animation.animateColorAsState(if (on) c.text else Color.Transparent, androidx.compose.animation.core.tween(Mo.SMALL, easing = Mo.Out), label = "style")
                    Box(
                        Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(50)).background(bg).clickable { Graph.prefs.cloudStyle = id },
                        contentAlignment = Alignment.Center,
                    ) { Txt(label, size = 15.sp, weight = FontWeight.Medium, color = if (on) c.bg else c.textDim) }
                }
            }
            Txt("Colors, fonts and corners switch right away. Light and dark mode work in every interface.", Modifier.padding(horizontal = 6.dp, vertical = 6.dp), size = 13.sp, color = c.textDim, lineHeight = 19.sp)
            var intro by remember { mutableStateOf(Graph.prefs.introEnabled) }
            SettingsGroup(Modifier.padding(top = 4.dp)) {
                SettingsRow("Launch animation", subtitle = "Plays when the app starts; tap to skip", icon = Ic.Play, trailing = {
                    OcSwitch(intro) { intro = it; Graph.prefs.introEnabled = it }
                })
                SettingsRow("Play it now", icon = Ic.Sparkle, onClick = { Intro.replay.intValue++ })
            }
        }
    }
}

/** A small screen mockup in the look's own palette, independent of the current theme. */
@Composable
internal fun LookPreview(l: Look) {
    val p: OcColors = l.dark
    val font = GoogleSansFlex
    Box(Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(14.dp)).background(p.bg).padding(9.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Txt("OpenCode", size = 14.sp, color = p.text, weight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.align(Alignment.End).clip(RoundedCornerShape(12.dp)).background(p.userBubble).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Txt("make it blue", size = 10.sp, color = p.text, family = font)
                }
                Spacer(Modifier.height(5.dp))
                Txt("Done, the button is blue.", size = 10.sp, color = p.text, family = font)
            }
            Row(
                Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(50)).background(p.surface).border(1.dp, p.border, RoundedCornerShape(50)).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt("Ask anything", size = 10.sp, color = p.textDim, family = font, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(18.dp).clip(CircleShape).background(p.text))
            }
        }
    }
}
