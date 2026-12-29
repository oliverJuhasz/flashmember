package flashmember.core

import kotlin.jvm.JvmInline
import kotlin.time.Instant
import kotlinx.serialization.Serializable

@Serializable @JvmInline value class ListId(val value: String)
@Serializable @JvmInline value class KitId(val value: String)
@Serializable @JvmInline value class ItemId(val value: String)

/** Identifies an item within one flashy. A flashy is a copy, so this is unrelated to [ItemId]. */
@Serializable @JvmInline value class FlashyItemId(val value: String)

/** Everything the screens and widgets show. */
data class FlashmemberState(
    val lists: List<ListState>,
    /** The Always kit comes first. */
    val kits: List<KitState>,
    /** Every flashy, including those in their last seconds, by the list it was started from. */
    val flashies: Map<ListId, FlashyState>,
    val killTimeHours: Int,
    /** When the next active flashy expires if nobody touches it, or null without active flashies. */
    val nextExpiry: Instant?,
    /** False while the phone refuses to store changes, which are then lost when the app closes. */
    val isSaved: Boolean,
) {
    fun list(id: ListId): ListState? = lists.find { it.id == id }
    fun kit(id: KitId): KitState? = kits.find { it.id == id }

    /** The kits that can still be added to [list]. */
    fun kitsToAdd(list: ListState): List<KitState> =
        kits.filter { kit -> !kit.isAlways && list.entries.none { it is EntryState.Kit && it.id == kit.id } }
}

data class ItemState(val id: ItemId, val name: String, val lastThing: Boolean)

data class ListState(
    val id: ListId,
    val name: String,
    /** The list's own items and kits, in order. The Always kit is part of every list and is not repeated here. */
    val entries: List<EntryState>,
    val duplicates: List<DuplicateItem>,
    /**
     * How many items the active flashy has left, or null when the list has no active flashy. Zero means that
     * the flashy still waits for the first optional kit to be picked.
     */
    val itemsLeft: Int?,
)

sealed interface EntryState {
    data class Item(val item: ItemState) : EntryState
    data class Kit(val id: KitId, val name: String, val items: List<ItemState>, val optional: Boolean) : EntryState
}

data class KitState(
    val id: KitId,
    val name: String,
    val items: List<ItemState>,
    val isAlways: Boolean,
    /** The lists this kit was added to. Empty for the Always kit, which is part of every list. */
    val usedBy: List<ListName>,
)

data class ListName(val id: ListId, val name: String)

/** An item that reaches a list more than once. */
data class DuplicateItem(val item: ItemState, val sources: List<Source>) {
    sealed interface Source {
        data object OwnItems : Source
        data class Kit(val id: KitId, val name: String) : Source
    }
}

data class FlashyState(
    val listId: ListId,
    val name: String,
    /** The items that are left, in order. */
    val items: List<FlashyItemState>,
    val clearedCount: Int,
    val optionalKits: List<OptionalKitState>,
    /** Set during the few seconds in which a flashy that just ended can still be brought back. */
    val ending: Ending?,
) {
    val canUndo: Boolean get() = clearedCount > 0 || ending != null
}

data class FlashyItemState(
    val id: FlashyItemId,
    val name: String,
    val lastThing: Boolean,
    val oneOff: Boolean,
    /** Whether this one-off item was kept for next time. */
    val kept: Boolean,
)

data class OptionalKitState(val id: KitId, val name: String, val picked: Boolean)

data class Ending(val reason: Reason, val until: Instant) {
    enum class Reason { Finished, Discarded }
}

enum class StartResult {
    /** The list's flashy is there, either new or the one that was already active. */
    Opened,

    /** The list would produce no items, so there is no flashy. */
    NothingOnList,
}

sealed interface UndoResult {
    data class BroughtBack(val name: String) : UndoResult
    data object NotDiscarded : UndoResult
    data object NothingToUndo : UndoResult
}

sealed interface AddResult {
    data class Added(val name: String) : AddResult
    data class AlreadyThere(val name: String) : AddResult

    /** The item was cleared from the flashy and is back. */
    data class BroughtBack(val name: String) : AddResult
    data object NoName : AddResult
}

sealed interface RenameResult {
    data object Renamed : RenameResult
    data object NoName : RenameResult

    /** Nothing changed yet, because [existing] already has this name. The two can be merged. */
    data class NameTaken(val existing: ItemState) : RenameResult
}
