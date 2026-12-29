package flashmember.core

import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okio.IOException

/**
 * All rules about lists, kits, items and flashies. Actions go in, and [state] shows the result right away.
 *
 * Actions must all come from one thread. An action that makes no sense, such as clearing an item that is
 * already cleared, does nothing.
 *
 * Time only moves on when something is called. [refresh] lets a flashy go that has expired or has ended.
 */
class Flashmember(private val storage: Storage, private val clock: Clock = Clock.System) {
    private var library: Library = loadLibrary()
    private var flashies: List<Flashy> = loadFlashies()

    /** Documents whose last write failed, for example because the phone is full. They are tried again. */
    private val unsaved = mutableSetOf<Document>()
    private val current: MutableStateFlow<FlashmemberState>

    val state: StateFlow<FlashmemberState>

    init {
        // What expired while the app was closed has to leave the storage too, or a longer kill time would revive it.
        val saved = flashies
        flashies = flashies.withoutGone(library)
        if (flashies != saved) save(Document.Flashies)
        if (storage.read(Document.Library) == null) save(Document.Library)
        current = MutableStateFlow(describe())
        state = current.asStateFlow()
    }

    /** Brings [state] up to date with the clock. */
    fun refresh() = change { }

    // Lists

    /** Returns null when [name] is blank. */
    fun createList(name: String): ListId? {
        if (name.isBlank()) return null
        val id = ListId(newId())
        change { library = library.copy(lists = library.lists + Library.Blueprint(id, name.tidied())) }
        return id
    }

    fun renameList(list: ListId, name: String) = change {
        if (name.isNotBlank()) library = library.editList(list) { it.copy(name = name.tidied()) }
    }

    /** Also throws away the list's flashy. */
    fun deleteList(list: ListId) = change {
        library = library.copy(lists = library.lists.filter { it.id != list })
        flashies = flashies.filter { it.listId != list }
    }

    fun addItem(list: ListId, name: String): AddResult {
        val entries = library.list(list)?.entries ?: return AddResult.NoName
        return addItem(name, isThere = { Library.Entry.OfItem(it) in entries }) { item ->
            library = library.editList(list) { it.copy(entries = it.entries + Library.Entry.OfItem(item)) }
        }
    }

    fun removeItem(list: ListId, item: ItemId) = change {
        library = library.editList(list) { it.copy(entries = it.entries - Library.Entry.OfItem(item)) }
    }

    /** The Always kit can't be added, because every list already has it. */
    fun addKit(list: ListId, kit: KitId, optional: Boolean = false) = change {
        if (kit == Library.Always || library.kit(kit) == null) return@change
        library = library.editList(list) { blueprint ->
            if (blueprint.entries.any { it is Library.Entry.OfKit && it.id == kit }) blueprint
            else blueprint.copy(entries = blueprint.entries + Library.Entry.OfKit(kit, optional))
        }
    }

    fun removeKit(list: ListId, kit: KitId) = change {
        library = library.editList(list) { blueprint ->
            blueprint.copy(entries = blueprint.entries.filterNot { it is Library.Entry.OfKit && it.id == kit })
        }
    }

    /** Whether [kit] waits to be picked on the day. This belongs to its place on this list, not to the kit. */
    fun setKitOptional(list: ListId, kit: KitId, optional: Boolean) = change {
        library = library.editList(list) { blueprint ->
            blueprint.copy(
                entries = blueprint.entries.map {
                    if (it is Library.Entry.OfKit && it.id == kit) it.copy(optional = optional) else it
                },
            )
        }
    }

    /** Moves the entry at position [from] to position [to]. */
    fun moveEntry(list: ListId, from: Int, to: Int) = change {
        library = library.editList(list) { it.copy(entries = it.entries.moved(from, to)) }
    }

    // Kits

    /** Returns null when [name] is blank. */
    fun createKit(name: String): KitId? {
        if (name.isBlank()) return null
        val id = KitId(newId())
        change { library = library.copy(kits = library.kits + Library.Kit(id, name.tidied())) }
        return id
    }

    fun renameKit(kit: KitId, name: String) = change {
        if (name.isNotBlank()) library = library.editKit(kit) { it.copy(name = name.tidied()) }
    }

