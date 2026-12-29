package flashmember.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

abstract class KitRules(storage: Storage) : CoreTest(storage) {
    init { startEmpty() }

    @Test
    fun a_kit_can_be_created_renamed_and_reordered() {
        val kit = kit("Cold", "Gloves", "Scarf", "Hat")
        app.renameKit(kit, "Cold weather")
        app.moveItem(kit, from = 0, to = 2)
        restart()
        assertEquals("Cold weather", state.kit(kit)!!.name)
        assertEquals(listOf("Scarf", "Hat", "Gloves"), state.kit(kit)!!.items.map { it.name })
        assertNull(app.createKit(" "))
    }

    @Test
    fun the_items_of_a_kit_appear_where_the_kit_stands_on_the_list() {
        val list = list("Walk", "Boots", "Map")
        app.addKit(list, kit("Cold weather", "Gloves", "Scarf"))
        app.moveEntry(list, from = 2, to = 1)
        assertEquals(listOf("Boots", "[Cold weather]", "Map"), entries(list))
        app.start(list)
        assertEquals(listOf("Boots", "Gloves", "Scarf", "Map"), left(list))
        app.removeKit(list, state.kits.last().id)
        assertEquals(listOf("Boots", "Map"), entries(list))
    }

    @Test
    fun a_kit_is_on_a_list_only_once() {
        val list = list("Walk")
        val kit = kit("Cold weather", "Gloves")
        app.addKit(list, kit)
        app.addKit(list, kit, optional = true)
        assertEquals(listOf("[Cold weather]"), entries(list))
    }

    @Test
    fun changing_a_kit_changes_the_next_flashy_of_every_list_that_uses_it() {
        val kit = kit("Cold weather", "Gloves")
        val walk = list("Walk", "Boots").also { app.addKit(it, kit) }
        val ride = list("Ride", "Helmet").also { app.addKit(it, kit) }
        app.start(walk)
        app.addItem(kit, "Scarf")
        app.start(ride)
        assertEquals(listOf("Boots", "Gloves"), left(walk))
        assertEquals(listOf("Helmet", "Gloves", "Scarf"), left(ride))
    }

    @Test
    fun an_item_shows_up_once_at_its_first_position() {
        val list = list("Walk", "Phone", "Boots")
        app.addKit(list, kit("Photos", "Camera", "phone", "Boots"))
        app.start(list)
        assertEquals(listOf("Phone", "Boots", "Camera"), left(list))
    }

    @Test
    fun removing_an_item_from_a_kit_leaves_it_everywhere_else() {
        val photos = kit("Photos", "Camera", "Charger")
        val work = kit("Work", "Laptop", "Charger")
        val list = list("Trip", "Charger")
        app.removeItem(photos, item("Charger"))
        assertEquals(listOf("Laptop", "Charger"), state.kit(work)!!.items.map { it.name })
        assertEquals(listOf("Charger"), entries(list))
    }

    @Test
    fun deleting_a_kit_removes_it_from_the_lists_it_names() {
        val kit = kit("Cold weather", "Gloves")
        val walk = list("Walk", "Boots").also { app.addKit(it, kit) }
        val ride = list("Ride", "Helmet").also { app.addKit(it, kit, optional = true) }
        list("Pool", "Towel")
        assertEquals(listOf("Walk", "Ride"), state.kit(kit)!!.usedBy.map { it.name })
        app.deleteKit(kit)
        restart()
        assertNull(state.kit(kit))
        assertEquals(listOf("Boots"), entries(walk))
        assertEquals(listOf("Helmet"), entries(ride))
    }

    // Always kit

    @Test
    fun the_always_kit_comes_first_in_every_flashy() {
        val before = list("Walk", "Boots")
        app.addItem(always, "Phone")
        app.addItem(always, "Keys")
        val after = list("Ride", "Helmet", "Phone")
        app.start(before)
        app.start(after)
        assertEquals(listOf("Phone", "Keys", "Boots"), left(before))
        assertEquals(listOf("Phone", "Keys", "Helmet"), left(after))
    }

    @Test
    fun the_always_kit_can_be_emptied_but_not_deleted() {
        app.addItem(always, "Phone")
        app.deleteKit(always)
        assertEquals(listOf("Phone"), state.kit(always)!!.items.map { it.name })
        app.removeItem(always, item("Phone"))
        restart()
        assertEquals(emptyList(), state.kit(always)!!.items)
    }

    @Test
    fun the_always_kit_cannot_be_added_by_hand() {
        val list = list("Walk", "Boots")
        app.addKit(list, always)
        assertEquals(listOf("Boots"), entries(list))
    }

    @Test
    fun a_list_without_items_of_its_own_starts_with_the_always_kit() {
        app.addItem(always, "Phone")
        val list = list("Walk")
        assertEquals(StartResult.Opened, app.start(list))
        assertEquals(listOf("Phone"), left(list))
    }
}

class KitRulesInMemoryTest : KitRules(MemoryStorage())
class KitRulesOnDiskTest : KitRules(temporaryFileStorage())
