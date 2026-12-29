package flashmember.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

abstract class ExpiryRules(storage: Storage) : CoreTest(storage) {
    init { startEmpty() }

    private val errand = list("Errand", "Bag", "Umbrella").also { app.start(it) }

    @Test
    fun the_kill_time_is_12_hours_by_default() {
        assertEquals(12, state.killTimeHours)
        clock.pass(12.hours - 1.minutes)
        app.refresh()
        assertNotNull(state.flashies[errand])
        clock.pass(1.minutes)
        app.refresh()
        assertNull(state.flashies[errand])
        assertNull(state.list(errand)!!.itemsLeft)
    }

    @Test
    fun opening_a_flashy_counts_as_touching_it() {
        listOf({ app.start(errand); Unit }, { app.reopen(errand) }).forEach { open ->
            clock.pass(11.hours)
            open()
        }
        clock.pass(11.hours)
        app.refresh()
        assertNotNull(state.flashies[errand])
    }

    @Test
    fun every_action_counts_as_touching_it() {
        clear(errand, "Bag")
        val actions = listOf<() -> Unit>(
            { app.undo(errand) },
            { app.addOneOffItem(errand, "Gift") },
            { app.addOneOffItem(errand, "Gift") },
            { app.keepForNextTime(errand, flashy(errand).items.last().id) },
            { clear(errand, "Umbrella") },
        )
        actions.forEach { act ->
            clock.pass(11.hours)
            act()
        }
        clock.pass(11.hours)
        app.refresh()
        assertNotNull(state.flashies[errand])
    }

    @Test
    fun using_other_parts_of_the_app_does_not_touch_a_flashy() {
        clock.pass(11.hours)
        list("Another", "Book")
        app.refresh()
        restart()
        clock.pass(1.hours)
        app.refresh()
        assertNull(state.flashies[errand])
    }

    @Test
    fun starting_a_list_whose_flashy_expired_gives_a_fresh_one() {
        clear(errand, "Bag")
        clock.pass(12.hours)
        app.start(errand)
        assertEquals(listOf("Bag", "Umbrella"), left(errand))
    }

    @Test
    fun acting_on_an_expired_flashy_does_not_bring_it_to_life() {
        val bag = flashy(errand).items.first().id
        clock.pass(13.hours)
        app.clear(errand, bag)
        assertNull(state.flashies[errand])
    }

    @Test
    fun a_new_kill_time_applies_to_active_flashies_right_away() {
        clock.pass(3.hours)
        app.setKillTime(48)
        clock.pass(44.hours)
        app.refresh()
        assertNotNull(state.flashies[errand])
        app.setKillTime(4)
        assertNull(state.flashies[errand])
    }

    @Test
    fun a_flashy_that_expired_while_the_app_was_closed_never_comes_back() {
        clock.pass(13.hours)
        restart()
        assertNull(state.flashies[errand])
        app.setKillTime(48)
        restart()
        assertNull(state.flashies[errand])
    }

    @Test
    fun the_kill_time_is_remembered_and_is_at_least_an_hour() {
        app.setKillTime(30)
        restart()
        assertEquals(30, state.killTimeHours)
        app.setKillTime(0)
        assertEquals(1, state.killTimeHours)
    }

    @Test
    fun the_next_expiry_is_that_of_the_flashy_that_was_left_alone_the_longest() {
        val first = clock.now()
        clock.pass(2.hours)
        list("Another", "Book").also { app.start(it) }
        assertEquals(first + 12.hours, state.nextExpiry)
        app.reopen(errand)
        assertEquals(first + 14.hours, state.nextExpiry)
        app.discard(errand)
        app.discard(state.lists.last().id)
        assertNull(state.nextExpiry)
    }
}

class ExpiryRulesInMemoryTest : ExpiryRules(MemoryStorage())
class ExpiryRulesOnDiskTest : ExpiryRules(temporaryFileStorage())
