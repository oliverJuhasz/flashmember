package flashmember.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import flashmember.core.Flashmember
import flashmember.core.FlashmemberState
import flashmember.core.ItemState
import flashmember.core.KitId
import flashmember.core.KitState

/** Everything in one kit. Each change counts at once, in every list that uses it. */
@Composable
internal fun KitEditor(app: Flashmember, state: FlashmemberState, id: KitId, navigator: Navigator) = key(id) {
    val kit = state.kit(id)
    if (kit == null) LaunchedEffect(Unit) { navigator.back() } else KitEditor(app, kit, navigator)
}

private enum class KitDialog { Rename, Delete }

@Composable
private fun KitEditor(app: Flashmember, kit: KitState, navigator: Navigator) {
    var dialog by remember { mutableStateOf<KitDialog?>(null) }
    var renaming by remember { mutableStateOf<ItemState?>(null) }
    val lists = kit.usedBy.map { it.name }.spoken()

    ScreenFrame(
        bar = {
            TopBar(kit.name, onBack = navigator::back) {
                IconAction(Icons.Edit, "Rename this kit", onClick = { dialog = KitDialog.Rename })
                if (!kit.isAlways) IconAction(Icons.Bin, "Delete this kit", onClick = { dialog = KitDialog.Delete })
            }
        },
    ) {
        Column {
            EntryColumn(
                entries = kit.items,
                key = { it.id.value },
                onMove = { from, to -> app.moveItem(kit.id, from, to) },
                modifier = Modifier.weight(1f),
                header = {
                    item("used by") {
                        Note(
                            when {
                                kit.isAlways -> "Part of every list, for what you never leave without."
                                kit.usedBy.isEmpty() -> "Not used by any list yet."
                                else -> "Used by $lists"
                            },
                            Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                },
                footer = {
                    if (kit.items.isEmpty()) item("empty") {
                        Note("Nothing here yet. Type the first item below.", Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
                    }
                },
            ) { item, mover ->
                ItemRow(
                    item, "kit", mover,
                    onRename = { renaming = item },
                    onLastThing = { app.setLastThing(item.id, !item.lastThing) },
                    onRemove = { app.removeItem(kit.id, item.id) },
                )
            }
            AddItemField(
                place = "kit",
                suggest = { app.suggestItems(kit.id, it) },
                onAdd = { app.addItem(kit.id, it) },
                focus = remember { FocusRequester() },
            )
            BottomSpace()
        }
    }

    renaming?.let { RenameItemDialog(app, it, onDismiss = { renaming = null }) }
    val close = { dialog = null }
    when (dialog) {
        null -> {}
        KitDialog.Rename -> NameDialog(
            title = "Rename kit",
            name = kit.name,
            confirm = "Rename",
            onName = { app.renameKit(kit.id, it); close() },
            onDismiss = close,
        )
        KitDialog.Delete -> ConfirmDialog(
            title = "Delete “${kit.name}”?",
            text = if (kit.usedBy.isEmpty()) "No list uses it." else "It also disappears from $lists.",
            confirm = "Delete",
            onConfirm = { app.deleteKit(kit.id) },
            onDismiss = close,
        )
    }
}
