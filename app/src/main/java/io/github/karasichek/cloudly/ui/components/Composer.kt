package io.github.karasichek.cloudly.ui.components

import io.github.karasichek.cloudly.ui.theme.Mo

import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.github.karasichek.cloudly.Graph
import io.github.karasichek.cloudly.data.Attachment
import io.github.karasichek.cloudly.data.Attachments
import io.github.karasichek.cloudly.ui.Nav
import io.github.karasichek.cloudly.ui.Route
import io.github.karasichek.cloudly.ui.theme.Ic
import io.github.karasichek.cloudly.ui.theme.Oc
import io.github.karasichek.cloudly.ui.theme.OcMotion
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import java.io.File

class ComposerState {
    /** The small + menu (Settings → Layout); its More opens the full one ([showAdd]). */
    var showPlus by mutableStateOf(false)
    /** Text together with the cursor: the "/" menu opens where the cursor is, not only at the start. */
    var input by mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(""))
    var text: String
        get() = input.text
        set(v) { input = androidx.compose.ui.text.input.TextFieldValue(v, androidx.compose.ui.text.TextRange(v.length)) }

    /** The "/…" word being typed before the cursor: (start, query without "/"), otherwise null. */
    val slashToken: Pair<Int, String>?
        get() {
            val t = input.text; val cur = input.selection.end.coerceIn(0, t.length)
            val start = t.lastIndexOf('/', cur - 1).takeIf { it >= 0 } ?: return null
            if (start > 0 && !t[start - 1].isWhitespace()) return null
            val q = t.substring(start + 1, cur)
            return if (q.any { it.isWhitespace() }) null else start to q
        }

    /** Puts "/name " in place of the word being typed, cursor after it. */
    fun pickSlash(name: String) {
        val (start, q) = slashToken ?: (input.text.length to "")
        val t = input.text
        val end = start + 1 + q.length
        val ins = "/$name "
        val nt = t.substring(0, start) + ins + t.substring(end.coerceAtMost(t.length)).trimStart(' ')
        input = androidx.compose.ui.text.input.TextFieldValue(nt, androidx.compose.ui.text.TextRange(start + ins.length))
    }
    val attachments = mutableStateListOf<Attachment>()
    var showAdd by mutableStateOf(false)
    var showModel by mutableStateOf(false)
    val canSend get() = text.isNotBlank() || attachments.isNotEmpty()
    fun clear() { text = ""; attachments.clear() }
}

@Composable
fun rememberComposerState() = remember { ComposerState() }

