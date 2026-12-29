package flashmember.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What a person changes on a flashy itself: optional kits and one-off items. Also where last things go. */
abstract class OnTheDayRules(storage: Storage) : CoreTest(storage) {
    init { startEmpty() }

    private val cold = kit("Cold weather", "Gloves", "Scarf")
    private val work = kit("Work", "Laptop", "Scarf")
    private val walk = list("Walk", "Boots", "Map").also {
        app.addKit(it, cold, optional = true)
        app.addKit(it, work, optional = true)
    }

    // Optional kits

    @Test
    fun a_kit_can_be_optional_on_one_list_and_included_on_another() {
        val ride = list("Ride", "Helmet").also { app.addKit(it, cold) }
        app.start(walk)
        app.start(ride)
        assertEquals(listOf("Boots", "Map"), left(walk))
        assertEquals(listOf("Helmet", "Gloves", "Scarf"), left(ride))
        app.setKitOptional(ride, cold, true)
        app.discard(ride)
        app.start(ride)
        assertEquals(listOf("Helmet"), left(ride))
    }

    @Test
    fun picked_kits_join_after_the_lists_own_items_in_the_order_they_were_picked() {
        app.start(walk)
        assertEquals(listOf("Cold weather" to false, "Work" to false), flashy(walk).optionalKits.map { it.name to it.picked })
        app.pickKit(walk, work)
        clear(walk, "Boots")
        app.pickKit(walk, cold)
        assertEquals(listOf("Map", "Laptop", "Scarf", "Gloves"), left(walk))
        assertEquals(listOf(true, true), flashy(walk).optionalKits.map { it.picked })
        restart()
        assertEquals(listOf("Map", "Laptop", "Scarf", "Gloves"), left(walk))
    }

    @Test
    fun unpicking_a_kit_removes_only_what_it_alone_brought_in() {
        app.start(walk)
        app.pickKit(walk, cold)
        app.pickKit(walk, work)
        app.unpickKit(walk, cold)
        assertEquals(listOf("Boots", "Map", "Laptop", "Scarf"), left(walk))
    }

    @Test
    fun a_cleared_item_stays_cleared_when_a_kit_with_it_is_picked() {
        app.start(walk)
        app.pickKit(walk, cold)
        clear(walk, "Scarf")
        app.pickKit(walk, work)
        assertEquals(listOf("Boots", "Map", "Gloves", "Laptop"), left(walk))
        app.unpickKit(walk, cold)
        app.unpickKit(walk, work)
        app.pickKit(walk, work)
        assertEquals(listOf("Boots", "Map", "Laptop"), left(walk))
    }

    @Test
    fun undo_skips_items_of_a_kit_that_was_unpicked() {
        app.start(walk)
        app.pickKit(walk, cold)
        clear(walk, "Boots", "Gloves")
        app.unpickKit(walk, cold)
        assertEquals(1, flashy(walk).clearedCount)
        assertEquals(UndoResult.BroughtBack("Boots"), app.undo(walk))
        assertEquals(false, flashy(walk).canUndo)
    }

    @Test
    fun a_list_with_only_optional_kits_starts_and_waits_for_a_pick() {
        val list = list("Trip").also { app.addKit(it, cold, optional = true) }
        assertEquals(StartResult.Opened, app.start(list))
        assertEquals(emptyList(), left(list))
        assertNull(flashy(list).ending)
        app.pickKit(list, cold)
        app.unpickKit(list, cold)
        assertNull(flashy(list).ending)
        app.pickKit(list, cold)
        clear(list, "Gloves", "Scarf")
        assertEquals(Ending.Reason.Finished, flashy(list).ending?.reason)
    }

    @Test
    fun unpicking_the_kit_with_the_last_items_finishes_the_flashy() {
        app.start(walk)
        app.pickKit(walk, cold)
        clear(walk, "Boots", "Map")
        app.unpickKit(walk, cold)
        assertEquals(Ending.Reason.Finished, flashy(walk).ending?.reason)
    }

    @Test
    fun deleting_or_changing_an_optional_kit_leaves_the_active_flashy_alone() {
        app.start(walk)
        app.addItem(cold, "Hat")
        app.deleteKit(work)
        app.pickKit(walk, cold)
        app.pickKit(walk, work)
        assertEquals(listOf("Boots", "Map", "Gloves", "Scarf", "Laptop"), left(walk))
    }

