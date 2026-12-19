package io.github.karasichek.cloudly.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.ui.components.CloudMood
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.Looks

/**
 * Intro animation: each look has its own. Shown on a cold start on top of the app
 * (while the server starts), skipped with a tap. Only lines, dots and flat color, no glow.
 */
object Intro {
    /** Already shown in this process. */
    var played = false
    /** Replay (from the "Preview" setting and for debugging). */
    val replay = mutableIntStateOf(0)
}

/** A time span [a, b] → 0..1 with a smooth start and end. */
private fun seg(t: Float, a: Float, b: Float): Float {
    val k = ((t - a) / (b - a)).coerceIn(0f, 1f)
    return k * k * (3 - 2 * k)
}

/** A spring with overshoot for "popping out". */
private fun pop(t: Float, a: Float, b: Float): Float {
    val k = ((t - a) / (b - a)).coerceIn(0f, 1f)
    if (k == 0f) return 0f
    val s = 1.70158f * 1.4f
    val x = k - 1
    return x * x * ((s + 1) * x + s) + 1
}

@Composable
fun IntroHost() {
    val replay by Intro.replay
    var show by remember { mutableStateOf(!Intro.played && Graph.prefs.introEnabled) }
    LaunchedEffect(replay) { if (replay > 0) show = true }
    if (!show) return
    val classic = io.github.karasichek.cloudly.ui.theme.Looks.classic
    val dur = if (classic) 2800 else 1500
    val t = remember(replay) { Animatable(0f) }
    val fade = remember(replay) { Animatable(1f) }
    LaunchedEffect(replay) {
        Intro.played = true
        t.snapTo(0f); fade.snapTo(1f)
        t.animateTo(1f, tween(dur, easing = LinearEasing))
        fade.animateTo(0f, if (classic) tween(700, easing = androidx.compose.animation.core.FastOutSlowInEasing) else tween(200))
        show = false
    }
    val p = t.value
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = if (classic) 1f else fade.value }
            .clickable(remember { MutableInteractionSource() }, null) { show = false },
    ) {
        if (classic) CloudIntro(p, exit = 1f - fade.value) else AlmostIntro(p, exit = 1f - fade.value)
    }
}

// ---------- cloudly: the cloud drops in and settles, looks around, the name rises letter by letter ----------

/**
 * The new cloudly splash on paper: the mascot drops a little and settles, blinks and glances left and
 * right, "cloudly" rises under it one letter at a time while a 1px line draws out from the middle, and
 * "almost" shows at the bottom. On exit everything lifts 8 dp and fades. Flat color, no glow.
 */
@Composable
private fun AlmostIntro(t: Float, exit: Float) {
    val c = Oc.c
    val lift = exit * 8f
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(
            Modifier.align(Alignment.Center).offset(y = (-40).dp).graphicsLayer { translationY = -lift.dp.toPx() },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(width = 124.dp, height = 84.dp)) {
                val drop = pop(t, 0f, 0.3f)
                val w = size.width
                val y = (size.height - CH * w / CW) / 2 - (1f - drop) * 28.dp.toPx()
                val blink = if (t in 0.4f..0.45f) 1f else 0f
                val eyeDx = if (t in 0.5f..0.6f) -0.035f else if (t in 0.6f..0.7f) 0.035f else 0f
                val mood = if (t > 0.8f) CloudMood.Happy else CloudMood.Idle
                val a = seg(t, 0f, 0.16f)
                if (a > 0f) {
                    // the layer is only needed while the cloud fades in; at full alpha it costs a frame buffer for nothing
                    val fade = a < 1f
                    if (fade) drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(-w, -size.height, w * 2, size.height * 2), androidx.compose.ui.graphics.Paint().apply { alpha = a })
                    drawIconCloud(0f, y, w, mood, eyeDx, blink, if (c.isDark) c.bg else INK, outline = if (c.isDark) null else INK)
                    if (fade) drawContext.canvas.restore()
                }
            }
            Spacer(Modifier.height(28.dp))
            // each letter rises 0.3 em and darkens from the pale line color into ink; the last stays pale
            val word = "cloudly"
            Row {
                word.forEachIndexed { i, ch ->
                    val k = seg(t, 0.22f + i * 0.045f, 0.42f + i * 0.045f)
                    val ink = if (i == word.lastIndex) c.textDim.copy(alpha = 0.55f) else c.text
                    Text(
                        ch.toString(),
                        Modifier.graphicsLayer { alpha = k; translationY = (1f - k) * 12.dp.toPx() },
                        color = lerp(c.border, ink, k), fontSize = 40.sp, fontFamily = io.github.karasichek.cloudly.ui.theme.GoogleSansFlexHeavy,
                        letterSpacing = (-0.03).em,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Canvas(Modifier.width(72.dp).height(1.dp)) {
                val k = seg(t, 0.5f, 0.74f)
                val half = size.width / 2 * k
                drawRect(c.border, Offset(size.width / 2 - half, 0f), Size(half * 2, size.height.coerceAtLeast(1f)))
            }
        }
        AlmostMark(
            15.sp,
            Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp).graphicsLayer { alpha = seg(t, 0.55f, 0.8f) },
            ink = c.textDim,
        )
    }
}
