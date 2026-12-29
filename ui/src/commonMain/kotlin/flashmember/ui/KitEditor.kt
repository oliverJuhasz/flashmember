package flashmember.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import flashmember.core.Flashmember
import flashmember.core.FlashmemberState
import flashmember.core.KitId

@Composable
internal fun KitEditor(app: Flashmember, state: FlashmemberState, id: KitId, navigator: Navigator) {
    Text(state.kit(id)?.name.orEmpty())
}
