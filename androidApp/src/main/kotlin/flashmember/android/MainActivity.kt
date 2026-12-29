package flashmember.android

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.flowWithLifecycle
import flashmember.core.ListId
import flashmember.ui.FlashmemberApp
import flashmember.ui.Navigator
import flashmember.ui.Screen
import flashmember.ui.rememberNavigator
import flashmember.ui.start

class MainActivity : ComponentActivity() {
    /** Null until the first frame is made. */
    private var navigator: Navigator? = null

    /** The list of the widget that was tapped, until its flashy is on screen. */
    private var tapped: ListId? = null

    private val shakes by lazy { shakes(this).flowWithLifecycle(lifecycle, Lifecycle.State.RESUMED) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // After a rotation, or on the way back from the recent apps, the intent is that of an old tap.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) tapped = intent.listToStart
        setContent {
            val navigator = rememberNavigator()
            if (this.navigator !== navigator) {
                this.navigator = navigator
                showTapped(navigator)
                reopenOnScreen()
            }
            BackHandler(enabled = navigator.canGoBack, onBack = navigator::back)
            FlashmemberApp(core, navigator, shakes)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        tapped = intent.listToStart
        navigator?.let(::showTapped)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The icons in the system bars have to follow dark mode.
        enableEdgeToEdge()
    }

    override fun onStart() {
        super.onStart()
        core.refresh()
        reopenOnScreen()
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        core.leave()
        (application as FlashmemberApplication).onLeftByPerson()
    }

    private fun showTapped(navigator: Navigator) {
        val list = tapped ?: return
        tapped = null
        if (core.state.value.list(list) != null) navigator.start(core, list) else navigator.jumpTo(Screen.Overview)
    }

    /** Coming back to a flashy counts as using it. */
    private fun reopenOnScreen() {
        (navigator?.current as? Screen.Flashy)?.let { core.reopen(it.list) }
    }

    companion object {
        /** Goes straight to the flashy of [list]. The address keeps the intents of different lists apart. */
        fun startIntent(context: Context, list: ListId): Intent =
            Intent(context, MainActivity::class.java)
                .setData("flashmember://start/${list.value}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        private val Intent.listToStart: ListId?
            get() = data?.takeIf { it.scheme == "flashmember" && it.host == "start" }?.lastPathSegment?.let(::ListId)
    }
}
