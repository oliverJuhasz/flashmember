package flashmember.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import flashmember.core.Flashmember
import flashmember.core.FlashmemberState
import flashmember.core.ListId

@Composable
internal fun ListEditor(app: Flashmember, state: FlashmemberState, id: ListId, navigator: Navigator) {
    Text(state.list(id)?.name.orEmpty())
}
