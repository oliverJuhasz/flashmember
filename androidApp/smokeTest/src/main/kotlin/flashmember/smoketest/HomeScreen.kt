package flashmember.smoketest

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout

/** Stands in for a phone's home screen: it adds one Flashmember widget, asks which list it is for, and shows it. */
class HomeScreen : Activity() {
    private val host by lazy { AppWidgetHost(applicationContext, 1) }
    private val widgetId by lazy { host.allocateAppWidgetId() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widget = ComponentName(App, "flashmember.android.ListWidgetReceiver")
        check(AppWidgetManager.getInstance(this).bindAppWidgetIdIfAllowed(widgetId, widget)) { "Not allowed to add widgets" }
        host.startAppWidgetConfigureActivityForResult(this, widgetId, 0, 0, null)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode != RESULT_OK) return
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)
        val density = resources.displayMetrics.density
        val place = FrameLayout.LayoutParams((180 * density).toInt(), (80 * density).toInt()).apply {
            leftMargin = (40 * density).toInt()
            topMargin = (200 * density).toInt()
        }
        findViewById<ViewGroup>(android.R.id.content).addView(host.createView(this, widgetId, info), place)
    }

    override fun onStart() {
        super.onStart()
        host.startListening()
    }

    override fun onStop() {
        super.onStop()
        host.stopListening()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) host.deleteAppWidgetId(widgetId)
    }
}
