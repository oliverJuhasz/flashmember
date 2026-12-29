package flashmember.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import flashmember.core.Flashmember
import flashmember.core.FlashmemberState

@Composable
internal fun SettingsScreen(app: Flashmember, state: FlashmemberState, onLeave: () -> Unit) {
    Text("${state.killTimeHours}")
}
