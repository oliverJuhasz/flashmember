package flashmember.core

import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * One disposable checklist. It is a copy of everything it needs from the library, optional kits included,
 * so that nothing changes under the person's hands while they use it.
 */
@Serializable
internal data class Flashy(
    val listId: ListId,
    val name: String,
    /** The Always kit's items and then the list's own, with its included kits in their places. */
    val base: List<Thing>,
    val optionalKits: List<OptionalKit>,
    /** In the order they were picked. */
    val picked: List<KitId> = emptyList(),
    val oneOffs: List<Thing> = emptyList(),
    val kept: Set<FlashyItemId> = emptySet(),
    /** Most recently cleared last. It may hold items of a kit that has been unpicked since. */
    val cleared: List<FlashyItemId> = emptyList(),
    val lastTouched: Long,
    /** Not saved, because an ended flashy is gone as soon as the app is. */
    @Transient val ending: Ending? = null,
) {
    @Serializable
    data class Thing(val name: String, val lastThing: Boolean) {
        val id: FlashyItemId get() = FlashyItemId(name.comparable())
    }

    @Serializable
    data class OptionalKit(val id: KitId, val name: String, val items: List<Thing>)

    private fun fromList(): List<Thing> =
        base + picked.flatMap { id -> optionalKits.first { it.id == id }.items }

    /** Everything on the flashy in order, cleared or not. A duplicate only counts at its first position. */
    fun things(): List<Thing> {
        val (last, others) = (fromList() + oneOffs).distinctBy { it.id }.partition { it.lastThing }
        return others + last
    }

    private fun left(): List<Thing> = things().filter { it.id !in cleared }

    /** The cleared items that undo can bring back, most recent last. */
    private fun undoable(): List<FlashyItemId> = things().mapTo(mutableSetOf()) { it.id }.let { here -> cleared.filter { it in here } }

    fun clear(id: FlashyItemId): Flashy =
        if (left().none { it.id == id }) this else copy(cleared = cleared + id)

    val lastCleared: Thing? get() = undoable().lastOrNull()?.let { id -> things().first { it.id == id } }

    fun bringBack(id: FlashyItemId): Flashy = copy(cleared = cleared - id)

    fun pick(id: KitId): Flashy =
        if (id in picked || optionalKits.none { it.id == id }) this else copy(picked = picked + id)

    fun unpick(id: KitId): Flashy = copy(picked = picked - id)

    fun addOneOff(thing: Thing): Flashy = copy(oneOffs = oneOffs + thing, cleared = cleared - thing.id)

    /** A flashy without any items, such as one with only optional kits, hasn't finished: it hasn't begun. */
    val isFinished: Boolean get() = left().isEmpty() && undoable().isNotEmpty()

    fun toState(): FlashyState {
        val fromList = fromList().mapTo(mutableSetOf()) { it.id }
        return FlashyState(
            listId = listId,
            name = name,
            items = left().map {
                FlashyItemState(it.id, it.name, it.lastThing, oneOff = it.id !in fromList, kept = it.id in kept)
            },
            clearedCount = undoable().size,
            optionalKits = optionalKits.map { OptionalKitState(it.id, it.name, picked = it.id in picked) },
            ending = ending,
        )
    }

    companion object {
        /** A flashy for [list], or null when it would never have any items. */
        fun start(list: Library.Blueprint, library: Library, now: Instant): Flashy? {
            fun thing(id: ItemId) = library.item(id).let { Thing(it.name, it.lastThing) }
            fun things(id: KitId) = library.kit(id)?.items.orEmpty().map(::thing)

            val own = list.entries.flatMap { entry ->
                when (entry) {
                    is Library.Entry.OfItem -> listOf(thing(entry.id))
                    is Library.Entry.OfKit -> if (entry.optional) emptyList() else things(entry.id)
                }
            }
            val optionalKits = list.entries
                .filterIsInstance<Library.Entry.OfKit>()
                .filter { it.optional }
                .mapNotNull { entry -> library.kit(entry.id) }
                .map { OptionalKit(it.id, it.name, things(it.id)) }
                .filter { it.items.isNotEmpty() }
            val base = things(Library.Always) + own
            if (base.isEmpty() && optionalKits.isEmpty()) return null
            return Flashy(list.id, list.name, base, optionalKits, lastTouched = now.toEpochMilliseconds())
        }
    }
}