/** The input like in Claude: plus, model picker, send; "Add" and "Select model" sheets under it. */
@Composable
fun ComposerHost(
    state: ComposerState,
    nav: Nav?,
    busy: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    sessionId: String? = null,
    placeholder: String = "Chat with OpenCode…",
    dashed: Boolean = false,
    modifier: Modifier = Modifier,
    onVoice: (() -> Unit)? = null,
    /** Over the chat, which shows a little through it. */
    floating: Boolean = false,
) {
    val ctx = LocalContext.current
    val c = Oc.c
    val haptic = rememberHaptic()
    val prefs = Graph.prefs
    val catalog = Graph.catalog
    val providers by catalog.providers.collectAsState()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val imeUp = io.github.karasichek.cloudly.ui.theme.rememberImeUp()
    var plusAfterIme by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    // a photo for a model that can't see it is caught here, before the draft goes: the send itself would fail
    fun addAttachment(a: Attachment) {
        val sees = Attachments.takesImages(Graph.catalog.model(Graph.prefs.providerId, Graph.prefs.modelId)?.capabilities?.input?.image)
        if (a.isImage && !sees && Graph.devices.isRemote) Graph.chats.toasts.tryEmit(Attachments.NO_IMAGES)
        else state.attachments.add(a)
    }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        uris.forEach { addAttachment(Attachments.describe(ctx, it)) }
    }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { u ->
            runCatching { ctx.contentResolver.takePersistableUriPermission(u, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            addAttachment(Attachments.describe(ctx, u))
        }
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { t ->
            state.text = if (state.text.isBlank()) t else state.text.trimEnd() + " " + t
        }
    }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = cameraUri
        if (ok && u != null) addAttachment(Attachments.describe(ctx, u))
    }
    // CAMERA is declared (the QR scanner needs it), and Android then refuses the camera intent until it is granted.
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val u = cameraUri
        if (granted && u != null) runCatching { camera.launch(u) }.onFailure { Graph.chats.toasts.tryEmit("No camera app is available") }
        else if (!granted) Graph.chats.toasts.tryEmit("Camera permission is needed to take a photo")
    }

    fun openPlus() {
        // clearFocus stops the input session and that already hides the keyboard (Compose sends hide + restart);
        // hide() before it was a second hide and the keyboard bounced back up
        if (!focused) keyboard?.hide()
        focusManager.clearFocus(force = true)
        plusAfterIme = true
    }
    fun openCamera() {
        val f = File(ctx.cacheDir, "camera").apply { mkdirs() }.let { File(it, "cam-${System.currentTimeMillis()}.jpg") }
        val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        cameraUri = u
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            runCatching { camera.launch(u) }.onFailure { Graph.chats.toasts.tryEmit("No camera app is available") }
        } else askCamera.launch(android.Manifest.permission.CAMERA)
    }
    val model = providers.firstOrNull { it.id == prefs.providerId }?.models?.get(prefs.modelId)
    val modelName = model?.name?.takeIf { it.isNotBlank() } ?: prefs.modelId.ifBlank { "Select model" }
    val (dict, startDict) = rememberDictation()
    // the mascot on home listens while dictation runs
    androidx.compose.runtime.LaunchedEffect(dict.active) { MascotSignals.listening = dict.active }
    androidx.compose.runtime.LaunchedEffect(dict.active) { while (dict.active) { MascotSignals.level = dict.levels.lastOrNull() ?: 0f; kotlinx.coroutines.delay(80) } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { MascotSignals.listening = false } }
    fun takeDictation() { val t = dict.finish(); if (t.isNotBlank()) state.text = if (state.text.isBlank()) t else state.text.trimEnd() + " " + t }
    // the model sits in the top bar
    val readyCol: Color? = null
    // cloudly: a hairline that darkens a little while you type, no glow
    // cloudly: the keyboard going away (back, swipe) ends typing, so a short draft folds back into one line
    androidx.compose.runtime.LaunchedEffect(imeUp, plusAfterIme) {
        if (!plusAfterIme || imeUp) return@LaunchedEffect
        plusAfterIme = false
        if (prefs.plusStyle == "popover") state.showPlus = true else state.showAdd = true
    }
    var imeSeen by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(imeUp) {
        if (imeUp) imeSeen = true
        else if (imeSeen) { imeSeen = false; if (focused) focusManager.clearFocus() }
    }
    // the field folds back into one line only when it's empty: any draft or attachment keeps it open when the keyboard goes away
    val longDraft = state.text.isNotEmpty() || state.attachments.isNotEmpty()
    // new design: the frame turns ink while typing, like the fields on the almost site
    val almost = Oc.almost
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val fieldFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val cloudEdge by animateColorAsState(if (focused && almost) c.text else c.textDim.copy(alpha = 0.6f), tween(Mo.SMALL, easing = Mo.Out), label = "edge")

    // cloudly: one line while idle, Claude's card while typing. One progress drives the layout inside and the
    // corners outside (a half circle of the 62dp line easing to the card's 24dp)
    val cloudFill = androidx.compose.ui.graphics.lerp(c.surface, c.surfaceHigh, 0.5f)
    // it opens with the keyboard, as Claude's does: a tap first only focuses, the card grows as the keyboard
    // starts to rise (and folds as it starts to go). With no on-screen keyboard it opens a moment after the tap
    val imeOpening = io.github.karasichek.cloudly.ui.theme.rememberImeOpening()
    // (it waited for the keyboard to be all the way down before folding, and stood open for a moment: only a
    // focus that never brought a keyboard up counts as "no keyboard")
    var noKeyboard by remember { mutableStateOf(false) }
    val imeNow = androidx.compose.runtime.rememberUpdatedState(imeOpening)
    androidx.compose.runtime.LaunchedEffect(focused) {
        noKeyboard = false
        if (focused) { kotlinx.coroutines.delay(400); noKeyboard = !imeNow.value }
    }
    androidx.compose.runtime.LaunchedEffect(imeOpening) { if (imeOpening) noKeyboard = false }
    val open = longDraft || (focused && (imeOpening || noKeyboard))
    val morph = androidx.compose.animation.core.animateFloatAsState(if (open) 1f else 0f, tween(MORPH_MS, delayMillis = if (open && !longDraft) MORPH_DELAY else 0, easing = MORPH_EASE), label = "inputMorph")
    val cloudShape = remember { MorphRound { 32f - 12f * morph.value } }

    Column(modifier) {
    SlashMenu(state, nav)
    // skills and commands in the text in the accent color (dim blue in cloudly)
    val known by Graph.catalog.commands.collectAsState()
    val names = remember(known) { known.map { it.name }.toSet() }
    val skillColors = remember(names, c.accent) { SkillHighlight(names, c.accent) }
    val inputRadius = 32f - 12f * morph.value
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            // winter: a drift lying on the bar's top edge (outside its clip)
            .then(if (dashed) Modifier else Modifier.snowLid(inputRadius.dp))
            .clip(cloudShape)
            .background(androidx.compose.ui.graphics.lerp(c.surface, c.surfaceHigh, 0.5f))
            .then(if (dashed) Modifier.dashedBorder(c.textDim, 28.dp) else Modifier.border(1.dp, cloudEdge, cloudShape))
            // winter: frost runs round the edge while the agent works
            .frostEdge(busy && !dashed, inputRadius.dp),
    ) {
        // the cloudly input does not animate its size (typing would lag), so the strip does: on send it folds
        // away instead of snapping, and the chat behind does not jump by its height
        Box(Modifier.fillMaxWidth().animateContentSize(tween(Mo.SMALL, easing = Mo.Out))) {
            if (state.attachments.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AttachmentStrip(state.attachments)
                }
            }
        }
        if (!dict.active) {
            val ready = busy || state.canSend
            // the call lives in + → Call; here the button only sends or stops
            val stopping = busy && !state.canSend
            CloudInput(
                // while typing, and while a draft longer than a line waits with the keyboard down
                t = morph,
                micShown = true,
                field = {
                    // grows line by line instead of jumping; past six lines it scrolls inside
                    // the whole line takes the tap, not just the 24dp of text in it
                    // the same height in both shapes (a jump of it under the morph read as a stutter), and the same timing
                    Box(Modifier.heightIn(min = 40.dp).pointerInput(Unit) {
                        detectTapGestures { fieldFocus.requestFocus(); kb?.show() }
                    }, contentAlignment = Alignment.CenterStart) {
                        if (state.text.isEmpty()) {
                            if (stopping && !focused) WorkingFor(sessionId) else Txt(placeholder, size = CLOUD_TEXT, color = c.textDim, maxLines = 1)
                        }
                        BasicTextField(
                            value = state.input, onValueChange = { state.input = it }, visualTransformation = skillColors,
                            textStyle = TextStyle(color = c.text, fontSize = CLOUD_TEXT, fontFamily = Oc.body),
                            cursorBrush = SolidColor(c.text), maxLines = 6,
                            modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus).onFocusChanged { focused = it.isFocused; if (it.isFocused) kb?.show() }
                                // a tap on a field that kept its focus with the keyboard down brings the keyboard back
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                        if (waitForUpOrCancellation(androidx.compose.ui.input.pointer.PointerEventPass.Initial) != null) kb?.show()
                                    }
                                },
                        )
                    }
                },
                plus = { IconBtn(Ic.Plus, { haptic(); openPlus() }, size = 40.dp, iconSize = 22.dp, bg = androidx.compose.ui.graphics.lerp(cloudFill, c.text, 0.08f)) },
                mic = { HoldMic({ haptic(); startDict() }, { takeDictation() }, 40.dp, androidx.compose.ui.graphics.lerp(cloudFill, c.text, 0.08f), c.text) },
                send = { CloudSend(ready, stopping, readyCol, voice = onVoice?.let { v -> { haptic(); v() } }, onClick = { if (stopping) { haptic(); onStop() } else { io.github.karasichek.cloudly.data.Haptics.send(); onSend() } }) },
            )
        } else {
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 2.dp).heightIn(min = 26.dp, max = 200.dp)) {
                // what's been said goes right into the input
                Txt(listOf(state.text, dict.text).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Listening…" }, size = 17.sp, color = if (dict.text.isBlank()) c.textDim else c.text, maxLines = 8)
            }
            DictationBar(dict, onCancel = { haptic(); dict.stop() }, onDone = { haptic(); takeDictation() }, onSend = { io.github.karasichek.cloudly.data.Haptics.send(); takeDictation(); if (state.canSend) onSend() })
        }
    }

    }

    // pinned to the composer it sits in, so hiding the keyboard or a layout change does not leave it in the air
    if (state.showPlus) FloatMenu({ state.showPlus = false }, listOf(
        FloatItem("Camera", Ic.Camera) { openCamera() },
        FloatItem("Photos", Ic.Image) { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        FloatItem("Files", Ic.FileUp) { files.launch(arrayOf("*/*")) },
        FloatItem("Connectors", Ic.Puzzle, dividerAbove = true) { nav?.push(Route.Connectors) },
        FloatItem("Skills", Ic.Scroll) { nav?.push(Route.Skills) },
        FloatItem("More", Ic.More) { state.showAdd = true },
    ), anchorParent = true)
    if (state.showAdd) {
        CloudAddPanel(
            onDismiss = { state.showAdd = false },
            sessionId = sessionId,
            nav = nav,
            onCamera = { openCamera() },
            onPhotos = { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onFiles = { files.launch(arrayOf("*/*")) },
            onVoice = onVoice,
            fromMenu = prefs.plusStyle == "popover",
        )
    }
    var allModels by remember { mutableStateOf(false) }
    if (state.showModel && !allModels) CloudModelPanel(onDismiss = { state.showModel = false }, onMore = { allModels = true }, onTeam = { state.showModel = false; nav?.push(Route.Team) })
    else if (state.showModel) ModelSheet(onDismiss = { state.showModel = false; allModels = false }, start = if (allModels) "all" else "main", onTeam = { state.showModel = false; allModels = false; nav?.push(Route.Team) })
}

/**
 * The attachments above the input. Hold one and drag it sideways to change the order; with two or more
 * each gets a number, and the agent is told the same numbers, so "photo 2" means the second one here.
 */
@Composable
private fun AttachmentStrip(list: androidx.compose.runtime.snapshots.SnapshotStateList<Attachment>) {
    val haptic = rememberHaptic()
    var held by remember { mutableStateOf<Attachment?>(null) }
    var dx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val widths = remember { androidx.compose.runtime.mutableStateMapOf<Attachment, Int>() }
    var editing by remember { mutableStateOf<Attachment?>(null) }
    // a tap on a picture opens it full screen, the other attached pictures a swipe away
    var viewing by remember { mutableStateOf<Attachment?>(null) }
    viewing?.let { v ->
        val pics = list.filter { it.isImage }
        ImageViewer(pics.map { it.uri.toString() }, pics.indexOf(v).coerceAtLeast(0)) { viewing = null }
    }
    editing?.let { e ->
        PhotoEditor(e, onDone = { n -> list.indexOf(e).takeIf { it >= 0 }?.let { list[it] = n }; editing = null }, onCancel = { editing = null })
    }
    val gap = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.toPx() }
    list.toList().forEachIndexed { i, a ->
        androidx.compose.runtime.key(a) {
            val lifted by androidx.compose.animation.core.animateFloatAsState(if (held == a) 1f else 0f, androidx.compose.animation.core.tween(Mo.SMALL, easing = Mo.Out), label = "lift")
            Box(
                Modifier.zIndex(if (held == a) 1f else 0f)
                    .onSizeChanged { widths[a] = it.width }
                    .graphicsLayer { translationX = if (held == a) dx else 0f; scaleX = 1f + 0.06f * lifted; scaleY = scaleX }
                    .pointerInput(a) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { held = a; dx = 0f; haptic() },
                            onDrag = { ch, d ->
                                ch.consume()
                                dx += d.x
                                val at = list.indexOf(a)
                                // past half of the neighbour: swap with it and keep the chip under the finger
                                if (dx > 0 && at < list.lastIndex) {
                                    val w = (widths[list[at + 1]] ?: 0) + gap
                                    if (dx > w / 2) { list.removeAt(at); list.add(at + 1, a); dx -= w; haptic() }
                                } else if (dx < 0 && at > 0) {
                                    val w = (widths[list[at - 1]] ?: 0) + gap
                                    if (-dx > w / 2) { list.removeAt(at); list.add(at - 1, a); dx += w; haptic() }
                                }
                            },
                            onDragEnd = { held = null; dx = 0f },
                            onDragCancel = { held = null; dx = 0f },
                        )
                    },
            ) { AttachmentChip(a, if (list.size > 1) i + 1 else null, onOpen = { viewing = a }, onEdit = { editing = a }) { list.remove(a) } }
        }
    }
}

