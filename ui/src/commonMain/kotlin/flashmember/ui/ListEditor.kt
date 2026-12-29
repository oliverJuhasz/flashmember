package flashmember.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import flashmember.core.DuplicateItem
import flashmember.core.EntryState
import flashmember.core.Flashmember
import flashmember.core.FlashmemberState
import flashmember.core.ItemState
import flashmember.core.KitState
import flashmember.core.ListId
import flashmember.core.ListState
import flashmember.core.StartResult

/** Everything on one list. Each change counts at once, so there is nothing to save. */
@Composable
internal fun ListEditor(app: Flashmember, state: FlashmemberState, id: ListId, navigator: Navigator) = key(id) {
    val list = state.list(id)
    if (list == null) LaunchedEffect(Unit) { navigator.back() } else ListEditor(app, state, list, navigator)
}

private enum class ListDialog { Rename, Delete, AddKit, NewKit }

@Composable
private fun ListEditor(app: Flashmember, state: FlashmemberState, list: ListState, navigator: Navigator) {
    var dialog by remember { mutableStateOf<ListDialog?>(null) }
    var renaming by remember { mutableStateOf<ItemState?>(null) }
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val addField = remember { FocusRequester() }
    val always = state.kits.first { it.isAlways }

    ScreenFrame(
        bar = {
            TopBar(list.name, onBack = navigator::back) {
                IconAction(Icons.Edit, "Rename this list", onClick = { dialog = ListDialog.Rename })
                IconAction(Icons.Bin, "Delete this list", onClick = { dialog = ListDialog.Delete })
            }
        },
    ) {
        Column {
            EntryColumn(
                entries = list.entries,
                key = EntryState::key,
                onMove = { from, to -> app.moveEntry(list.id, from, to) },
                modifier = Modifier.weight(1f),
                header = {
                    if (list.duplicates.isNotEmpty()) item("duplicates") { DuplicateNotice(list.duplicates) }
                    item("always") { AlwaysRow(always, onOpen = { navigator.goTo(Screen.EditKit(always.id)) }) }
                },
                footer = {
                    if (list.entries.isEmpty()) item("empty") {
                        Note("Nothing here yet. Type the first item below, or add a kit.", Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
                    }
                    item("add kit") { QuietButton("Add a kit", Icons.Plus, onClick = { dialog = ListDialog.AddKit }) }
                },
            ) { entry, mover ->
                when (entry) {
                    is EntryState.Item -> ItemRow(
                        entry.item, "list", mover,
                        onRename = { renaming = entry.item },
                        onLastThing = { app.setLastThing(entry.item.id, !entry.item.lastThing) },
                        onRemove = { app.removeItem(list.id, entry.item.id) },
                    )
                    is EntryState.Kit -> KitRow(
                        entry, mover,
                        onOptional = { app.setKitOptional(list.id, entry.id, it) },
                        onOpen = { navigator.goTo(Screen.EditKit(entry.id)) },
                        onRemove = { app.removeKit(list.id, entry.id) },
                    )
                }
            }
            AddItemField(
                place = "list",
                suggest = { app.suggestItems(list.id, it) },
                onAdd = { app.addItem(list.id, it) },
                focus = addField,
            )
            // While the keyboard is up, the room goes to the list.
            if (!typing) MainButton(
                "Start",
                icon = Icons.Bolt,
                onClick = {
                    when (app.start(list.id)) {
                        StartResult.Opened -> navigator.jumpTo(Screen.Flashy(list.id))
                        StartResult.NothingOnList -> addField.requestFocus()
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(start = ScreenEdge, end = ScreenEdge, top = 12.dp),
            )
            BottomSpace()
        }
    }

    renaming?.let { RenameItemDialog(app, it, onDismiss = { renaming = null }) }
    val close = { dialog = null }
    when (dialog) {
        null -> {}
        ListDialog.Rename -> NameDialog(
            title = "Rename list",
            name = list.name,
            confirm = "Rename",
            onName = { app.renameList(list.id, it); close() },
            onDismiss = close,
        )
        ListDialog.Delete -> ConfirmDialog(
            title = "Delete “${list.name}”?",
            text = if (list.itemsLeft == null) "Your kits stay." else "The flashy you started from it goes away too. Your kits stay.",
            confirm = "Delete",
            onConfirm = { app.deleteList(list.id) },
            onDismiss = close,
        )
        ListDialog.AddKit -> AddKitDialog(
            kits = state.kits.filter { kit -> !kit.isAlways && list.entries.none { it is EntryState.Kit && it.id == kit.id } },
            onPick = { app.addKit(list.id, it.id); close() },
            onNew = { dialog = ListDialog.NewKit },
            onDismiss = close,
        )
        ListDialog.NewKit -> NewKitDialog(
            onName = { name ->
                close()
                app.createKit(name)?.let { kit ->
                    app.addKit(list.id, kit)
                    navigator.goTo(Screen.EditKit(kit))
                }
            },
            onDismiss = close,
        )
    }
}

private val EntryState.key: String
    get() = when (this) {
        is EntryState.Item -> "item ${item.id.value}"
        is EntryState.Kit -> "kit ${id.value}"
    }

/** Says which items reach the list more than once. It is only a hint, because a flashy shows each item once. */
@Composable
private fun DuplicateNotice(duplicates: List<DuplicateItem>) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            duplicates.forEach { Text(it.sentence(), style = MaterialTheme.typography.bodyLarge) }
            Note("That’s fine: a flashy shows each item once.", Modifier.padding(top = 4.dp))
        }
    }
}

