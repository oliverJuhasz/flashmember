package flashmember.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import flashmember.core.AddResult
import flashmember.core.Ending
import flashmember.core.Flashmember
import flashmember.core.FlashyItemState
import flashmember.core.FlashyState
import flashmember.core.OptionalKitState
import flashmember.core.UndoResult
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Points out [item], in words if there is something to say. Two notices about the same item are still two. */
private class Notice(val item: String, val text: String? = null)

/** [flashy] is null once it is gone. */
@Composable
internal fun FlashyScreen(app: Flashmember, flashy: FlashyState?, shakes: Flow<Unit>, onLeave: () -> Unit) {
    val leave by rememberUpdatedState(onLeave)
    LaunchedEffect(flashy == null) { if (flashy == null) leave() }
    DisposableEffect(app) { onDispose { app.leave() } }

    // A flashy that is gone stays in view for the moment it takes to leave, instead of an empty screen.
    var lastSeen by remember { mutableStateOf(flashy) }
    if (flashy != null) lastSeen = flashy
    val shown = flashy ?: lastSeen ?: return
    val list = shown.listId

    var notice by remember { mutableStateOf<Notice?>(null) }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(4.seconds)
            notice = null
        }
    }

    fun undo() {
        val result = app.undo(list)
        if (result is UndoResult.BroughtBack) notice = Notice(result.name, "${result.name} is back")
    }
    LaunchedEffect(app, shakes, list) { shakes.collect { undo() } }

    val ending = shown.ending
    LaunchedEffect(ending) {
        while (ending != null) {
            delay((ending.until - Clock.System.now()).coerceIn(50.milliseconds, Flashmember.UndoTimeAfterEnding))
            app.refresh()
        }
    }

    Crossfade(ending?.reason, animationSpec = tween(180)) { reason ->
        when (reason) {
            null -> ActiveFlashy(app, shown, notice, onNotice = { notice = it }, onUndo = ::undo, onBack = { leave() })
            Ending.Reason.Finished -> EndedFlashy(
                "All done",
                Icons.Check,
                background = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
                onUndo = ::undo,
            )
            Ending.Reason.Discarded -> EndedFlashy(
                "Thrown away",
                Icons.Bin,
                background = MaterialTheme.colorScheme.background,
                content = MaterialTheme.colorScheme.onBackground,
                onUndo = ::undo,
            )
        }
    }
}

@Composable
private fun ActiveFlashy(
    app: Flashmember,
    flashy: FlashyState,
    notice: Notice?,
    onNotice: (Notice) -> Unit,
    onUndo: () -> Unit,
    onBack: () -> Unit,
) {
    val list = flashy.listId
    val (lastThings, others) = flashy.items.partition { it.lastThing }
    val listState = rememberLazyListState()

    // An item that came back or was added may be above or below what is in view.
    LaunchedEffect(notice) {
        val wanted = flashy.items.find { it.name == notice?.item } ?: return@LaunchedEffect
        repeat(2) { withFrameNanos { } } // Until the list has made room for it.
        val visible = listState.layoutInfo.visibleItemsInfo.any { it.key == wanted.key }
        // The optional kits and the heading of the last things take up a place in the list too.
        val position = 1 + flashy.items.indexOf(wanted) + if (wanted.lastThing) 1 else 0
        if (!visible) listState.animateScrollToItem(position)
    }

    // On a phone on its side with the keyboard up, there is only room for what is being typed.
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        ScreenFrame(
            bar = {
                if (maxHeight >= RoomForBar) {
                    TopBar(flashy.name, onBack = onBack) {
                        IconAction(Icons.Bin, "Throw away", onClick = { app.discard(list) })
                    }
                }
            },
        ) {
            Column {
                if (this@BoxWithConstraints.maxHeight >= RoomForCount) ItemsLeft(flashy)
                Box(Modifier.weight(1f)) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = ScreenEdge, end = ScreenEdge, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "optional kits") {
                            OptionalKits(flashy.optionalKits, Modifier.animateItem()) { kit ->
                                if (kit.picked) app.unpickKit(list, kit.id) else app.pickKit(list, kit.id)
                            }
                        }
                        items(others, key = { it.key }) { item ->
                            ItemRow(item, onClear = { app.clear(list, item.id) }, onKeep = { app.keepForNextTime(list, item.id) })
                        }
                        if (lastThings.isNotEmpty()) {
                            item(key = "last things") { SmallHeading("Last things", Modifier.animateItem().padding(top = 12.dp)) }
                        }
                        items(lastThings, key = { it.key }) { item ->
                            ItemRow(item, onClear = { app.clear(list, item.id) }, onKeep = { app.keepForNextTime(list, item.id) })
                        }
                    }
                    NoticeBar(notice, Modifier.align(Alignment.BottomCenter))
                }
                BottomBar(
                    canUndo = flashy.canUndo,
                    onUndo = onUndo,
                    onAdd = { name ->
                        when (val result = app.addOneOffItem(list, name)) {
                            is AddResult.Added -> onNotice(Notice(result.name))
                            is AddResult.AlreadyThere -> onNotice(Notice(result.name, "${result.name} is already here"))
                            is AddResult.BroughtBack -> onNotice(Notice(result.name, "${result.name} is back"))
                            AddResult.NoName -> {}
                        }
                    },
                )
            }
        }
    }
}

