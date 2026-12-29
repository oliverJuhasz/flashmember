package flashmember.core

private val whitespace = Regex("\\s+")

/** The name as it is kept: without surrounding spaces and without double spaces inside. */
internal fun String.tidied(): String = trim().replace(whitespace, " ")

/** What two names are compared by, so that "charger" and " Charger" are the same item. */
internal fun String.comparable(): String = tidied().lowercase()
