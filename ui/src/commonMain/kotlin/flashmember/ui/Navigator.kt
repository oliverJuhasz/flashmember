package flashmember.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import flashmember.core.KitId
import flashmember.core.ListId

/** Where the person can be in the app. [id] is also what is stored to return there. */
sealed interface Screen {
    val id: String
        get() = when (this) {
            Overview -> "overview"
            is Flashy -> "flashy:${list.value}"
            is EditList -> "list:${list.value}"
            is EditKit -> "kit:${kit.value}"
            Settings -> "settings"
        }

    data object Overview : Screen
    data class Flashy(val list: ListId) : Screen
    data class EditList(val list: ListId) : Screen
    data class EditKit(val kit: KitId) : Screen
    data object Settings : Screen
}

/** The screens the person came through. The overview is always at the bottom. */
@Stable
class Navigator internal constructor(screens: List<Screen>) {
    private val stack = mutableStateListOf<Screen>().apply { addAll(screens) }

    val current: Screen get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    operator fun contains(screen: Screen): Boolean = screen in stack

    fun goTo(screen: Screen) {
        if (screen != current) stack.add(screen)
    }

    fun back() {
        if (canGoBack) stack.removeAt(stack.lastIndex)
    }

    /** Goes straight to [screen], with only the overview behind it. */
    fun jumpTo(screen: Screen) {
        stack.clear()
        stack.add(Screen.Overview)
        if (screen != Screen.Overview) stack.add(screen)
    }

    internal companion object {
        /** Lets the person return to the same screen after Android has closed the app in the background. */
        val Saver = listSaver<Navigator, String>(
            save = { navigator ->
                navigator.stack.map { it.id }
            },
            restore = { saved ->
                Navigator(
                    saved.map {
                        val id = it.substringAfter(':')
                        when (it.substringBefore(':')) {
                            "flashy" -> Screen.Flashy(ListId(id))
                            "list" -> Screen.EditList(ListId(id))
                            "kit" -> Screen.EditKit(KitId(id))
                            "settings" -> Screen.Settings
                            else -> Screen.Overview
                        }
                    },
                )
            },
        )
    }
}

@Composable
fun rememberNavigator(vararg start: Screen): Navigator =
    rememberSaveable(saver = Navigator.Saver) { Navigator(listOf(Screen.Overview) + start) }
