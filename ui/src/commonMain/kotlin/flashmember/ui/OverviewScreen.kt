package flashmember.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import flashmember.core.Flashmember
import flashmember.core.FlashmemberState

@Composable
internal fun OverviewScreen(app: Flashmember, state: FlashmemberState, navigator: Navigator) {
    Column { state.lists.forEach { Text(it.name, Modifier.clickable { navigator.start(app, it.id) }) } }
}
