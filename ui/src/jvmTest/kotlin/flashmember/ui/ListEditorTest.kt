package flashmember.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import flashmember.core.EntryState
import flashmember.core.ListId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ListEditorTest : EditingTest() {
    private val walk: ListId = list("Walk", "Boots", "Map", "Compass")
    private fun kitNamed(name: String) = state.kits.first { it.name == name }.id

    private fun ComposeUiTest.openWalk(dark: Boolean = false, fontScale: Float = 1f) =
        open(Screen.EditList(walk), dark = dark, fontScale = fontScale)

    private fun ComposeUiTest.choose(name: String, action: String) {
        onNodeWithContentDescription("More for $name").performClick()
        tap(action)
        waitForIdle()
    }

    @Test
    fun several_items_can_be_typed_in_a_row() = onPhone {
        openWalk()
        val field = onNodeWithTag("Add an item")
        field.performClick()
        listOf("Snack", "Water").forEach { field.performTextInput(it); field.performImeAction() }
        field.assertIsFocused()
        assertEquals(listOf("Boots", "Map", "Compass", "Snack", "Water"), entries(walk))
        onNodeWithText("Water").assertIsDisplayed()
        field.performTextInput("boots")
        field.performImeAction()
        onNodeWithText("Boots is already on this list").assertIsDisplayed()
    }

    @Test
    fun existing_items_are_suggested_while_typing() = onPhone {
        openWalk()
        onNodeWithTag("Add an item").performTextInput("sca")
        wholeScreenshot("list-suggestions")
        tap("Scarf")
        waitForIdle()
        assertEquals("Scarf", entries(walk).last())
        onNodeWithTag("Add an item").assertIsFocused()
    }

    @Test
    fun an_item_is_dragged_to_another_place() = onPhone {
        openWalk()
        onNodeWithTag("Drag Boots", useUnmergedTree = true).performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, 8f)); advanceEventTime(16) }
        }
        waitForIdle()
        assertEquals(listOf("Boots", "Map", "Compass"), entries(walk), "nothing changes before it is let go")
        onNodeWithTag("Drag Boots", useUnmergedTree = true).performTouchInput { up() }
        waitForIdle()
        assertEquals(listOf("Map", "Boots", "Compass"), entries(walk))
    }

    @Test
    fun the_same_item_is_dragged_again() = onPhone {
        openWalk()
        repeat(2) {
            onNodeWithTag("Drag Boots", useUnmergedTree = true).performTouchInput {
                down(center)
                repeat(20) { moveBy(Offset(0f, 8f)); advanceEventTime(16) }
            }
            waitForIdle()
            onNodeWithTag("Drag Boots", useUnmergedTree = true).performTouchInput { up() }
            waitForIdle()
        }
        assertEquals(listOf("Map", "Compass", "Boots"), entries(walk))
    }

    @Test
    fun coming_back_from_a_kit_leaves_a_long_list_where_it_was() = onPhone {
        repeat(30) { app.addItem(walk, "Thing $it") }
        app.addKit(walk, kit("Hiking", "Rope"))
        openWalk()
        onNode(hasScrollToIndexAction()).performScrollToIndex(33)
        tap("Hiking")
        waitForIdle()
        runOnIdle { navigator.back() }
        waitForIdle()
        onNodeWithText("Hiking").assertIsDisplayed()
    }

    @Test
    fun an_item_can_be_moved_without_dragging() = onPhone {
        openWalk()
        val row = onNode(hasText("Compass") and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
        val actions = row.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Move up"), actions.map { it.label })
        runOnIdle { actions.single().action() }
        assertEquals(listOf("Boots", "Compass", "Map"), entries(walk))
    }

    @Test
    fun an_item_becomes_a_last_thing_and_is_removed() = onPhone {
        openWalk()
        choose("Boots", "Make it a last thing")
        assertTrue((state.list(walk)!!.entries.first() as EntryState.Item).item.lastThing)
        onNodeWithText("Last thing", substring = true).assertIsDisplayed()
        onNodeWithContentDescription("More for Boots").performClick()
        wholeScreenshot("list-item-menu")
        tap("Not a last thing any more")
        choose("Boots", "Remove from this list")
        assertEquals(listOf("Map", "Compass"), entries(walk))
    }

    @Test
    fun an_item_is_renamed_everywhere() = onPhone {
        val hiking = kit("Hiking", "Boots")
        openWalk()
        tap("Boots")
        wholeScreenshot("rename-item")
        type("Big boots")
        assertEquals("Big boots", entries(walk).first())
        assertEquals(listOf("Big boots"), items(hiking))
    }

    @Test
    fun a_name_that_is_taken_offers_a_merge() = onPhone {
        openWalk()
        tap("Map")
        type("scarf")
        onNodeWithText("There already is “Scarf”").assertIsDisplayed()
        wholeScreenshot("merge-items")
        tap("Make them one")
        waitForIdle()
        assertEquals(listOf("Boots", "Scarf", "Compass"), entries(walk))
    }

    @Test
    fun kits_are_added_made_optional_opened_and_removed() = onPhone {
        openWalk()
        tap("Add a kit")
        wholeScreenshot("add-kit")
        tap("Cold weather")
        waitForIdle()
        assertEquals("[Cold weather]", entries(walk).last())

        tap("Optional")
        waitForIdle()
        assertEquals(true, (state.list(walk)!!.entries.last() as EntryState.Kit).optional)

        tap("Cold weather")
        waitForIdle()
        assertEquals(Screen.EditKit(kitNamed("Cold weather")), navigator.current)
        runOnIdle { navigator.back() }
        choose("Cold weather", "Remove from this list")
        assertEquals(listOf("Boots", "Map", "Compass"), entries(walk))
    }

    @Test
    fun a_new_kit_can_be_made_from_the_list() = onPhone {
        openWalk()
        tap("Add a kit")
        tap("New kit")
        type("Rainy day")
        assertEquals("[Rainy day]", entries(walk).last())
        assertEquals(Screen.EditKit(kitNamed("Rainy day")), navigator.current)
    }

    @Test
    fun the_always_kit_shows_that_it_is_included() = onPhone {
        openWalk()
        onNodeWithText("Part of every list, at the top").assertIsDisplayed()
        tap("Always")
        waitForIdle()
        assertEquals(Screen.EditKit(state.kits.first { it.isAlways }.id), navigator.current)
    }

    @Test
    fun duplicates_are_pointed_out_until_they_are_resolved() = onPhone {
        app.addKit(walk, kitNamed("Work"))
        app.addKit(walk, kit("Photos", "Camera", "Laptop charger", "Map"), optional = true)
        openWalk()
        onNodeWithText("Laptop charger is in Work and Photos").assertIsDisplayed()
        onNodeWithText("Map is on the list itself and in Photos").assertIsDisplayed()
        wholeScreenshot("list")
        runOnIdle { app.removeKit(walk, kitNamed("Photos")) }
        onNodeWithText("Laptop charger is in", substring = true).assertDoesNotExist()
        tap("Start")
        waitForIdle()
        assertEquals(Screen.Flashy(walk), navigator.current)
    }

    @Test
    fun a_list_with_nothing_on_it_waits_for_a_first_item_instead_of_starting() = onPhone {
        state.kits.first().let { always -> always.items.forEach { app.removeItem(always.id, it.id) } }
        val empty = list("Swimming")
        open(Screen.EditList(empty))
        tap("Start")
        onNodeWithTag("Add an item").assertIsFocused()
        assertNull(state.flashies[empty])
    }

    @Test
    fun a_list_is_renamed_and_deleted() = onPhone {
        app.start(walk)
        openWalk()
        onNodeWithContentDescription("Rename this list").performClick()
        type("Long walk")
        assertEquals("Long walk", state.list(walk)!!.name)
        onNodeWithContentDescription("Delete this list").performClick()
        onNodeWithText("The flashy you started", substring = true).assertIsDisplayed()
        wholeScreenshot("delete-list")
        tap("Cancel")
        assertNotNull(state.list(walk))
        onNodeWithContentDescription("Delete this list").performClick()
        tap("Delete")
        waitForIdle()
        assertNull(state.list(walk))
        assertEquals(Screen.Overview, navigator.current)
    }

    @Test
    fun it_also_looks_right_in_the_dark_and_with_big_text() {
        app.addKit(walk, kitNamed("Work"))
        app.addKit(walk, kit("Photos", "Camera", "Laptop charger"), optional = true)
        onPhone { openWalk(dark = true); wholeScreenshot("list-dark") }
        onPhone { openWalk(fontScale = 1.8f); wholeScreenshot("list-big-text") }
    }
}