@Composable
private fun AttachmentChip(a: Attachment, number: Int?, onOpen: () -> Unit, onEdit: () -> Unit, onRemove: () -> Unit) {
    val c = Oc.c
    Box {
        if (a.isImage) {
            AsyncImage(a.uri, if (a.name.isBlank()) "Attached image" else a.name, contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp).clip(Oc.round(16.dp)).background(c.surfaceHigh))
        } else {
            Row(Modifier.height(72.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(start = 10.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                ExtBadge(a.name, 36.dp); Spacer(Modifier.width(10.dp))
                Txt(a.name, size = 14.sp, maxLines = 2, modifier = Modifier.width(96.dp))
            }
        }
        Box(
            Modifier.align(Alignment.TopEnd).size(48.dp)
                .clickable(onClickLabel = io.github.karasichek.cloudly.data.I18n.t("Remove attachment"), onClick = onRemove),
        ) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(c.bg.copy(alpha = .85f)),
                contentAlignment = Alignment.Center,
            ) { Ico(Ic.Close, tint = c.text, size = 14.dp) }
        }
        // a pencil beside the cross: draw on the photo to show what you mean, or crop it, before it goes
        if (a.isImage) Box(
            Modifier.align(Alignment.BottomEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(c.bg.copy(alpha = .85f)).clickable(onClick = onEdit),
            contentAlignment = Alignment.Center,
        ) { Ico(Ic.Edit, tint = c.text, size = 13.dp) }
        // the same number the agent is told
        if (number != null) Box(
            Modifier.align(Alignment.TopStart).padding(4.dp).size(22.dp).clip(CircleShape).background(c.text),
            contentAlignment = Alignment.Center,
        ) { Txt("$number", size = 12.sp, color = c.bg, weight = FontWeight.SemiBold) }
    }
}

