package flashmember.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import flashmember.core.AddResult
import flashmember.core.Flashmember
import flashmember.core.ItemState
import flashmember.core.RenameResult
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

// What the list editor and the kit editor have in common.

/** What a row needs so that the person can put it in another place. */
internal class Mover(
    /** Goes on the part of the row to drag by. */
    val handle: Modifier,
    /** The same for a person who can't drag. */
    val actions: List<CustomAccessibilityAction>,
    val isDragging: Boolean,
)

/**
 * The scrolling part of an editor: [entries] that can be dragged into order, between a header and a footer.
 * While a row is dragged only the picture changes. [onMove] is called once, when it is let go.
 */
@Composable
internal fun <T> EntryColumn(
    entries: List<T>,
    key: (T) -> String,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    header: LazyListScope.() -> Unit,
    footer: LazyListScope.() -> Unit,
    row: @Composable (entry: T, mover: Mover) -> Unit,
) {
    val list = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    var shown by remember(entries) { mutableStateOf(entries) }
    val reordering = rememberReorderableLazyListState(list) { from, to ->
        val start = shown.indexOfFirst { key(it) == from.key }
        val end = shown.indexOfFirst { key(it) == to.key }
        if (start >= 0 && end >= 0) shown = shown.toMutableList().apply { add(end, removeAt(start)) }
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }

    // What was just added is at the end, so go there.
    var count by remember { mutableIntStateOf(entries.size) }
    LaunchedEffect(entries.size) {
        if (entries.size > count) list.animateScrollToItem(list.layoutInfo.totalItemsCount)
        count = entries.size
    }

    LazyColumn(
        state = list,
        contentPadding = PaddingValues(start = ScreenEdge, end = ScreenEdge, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        header()
        items(shown, key = key) { entry ->
            // The library holds on to the first function it gets, so that one has to look up the latest order.
            val letGo by rememberUpdatedState {
                val from = entries.indexOfFirst { key(it) == key(entry) }
                val to = shown.indexOfFirst { key(it) == key(entry) }
                if (from != to) onMove(from, to)
            }
            ReorderableItem(reordering, key = key(entry)) { isDragging ->
                val index = entries.indexOfFirst { key(it) == key(entry) }
                val handle = Modifier.draggableHandle(
                    onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                    onDragStopped = { letGo() },
                )
                val actions = buildList {
                    if (index > 0) add(CustomAccessibilityAction("Move up") { onMove(index, index - 1); true })
                    if (index < entries.lastIndex) add(CustomAccessibilityAction("Move down") { onMove(index, index + 1); true })
                }
                row(entry, Mover(handle, actions, isDragging))
            }
        }
        footer()
    }
}

/** The card that every entry in an editor sits on. */
@Composable
internal fun EntryCard(isDragging: Boolean, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = if (isDragging) 6.dp else 0.dp,
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

/** The part of a row to drag by. A screen reader skips it and offers [Mover.actions] instead. */
@Composable
internal fun Handle(mover: Mover, name: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = mover.handle.size(48.dp).clearAndSetSemantics { testTag = "Drag $name" },
    ) {
        Icon(Icons.Drag, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
    }
}

/** An item on a list or in a kit. [place] is "list" or "kit". */
@Composable
internal fun ItemRow(item: ItemState, place: String, mover: Mover, onRename: () -> Unit, onLastThing: () -> Unit, onRemove: () -> Unit) {
    EntryCard(mover.isDragging) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 56.dp)) {
            Handle(mover, item.name)
            Column(
                Modifier.weight(1f)
                    .clickable(onClickLabel = "Rename", onClick = onRename)
                    .semantics { customActions = mover.actions }
                    .padding(vertical = 12.dp),
            ) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge)
                if (item.lastThing) Note("Last thing: always at the end")
            }
            MoreMenu("More for ${item.name}") { close ->
                MenuItem("Rename") { close(); onRename() }
                MenuItem(if (item.lastThing) "Not a last thing any more" else "Make it a last thing") { close(); onLastThing() }
                MenuItem("Remove from this $place") { close(); onRemove() }
            }
        }
    }
}

/** Small, quiet text that explains what is above it. */
@Composable
internal fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
internal fun MoreMenu(label: String, items: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconAction(Icons.More, label, onClick = { open = true })
        DropdownMenu(open, onDismissRequest = { open = false }) { items { open = false } }
    }
}

