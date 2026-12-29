package flashmember.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import flashmember.core.Flashmember
import flashmember.core.FlashyState
import kotlinx.coroutines.flow.Flow

/** [flashy] is null once it is gone. */
@Composable
internal fun FlashyScreen(app: Flashmember, flashy: FlashyState?, shakes: Flow<Unit>, onLeave: () -> Unit) {
    Column { flashy?.items?.forEach { Text(it.name) } }
}