@Composable
fun ModelSheet(start: String = "main", onTeam: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val c = Oc.c
    val prefs = Graph.prefs
    val providers by Graph.catalog.providers.collectAsState()
    // opened with nothing in it: ask the server once more instead of saying there are no providers
    androidx.compose.runtime.LaunchedEffect(Unit) { if (Graph.catalog.providers.value.none { it.models.isNotEmpty() }) runCatching { Graph.catalog.refresh() } }
    var page by remember { mutableStateOf(start) }
    var query by remember { mutableStateOf("") }
    val current = Graph.catalog.model(prefs.providerId, prefs.modelId)

    PickerFrame(
        onDismiss = onDismiss,
        title = when (page) { "effort" -> "Effort"; "all" -> "More models"; "team" -> "Sub-agents"; else -> "Select model" },
        onBack = if (page != "main") ({ page = "main" }) else null,
        skipHalf = false,
    ) {
        // sub-agents right here, a page like More models; the full screen is one row away
        if (page == "team") {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) { io.github.karasichek.cloudly.ui.screens.TeamPanel(onAll = onTeam, onCreated = onDismiss) }
            return@PickerFrame
        }
        if (page == "effort") {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                EffortMenu(onPicked = { page = "main" }, pad = 20.dp) { Ico(Ic.Check, tint = c.link, size = 24.dp) }
                Txt("Higher effort means more thorough responses, but takes longer and uses your limits faster.", size = 15.sp, color = c.textDim, modifier = Modifier.padding(24.dp))
            }
            return@PickerFrame
        }
        PickSearch(query, { query = it }, "Search models")
        LazyColumn(Modifier.heightIn(max = 520.dp).padding(bottom = 8.dp)) {
            if (current != null && (current.variantNames.isNotEmpty() || current.reasoning)) item {
                PickRow("Effort", { page = "effort" }, trailing = io.github.karasichek.cloudly.data.Levels.title(prefs.variant), chevron = true)
            }
            providers.filter { !prefs.providerHidden(it.id) || it.id == prefs.providerId }.forEach { p ->
                val ms = p.models.values.filter { query.isBlank() || it.name.contains(query, true) || it.id.contains(query, true) }
                    .filter { !prefs.modelHidden(p.id, it.id) || (prefs.providerId == p.id && prefs.modelId == it.id) }
                    .sortedWith(compareByDescending<io.github.karasichek.cloudly.api.ModelInfo> { it.release_date ?: "" }.thenBy { it.name })
                if (ms.isNotEmpty()) {
                    item(key = "h-${p.id}") { ProviderHeader(p.id, p.name.ifBlank { p.id }) }
                    items(ms, key = { p.id + "/" + it.id }) { m ->
                        val sel = prefs.providerId == p.id && prefs.modelId == m.id
                        val meta = buildList {
                            m.limit?.context?.takeIf { it > 0 }?.let { add("${it / 1000}k ctx") }
                            if (m.supportsImages) add("images")
                            if (m.reasoning) add("reasoning")
                        }.joinToString(" · ")
                        PickRow(m.name.ifBlank { m.id }, {
                            pickModel(p.id, m)
                            if (m.variantNames.isEmpty()) onDismiss()
                        }, selected = sel, subtitle = meta.ifBlank { null }, onLongClick = {
                            prefs.setModelHidden(p.id, m.id, true)
                            io.github.karasichek.cloudly.Graph.chats.toasts.tryEmit(io.github.karasichek.cloudly.data.I18n.t("Hidden. Show hidden models at the bottom of the menu brings it back"))
                        })
                    }
                }
            }
            item { HiddenProvidersRow() }
            if (providers.isEmpty()) item { Txt("No connected providers yet. Connect one in Settings → Providers.", color = c.textDim, modifier = Modifier.padding(24.dp)) }
            if (current != null && (current.variantNames.isNotEmpty() || current.reasoning)) item {
                Box(Modifier.padding(16.dp)) {
                    SettingsGroup {
                        SettingsRow("Effort", subtitle = io.github.karasichek.cloudly.data.Levels.title(prefs.variant), chevron = true, onClick = { page = "effort" })
                    }
                }
            }
        }
    }
}