@Composable
internal fun MenuItem(text: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, style = MaterialTheme.typography.bodyLarge) }, onClick = onClick)
}

/**
 * The field at the bottom of an editor. It keeps the keyboard open, so that several items can be typed in a
 * row, and offers existing items while the person types. [place] is "list" or "kit".
 */
@Composable
internal fun AddItemField(
    place: String,
    suggest: (String) -> List<ItemState>,
    onAdd: (String) -> AddResult,
    focus: FocusRequester,
) {
    var typed by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf<String?>(null) }

    fun add(name: String) {
        answer = when (val result = onAdd(name)) {
            is AddResult.AlreadyThere -> "${result.name} is already ${if (place == "kit") "in" else "on"} this $place"
            else -> null
        }
        typed = ""
        focus.requestFocus()
    }

    Column(Modifier.fillMaxWidth()) {
        val suggestions = suggest(typed).take(8)
        if (suggestions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = ScreenEdge),
            ) {
                suggestions.forEach { item ->
                    SuggestionChip(
                        onClick = { add(item.name) },
                        label = { Text(item.name, style = MaterialTheme.typography.bodyLarge) },
                        shape = MaterialTheme.shapes.small,
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }
        }
        answer?.let { Note(it, Modifier.padding(horizontal = ScreenEdge, vertical = 6.dp)) }
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it; answer = null },
            placeholder = { Text("Add an item") },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) add(typed) else defaultKeyboardAction(ImeAction.Done) }),
            trailingIcon = { if (typed.isNotBlank()) IconAction(Icons.Plus, "Add", onClick = { add(typed) }) },
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = ScreenEdge)
                .focusRequester(focus)
                .testTag("Add an item"),
        )
    }
}

/** Asks for the name of something new, or for another name. */
@Composable
internal fun NameDialog(
    title: String,
    confirm: String,
    onName: (String) -> Unit,
    onDismiss: () -> Unit,
    name: String = "",
    note: String? = null,
    example: String? = null,
) {
    var typed by remember { mutableStateOf(TextFieldValue(name, TextRange(0, name.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val done = { if (typed.text.isNotBlank()) onName(typed.text) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (note != null) Note(note)
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text("Name") },
                    placeholder = example?.let { { Text(it) } },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { done() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("Name"),
                )
            }
        },
        confirmButton = { TextButton(onClick = done, enabled = typed.text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** Renames an item everywhere, and offers to make it one with another item that already has the name. */
@Composable
internal fun RenameItemDialog(app: Flashmember, item: ItemState, onDismiss: () -> Unit) {
    var taken by remember { mutableStateOf<ItemState?>(null) }
    val other = taken
    if (other == null) {
        NameDialog(
            title = "Rename item",
            name = item.name,
            note = "It changes in every list and kit that has it.",
            confirm = "Rename",
            onName = { name ->
                when (val result = app.renameItem(item.id, name)) {
                    is RenameResult.NameTaken -> taken = result.existing
                    else -> onDismiss()
                }
            },
            onDismiss = onDismiss,
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("There already is “${other.name}”") },
            text = { Text("Do you want to make them one item? Every list and kit that has “${item.name}” gets “${other.name}” instead.") },
            confirmButton = {
                TextButton(onClick = { app.mergeItems(item.id, into = other.id); onDismiss() }) { Text("Make them one") }
            },
            dismissButton = { TextButton(onDismiss) { Text("Keep both") } },
        )
    }
}

/** "Walk", "Walk and Ride" or "Walk, Ride and Trip". */
internal fun List<String>.spoken(): String =
    if (size < 2) joinToString() else dropLast(1).joinToString() + " and " + last()

/** What is in a kit, at a glance. */
internal fun List<ItemState>.preview(): String = if (isEmpty()) "Nothing in it yet" else joinToString { it.name }

@Composable
internal fun NewKitDialog(onName: (String) -> Unit, onDismiss: () -> Unit) = NameDialog(
    title = "New kit",
    note = "Items that belong together, to use in your lists.",
    example = "Rainy day",
    confirm = "Make kit",
    onName = onName,
    onDismiss = onDismiss,
)

/** Something the person can do here, but not the main thing. */
@Composable
internal fun QuietButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    TextButton(onClick, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 10.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Keeps what is docked at the bottom off the edge of the screen. */
@Composable
internal fun BottomSpace() = Spacer(Modifier.height(12.dp))
