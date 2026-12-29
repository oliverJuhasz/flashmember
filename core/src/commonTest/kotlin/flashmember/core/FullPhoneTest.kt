package flashmember.core

import kotlin.test.Test
import kotlin.test.assertEquals
import okio.IOException

class FullPhoneTest {
    private class FullStorage : Storage {
        private val memory = MemoryStorage()
        var isFull = false
        override fun read(document: Document) = memory.read(document)
        override fun write(document: Document, text: String) {
            if (isFull) throw IOException("No space left")
            memory.write(document, text)
        }
    }

    private val storage = FullStorage()
    private val app = Flashmember(storage, TestClock())
    private val state get() = app.state.value
    private val list = state.lists.single().id

    @Test
    fun a_flashy_still_works_on_a_full_phone_and_is_stored_once_there_is_room() {
        storage.isFull = true
        app.start(list)
        app.clear(list, state.flashies.getValue(list).items.first().id)
        app.renameList(list, "Off we go")
        val left = state.flashies.getValue(list).items
        assertEquals("Wallet", left.first().name)
        assertEquals(false, state.isSaved)

        storage.isFull = false
        app.refresh()
        assertEquals(true, state.isSaved)
        val reopened = Flashmember(storage, TestClock()).state.value
        assertEquals(left, reopened.flashies.getValue(list).items)
        assertEquals("Off we go", reopened.lists.single().name)
    }

    @Test
    fun a_first_launch_on_a_full_phone_still_opens() {
        val fullFromTheStart = FullStorage().apply { isFull = true }
        assertEquals("Leaving home", Flashmember(fullFromTheStart, TestClock()).state.value.lists.single().name)
    }
}