/**
 * cloudly input, laid out like the Claude app (measured off its screen at 1080px, 2.625 per dp).
 * One line, 62dp: +, the text, mic, send, 11dp in from every edge. Typing, a card: the text on top, under it
 * + on the left, mic and send on the right, 8.75dp from the edges.
 *
 * The opening only moves things. Every piece is measured once, at the same size in both shapes (the text field
 * always at the card's full width; folded it is empty, so nothing shows past the mic), and each frame of [t]
 * places them and sets the card's height. Nothing is laid out again while it moves, so it keeps pace with the
 * keyboard frame by frame.
 */
@Composable
private fun CloudInput(
    t: androidx.compose.runtime.State<Float>,
    micShown: Boolean,
    field: @Composable () -> Unit,
    plus: @Composable () -> Unit,
    mic: @Composable () -> Unit,
    send: @Composable () -> Unit,
) {
    val m = androidx.compose.animation.core.animateFloatAsState(if (micShown) 1f else 0f, tween(Mo.SMALL, easing = Mo.Out), label = "micIn")
    androidx.compose.ui.layout.Layout(
        contents = listOf(field, plus, mic, send),
        modifier = Modifier.fillMaxWidth(),
    ) { (fieldM, plusM, micM, sendM), cons ->
        val w = cons.maxWidth
        val btn = 40.dp.roundToPx()
        val f = fieldM.first().measure(androidx.compose.ui.unit.Constraints.fixedWidth((w - 29.dp.toPx()).toInt().coerceAtLeast(0)))
        val bc = androidx.compose.ui.unit.Constraints.fixed(btn, btn)
        val pl = plusM.first().measure(bc); val mi = micM.first().measure(bc); val se = sendM.first().measure(bc)
        // the two shapes, then the frame between them
        val lineH = maxOf(62.dp.toPx(), f.height + 22.dp.toPx())
        val rowY = 9.75.dp.toPx() + f.height + 11.6.dp.toPx()
        val cardH = rowY + btn + 8.75.dp.toPx()
        val p = t.value
        fun mix(a: Float, b: Float) = a + (b - a) * p
        val h = mix(lineH, cardH)
        val pad = mix(11.dp.toPx(), 8.75.dp.toPx())
        val btnY = mix((lineH - btn) / 2f, rowY)
        val sendX = w - pad - btn
        val micX = sendX - 13.5.dp.toPx() - btn
        layout(w, h.toInt()) {
            f.place(mix(pad + btn + 14.dp.toPx(), 14.5.dp.toPx()).toInt(), mix((lineH - f.height) / 2f, 9.75.dp.toPx()).toInt())
            pl.place(pad.toInt(), btnY.toInt())
            val mv = m.value
            // the mic hides under send (placed after it, so send takes the taps)
            mi.placeWithLayer((sendX + (micX - sendX) * mv).toInt(), btnY.toInt()) { alpha = mv; scaleX = 0.7f + 0.3f * mv; scaleY = scaleX }
            se.place(sendX.toInt(), btnY.toInt())
        }
    }
}