    // One-off items

    @Test
    fun a_one_off_item_comes_last_and_goes_away_with_the_flashy() {
        app.start(walk)
        assertEquals(AddResult.Added("Gift for Anna"), app.addOneOffItem(walk, " Gift for  Anna "))
        app.pickKit(walk, cold)
        assertEquals(listOf("Boots", "Map", "Gloves", "Scarf", "Gift for Anna"), left(walk))
        assertEquals(listOf(true), flashy(walk).items.filter { it.oneOff }.map { it.name == "Gift for Anna" })
        app.discard(walk)
        app.start(walk)
        assertEquals(listOf("Boots", "Map"), left(walk))
        assertEquals(emptyList(), app.suggestItems(walk, "gift"))
    }

    @Test
    fun a_one_off_item_can_be_kept_for_next_time() {
        app.start(walk)
        app.addOneOffItem(walk, "Snack")
        app.keepForNextTime(walk, flashy(walk).items.last().id)
        assertEquals(true, flashy(walk).items.last().kept)
        assertEquals(listOf("Boots", "Map", "[Cold weather]", "[Work]", "Snack"), entries(walk))
        app.keepForNextTime(walk, flashy(walk).items.last().id)
        assertEquals(5, entries(walk).size)
        assertEquals(listOf("Boots", "Map", "Snack"), left(walk))
    }

    @Test
    fun typing_an_item_that_is_there_adds_no_second_one() {
        app.start(walk)
        assertEquals(AddResult.AlreadyThere("Boots"), app.addOneOffItem(walk, " BOOTS "))
        assertEquals(AddResult.NoName, app.addOneOffItem(walk, "  "))
        assertEquals(listOf("Boots", "Map"), left(walk))
    }

    @Test
    fun typing_a_cleared_item_brings_it_back() {
        app.start(walk)
        clear(walk, "Boots")
        assertEquals(AddResult.BroughtBack("Boots"), app.addOneOffItem(walk, "boots"))
        assertEquals(listOf("Boots", "Map"), left(walk))
        assertEquals(false, flashy(walk).canUndo)
    }

    @Test
    fun a_one_off_item_stays_when_a_kit_that_also_has_it_is_unpicked() {
        app.start(walk)
        app.addOneOffItem(walk, "scarf")
        app.pickKit(walk, cold)
        assertEquals(listOf("Boots", "Map", "Gloves", "Scarf"), left(walk))
        app.unpickKit(walk, cold)
        assertEquals(listOf("Boots", "Map", "Scarf"), left(walk))
    }

    // Last things

    @Test
    fun last_things_come_after_everything_else_and_keep_their_order() {
        app.addItem(walk, "Lights off")
        app.addItem(walk, "Lock the door")
        app.moveEntry(walk, from = 4, to = 0)
        app.moveEntry(walk, from = 5, to = 1)
        app.setLastThing(item("Lights off"), true)
        app.setLastThing(item("Lock the door"), true)
        app.start(walk)
        app.pickKit(walk, work)
        app.pickKit(walk, cold)
        app.addOneOffItem(walk, "Gift")
        assertEquals(
            listOf("Boots", "Map", "Laptop", "Scarf", "Gloves", "Gift", "Lights off", "Lock the door"),
            left(walk),
        )
    }

    @Test
    fun a_last_thing_is_one_in_every_list_and_kit_but_not_on_active_flashies() {
        app.start(walk)
        app.setLastThing(item("Boots"), true)
        assertEquals(listOf("Boots", "Map"), left(walk))
        val ride = list("Ride", "boots", "Helmet")
        app.start(ride)
        assertEquals(listOf("Helmet", "Boots"), left(ride))
        app.setLastThing(item("Boots"), false)
        app.discard(ride)
        app.start(ride)
        assertEquals(listOf("Boots", "Helmet"), left(ride))
        assertNotNull(state.flashies[walk])
    }
}

class OnTheDayRulesInMemoryTest : OnTheDayRules(MemoryStorage())
class OnTheDayRulesOnDiskTest : OnTheDayRules(temporaryFileStorage())