/** "Charger is in Work and Photos", or "Charger is on the list itself and in Work". */
private fun DuplicateItem.sentence(): String {
    val kits = sources.filterIsInstance<DuplicateItem.Source.Kit>().map { it.name }.spoken()
    val onList = DuplicateItem.Source.OwnItems in sources
    return if (onList) "${item.name} is on the list itself and in $kits" else "${item.name} is in $kits"
}

@Composable
private fun AlwaysRow(always: KitState, onOpen: () -> Unit) {
    EntryCard(isDragging = false) {
        Column(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = "Open kit", onClick = onOpen)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(always.name, style = MaterialTheme.typography.titleMedium)
            Note(always.items.preview())
            Note("Part of every list, at the top")
        }
    }
}

@Composable
private fun KitRow(kit: EntryState.Kit, mover: Mover, onOptional: (Boolean) -> Unit, onOpen: () -> Unit, onRemove: () -> Unit) {
    EntryCard(mover.isDragging) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Handle(mover, kit.name)
                Column(
                    Modifier.weight(1f)
                        .clickable(onClickLabel = "Open kit", onClick = onOpen)
                        .semantics { customActions = mover.actions }
                        .padding(vertical = 12.dp),
                ) {
                    Text(kit.name, style = MaterialTheme.typography.titleMedium)
                    Note(kit.items.preview())
                }
                MoreMenu("More for ${kit.name}") { close ->
                    MenuItem("Open kit") { close(); onOpen() }
                    MenuItem("Remove from this list") { close(); onRemove() }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .toggleable(kit.optional, role = Role.Switch, onValueChange = onOptional)
                    .heightIn(min = 56.dp)
                    .padding(start = 48.dp, end = 12.dp, bottom = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Optional", style = MaterialTheme.typography.bodyLarge)
                    Note(if (kit.optional) "You pick it on the day" else "Joins every flashy from this list")
                }
                Switch(kit.optional, onCheckedChange = null)
            }
        }
    }
}

/** The kits that aren't on the list yet, and a way to make a new one. */
@Composable
private fun AddKitDialog(kits: List<KitState>, onPick: (KitState) -> Unit, onNew: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a kit") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (kits.isEmpty()) Note("Every kit you have is on this list already.")
                kits.forEach { kit ->
                    Column(
                        Modifier.fillMaxWidth().clickable { onPick(kit) }.heightIn(min = 56.dp).padding(vertical = 8.dp),
                    ) {
                        Text(kit.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Note(kit.items.preview())
                    }
                }
            }
        },
        confirmButton = { TextButton(onNew) { Text("New kit") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
