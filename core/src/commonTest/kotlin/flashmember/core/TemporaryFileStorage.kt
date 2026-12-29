package flashmember.core

import kotlin.random.Random
import okio.FileSystem

/** The real storage, in a folder of its own. */
fun temporaryFileStorage() =
    FileStorage(FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "flashmember-test-${Random.nextLong().toULong()}")
