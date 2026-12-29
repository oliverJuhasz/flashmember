package flashmember.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class OverviewTest : EditingTest() {
    private val leaving get() = state.lists.first { it.name == "Leaving home" }

    @Test
    fun a_list_shows_how_many_items_its_flashy_has_left() = onPhone {
        app.start(leaving.id)
        val swimming = list("Swimming", "Towel")
        open()
        onNodeWithText("6 left").assertIsDisplayed()
        wholeScreenshot("overview-active")
        tap("Swimming")
        waitForIdle()
        assertEquals(Screen.Flashy(swimming), navigator.current)
    }

    @Test
    fun editing_a_list_does_not_start_it() = onPhone {
        open()
        onNodeWithContentDescription("Edit Leaving home").performClick()
        waitForIdle()
        assertEquals(Screen.EditList(leaving.id), navigator.current)
        assertNull(state.flashies[leaving.id])
    }

    @Test
    fun a_new_list_gets_a_name_and_opens_for_editing() = onPhone {
        open()
        tap("New list")
        onNodeWithText("Make list").assertIsNotEnabled()
        wholeScreenshot("overview-new-list")
        type("Swimming")
        assertEquals(Screen.EditList(state.lists.last().id), navigator.current)
        assertEquals("Swimming", state.lists.last().name)
    }

    @Test
    fun a_new_kit_gets_a_name_and_opens_for_editing() = onPhone {
        open()
        tap("New kit")
        type("Rainy day")
        assertEquals(Screen.EditKit(state.kits.last().id), navigator.current)
        assertNotNull(state.kits.find { it.name == "Rainy day" })
    }

    @Test
    fun starting_a_list_that_has_nothing_on_it_opens_the_list() = onPhone {
        state.kits.first().let { always -> always.items.forEach { app.removeItem(always.id, it.id) } }
        val empty = list("Swimming")
        open()
        tap("Swimming")
        waitForIdle()
        assertEquals(Screen.EditList(empty), navigator.current)
        wholeScreenshot("list-empty")
    }

    @Test
    fun without_lists_there_is_a_hint() = onPhone {
        app.deleteList(leaving.id)
        open()
        onNodeWithText("Make a list", substring = true).assertIsDisplayed()
        wholeScreenshot("overview-empty")
    }

    @Test
    fun it_also_looks_right_in_the_dark_and_with_big_text() {
        app.start(leaving.id)
        list("Vacation with the whole family", "Tent")
        onPhone { open(dark = true); wholeScreenshot("overview-dark") }
        onPhone { open(fontScale = 1.8f); onNodeWithText("6 left").assertIsDisplayed(); wholeScreenshot("overview-big-text") }
    }
}
