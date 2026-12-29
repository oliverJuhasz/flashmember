package flashmember.smoketest

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout

/** Stands in for a phone's home screen: it adds one Flashmember widget, asks which list it is for, and shows it. */
class HomeScreen : Activity() {
    private val host by lazy { AppWidgetHost(applicationContext, 1) }
    private val widgetId by lazy { host.allocateAppWidgetId() }
    private var hasAsked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widget = ComponentName(App, "flashmember.android.ListWidgetReceiver")
        check(AppWidgetManager.getInstance(this).bindAppWidgetIdIfAllowed(widgetId, widget)) { "Not allowed to add widgets" }
    }

    /** Android only lets an app that is on screen open the chooser, and wants to hear that it is meant to. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || hasAsked) return
        hasAsked = true
        val options = ActivityOptions.makeBasic()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        }
        host.startAppWidgetConfigureActivityForResult(this, widgetId, 0, 0, options.toBundle())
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
