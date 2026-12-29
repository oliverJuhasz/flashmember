package flashmember.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
            val screen = navigator.current
            // Coming back to a screen shows it as it was, for example with a long list where it was scrolled to.
            val screens = rememberSaveableStateHolder()
            Column {
                if (!state.isSaved) NotSavedNotice()
                // The notice already keeps clear of the status bar.
                val top = if (state.isSaved) WindowInsets(0) else WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                Box(Modifier.weight(1f).consumeWindowInsets(top)) {
                    screens.SaveableStateProvider(screen.id) {
                        when (screen) {
                            Screen.Overview -> OverviewScreen(app, state, navigator)
                            is Screen.Flashy -> FlashyScreen(app, state.flashies[screen.list], shakes, onLeave = navigator::back)
                            is Screen.EditList -> ListEditor(app, state, screen.list, navigator)
                            is Screen.EditKit -> KitEditor(app, state, screen.kit, navigator)
                            Screen.Settings -> SettingsScreen(app, state, onLeave = navigator::back)
                        }
                    }
                }
            }
            DisposableEffect(screen) {
                onDispose { if (screen !in navigator) screens.removeState(screen.id) }
            }
        }
    }
}

/** The phone is probably full. What is on screen still works, so this only warns. */
@Composable
private fun NotSavedNotice() {
    Text(
        "Your phone can’t store changes right now. Is it full?",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.error)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = ScreenEdge, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Opens the list's flashy, or the list itself when there is nothing on it yet. */
fun Navigator.start(app: Flashmember, list: ListId) = jumpTo(
    when (app.start(list)) {
        StartResult.Opened -> Screen.Flashy(list)
        StartResult.NothingOnList -> Screen.EditList(list)
    },
)
