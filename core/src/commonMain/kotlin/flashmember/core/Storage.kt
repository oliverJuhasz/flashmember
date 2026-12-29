package flashmember.core

/** Keeps the core's data between runs. The core decides what is in a document; storage only holds the text. */
interface Storage {
    fun read(document: Document): String?

    /** Throws an okio.IOException when the text can't be kept. What was there before must then still be there. */
    fun write(document: Document, text: String)
}

enum class Document(val fileName: String) {
    /** Lists, kits, items and settings: what stays. This is the only document that belongs in a backup. */
    Library("library.json"),

    /** Active flashies: what goes away. */
    Flashies("flashies.json"),
}