/** Rounded corners whose radius (in dp) is read each time the outline is made: it follows the input's morph. */
private class MorphRound(private val radius: () -> Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
        RoundedCornerShape(radius().dp).createOutline(size, layoutDirection, density)
}

/**
 * The input opening into the card and folding back: one timing for the shape and the field. Measured frame by
 * frame off a 120 Hz recording of the Claude app: it starts about 30ms after the keyboard, covers 84% of the way
 * in the first 50ms and settles over the next 90, about 145ms in all.
 */
private const val MORPH_MS = 145
private const val MORPH_DELAY = 30
private val MORPH_EASE = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.6f, 0.2f, 1f)

/** Claude's 18sp, at the phone's own font size (see the density note in [ComposerHost]). */
private val CLOUD_TEXT = 18.sp

/**
 * cloudly's send button. Idle: an ink circle with the arrow. While the agent works it is a quiet circle with a
 * rounded square to stop; the work itself shows as the frost running round the input.
 */
@Composable
private fun CloudSend(ready: Boolean, stopping: Boolean, readyCol: androidx.compose.ui.graphics.Color?, voice: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = Oc.c
    // an empty field: the white voice mode button, as in the Claude app
    val talk = !ready && voice != null
    val fill by animateColorAsState(
        when { stopping -> c.text.copy(alpha = 0.08f); ready -> readyCol ?: c.text; talk -> c.text; else -> c.border }, tween(Mo.SMALL, easing = Mo.Out), label = "sendBg",
    )
    val arrowInk = if (ready && readyCol != null) androidx.compose.ui.graphics.Color.White else if (ready) c.bg else c.text
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(fill)
            .tap(enabled = ready || talk) { if (talk) voice?.invoke() else onClick() },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.animation.AnimatedContent(
            if (talk) 2 else if (stopping) 1 else 0, label = "sendIcon",
            transitionSpec = {
                val enter = if (targetState == 0) androidx.compose.animation.slideInVertically(tween(Mo.SMALL, easing = Mo.Out)) { it / 2 } + androidx.compose.animation.fadeIn(tween(Mo.TAP, easing = Mo.Out))
                else androidx.compose.animation.scaleIn(tween(Mo.SMALL, easing = Mo.Out), 0.4f) + androidx.compose.animation.fadeIn(tween(Mo.TAP, easing = Mo.Out))
                enter togetherWith (androidx.compose.animation.fadeOut(tween(Mo.TAP, easing = Mo.Out)) + androidx.compose.animation.scaleOut(tween(Mo.TAP, easing = Mo.Out), 0.8f))
            },
        ) { k ->
            when (k) {
                1 -> Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(c.text))
                2 -> Ico(Ic.Waveform, tint = c.bg, size = 20.dp)
                else -> Ico(Ic.ArrowUp, tint = arrowInk, size = 20.dp)
            }
        }
    }
}

