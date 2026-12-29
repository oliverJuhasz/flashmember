package flashmember.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import flashmember.core.Flashmember
import flashmember.core.FlashmemberState
import flashmember.core.KitState
import flashmember.core.ListState

private enum class NewDialog { List, Kit }

/** The first screen: the lists to start from, and the kits they are made of. */
@Composable
internal fun OverviewScreen(app: Flashmember, state: FlashmemberState, navigator: Navigator) {
    var dialog by remember { mutableStateOf<NewDialog?>(null) }

    ScreenFrame(
        bar = {
            TopBar("Flashmember") {
                IconAction(Icons.Settings, "Settings", onClick = { navigator.goTo(Screen.Settings) })
            }
        },
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = ScreenEdge, end = ScreenEdge, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.lists.isEmpty()) item {
                Note("Make a list for something you do often, like going swimming.", Modifier.padding(horizontal = 4.dp))
            }
            items(state.lists, key = { it.id.value }) { list ->
                ListCard(
                    list,
                    onStart = { navigator.start(app, list.id) },
                    onEdit = { navigator.goTo(Screen.EditList(list.id)) },
                )
            }
            item { QuietButton("New list", Icons.Plus, onClick = { dialog = NewDialog.List }) }

            item {
                Column(Modifier.padding(start = 4.dp, top = 24.dp)) {
                    Text("Kits", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Note("Items that belong together, to use in your lists")
                }
            }
            items(state.kits, key = { it.id.value }) { kit ->
                KitCard(kit, onOpen = { navigator.goTo(Screen.EditKit(kit.id)) })
            }
            item { QuietButton("New kit", Icons.Plus, onClick = { dialog = NewDialog.Kit }) }
        }
    }

    val close = { dialog = null }
    when (dialog) {
        null -> {}
        NewDialog.List -> NameDialog(
            title = "New list",
            example = "Swimming",
            confirm = "Make list",
            onName = { name -> close(); app.createList(name)?.let { navigator.goTo(Screen.EditList(it)) } },
            onDismiss = close,
        )
        NewDialog.Kit -> NewKitDialog(
            onName = { name -> close(); app.createKit(name)?.let { navigator.goTo(Screen.EditKit(it)) } },
            onDismiss = close,
        )
    }
}

/** Nearly the whole card starts the list. Editing it has its own corner, so that a hurried tap never lands there. */
@Composable
private fun ListCard(list: ListState, onStart: () -> Unit, onEdit: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // With a long name or big text, the count goes below the name.
            FlowRow(
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                modifier = Modifier.weight(1f)
                    .clickable(onClickLabel = if (list.itemsLeft == null) "Start" else "Open", onClick = onStart)
                    .heightIn(min = 88.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Text(list.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(end = 12.dp))
                list.itemsLeft?.let { ItemsLeft(it) }
            }
            VerticalDivider(Modifier.height(56.dp), color = MaterialTheme.colorScheme.outlineVariant)
            IconAction(Icons.Edit, "Edit ${list.name}", onEdit, Modifier.size(64.dp, 88.dp))
        }
    }
}

@Composable
private fun ItemsLeft(count: Int) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        // With only optional kits to pick from, a flashy can be active without any items yet.
        Text(
            if (count == 0) "Started" else "$count left",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun KitCard(kit: KitState, onOpen: () -> Unit) {
    EntryCard(isDragging = false) {
        Column(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = "Open kit", onClick = onOpen)
                .heightIn(min = 56.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(kit.name, style = MaterialTheme.typography.titleMedium)
            Note(kit.items.preview())
            if (kit.isAlways) Note("Part of every list")
        }
    }
}
