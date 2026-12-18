package io.github.karasichek.cloudly.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.data.Levels
import io.github.karasichek.cloudly.ui.theme.Oc

/**
 * The reasoning level list, the same in every look: a heading and one row per level the model's data
 * gives, with its strength in bars and a line on what it is for. [mark] draws the selected mark in the
 * look's own way.
 */
@Composable
fun EffortMenu(onPicked: () -> Unit, pad: Dp = 24.dp, mark: @Composable () -> Unit) {
    val c = Oc.c
    val prefs = Graph.prefs
    val providers by Graph.catalog.providers.collectAsState()
    val pid = prefs.providerId
    val mid = prefs.modelId
    val m = providers.firstOrNull { it.id == pid }?.models?.get(mid)
    Column(Modifier.fillMaxWidth()) {
        Txt("How long the model thinks before it answers", Modifier.padding(horizontal = pad, vertical = 10.dp), size = 14.sp, color = c.textDim, lineHeight = 19.sp)
        LevelRow("Auto", "Let the model decide", null, prefs.variant.isBlank(), pad, mark) { prefs.variant = ""; io.github.karasichek.cloudly.data.ChatModels.picked(); onPicked() }
        Levels.ordered(m).forEach { n ->
            val lv = Levels.of(n)
            LevelRow(lv.title, lv.sub.ifBlank { null }, lv.bars, prefs.variant == n, pad, mark) {
                prefs.variant = n; io.github.karasichek.cloudly.data.ChatModels.picked(); onPicked()
            }
        }
    }
}

@Composable
private fun LevelRow(
    title: String, sub: String?, bars: Int?, selected: Boolean, pad: Dp,
    mark: @Composable () -> Unit, onClick: () -> Unit,
) {
    val c = Oc.c
    Row(Modifier.fillMaxWidth().tap(scale = 1f, onClick = onClick).padding(horizontal = pad, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Bars(bars, if (selected) c.link else c.text)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, size = 18.sp, weight = FontWeight.Medium, color = if (selected) c.link else c.text, maxLines = 1)
            if (sub != null) Txt(sub, Modifier.padding(top = 3.dp), size = 14.sp, color = c.textDim, lineHeight = 19.sp, maxLines = 2)
        }
        if (selected) { Spacer(Modifier.width(12.dp)); mark() }
    }
}

/** Strength as four rising bars, as many lit as the level is strong; Auto (null) has a dashed look: all faint. */
@Composable
private fun Bars(lit: Int?, color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.width / 7
        for (i in 0 until 4) {
            val h = size.height * (0.3f + 0.7f * (i + 1) / 4)
            val on = lit != null && i < lit
            drawRoundRect(
                if (on) color else color.copy(alpha = .22f),
                Offset(i * w * 2f, size.height - h), Size(w, h), CornerRadius(w / 2, w / 2),
            )
        }
    }
}
