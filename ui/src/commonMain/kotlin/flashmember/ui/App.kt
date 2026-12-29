package flashmember.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import flashmember.core.Flashmember
import flashmember.core.ListId
import flashmember.core.StartResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * The whole app. [shakes] is only listened to while a flashy is on screen, so a phone can leave its
 * motion sensor off the rest of the time.
 */
@Composable
fun FlashmemberApp(
    app: Flashmember,
    navigator: Navigator = rememberNavigator(),
    shakes: Flow<Unit> = emptyFlow(),
    dark: Boolean = isSystemInDarkTheme(),
) {
    val state by app.state.collectAsState()
    FlashmemberTheme(dark) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            when (val screen = navigator.current) {
                Screen.Overview -> OverviewScreen(app, state, navigator)
                is Screen.Flashy -> key(screen.list) {
                    FlashyScreen(app, state.flashies[screen.list], shakes, onLeave = navigator::back)
                }
                is Screen.EditList -> ListEditor(app, state, screen.list, navigator)
                is Screen.EditKit -> KitEditor(app, state, screen.kit, navigator)
                Screen.Settings -> SettingsScreen(app, state, onLeave = navigator::back)
            }
        }
    }
}

/** Opens the list's flashy, or the list itself when there is nothing on it yet. */
fun Navigator.start(app: Flashmember, list: ListId) = jumpTo(
    when (app.start(list)) {
        StartResult.Opened -> Screen.Flashy(list)
        StartResult.NothingOnList -> Screen.EditList(list)
    },
)
