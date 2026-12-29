package flashmember.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What stays: lists, kits, items and settings. */
@Serializable
internal data class Library(
    val items: List<Item> = emptyList(),
    val kits: List<Kit> = listOf(Kit(Always, "Always")),
    val lists: List<Blueprint> = emptyList(),
    val killTimeHours: Int = DefaultKillTimeHours,
) {
    @Serializable
    data class Item(val id: ItemId, val name: String, val lastThing: Boolean = false)

    @Serializable
    data class Kit(val id: KitId, val name: String, val items: List<ItemId> = emptyList())

    /** A list. It has another name here only because Kotlin already has a List. */
    @Serializable
    data class Blueprint(val id: ListId, val name: String, val entries: List<Entry> = emptyList())

    @Serializable
    sealed interface Entry {
        @Serializable @SerialName("item")
        data class OfItem(val id: ItemId) : Entry

        @Serializable @SerialName("kit")
        data class OfKit(val id: KitId, val optional: Boolean = false) : Entry
    }

    fun item(id: ItemId): Item = items.first { it.id == id }
    fun itemNamed(name: String): Item? = name.comparable().let { wanted -> items.find { it.name.comparable() == wanted } }
    fun kit(id: KitId): Kit? = kits.find { it.id == id }
    fun list(id: ListId): Blueprint? = lists.find { it.id == id }

    fun editList(id: ListId, edit: (Blueprint) -> Blueprint) =
        copy(lists = lists.map { if (it.id == id) edit(it) else it })

    fun editKit(id: KitId, edit: (Kit) -> Kit) =
        copy(kits = kits.map { if (it.id == id) edit(it) else it })

    fun editItem(id: ItemId, edit: (Item) -> Item) =
        copy(items = items.map { if (it.id == id) edit(it) else it })

    fun removeKit(id: KitId) = copy(
        kits = kits.filter { it.id != id },
        lists = lists.map { list -> list.copy(entries = list.entries.filter { it != Entry.OfKit(id, true) && it != Entry.OfKit(id, false) }) },
    )

    /** Every place that had [from] gets [into] instead. A place that had both keeps the first position. */
    fun merge(from: ItemId, into: ItemId): Library {
        fun swap(id: ItemId) = if (id == from) into else id
        val lastThing = item(from).lastThing || item(into).lastThing
        return copy(
            kits = kits.map { kit -> kit.copy(items = kit.items.map(::swap).distinct()) },
            lists = lists.map { list ->
                list.copy(entries = list.entries.map { if (it is Entry.OfItem) Entry.OfItem(swap(it.id)) else it }.distinct())
            },
        ).editItem(into) { it.copy(lastThing = lastThing) }
    }

    /** Leaves out the items that no list or kit uses any more. */
    fun withoutUnusedItems(): Library {
        val used = kits.flatMapTo(mutableSetOf()) { it.items }
        lists.forEach { list -> list.entries.forEach { if (it is Entry.OfItem) used += it.id } }
        return if (items.all { it.id in used }) this else copy(items = items.filter { it.id in used })
    }

    companion object {
        /** The Always kit has the same id everywhere, so that it can never exist twice. */
        val Always = KitId("always")
        const val DefaultKillTimeHours = 12
    }
}

internal fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