private val RoomForBar = 240.dp
private val RoomForCount = 360.dp

private val FlashyItemState.key get() = "item:${id.value}"

@Composable
private fun ItemsLeft(flashy: FlashyState) {
    val nothingYet = flashy.items.isEmpty() && flashy.clearedCount == 0
    Column(Modifier.fillMaxWidth().padding(horizontal = ScreenEdge).padding(bottom = 12.dp)) {
        Text(
            if (nothingYet) "Pick what applies today" else "${flashy.items.size} left",
            style = if (nothingYet) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (!nothingYet) {
            Text(
                if (flashy.clearedCount == 0) "Swipe an item away once you have it" else "${flashy.clearedCount} cleared",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SmallHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionalKits(kits: List<OptionalKitState>, modifier: Modifier, onToggle: (OptionalKitState) -> Unit) {
    if (kits.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        kits.forEach { kit ->
            val colors = MaterialTheme.colorScheme
            Surface(
                checked = kit.picked,
                onCheckedChange = { onToggle(kit) },
                shape = MaterialTheme.shapes.medium,
                color = if (kit.picked) colors.primary else Color.Transparent,
                contentColor = if (kit.picked) colors.onPrimary else colors.onSurface,
                border = BorderStroke(1.5.dp, if (kit.picked) colors.primary else colors.outline),
                modifier = Modifier.semantics { role = Role.Checkbox },
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.heightIn(min = 48.dp).padding(start = 12.dp, end = 16.dp),
                ) {
                    Icon(if (kit.picked) Icons.Check else Icons.Plus, contentDescription = null, Modifier.size(20.dp))
                    Text(kit.name, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun LazyItemScope.ItemRow(item: FlashyItemState, onClear: () -> Unit, onKeep: () -> Unit) {
    SwipeToClear(onClear, Modifier.animateItem()) {
        Text(item.name, style = MaterialTheme.typography.titleLarge)
        if (item.oneOff) {
            TextButton(
                onClick = onKeep,
                enabled = !item.kept,
                contentPadding = PaddingValues(),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(if (item.kept) Icons.Check else Icons.Plus, contentDescription = null, Modifier.padding(end = 6.dp).size(20.dp))
                Text(if (item.kept) "Kept for next time" else "Keep for next time", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** A row that clears its item when it is swiped far enough, or flicked, to either side. */
@Composable
private fun SwipeToClear(onClear: () -> Unit, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val clear by rememberUpdatedState(onClear)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val flick = with(LocalDensity.current) { FlickSpeed.toPx() }

    // Not saveable on purpose: an item that comes back must be in its place again.
    var offset by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(0) }
    var settling by remember { mutableStateOf<Job?>(null) }
    var swipedAway by remember { mutableStateOf(false) }

    fun settle(speed: Float) {
        val farEnough = abs(offset) > width * 0.35f || (abs(speed) > flick && speed * offset > 0)
        if (farEnough) {
            swipedAway = true
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
        settling = scope.launch {
            if (!farEnough) {
                animate(offset, 0f, speed, spring()) { value, _ -> offset = value }
                return@launch
            }
            try {
                animate(offset, if (offset > 0) width.toFloat() else -width.toFloat(), animationSpec = tween(120)) { value, _ -> offset = value }
            } finally {
                // Also when the row scrolls out of view first: the person did swipe it.
                clear()
            }
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .onSizeChanged { width = it.width }
            .clip(MaterialTheme.shapes.medium)
            .background(if (offset != 0f) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .draggable(
                state = rememberDraggableState { offset += it },
                orientation = Orientation.Horizontal,
                enabled = !swipedAway,
                onDragStarted = { settling?.cancel() },
                onDragStopped = { settle(it) },
            )
            .semantics(mergeDescendants = true) {
                customActions = listOf(CustomAccessibilityAction("Clear") { clear(); true })
            },
    ) {
        if (offset != 0f) {
            Icon(
                Icons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .align(if (offset > 0) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight)
                    .padding(horizontal = 20.dp)
                    .size(28.dp),
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().absoluteOffset { IntOffset(offset.roundToInt(), 0) },
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.heightIn(min = 68.dp).padding(horizontal = 20.dp, vertical = 12.dp),
                content = content,
            )
        }
    }
}

private val FlickSpeed = 600.dp

/** Tells what just happened, on screen and through a screen reader. */
@Composable
private fun NoticeBar(notice: Notice?, modifier: Modifier) {
    // Keeps the words while the bar fades out.
    var text by remember { mutableStateOf("") }
    if (notice?.text != null) text = notice.text
    Box(modifier.padding(ScreenEdge).semantics { liveRegion = LiveRegionMode.Polite }) {
        AnimatedVisibility(notice?.text != null, enter = fadeIn(), exit = fadeOut()) {
            // Not a Surface, which would block swipes on the item behind it.
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.onBackground, MaterialTheme.shapes.medium)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun BottomBar(canUndo: Boolean, onUndo: () -> Unit, onAdd: (String) -> Unit) {
    var typed by rememberSaveable { mutableStateOf("") }
    fun add() {
        if (typed.isBlank()) return
        onAdd(typed)
        typed = ""
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenEdge, vertical = 12.dp),
    ) {
        TextField(
            value = typed,
            onValueChange = { typed = it },
            placeholder = { Text("Add for today", maxLines = 1) },
            singleLine = true,
            trailingIcon = if (typed.isBlank()) null else { { IconAction(Icons.Plus, "Add", ::add) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (typed.isBlank()) defaultKeyboardAction(ImeAction.Done) else add() }),
            shape = MaterialTheme.shapes.medium,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f),
        )
        UndoButton(onUndo, enabled = canUndo)
    }
}

@Composable
private fun UndoButton(onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Icon(Icons.Undo, contentDescription = null, Modifier.padding(end = 8.dp).size(22.dp))
        Text("Undo", style = MaterialTheme.typography.labelLarge)
    }
}

/** The few seconds in which a flashy that ended can still be brought back. */
@Composable
private fun EndedFlashy(title: String, icon: ImageVector, background: Color, content: Color, onUndo: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().background(background).windowInsetsPadding(WindowInsets.safeDrawing).padding(ScreenEdge),
    ) {
        Spacer(Modifier.weight(1f))
        Icon(icon, contentDescription = null, Modifier.size(112.dp), tint = content)
        Text(
            title,
            style = MaterialTheme.typography.displaySmall,
            color = content,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onUndo,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = content, contentColor = background),
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        ) {
            Icon(Icons.Undo, contentDescription = null, Modifier.padding(end = 10.dp))
            Text("Undo", style = MaterialTheme.typography.titleMedium)
        }
    }
}