    /** Also removes the kit from the lists that use it. The Always kit can't be deleted. */
    fun deleteKit(kit: KitId) = change {
        if (kit != Library.Always) library = library.removeKit(kit)
    }

    fun addItem(kit: KitId, name: String): AddResult {
        val items = library.kit(kit)?.items ?: return AddResult.NoName
        return addItem(name, isThere = { it in items }) { item ->
            library = library.editKit(kit) { it.copy(items = it.items + item) }
        }
    }

    fun removeItem(kit: KitId, item: ItemId) = change {
        library = library.editKit(kit) { it.copy(items = it.items - item) }
    }

    /** Moves the item at position [from] to position [to]. */
    fun moveItem(kit: KitId, from: Int, to: Int) = change {
        library = library.editKit(kit) { it.copy(items = it.items.moved(from, to)) }
    }

    // Items

    /** Existing items that match what is being typed and aren't on [list] themselves yet, best match first. */
    fun suggestItems(list: ListId, typed: String): List<ItemState> =
        suggestItems(typed, library.list(list)?.entries.orEmpty().mapNotNull { (it as? Library.Entry.OfItem)?.id })

    /** Existing items that match what is being typed and aren't in [kit] yet, best match first. */
    fun suggestItems(kit: KitId, typed: String): List<ItemState> =
        suggestItems(typed, library.kit(kit)?.items.orEmpty())

    /** Changes the item in every list and kit. */
    fun renameItem(item: ItemId, name: String): RenameResult {
        if (name.isBlank()) return RenameResult.NoName
        val existing = library.itemNamed(name)
        if (existing != null && existing.id != item) return RenameResult.NameTaken(existing.toState())
        change { library = library.editItem(item) { it.copy(name = name.tidied()) } }
        return RenameResult.Renamed
    }

    /** Every list and kit that has [item] gets [into] instead. If either was a last thing, the result is too. */
    fun mergeItems(item: ItemId, into: ItemId) = change {
        val both = library.items.count { it.id == item || it.id == into } == 2
        if (both) library = library.merge(item, into)
    }

    fun setLastThing(item: ItemId, lastThing: Boolean) = change {
        library = library.editItem(item) { it.copy(lastThing = lastThing) }
    }

    // Flashies

    /** Opens the list's active flashy, or starts one. */
    fun start(list: ListId): StartResult {
        change {
            val active = flashies.find { it.listId == list && it.ending == null }
            if (active != null) {
                flashies = flashies.map { if (it === active) it.touched() else it }
            } else {
                val started = library.list(list)?.let { Flashy.start(it, library, clock.now()) }
                flashies = flashies.filter { it.listId != list } + listOfNotNull(started)
            }
        }
        return if (flashies.any { it.listId == list }) StartResult.Opened else StartResult.NothingOnList
    }

    /** The person is looking at this flashy again, which counts as using it. */
    fun reopen(list: ListId) = changeFlashy(list) { it }

    fun clear(list: ListId, item: FlashyItemId) = changeFlashy(list) { it.clear(item) }

    /** Brings back the flashy if it was just thrown away, and otherwise the most recently cleared item. */
    fun undo(list: ListId): UndoResult {
        var result: UndoResult = UndoResult.NothingToUndo
        change {
            flashies = flashies.map { flashy ->
                val lastCleared = flashy.lastCleared
                when {
                    flashy.listId != list -> flashy
                    flashy.ending?.reason == Ending.Reason.Discarded -> {
                        result = UndoResult.NotDiscarded
                        flashy.copy(ending = null).touched()
                    }
                    lastCleared != null -> {
                        result = UndoResult.BroughtBack(lastCleared.name)
                        flashy.bringBack(lastCleared.id).copy(ending = null).touched()
                    }
                    else -> flashy.touched()
                }
            }
        }
        return result
    }

    fun pickKit(list: ListId, kit: KitId) = changeFlashy(list) { it.pick(kit) }

    /** Removes the items that only this kit brought in. */
    fun unpickKit(list: ListId, kit: KitId) = changeFlashy(list) { it.unpick(kit) }

