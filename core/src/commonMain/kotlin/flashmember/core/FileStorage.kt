package flashmember.core

import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import okio.buffer

/** The real storage: one file per document in [directory]. */
class FileStorage(private val directory: Path) : Storage {
    constructor(directory: String) : this(directory.toPath())

    private val files = FileSystem.SYSTEM

    override fun read(document: Document): String? {
        val file = directory / document.fileName
        if (!files.exists(file)) return null
        return files.read(file) { readUtf8() }
    }

    /**
     * Writes next to the old file and then swaps them, so that a crash halfway leaves the old text.
     *
     * The library is also forced onto the disk, because losing it would hurt. Flashies are written on
     * every swipe, where that wait would be noticeable, and they are disposable.
     */
    override fun write(document: Document, text: String) {
        files.createDirectories(directory)
        val file = directory / document.fileName
        val draft = directory / "${document.fileName}.new"
        files.delete(draft, mustExist = false)
        files.openReadWrite(draft).use { handle ->
            handle.sink().buffer().use { it.writeUtf8(text) }
            if (document == Document.Library) handle.flush()
        }
        files.atomicMove(draft, file)
    }
}
