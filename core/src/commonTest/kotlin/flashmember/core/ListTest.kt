package flashmember.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

abstract class ListRules(storage: Storage) : CoreTest(storage) {
    init { startEmpty() }

    @Test
    fun a_list_can_be_created_renamed_and_deleted() {
        val list = app.createList("  Swimming ")!!
        assertEquals("Swimming", state.list(list)!!.name)
        app.renameList(list, "Pool")
        restart()
        assertEquals(listOf("Pool"), state.lists.map { it.name })
        app.deleteList(list)
        restart()
        assertEquals(emptyList(), state.lists)
    }

    @Test
    fun a_list_needs_a_name() {
        assertNull(app.createList("  "))
        val list = list("Pool")
        app.renameList(list, " ")
        assertEquals("Pool", state.list(list)!!.name)
    }

    @Test
    fun items_can_be_added_removed_and_put_in_order() {
        val list = list("Pool", "Towel", "Goggles", "Soap", "Cap")
        app.moveEntry(list, from = 3, to = 0)
        app.moveEntry(list, from = 1, to = 2)
        assertEquals(listOf("Cap", "Goggles", "Towel", "Soap"), entries(list))
        app.removeItem(list, item("Goggles"))
        restart()
        assertEquals(listOf("Cap", "Towel", "Soap"), entries(list))
    }

    @Test
    fun a_list_holds_an_item_only_once() {
        val list = list("Pool", "Towel")
        assertEquals(AddResult.AlreadyThere("Towel"), app.addItem(list, " towel "))
        assertEquals(AddResult.NoName, app.addItem(list, " "))
        assertEquals(listOf("Towel"), entries(list))
    }

    @Test
    fun flashies_from_different_lists_are_active_side_by_side() {
        val pool = list("Pool", "Towel", "Cap").also { app.start(it) }
        val trip = list("Trip", "Tent", "Towel").also { app.start(it) }
        clear(pool, "Towel")
        assertEquals(listOf("Cap"), left(pool))
        assertEquals(listOf("Tent", "Towel"), left(trip))
        assertEquals(listOf<Int?>(1, 2), state.lists.map { it.itemsLeft })
    }

    @Test
    fun editing_a_list_only_changes_the_next_flashy() {
        val pool = list("Pool", "Towel", "Cap").also { app.start(it) }
        app.addItem(pool, "Soap")
        app.removeItem(pool, item("Cap"))
        app.renameItem(item("Towel"), "Big towel")
        app.setLastThing(item("Big towel"), true)
        app.renameList(pool, "Swimming")
        assertEquals(listOf("Towel", "Cap"), left(pool))
        assertEquals("Pool", flashy(pool).name)
        app.discard(pool)
        app.start(pool)
        assertEquals(listOf("Soap", "Big towel"), left(pool))
    }

    @Test
    fun deleting_a_list_throws_away_its_flashy_only() {
        val pool = list("Pool", "Towel").also { app.start(it) }
        val trip = list("Trip", "Tent").also { app.start(it) }
        app.deleteList(pool)
        assertEquals(setOf(trip), state.flashies.keys)
    }

    @Test
    fun a_list_without_items_does_not_start() {
        val list = list("Pool")
        assertEquals(StartResult.NothingOnList, app.start(list))
        assertNull(state.flashies[list])
        app.addKit(list, kit("Empty"), optional = true)
        assertEquals(StartResult.NothingOnList, app.start(list))
    }
}

class ListRulesInMemoryTest : ListRules(MemoryStorage())
class ListRulesOnDiskTest : ListRules(temporaryFileStorage())
