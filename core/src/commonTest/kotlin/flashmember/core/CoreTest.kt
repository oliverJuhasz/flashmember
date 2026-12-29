package flashmember.core

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** Time that only moves when a test says so. */
class TestClock(private var now: Instant = Instant.parse("2027-01-04T07:30:00Z")) : Clock {
    override fun now() = now
    fun pass(time: Duration) { now += time }
}

class MemoryStorage : Storage {
    private val documents = mutableMapOf<Document, String>()
    override fun read(document: Document) = documents[document]
    override fun write(document: Document, text: String) { documents[document] = text }
}

/**
 * The base of every test of the rules. Tests send actions to [app] and check its state, like the screens do,
 * and never look at how anything is stored. Each test class runs once with storage in memory and once with
 * the real storage, by way of a subclass that passes in the other one.
 */
abstract class CoreTest(private val storage: Storage) {
    val clock = TestClock()
    var app = Flashmember(storage, clock)
        private set

    /** Closes the app and opens it again, so that only what was stored is left. */
    fun restart() { app = Flashmember(storage, clock) }

    /** Clears away the example content. */
    fun startEmpty() {
        state.lists.forEach { app.deleteList(it.id) }
        state.kits.forEach { kit ->
            app.deleteKit(kit.id)
            state.kit(kit.id)?.items?.forEach { app.removeItem(kit.id, it.id) }
        }
    }

    val state get() = app.state.value
    val always get() = state.kits.single { it.isAlways }.id

    fun list(name: String, vararg items: String): ListId =
        app.createList(name)!!.also { id -> items.forEach { app.addItem(id, it) } }

    fun kit(name: String, vararg items: String): KitId =
        app.createKit(name)!!.also { id -> items.forEach { app.addItem(id, it) } }

    fun item(name: String): ItemId = state.kits.flatMap { it.items }
        .plus(state.lists.flatMap { it.entries }.filterIsInstance<EntryState.Item>().map { it.item })
        .first { it.name == name }.id

    fun entries(list: ListId): List<String> = state.list(list)!!.entries.map {
        when (it) {
            is EntryState.Item -> it.item.name
            is EntryState.Kit -> "[${it.name}]"
        }
    }

    fun flashy(list: ListId): FlashyState = state.flashies.getValue(list)
    fun left(list: ListId): List<String> = flashy(list).items.map { it.name }
    fun clear(list: ListId, vararg names: String) = names.forEach { name ->
        app.clear(list, flashy(list).items.single { it.name == name }.id)
    }
}
