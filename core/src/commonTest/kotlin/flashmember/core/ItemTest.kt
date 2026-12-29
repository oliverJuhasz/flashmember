package flashmember.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

abstract class ItemRules(storage: Storage) : CoreTest(storage) {
    init { startEmpty() }

    private val work = kit("Work", "Laptop", "Charger")
    private val trip = list("Trip", "Tent", "Phone charger")

    private fun kitItems(kit: KitId) = state.kit(kit)!!.items.map { it.name }

    @Test
    fun the_same_name_is_the_same_item() {
        app.addItem(trip, "  CHARGER ")
        assertEquals(listOf("Tent", "Phone charger", "Charger"), entries(trip))
        app.renameItem(item("Charger"), "USB charger")
        assertEquals(listOf("Laptop", "USB charger"), kitItems(work))
        assertEquals(listOf("Tent", "Phone charger", "USB charger"), entries(trip))
    }

    @Test
    fun typing_suggests_existing_items_that_are_not_there_yet() {
        assertEquals(listOf("Charger"), app.suggestItems(trip, " cHa").map { it.name })
        assertEquals(listOf("Phone charger"), app.suggestItems(work, "cha").map { it.name })
        app.addItem(trip, "Chair")
        val empty = kit("Empty")
        assertEquals(listOf("Chair", "Charger", "Phone charger"), app.suggestItems(empty, "cha").map { it.name })
        assertEquals(emptyList(), app.suggestItems(empty, " "))
    }

    @Test
    fun renaming_only_the_capitals_is_a_rename() {
        assertEquals(RenameResult.Renamed, app.renameItem(item("Laptop"), "LAPTOP"))
        assertEquals(listOf("LAPTOP", "Charger"), kitItems(work))
        assertEquals(RenameResult.NoName, app.renameItem(item("LAPTOP"), " "))
    }

    @Test
    fun renaming_to_a_name_that_exists_offers_a_merge() {
        val both = kit("Both", "Charger", "Cable", "Phone charger")
        app.setLastThing(item("Charger"), true)
        val result = app.renameItem(item("Charger"), "phone  charger")
        assertIs<RenameResult.NameTaken>(result)
        assertEquals("Phone charger", result.existing.name)
        assertEquals(listOf("Laptop", "Charger"), kitItems(work))

        app.mergeItems(item("Charger"), into = result.existing.id)
        restart()
        assertEquals(listOf("Laptop", "Phone charger"), kitItems(work))
        assertEquals(listOf("Phone charger", "Cable"), kitItems(both))
        assertEquals(listOf("Tent", "Phone charger"), entries(trip))
        assertEquals(true, state.kit(work)!!.items.last().lastThing)
        assertEquals(listOf("Phone charger"), app.suggestItems(kit("New"), "charger").map { it.name })
    }

    @Test
    fun an_item_that_nothing_uses_any_more_is_gone() {
        val new = kit("New")
        app.addItem(trip, "Laptop")
        app.removeItem(trip, item("Laptop"))
        assertEquals(listOf("Laptop"), app.suggestItems(new, "laptop").map { it.name })
        app.setLastThing(item("Laptop"), true)
        app.deleteKit(work)
        assertEquals(emptyList(), app.suggestItems(new, "laptop"))
        app.addItem(new, "laptop")
        assertEquals(ItemState(item("laptop"), "laptop", lastThing = false), state.kit(new)!!.items.single())
    }

    // Duplicate notice

    @Test
    fun a_list_names_the_items_that_reach_it_more_than_once_and_from_where() {
        assertEquals(emptyList(), state.list(trip)!!.duplicates)
        val photos = kit("Photos", "Camera", "Charger", "Tent")
        app.addItem(always, "Tent")
        app.addKit(trip, work)
        app.addKit(trip, photos, optional = true)

        val duplicates = state.list(trip)!!.duplicates.associate { duplicate ->
            duplicate.item.name to duplicate.sources.map {
                when (it) {
                    DuplicateItem.Source.OwnItems -> "own"
                    is DuplicateItem.Source.Kit -> it.name
                }
            }
        }
        assertEquals(mapOf("Tent" to listOf("Always", "own", "Photos"), "Charger" to listOf("Work", "Photos")), duplicates)

        app.removeItem(photos, item("Charger"))
        app.removeKit(trip, photos)
        app.removeItem(trip, item("Tent"))
        assertEquals(emptyList(), state.list(trip)!!.duplicates)
    }

    @Test
    fun duplicates_do_not_stop_a_flashy() {
        app.addKit(trip, kit("Camping", "Tent"))
        app.start(trip)
        assertEquals(listOf("Tent", "Phone charger"), left(trip))
    }
}

class ItemRulesInMemoryTest : ItemRules(MemoryStorage())
class ItemRulesOnDiskTest : ItemRules(temporaryFileStorage())
