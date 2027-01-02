package io.github.karasichek.sprout.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.karasichek.sprout.Graph
import io.github.karasichek.sprout.data.ChatModels
import io.github.karasichek.sprout.data.Haptics
import io.github.karasichek.sprout.data.I18n
import io.github.karasichek.sprout.data.Levels
import io.github.karasichek.sprout.ui.theme.Ic
import io.github.karasichek.sprout.ui.theme.Oc

/**
 * The Noderaft "Group 5" message box, wired to the live composer for the test beta.
 * The new control is Thinking: a tap toggles the reasoning level between none and the model's default,
 * the arrow opens the full level list ([EffortMenu]). The Plan chip folds the plan panel; the folder,
 * branch and port preview chips share its row and style.
 */
@Composable
fun MsgBoxConcept(
    state: ComposerState,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    placeholder: String = "Enter the message...",
    skillColors: VisualTransformation? = null,
    planSteps: List<String> = emptyList(),
    leadingChips: (@Composable () -> Unit)? = null,
    onBoxBounds: (Rect) -> Unit = {},
    onPlus: () -> Unit = {},
    onVoice: (() -> Unit)? = null,
    onDictate: () -> Unit = {},
    onSend: () -> Unit = {},
    onStop: () -> Unit = {},
    onPlan: () -> Unit = {},
) {
    val c = Oc.c
    val bar = c.boxBar
    val onBar = c.text
    var levelsOpen by remember { mutableStateOf(false) }
    val variant = Graph.prefs.variant
    val thinkingOn = variant != "none"
    val stopping = busy && !state.canSend
    val ready = busy || state.canSend
    val kb = LocalSoftwareKeyboardController.current

    if (levelsOpen) PickerFrame(title = I18n.t("Effort"), onDismiss = { levelsOpen = false }) {
        EffortMenu(onPicked = { levelsOpen = false }, mark = { Ico(Ic.Check, tint = c.link, size = 20.dp) })
    }

    Column(modifier.fillMaxWidth()) {
        if (planSteps.isNotEmpty() || leadingChips != null) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (planSteps.isNotEmpty()) ConceptChip(Ic.ListCheck, "Plan", onPlan)
                leadingChips?.invoke()
            }
        }
        if (state.attachments.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) { AttachmentStrip(state.attachments) }
        }
        Column(
            Modifier.fillMaxWidth().onGloballyPositioned { onBoxBounds(it.boundsInWindow()) }
                .background(bar, RoundedCornerShape(24.dp))
                .padding(start = 14.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = 28.dp), contentAlignment = Alignment.CenterStart) {
                if (state.text.isEmpty()) Txt(placeholder, color = onBar.copy(alpha = 0.5f), size = 18.sp, weight = FontWeight.Medium, maxLines = 1)
                CompositionLocalProvider(
                    LocalTextSelectionColors provides remember(onBar) {
                        TextSelectionColors(handleColor = onBar, backgroundColor = onBar.copy(alpha = 0.3f))
                    },
                ) {
                    BasicTextField(
                        value = state.input, onValueChange = { state.input = it },
                        textStyle = TextStyle(color = onBar, fontSize = 18.sp, fontFamily = Oc.body),
                        visualTransformation = skillColors ?: VisualTransformation.None,
                        cursorBrush = SolidColor(onBar), maxLines = 6,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) kb?.show() },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ConceptCircle(Ic.Plus, bar, onBar, onPlus)
                Spacer(Modifier.width(8.dp))
                val end = 8.dp
                Row(Modifier.height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.fillMaxHeight()
                            .clip(RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp, topEnd = end, bottomEnd = end))
                            .background(onBar)
                            .tap(onClick = {
                                Graph.prefs.variant = if (thinkingOn) "none" else ""
                                ChatModels.picked()
                            }).padding(start = 12.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Ico(if (thinkingOn) Ic.Sparkle else Ic.Close, tint = bar, size = 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Txt(if (thinkingOn) Levels.title(variant) else "No thinking", color = bar, size = 15.sp, weight = FontWeight.Medium, maxLines = 1)
                    }
                    Spacer(Modifier.width(2.dp))
                    Box(
                        Modifier.fillMaxHeight().width(36.dp)
                            .clip(RoundedCornerShape(topStart = end, bottomStart = end, topEnd = 18.dp, bottomEnd = 18.dp))
                            .background(onBar)
                            .tap(onClick = { levelsOpen = true }),
                        contentAlignment = Alignment.Center,
                    ) { Ico(Ic.ChevronDown, tint = bar, size = 18.dp) }
                }
                Spacer(Modifier.weight(1f))
                ConceptCircle(Ic.Mic, bar, onBar, onDictate)
                Spacer(Modifier.width(6.dp))
                val talk = !ready && onVoice != null
                val sendIcon = when {
                    stopping -> Ic.Stop
                    talk -> Ic.Waveform
                    else -> Ic.ArrowUp
                }
                ConceptCircle(sendIcon, bar, onBar, {
                    if (stopping) onStop() else if (talk) onVoice?.invoke() else { Haptics.send(); onSend() }
                })
            }
        }
    }
}

/** One chip style for the row above the message box: Plan, folder, branch and port preview. */
@Composable
internal fun ConceptChip(
    icon: ImageVector? = null,
    label: String,
    onClick: () -> Unit,
    dot: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = Oc.c
    Row(
        Modifier.height(36.dp).clip(RoundedCornerShape(14.dp)).background(c.boxBar),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.fillMaxHeight().tap(scale = 0.97f, onClick = onClick)
                .padding(start = 10.dp, end = if (trailing == null) 10.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dot) Box(Modifier.padding(end = 8.dp).size(6.dp).clip(CircleShape).background(c.ok))
            if (icon != null) { Ico(icon, tint = c.text, size = 20.dp); Spacer(Modifier.width(8.dp)) }
            Txt(label, color = c.text, size = 15.sp, weight = FontWeight.Medium, maxLines = 1, raw = true)
        }
        trailing?.invoke()
    }
}

@Composable
private fun ConceptCircle(
    icon: ImageVector,
    bar: Color,
    onBar: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(onBar).tap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Ico(icon, tint = bar, size = 22.dp) }
}
