package flashmember.core

/** What a new person finds on the first launch. It is ordinary content from then on. */
internal fun exampleLibrary(newId: () -> String): Library {
    val items = mutableListOf<Library.Item>()
    fun item(name: String, lastThing: Boolean = false) =
        Library.Item(ItemId(newId()), name, lastThing).also { items += it }.id

    fun kit(name: String, vararg names: String) = Library.Kit(KitId(newId()), name, names.map { item(it) })

    val always = Library.Kit(Library.Always, "Always", listOf("Phone", "Wallet", "Keys").map { item(it) })
    val coldWeather = kit("Cold weather", "Gloves", "Scarf", "Hat")
    val work = kit("Work", "Laptop", "Laptop charger", "Badge")
    val leavingHome = Library.Blueprint(
        ListId(newId()),
        "Leaving home",
        listOf(
            Library.Entry.OfItem(item("Water bottle")),
            Library.Entry.OfKit(coldWeather.id, optional = true),
            Library.Entry.OfKit(work.id, optional = true),
            Library.Entry.OfItem(item("Turn off the lights")),
            Library.Entry.OfItem(item("Lock the door", lastThing = true)),
        ),
    )
    return Library(items, listOf(always, coldWeather, work), listOf(leavingHome))
}
