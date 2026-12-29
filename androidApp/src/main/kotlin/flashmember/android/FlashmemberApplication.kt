package flashmember.android

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Configuration
import flashmember.core.FileStorage
import flashmember.core.Flashmember
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Being a [Configuration.Provider] lets WorkManager wait until it is needed, instead of slowing every start. */
class FlashmemberApplication : Application(), Configuration.Provider {
    /** The one core that the screens and the widgets share. Its actions belong on the main thread. */
    val core: Flashmember by lazy { Flashmember(FileStorage(filesDir.path)) }

    private val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        background.launch {
            // Reading the files here saves the main thread some of the wait.
            val state = core.state
            // The first frame comes first. After it, bring the widgets up to date and keep them so.
            delay(2.seconds)
            launch {
                state.map { now -> now.lists.map { Triple(it.id, it.name, it.itemsLeft) } }
                    .distinctUntilChanged()
                    .collect { ListWidget().updateAll(this@FlashmemberApplication) }
            }
            launch {
                state.map { now -> now.lists.filter { it.itemsLeft != null }.map { it.id } }
                    .distinctUntilChanged()
                    .collect { planExpiry(this@FlashmemberApplication) }
            }
        }
    }

    /** Using a flashy moves its expiry. Planning again when the person leaves is enough to keep up with that. */
    fun onLeftByPerson() {
        background.launch { planExpiry(this@FlashmemberApplication) }
    }
}

val Context.core: Flashmember get() = (applicationContext as FlashmemberApplication).core
