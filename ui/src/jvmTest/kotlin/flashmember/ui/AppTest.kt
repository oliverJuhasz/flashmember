package flashmember.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class AppTest : ScreenTest() {
    @Test
    fun a_new_person_starts_the_example_with_one_tap() = onPhone {
        setContent { FlashmemberApp(app) }
        screenshot("overview")
        onNodeWithText("Leaving home").performClick()
        onNodeWithText("Wallet").assertIsDisplayed()
    }
}
