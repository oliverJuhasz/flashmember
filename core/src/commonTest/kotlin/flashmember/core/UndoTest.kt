package flashmember.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

abstract class UndoRules(storage: Storage) : CoreTest(storage) {
    init { startEmpty() }

    private val errand = list("Errand", "Bag", "Umbrella", "Letters").also { app.start(it) }

    @Test
    fun undo_brings_back_cleared_items_one_at_a_time_to_their_own_places() {
        clear(errand, "Umbrella", "Bag")
        assertEquals(UndoResult.BroughtBack("Bag"), app.undo(errand))
        assertEquals(listOf("Bag", "Letters"), left(errand))
        assertEquals(UndoResult.BroughtBack("Umbrella"), app.undo(errand))
        assertEquals(listOf("Bag", "Umbrella", "Letters"), left(errand))
        assertEquals(false, flashy(errand).canUndo)
        assertEquals(UndoResult.NothingToUndo, app.undo(errand))
    }

    @Test
    fun undo_still_works_after_a_restart() {
        clear(errand, "Bag")
        restart()
        assertTrue(flashy(errand).canUndo)
        app.undo(errand)
        assertEquals(listOf("Bag", "Umbrella", "Letters"), left(errand))
    }

    @Test
    fun finishing_can_be_undone_for_about_five_seconds() {
        clear(errand, "Bag", "Umbrella", "Letters")
        clock.pass(4.seconds)
        app.refresh()
        app.undo(errand)
        assertEquals(listOf("Letters"), left(errand))
        assertNull(flashy(errand).ending)
        clock.pass(1.hours)
        app.refresh()
        assertNotNull(state.flashies[errand])
    }

    @Test
    fun undo_comes_too_late_once_a_finished_flashy_is_gone() {
        clear(errand, "Bag", "Umbrella", "Letters")
        clock.pass(5.seconds)
        assertEquals(UndoResult.NothingToUndo, app.undo(errand))
        assertNull(state.flashies[errand])
    }

    @Test
    fun leaving_ends_a_finished_flashy_but_not_an_active_one() {
        val other = list("Other", "Book").also { app.start(it) }
        clear(errand, "Bag", "Umbrella", "Letters")
        app.leave()
        assertNull(state.flashies[errand])
        assertNotNull(state.flashies[other])
    }

    @Test
    fun a_finished_flashy_does_not_survive_a_restart() {
        clear(errand, "Bag", "Umbrella", "Letters")
        restart()
        assertNull(state.flashies[errand])
    }

    @Test
    fun a_flashy_can_be_thrown_away_and_brought_back_with_its_progress() {
        clear(errand, "Bag")
        app.discard(errand)
        assertEquals(Ending.Reason.Discarded, flashy(errand).ending?.reason)
        assertNull(state.list(errand)!!.itemsLeft)
        assertEquals(UndoResult.NotDiscarded, app.undo(errand))
        assertEquals(listOf("Umbrella", "Letters"), left(errand))
    }

    @Test
    fun a_discarded_flashy_is_gone_after_the_brief_undo() {
        app.discard(errand)
        clock.pass(5.seconds)
        app.refresh()
        assertNull(state.flashies[errand])
    }

    @Test
    fun starting_again_right_after_finishing_gives_a_fresh_flashy() {
        clear(errand, "Bag", "Umbrella", "Letters")
        app.start(errand)
        assertEquals(listOf("Bag", "Umbrella", "Letters"), left(errand))
        assertEquals(false, flashy(errand).canUndo)
    }

    @Test
    fun an_ended_flashy_can_only_be_brought_back() {
        app.discard(errand)
        app.clear(errand, flashy(errand).items.first().id)
        app.addOneOffItem(errand, "Gift")
        app.undo(errand)
        assertEquals(listOf("Bag", "Umbrella", "Letters"), left(errand))
    }
}

class UndoRulesInMemoryTest : UndoRules(MemoryStorage())
class UndoRulesOnDiskTest : UndoRules(temporaryFileStorage())
