package flashmember.android

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import flashmember.core.ListId
import flashmember.core.ListState
import flashmember.ui.FlashmemberTheme
import kotlinx.coroutines.launch

/** Asks which list a widget is for. Android opens it when a widget is added or changed. */
class ChooseListActivity : ComponentActivity() {
    private val appWidgetId
        get() = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Leaving without a choice means that no widget is added.
        answer(Activity.RESULT_CANCELED)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        setContent {
            val state by core.state.collectAsState()
            FlashmemberTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    ChooseList(state.lists, onChoose = ::choose, onOpenApp = ::openApp)
                }
            }
        }
    }

    private fun choose(list: ListId) {
        lifecycleScope.launch {
            ListWidget.choose(applicationContext, appWidgetId, list)
            answer(Activity.RESULT_OK)
            finish()
        }
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun answer(result: Int) = setResult(result, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))

    companion object {
        /** For a widget that has lost its list. The address keeps the intents of different widgets apart. */
        fun intent(context: Context, appWidgetId: Int): Intent =
            Intent(context, ChooseListActivity::class.java)
                .setData("flashmember://widget/$appWidgetId".toUri())
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

@Composable
private fun ChooseList(lists: List<ListState>, onChoose: (ListId) -> Unit, onOpenApp: () -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.safeDrawingPadding(),
    ) {
        item {
            Text(
                stringResource(R.string.choose_list_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(vertical = 12.dp).semantics { heading() },
            )
        }
        items(lists, key = { it.id.value }) { list ->
            Surface(
                onClick = { onChoose(list.id) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    list.name,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.heightIn(min = 72.dp).wrapContentHeight(Alignment.CenterVertically)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        }
        if (lists.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.choose_list_none), style = MaterialTheme.typography.bodyLarge)
                    Button(onOpenApp) { Text(stringResource(R.string.choose_list_open_app)) }
                }
            }
        }
    }
}
