package flashmember.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class KitEditorTest : EditingTest() {
    private val hiking = kit("Hiking", "Boots", "Map")
    private val always = state.kits.first { it.isAlways }.id

    @Test
    fun a_kit_names_the_lists_that_use_it_also_before_it_is_deleted() = onPhone {
        app.addKit(list("Walk"), hiking)
        app.addKit(list("Vacation"), hiking, optional = true)
        open(Screen.EditKit(hiking))
        onNodeWithText("Used by Walk and Vacation").assertIsDisplayed()
        wholeScreenshot("kit")
        onNodeWithContentDescription("Delete this kit").performClick()
        onNodeWithText("It also disappears from Walk and Vacation.").assertIsDisplayed()
        wholeScreenshot("delete-kit")
        tap("Delete")
        waitForIdle()
        assertNull(state.kit(hiking))
        assertEquals(Screen.Overview, navigator.current)
    }

    @Test
    fun items_are_added_removed_and_renamed() = onPhone {
        open(Screen.EditKit(hiking))
        onNodeWithText("Not used by any list yet.").assertIsDisplayed()
        onNodeWithTag("Add an item").performTextInput("Compass")
        onNodeWithTag("Add an item").performImeAction()
        onNodeWithContentDescription("More for Boots").performClick()
        tap("Remove from this kit")
        waitForIdle()
        assertEquals(listOf("Map", "Compass"), items(hiking))
        tap("Map")
        type("Paper map")
        assertEquals(listOf("Paper map", "Compass"), items(hiking))
        onNodeWithContentDescription("Rename this kit").performClick()
        type("Long hikes")
        assertEquals("Long hikes", state.kit(hiking)!!.name)
    }

    @Test
    fun the_always_kit_can_be_emptied_but_not_deleted() = onPhone {
        open(Screen.EditKit(always), dark = true)
        onNodeWithContentDescription("Delete this kit").assertDoesNotExist()
        listOf("Phone", "Wallet", "Keys").forEach {
            onNodeWithContentDescription("More for $it").performClick()
            tap("Remove from this kit")
            waitForIdle()
        }
        assertEquals(emptyList(), items(always))
        onNodeWithText("Nothing here yet", substring = true).assertIsDisplayed()
        wholeScreenshot("kit-always-empty-dark")
    }
}