/** In the empty input while the agent works: how long it has been at it, so the wait has a shape. */
@Composable
private fun WorkingFor(sessionId: String?) {
    val c = Oc.c
    // from the message it answers, so a chat opened mid-task shows the real time
    val since = remember(sessionId) {
        sessionId?.let { Graph.chats.chat(it).messages.lastOrNull { m -> m.info.isUser }?.info?.time?.created }?.takeIf { it > 0 } ?: System.currentTimeMillis()
    }
    var now by remember { mutableStateOf(since) }
    androidx.compose.runtime.LaunchedEffect(sessionId) { while (true) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) } }
    val sec = ((now - since) / 1000).toInt()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Txt("Working", size = 19.sp, color = c.textDim, maxLines = 1)
        Spacer(Modifier.width(10.dp))
        Txt("%d:%02d".format(sec / 60, sec % 60), size = 15.sp, color = c.textDim.copy(alpha = 0.7f), family = Oc.mono, maxLines = 1, raw = true)
    }
}

private fun Modifier.dashedBorder(color: androidx.compose.ui.graphics.Color, radius: Dp, width: Dp = 1.5.dp): Modifier = drawBehind {
    drawRoundRect(color, cornerRadius = CornerRadius(radius.toPx()), style = Stroke(width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f))))
}


