package flashmember.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import flashmember.core.Ending
import flashmember.core.ListId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

@OptIn(ExperimentalTestApi::class)
class FlashyScreenTest : ScreenTest() {
    private val shakes = Channel<Unit>(Channel.UNLIMITED)
    private val list: ListId = state.lists.single().id
    private val left get() = state.flashies.getValue(list).items.map { it.name }

    private lateinit var navigator: Navigator

    private fun ComposeUiTest.open(list: ListId = this@FlashyScreenTest.list, dark: Boolean = false, fontScale: Float = 1f) {
        app.start(list)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, fontScale)) {
                navigator = rememberNavigator(Screen.Flashy(list))
                FlashmemberApp(app, navigator, shakes.receiveAsFlow(), dark)
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.swipeAway(name: String) {
        onNodeWithText(name).performTouchInput { swipeRight() }
        waitForIdle()
    }

    @Test
    fun clearing_the_last_item_goes_straight_to_all_done() = onPhone {
        open()
        left.dropLast(1).forEach { swipeAway(it) }
        mainClock.autoAdvance = false
        onNodeWithText("Lock the door").performTouchInput { swipeRight() }
        repeat(40) {
            mainClock.advanceTimeByFrame()
            onAllNodesWithText("Pick what applies today").assertCountEquals(0)
        }
        onNodeWithText("All done").assertIsDisplayed()
    }

    @Test
    fun typing_still_works_on_a_phone_on_its_side() =
        runSkikoComposeUiTest(size = Size(1600f, 280f), density = Density(2f)) {
            open()
            onNode(hasSetTextAction()).assertHeightIsAtLeast(48.dp)
            onNode(hasSetTextAction()).performTextInput("Gift")
            onNode(hasSetTextAction()).performImeAction()
            waitForIdle()
            assertEquals("Gift", left[left.lastIndex - 1])
        }

    @Test
    fun swiping_either_way_clears_an_item_and_counts_down() = onPhone {
        open()
        onNodeWithText("6 left").assertIsDisplayed()
        onNodeWithText("Last things").assertIsDisplayed()
        screenshot("flashy")
        swipeAway("Wallet")
        onNodeWithText("Phone").performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(listOf("Keys", "Water bottle", "Turn off the lights", "Lock the door"), left)
        onNodeWithText("4 left").assertIsDisplayed()
    }

    @Test
    fun a_short_or_undecided_swipe_leaves_the_item() = onPhone {
        open()
        onNodeWithText("Wallet").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(10f, 0f), delayMillis = 30) }
            advanceEventTime(200)
            up()
        }
        waitForIdle()
        assertEquals(6, left.size)
        onNodeWithText("Wallet").assertLeftPositionInRootIsEqualTo(ScreenEdge)
    }

    @Test
    fun a_swipe_partway_shows_the_flash() = onPhone {
        open()
        onNodeWithText("Wallet").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(26f, 0f), delayMillis = 16) }
        }
        screenshot("flashy-swiping")
        onNodeWithText("Wallet").performTouchInput { up() }
    }

    @Test
    fun quick_swipes_in_the_same_spot_clear_each_item_once() = onPhone {
        open()
        val all = left
        mainClock.autoAdvance = false
        repeat(3) { round ->
            onNodeWithText(all[round]).performTouchInput { swipeRight(durationMillis = 60) }
            mainClock.advanceTimeBy(150)
        }
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(all.drop(3), left)
    }

    @Test
    fun undo_puts_the_item_back_in_its_place() = onPhone {
        open()
        onNodeWithText("Undo").assertIsNotEnabled()
        swipeAway("Wallet")
        onNodeWithText("Undo").assertIsEnabled().performClick()
        onNodeWithText("Wallet is back").assertIsDisplayed()
        onNodeWithText("Wallet").assertIsDisplayed().assertLeftPositionInRootIsEqualTo(ScreenEdge)
        screenshot("flashy-undone")
        swipeAway("Wallet")
        assertEquals(5, left.size)
    }

    @Test
    fun a_shake_undoes_and_says_what_came_back() = onPhone {
        open()
        swipeAway("Keys")
        swipeAway("Phone")
        shakes.trySend(Unit)
        waitForIdle()
        onNodeWithText("Phone is back").assertIsDisplayed()
        assertEquals(listOf("Phone", "Wallet"), left.take(2))
        assertEquals(5, left.size)
    }

    @Test
    fun a_screen_reader_can_clear_without_swiping() = onPhone {
        open()
        val actions = onNodeWithText("Wallet").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        runOnIdle { actions.single { it.label == "Clear" }.action() }
        waitForIdle()
        assertEquals(5, left.size)
        onAllNodesWithText("Wallet").assertCountEquals(0)
    }

    @Test
    fun optional_kits_are_buttons_that_can_be_tapped_again() = onPhone {
        open()
        onNodeWithText("Cold weather").assertIsOff().performClick()
        onNodeWithText("Cold weather").assertIsOn()
        onNodeWithText("9 left").assertIsDisplayed()
        onNodeWithText("Gloves").assertIsDisplayed()
        screenshot("flashy-kit-picked")
        onNodeWithText("Cold weather").performClick()
        onNodeWithText("6 left").assertIsDisplayed()
    }

    @Test
    fun a_flashy_with_only_optional_kits_asks_to_pick() = onPhone {
        val trip = app.createList("Weekend trip")!!
        app.state.value.kits.forEach { kit ->
            if (kit.isAlways) kit.items.forEach { app.removeItem(kit.id, it.id) } else app.addKit(trip, kit.id, optional = true)
        }
        open(trip)
        onNodeWithText("Pick what applies today").assertIsDisplayed()
        screenshot("flashy-only-optional")
        onNodeWithText("Work").performClick()
        onNodeWithText("3 left").assertIsDisplayed()
    }

    @Test
    fun a_one_off_item_can_be_typed_and_kept() = onPhone {
        open()
        onNode(hasSetTextAction()).performTextInput("Gift for Anna")
        onNode(hasSetTextAction()).performImeAction()
        waitForIdle()
        onNodeWithText("7 left").assertIsDisplayed()
        onNodeWithText("Keep for next time").performClick()
        onNodeWithText("Kept for next time").assertIsDisplayed()
        screenshot("flashy-one-off")
        assertEquals(6, state.list(list)!!.entries.size)

        onNode(hasSetTextAction()).performTextInput("wallet")
        onNodeWithContentDescription("Add").performClick()
        onNodeWithText("Wallet is already here").assertIsDisplayed()
        assertEquals(7, left.size)
    }

    @Test
    fun clearing_the_last_item_says_all_done_and_then_leaves() = onPhone {
        open()
        left.forEach { swipeAway(it) }
        onNodeWithText("All done").assertIsDisplayed()
        screenshot("flashy-all-done")
        onNodeWithText("Undo").performClick()
        onNodeWithText("1 left").assertIsDisplayed()
        onNodeWithText("Lock the door").assertIsDisplayed()

        swipeAway("Lock the door")
        clock.pass(5.seconds)
        mainClock.advanceTimeBy(5_500)
        waitForIdle()
        assertNull(state.flashies[list])
        onAllNodesWithText("All done").assertCountEquals(0)
        onNodeWithText("Leaving home").assertIsDisplayed()
    }

    @Test
    fun a_flashy_can_be_thrown_away_and_brought_back() = onPhone {
        open()
        onNodeWithContentDescription("Throw away").performClick()
        onNodeWithText("Thrown away").assertIsDisplayed()
        screenshot("flashy-thrown-away")
        assertEquals(Ending.Reason.Discarded, state.flashies[list]?.ending?.reason)
        onNodeWithText("Undo").performClick()
        onNodeWithText("6 left").assertIsDisplayed()
        assertNotNull(state.list(list)!!.itemsLeft)
    }

    @Test
    fun going_back_keeps_an_active_flashy_and_ends_a_thrown_away_one() = onPhone {
        open()
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
        assertEquals(6, state.list(list)!!.itemsLeft)

        navigator.start(app, list)
        waitForIdle()
        onNodeWithContentDescription("Throw away").performClick()
        navigator.back()
        waitForIdle()
        assertNull(state.flashies[list])
    }

    @Test
    fun an_item_that_comes_back_out_of_view_is_scrolled_to() = onPhone {
        repeat(20) { app.addItem(list, "Thing $it") }
        open()
        swipeAway("Phone")
        onNode(hasScrollToIndexAction()).performScrollToIndex(20)
        onAllNodesWithText("Wallet").assertCountEquals(0)
        onNodeWithText("Undo").performClick()
        waitForIdle()
        onNodeWithText("Phone").assertIsDisplayed()

        onNode(hasSetTextAction()).performTextInput("Gift for Anna")
        onNode(hasSetTextAction()).performImeAction()
        waitForIdle()
        onNodeWithText("Gift for Anna").assertIsDisplayed()
    }

    @Test
    fun an_item_that_comes_back_in_view_does_not_move_the_list() = onPhone {
        repeat(20) { app.addItem(list, "Thing $it") }
        open()
        swipeAway("Keys")
        onNodeWithText("Undo").performClick()
        waitForIdle()
        onNodeWithText("Keys").assertIsDisplayed()
        onNodeWithText("Phone").assertIsDisplayed()
    }

    @Test
    fun it_looks_right_in_the_dark() = onPhone {
        open(dark = true)
        app.pickKit(list, state.kits.last().id)
        app.addOneOffItem(list, "Gift for Anna")
        swipeAway("Phone")
        screenshot("flashy-dark")
        onNodeWithContentDescription("Throw away").performClick()
        screenshot("flashy-thrown-away-dark")
    }

    @Test
    fun it_stays_usable_with_very_large_text() = onPhone {
        app.addItem(list, "Reusable shopping bags and the empty bottles")
        open(fontScale = 2f)
        swipeAway("Phone")
        onNodeWithText("Undo").assertIsDisplayed()
        screenshot("flashy-large-text")
    }
}
