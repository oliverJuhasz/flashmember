package flashmember.android

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.ColorRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import flashmember.core.ListId

/** Starts the flashy of one list with one tap, and shows how many items it has left. */
class ListWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(Narrow, Wide, Tall))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val state = context.core.state
        provideContent {
            val now by state.collectAsState()
            val chosen = currentState(ChosenList)
            val list = now.lists.find { it.id.value == chosen }
            val left = list?.itemsLeft
            when {
                list == null -> Face(
                    title = context.getString(if (chosen == null) R.string.widget_no_list else R.string.widget_list_deleted),
                    detail = context.getString(R.string.widget_choose_list),
                    active = false,
                    onTap = ChooseListActivity.intent(context, widgetId),
                )
                left == null -> Face(list.name, detail = null, active = false, MainActivity.startIntent(context, list.id))
                else -> Face(
                    title = list.name,
                    detail = if (left == 0) context.getString(R.string.widget_started) else context.getString(R.string.widget_items_left, left),
                    active = true,
                    onTap = MainActivity.startIntent(context, list.id),
                )
            }
        }
    }

    companion object {
        private val ChosenList = stringPreferencesKey("list")

        private val Narrow = DpSize(100.dp, 40.dp)
        private val Wide = DpSize(180.dp, 40.dp)
        private val Tall = DpSize(100.dp, 100.dp)

        suspend fun choose(context: Context, appWidgetId: Int, list: ListId) {
            val id = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(context, id) { it[ChosenList] = list.value }
            ListWidget().update(context, id)
        }
    }

    /** Quiet while there is nothing to do, and in the loud colour while a flashy is waiting. */
    @Composable
    private fun Face(title: String, detail: String?, active: Boolean, onTap: Intent) {
        val size = LocalSize.current
        val background = if (active) R.drawable.widget_background_active else R.drawable.widget_background
        val text = if (active) fixedColor(R.color.ink) else QuietText
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = GlanceModifier.fillMaxSize()
                .appWidgetBackground()
                .background(ImageProvider(background))
                .clickable(actionStartActivity(onTap))
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            when {
                size.height >= Tall.height -> Column {
                    Bolt(active)
                    Spacer(GlanceModifier.height(8.dp))
                    Words(title, detail, text, titleLines = 2)
                }
                size.width >= Wide.width -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Bolt(active)
                    Spacer(GlanceModifier.width(12.dp))
                    Words(title, detail, text, titleLines = if (detail == null) 2 else 1)
                }
                else -> Words(title, detail, text, titleLines = if (detail == null) 2 else 1)
            }
        }
    }

    @Composable
    private fun Words(title: String, detail: String?, color: ColorProvider, titleLines: Int) {
        Column {
            Text(title, style = TextStyle(color, 16.sp, FontWeight.Bold), maxLines = titleLines)
            if (detail != null) {
                Text(detail, style = TextStyle(color, 14.sp, FontWeight.Medium), maxLines = 1)
            }
        }
    }

    @Composable
    private fun Bolt(active: Boolean) {
        val circle = if (active) R.drawable.widget_circle_active else R.drawable.widget_circle
        val bolt = if (active) R.color.flash else R.color.ink
        Box(GlanceModifier.size(36.dp).background(ImageProvider(circle)), contentAlignment = Alignment.Center) {
            Image(
                ImageProvider(R.drawable.ic_bolt),
                contentDescription = null,
                colorFilter = ColorFilter.tint(fixedColor(bolt)),
                modifier = GlanceModifier.size(20.dp),
            )
        }
    }
}

/**
 * Before Android 12, a widget keeps the text colour of its last update when the phone turns dark, while its
 * background follows at once. The widget stays light there (see values-night-v31), so that it stays readable.
 */
private val QuietText = ColorProvider(
    day = Color(0xFF12161C),
    night = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Color(0xFFF1F4F7) else Color(0xFF12161C),
)

/** A colour that is the same in light and dark. */
@Composable
private fun fixedColor(@ColorRes color: Int) = ColorProvider(Color(LocalContext.current.getColor(color)))

class ListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ListWidget()
}