    fun addOneOffItem(list: ListId, name: String): AddResult {
        if (name.isBlank()) return AddResult.NoName
        var result: AddResult = AddResult.NoName
        changeFlashy(list) { flashy ->
            val known = library.itemNamed(name)
            val typed = Flashy.Thing(known?.name ?: name.tidied(), known?.lastThing ?: false)
            val there = flashy.things().find { it.id == typed.id }
            when {
                there == null -> flashy.addOneOff(typed).also { result = AddResult.Added(typed.name) }
                there.id in flashy.cleared -> flashy.bringBack(there.id).also { result = AddResult.BroughtBack(there.name) }
                else -> flashy.also { result = AddResult.AlreadyThere(there.name) }
            }
        }
        return result
    }

    /** Adds a one-off item to the end of the list that the flashy was started from. */
    fun keepForNextTime(list: ListId, item: FlashyItemId) {
        refresh()
        val flashy = flashies.find { it.listId == list && it.ending == null }
        val oneOff = flashy?.oneOffs?.find { it.id == item } ?: return
        addItem(list, oneOff.name)
        changeFlashy(list) { it.copy(kept = it.kept + item) }
    }

    /** Throws the flashy away. For a few seconds, [undo] brings it back. */
    fun discard(list: ListId) = changeFlashy(list) { it.copy(ending = endingNow(Ending.Reason.Discarded)) }

    /** The person looked away, by leaving the app or the flashy, so what has ended is gone for good. */
    fun leave() = change { flashies = flashies.filter { it.ending == null } }

    // Settings

    /** How many hours a flashy may go untouched, for active flashies too. */
    fun setKillTime(hours: Int) = change { library = library.copy(killTimeHours = hours.coerceIn(KillTimeRange)) }

    // How it works inside

    private fun change(action: () -> Unit) {
        val libraryBefore = library
        val flashiesBefore = flashies
        flashies = flashies.withoutGone(library)
        action()
        library = library.withoutUnusedItems()
        flashies = flashies.withoutGone(library)
        if (library != libraryBefore || Document.Library in unsaved) save(Document.Library)
        if (flashies != flashiesBefore || Document.Flashies in unsaved) save(Document.Flashies)
        current.value = describe()
    }

    /** For everything done to an active flashy. It counts as touching it, and may finish it. */
    private fun changeFlashy(list: ListId, action: (Flashy) -> Flashy) = change {
        flashies = flashies.map { flashy ->
            if (flashy.listId != list || flashy.ending != null) return@map flashy
            val changed = action(flashy).touched()
            if (changed.isFinished && changed.ending == null) changed.copy(ending = endingNow(Ending.Reason.Finished)) else changed
        }
    }

    private fun addItem(name: String, isThere: (ItemId) -> Boolean, add: (ItemId) -> Unit): AddResult {
        if (name.isBlank()) return AddResult.NoName
        val known = library.itemNamed(name)
        if (known != null && isThere(known.id)) return AddResult.AlreadyThere(known.name)
        val item = known ?: Library.Item(ItemId(newId()), name.tidied())
        change {
            if (known == null) library = library.copy(items = library.items + item)
            add(item.id)
        }
        return AddResult.Added(item.name)
    }

    private fun suggestItems(typed: String, alreadyThere: List<ItemId>): List<ItemState> {
        val wanted = typed.comparable()
        if (wanted.isEmpty()) return emptyList()
        return library.items
            .filter { it.id !in alreadyThere && wanted in it.name.comparable() }
            .sortedWith(compareBy({ !it.name.comparable().startsWith(wanted) }, { it.name.comparable() }))
            .map { it.toState() }
    }

    private fun Flashy.touched() = copy(lastTouched = clock.now().toEpochMilliseconds())

    private fun endingNow(reason: Ending.Reason) = Ending(reason, clock.now() + UndoTimeAfterEnding)

    private fun Flashy.expiry(library: Library): Instant =
        Instant.fromEpochMilliseconds(lastTouched) + library.killTimeHours.hours

    /** Worked out from the time of last use, so it doesn't matter whether the phone was on. */
    private fun List<Flashy>.withoutGone(library: Library): List<Flashy> {
        val now = clock.now()
        return filter { flashy -> flashy.ending?.let { now < it.until } ?: (now < flashy.expiry(library)) }
    }

