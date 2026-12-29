package flashmember.smoketest

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

internal const val App = "io.github.oliverjuhasz.flashmember.test"
private const val MainActivity = "$App/flashmember.android.MainActivity"
private const val Patience = 30_000L

/**
 * Whether the parts work together on a real Android: starting, storing, the widget. The rules have their own
 * tests in the core. Everything here goes by the example list that a new person finds.
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    private val phone = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Before
    fun a_new_phone() {
        phone.wakeUp()
        shell("wm dismiss-keyguard")
        shell("pm clear $App")
        phone.pressHome()
    }

    @Test
    fun a_flashy_survives_the_app_being_closed_by_android() {
        openApp()
        val list = see("Leaving home")
        screenshot("overview")
        list.click()
        see("Phone")
        screenshot("flashy")
        swipeAway("Wallet")

        closeAppInBackground()
        openApp()
        see("Phone")
        assertFalse("Wallet was cleared", phone.hasObject(By.text("Wallet")))
        screenshot("flashy-after-being-closed")
    }

    @Test
    fun the_widget_starts_the_flashy_and_counts_down() {
        shell("appwidget grantbind --package ${InstrumentationRegistry.getInstrumentation().targetContext.packageName} --user 0")
        goToHomeScreen()
        see("Which list is this for?")
        screenshot("widget-choose-list")
        see("Leaving home").click()
        assertTrue("The chooser closes", phone.wait(Until.gone(By.text("Which list is this for?")), Patience))
        see("Leaving home")
        screenshot("widget")

        // As on an ordinary morning, when Android has long closed the app.
        waitUntilClosed()
        shell("logcat -c")
        see("Leaving home").click()
        see("Phone")
        screenshot("flashy-from-widget")
        report("tap on the widget until the flashy is visible", timeUntilDisplayed())
        swipeAway("Wallet")

        goToHomeScreen()
        see("5 left")
        screenshot("widget-while-active")
    }

    @Test
    fun a_cold_start_is_quick() {
        openApp()
        see("Leaving home")
        report("cold start right after installing", coldStarts())
        // What Android does by itself at night, with the baseline profile that comes with the app.
        shell("cmd package compile -m speed-profile -f $App")
        report("cold start once Android has optimised the app", coldStarts())
    }

    private fun coldStarts(): String {
        val times = List(7) {
            shell("am force-stop $App")
            Thread.sleep(1_000)
            openApp().lines().first { it.startsWith("TotalTime:") }.substringAfter(':').trim().toInt()
        }
        return "median ${times.sorted()[times.size / 2]} ms, from $times"
    }

    private fun openApp() = shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $MainActivity")

    private fun goToHomeScreen() = shell(
        "am start -W -n ${InstrumentationRegistry.getInstrumentation().targetContext.packageName}/flashmember.smoketest.HomeScreen",
    )

    private fun closeAppInBackground() {
        phone.pressHome()
        waitUntilClosed()
    }

    /** What Android does when it needs the memory. It lets the app finish updating its widgets first. */
    private fun waitUntilClosed() {
        repeat(90) {
            shell("am kill $App")
            Thread.sleep(1_000)
            if (shell("pidof $App").isBlank()) return
        }
        throw AssertionError("Android didn't close the app")
    }

    private fun see(text: String): UiObject2 =
        phone.wait(Until.findObject(By.text(text)), Patience) ?: throw AssertionError("\"$text\" is not on screen").also { screenshot("missing") }

    private fun swipeAway(item: String) {
        val y = see(item).visibleCenter.y
        phone.swipe(phone.displayWidth / 4, y, phone.displayWidth * 9 / 10, y, 12)
        assertTrue("$item goes away", phone.wait(Until.gone(By.text(item)), Patience))
    }

    /** Android's own measurement, such as "+812ms". */
    private fun timeUntilDisplayed(): String {
        val displayed = Regex("Displayed $App/\\S+.*?(\\+\\S*ms)")
        repeat(20) {
            displayed.find(shell("logcat -d -s ActivityTaskManager:I"))?.let { return it.groupValues[1] }
            Thread.sleep(500)
        }
        return "not measured"
    }

    private fun shell(command: String): String = phone.executeShellCommand(command)

    private val output: File
        get() = File(
            InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
                ?: InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!.path,
        ).apply { mkdirs() }

    private fun screenshot(name: String) {
        phone.waitForIdle()
        phone.takeScreenshot(File(output, "$name.png"))
    }

    private fun report(what: String, time: String) {
        Log.i("SmokeTest", "$what: $time")
        File(output, "times.txt").appendText("$what: $time\n")
    }
}
