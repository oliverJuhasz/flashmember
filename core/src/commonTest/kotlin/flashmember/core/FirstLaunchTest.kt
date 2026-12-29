package flashmember.core

import kotlin.test.Test
import kotlin.test.assertEquals

abstract class FirstLaunchRules(private val storage: Storage) : CoreTest(storage) {
    @Test
    fun a_new_person_finds_an_example_they_can_start_right_away() {
        val list = state.lists.single()
        assertEquals("Leaving home", list.name)
        assertEquals(listOf("Always", "Cold weather", "Work"), state.kits.map { it.name })
        assertEquals(listOf("Phone", "Wallet", "Keys"), state.kit(always)!!.items.map { it.name })
        app.start(list.id)
        assertEquals(listOf("Cold weather", "Work"), flashy(list.id).optionalKits.map { it.name })
        assertEquals("Lock the door", left(list.id).last())
    }

    @Test
    fun the_examples_never_come_back() {
        startEmpty()
        restart()
        assertEquals(emptyList(), state.lists)
        assertEquals(listOf("Always"), state.kits.map { it.name })
        assertEquals(emptyList(), state.kits.single().items)
    }

    @Test
    fun a_restored_backup_brings_back_lists_but_no_flashies_and_no_examples() {
        startEmpty()
        val pool = list("Pool", "Towel")
        app.setKillTime(20)
        app.start(pool)

        val newPhone = MemoryStorage()
        newPhone.write(Document.Library, storage.read(Document.Library)!!)
        val restored = Flashmember(newPhone, clock).state.value
        assertEquals(listOf("Pool"), restored.lists.map { it.name })
        assertEquals(20, restored.killTimeHours)
        assertEquals(emptyMap(), restored.flashies)
    }
}

class FirstLaunchRulesInMemoryTest : FirstLaunchRules(MemoryStorage())
class FirstLaunchRulesOnDiskTest : FirstLaunchRules(temporaryFileStorage())