    private fun Library.Item.toState() = ItemState(id, name, lastThing)

    private fun describe(): FlashmemberState {
        val itemStates = library.items.associate { it.id to it.toState() }
        fun items(ids: List<ItemId>) = ids.map { itemStates.getValue(it) }
        val kits = library.kits.associateBy { it.id }
        val always = kits.getValue(Library.Always)

        fun duplicates(list: Library.Blueprint): List<DuplicateItem> {
            val sources = linkedMapOf<ItemId, List<DuplicateItem.Source>>()
            fun reached(item: ItemId, source: DuplicateItem.Source) { sources[item] = sources[item].orEmpty() + source }
            fun reached(kit: Library.Kit) = kit.items.forEach { reached(it, DuplicateItem.Source.Kit(kit.id, kit.name)) }
            reached(always)
            list.entries.forEach { entry ->
                when (entry) {
                    is Library.Entry.OfItem -> reached(entry.id, DuplicateItem.Source.OwnItems)
                    is Library.Entry.OfKit -> reached(kits.getValue(entry.id))
                }
            }
            return sources.filterValues { it.size > 1 }.map { (item, from) -> DuplicateItem(itemStates.getValue(item), from) }
        }

        val active = flashies.filter { it.ending == null }
        return FlashmemberState(
            lists = library.lists.map { list ->
                ListState(
                    id = list.id,
                    name = list.name,
                    entries = list.entries.map { entry ->
                        when (entry) {
                            is Library.Entry.OfItem -> EntryState.Item(itemStates.getValue(entry.id))
                            is Library.Entry.OfKit -> kits.getValue(entry.id).let {
                                EntryState.Kit(it.id, it.name, items(it.items), entry.optional)
                            }
                        }
                    },
                    duplicates = duplicates(list),
                    itemsLeft = active.find { it.listId == list.id }?.toState()?.items?.size,
                )
            },
            kits = (listOf(always) + library.kits.filter { it.id != Library.Always }).map { kit ->
                KitState(
                    id = kit.id,
                    name = kit.name,
                    items = items(kit.items),
                    isAlways = kit.id == Library.Always,
                    usedBy = library.lists
                        .filter { list -> list.entries.any { it is Library.Entry.OfKit && it.id == kit.id } }
                        .map { ListName(it.id, it.name) },
                )
            },
            flashies = flashies.associate { it.listId to it.toState() },
            killTimeHours = library.killTimeHours,
            nextExpiry = active.minOfOrNull { it.expiry(library) },
            isSaved = unsaved.isEmpty(),
        )
    }

    /**
     * Only a first launch has no library yet. After a restored backup it is there, so no examples are added.
     * A library that can't be read is an error, because starting over would overwrite the person's own lists.
     */
    private fun loadLibrary(): Library {
        storage.read(Document.Library)?.let { return json.decodeFromString(Library.serializer(), it) }
        return exampleLibrary(::newId)
    }

    /** Unreadable flashies are given up, because they are disposable and the app must still open. */
    private fun loadFlashies(): List<Flashy> = try {
        storage.read(Document.Flashies)?.let { json.decodeFromString(ListSerializer(Flashy.serializer()), it) }.orEmpty()
    } catch (_: SerializationException) {
        emptyList()
    }

    /** Goes on without saving when that fails, because a flashy is still useful on a full phone. */
    private fun save(document: Document) {
        val text = when (document) {
            Document.Library -> json.encodeToString(Library.serializer(), library)
            Document.Flashies -> json.encodeToString(ListSerializer(Flashy.serializer()), flashies.filter { it.ending == null })
        }
        try {
            storage.write(document, text)
            unsaved -= document
        } catch (_: IOException) {
            unsaved += document
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun newId() = Uuid.random().toString()

    companion object {
        val KillTimeRange = 1..24 * 30

        /** How long a flashy that finished or was thrown away can still be brought back. */
        val UndoTimeAfterEnding = 5.seconds

        private val json = Json { ignoreUnknownKeys = true }
    }
}