internal fun pickModel(providerId: String, m: io.github.karasichek.cloudly.api.ModelInfo) {
    val prefs = Graph.prefs
    prefs.providerId = providerId; prefs.modelId = m.id
    if (prefs.variant !in m.variantNames) prefs.variant = ""
    io.github.karasichek.cloudly.data.ChatModels.picked()
    val key = "$providerId/${m.id}"
    val recent = prefs.recentModels.split(',').filter { it.isNotBlank() }
    // a model already in the short list keeps its place: picking the second one must not make it the first
    if (key in recent.take(3)) return
    prefs.recentModels = (listOf(key) + recent.filter { it != key }).take(6).joinToString(",")
}

/** The model as a "pill" in the top bar next to the menu. */
@Composable
fun TopModelPill(state: ComposerState) {
    CloudModelPill { state.showModel = true }
}

/** Colors "/name" of known skills and commands; the text length doesn't change. */
class SkillHighlight(private val names: Set<String>, private val color: androidx.compose.ui.graphics.Color) : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        if (names.isEmpty() || '/' !in text) return androidx.compose.ui.text.input.TransformedText(text, androidx.compose.ui.text.input.OffsetMapping.Identity)
        val b = androidx.compose.ui.text.AnnotatedString.Builder(text)
        SLASH_TOKEN.findAll(text.text).forEach { m ->
            if (m.groupValues[2] in names) {
                val s = m.range.first + m.groupValues[1].length
                b.addStyle(androidx.compose.ui.text.SpanStyle(color = color, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), s, m.range.last + 1)
            }
        }
        return androidx.compose.ui.text.input.TransformedText(b.toAnnotatedString(), androidx.compose.ui.text.input.OffsetMapping.Identity)
    }
}

/** "/name" at the start of the text or after a space. */
val SLASH_TOKEN = Regex("""(^|\s)/([\w.:-]+)""")

/** The sub-agents row's value: off, automatic, or how many of your helpers are on. */
internal fun teamLabel(): String = when (Graph.prefs.teamMode) {
    "manual" -> io.github.karasichek.cloudly.data.Team.members.count { it.on }.let { if (it == 1) "1 helper" else "$it helpers" }
    "auto" -> "Automatic"
    else -> "Off"
}

/**
 * The mic: a tap starts dictation as before; with "Hold the mic" on (Settings → Layout) holding it records
 * and letting go puts the words into the field.
 */
@Composable
private fun HoldMic(start: () -> Unit, finish: () -> Unit, size: Dp, bg: androidx.compose.ui.graphics.Color?, tint: androidx.compose.ui.graphics.Color) {
    val haptic = rememberHaptic()
    val hold = Graph.prefs.micHold
    Box(
        Modifier.minimumInteractiveComponentSize().size(size).clip(CircleShape).then(if (bg != null) Modifier.background(bg) else Modifier)
            .pointerInput(hold) {
                detectTapGestures(
                    onTap = { start() },
                    onLongPress = if (hold) { _ -> haptic(); HoldRelease.arm(finish); start() } else null,
                )
            },
        contentAlignment = Alignment.Center,
    ) { Ico(Ic.Mic, tint = tint, size = 24.dp, contentDescription = io.github.karasichek.cloudly.data.I18n.t(if (hold) "Dictate, or hold to talk" else "Dictate")) }
}
