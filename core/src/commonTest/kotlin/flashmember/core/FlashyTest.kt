package flashmember.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

abstract class FlashyRules(storage: Storage) : CoreTest(storage) {
    init { startEmpty() }

    private val errand = list("Errand", "Bag", "Umbrella", "Letters")

    @Test
    fun starting_a_list_opens_a_flashy_with_its_items_in_order() {
        assertEquals(StartResult.Opened, app.start(errand))
        assertEquals(listOf("Bag", "Umbrella", "Letters"), left(errand))
        assertEquals(3, state.list(errand)!!.itemsLeft)
    }

    @Test
    fun a_cleared_item_leaves_the_flashy() {
        app.start(errand)
        clear(errand, "Umbrella")
        assertEquals(listOf("Bag", "Letters"), left(errand))
        assertEquals(2, state.list(errand)!!.itemsLeft)
    }

    @Test
    fun clearing_the_last_item_finishes_the_flashy_and_nothing_is_kept() {
        app.start(errand)
        clear(errand, "Bag", "Umbrella", "Letters")
        assertEquals(Ending.Reason.Finished, flashy(errand).ending?.reason)
        assertNull(state.list(errand)!!.itemsLeft)

        clock.pass(5.seconds)
        app.refresh()
        assertNull(state.flashies[errand])

        app.start(errand)
        assertEquals(3, flashy(errand).items.size)
        assertEquals(false, flashy(errand).canUndo)
    }

    @Test
    fun starting_a_list_with_an_active_flashy_opens_that_one() {
        app.start(errand)
        clear(errand, "Bag")
        assertEquals(StartResult.Opened, app.start(errand))
        assertEquals(listOf("Umbrella", "Letters"), left(errand))
    }

    @Test
    fun a_restart_partway_through_loses_nothing() {
        app.start(errand)
        app.addOneOffItem(errand, "Gift for Anna")
        clear(errand, "Umbrella", "Bag")
        val before = flashy(errand)
        restart()
        assertEquals(before, flashy(errand))
        app.undo(errand)
        assertEquals(listOf("Bag", "Letters", "Gift for Anna"), left(errand))
    }

    @Test
    fun an_untouched_flashy_expires_after_the_kill_time() {
        app.start(errand)
        clock.pass(11.hours)
        clear(errand, "Bag")
        clock.pass(11.hours)
        app.refresh()
        assertNotNull(state.flashies[errand])
        clock.pass(1.hours)
        restart()
        assertNull(state.flashies[errand])
    }
}

class FlashyRulesInMemoryTest : FlashyRules(MemoryStorage())
class FlashyRulesOnDiskTest : FlashyRules(temporaryFileStorage())
