package flashmember.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SettingsTest : EditingTest() {
    @Test
    fun the_kill_time_goes_up_and_down_by_the_hour() = onPhone {
        open(Screen.Settings)
        wholeScreenshot("settings")
        onNodeWithContentDescription("One hour more").performClick()
        onNodeWithText("13 hours").assertIsDisplayed()
        repeat(2) { onNodeWithContentDescription("One hour less").performClick() }
        waitForIdle()
        assertEquals(11, state.killTimeHours)
        tap("3 days")
        waitForIdle()
        assertEquals(72, state.killTimeHours)
        runOnIdle { app.setKillTime(1) }
        onNodeWithText("1 hour").assertIsDisplayed()
        onNodeWithContentDescription("One hour less").assertIsNotEnabled()
    }

    @Test
    fun it_also_looks_right_in_the_dark_and_with_big_text() {
        onPhone { open(Screen.Settings, dark = true, fontScale = 1.8f); wholeScreenshot("settings-dark-big-text") }
    }
}
