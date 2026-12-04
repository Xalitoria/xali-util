package com.xalitoria.util.kotlin

/**
 * Puts [element] in this collection when [state] is `true`, takes it out when `false`, and does the other of the two
 * than what it is now when `null`. The result is the state asked for, which is also whether the element is in it: it is
 * added only if it is not there already, and all of its copies are removed from a list that held several.
 */
fun <T> MutableCollection<T>.toggle(element: T, state: Boolean? = null): Boolean {
    val result = state ?: !contains(element)
    if (result) {
        if (!contains(element)) add(element)
    } else {
        while (remove(element)) continue
    }
    return result
}

/** Whether this text is what [query] is after, ignoring case: it starts with a one-letter query, and contains a longer one. */
fun String.matchesQuery(query: String): Boolean =
    if (query.length <= 1) startsWith(query, ignoreCase = true) else contains(query, ignoreCase = true)

/** The strings that match [query], for tab completion (see [matchesQuery]). */
fun Collection<String>.stringFilter(query: String): List<String> = filter { it.matchesQuery(query) }

/** The strings [task] makes of the elements that match [query]; an element it makes nothing of is left out. */
inline fun <T> Collection<T>.stringFilter(query: String, task: (T) -> String?): List<String> =
    mapNotNull(task).filter { it.matchesQuery(query) }
