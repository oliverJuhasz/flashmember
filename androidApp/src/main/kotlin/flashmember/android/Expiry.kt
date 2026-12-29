package flashmember.android

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val WorkName = "expiry"

/**
 * Plans a look at the clock for when the next flashy expires, so that its widget stops showing a count
 * without the app being opened. Android remembers it across a restart, and may run it somewhat later.
 */
internal fun planExpiry(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
    val work = WorkManager.getInstance(context)
    val expiry = context.core.state.value.nextExpiry
    if (expiry == null) {
        if (policy == ExistingWorkPolicy.REPLACE) work.cancelUniqueWork(WorkName)
        return
    }
    val wait = (expiry - Clock.System.now()).inWholeMilliseconds.coerceAtLeast(0)
    val request = OneTimeWorkRequestBuilder<ExpiryWorker>().setInitialDelay(wait, TimeUnit.MILLISECONDS).build()
    work.enqueueUniqueWork(WorkName, policy, request)
}

/** Lets the core find out what has expired, and shows it on the widgets. */
class ExpiryWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        withContext(Dispatchers.Main) { applicationContext.core.refresh() }
        // The flashy may already have expired while the core was loading, which changes no state to react to.
        ListWidget().updateAll(applicationContext)
        // Replacing would cancel this very work, so the next one is lined up behind it.
        planExpiry(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}
