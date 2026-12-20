package com.xalitoria.util.strings

import kotlin.math.ceil

/** 1-based paginator over [elements] with [perPage] items per page and [Placeholderable] page-metadata support. */
class Pager<T>(
    val perPage: Int = 10,
    var currentPage: Int = 1,
    vararg val elements: T,
) : Placeholderable {
    init {
        require(perPage > 0) { ValidationMessages.PER_PAGE_POSITIVE }
    }

    /** Total number of pages (at least 1 even when [elements] is empty). */
    val totalPages: Int = if (elements.isEmpty()) 1 else ceil(elements.size.toFloat() / perPage).toInt()

    /**
     * @param page The page number to get the range for; clamped to `1..totalPages`.
     * @return The 0-based index range for [page].
     */
    fun getRange(page: Int = currentPage): IntRange {
        val startIndex = (page.coerceIn(1, totalPages) - 1) * perPage
        return startIndex..<minOf(startIndex + perPage, elements.size)
    }

    /** Returns the elements belonging to [page]. */
    fun getPage(page: Int = currentPage): List<T> = getRange(page).map { elements[it] }

    /**
     * Note: sort elements before creating a [Pager] instance.
     */
    fun getPageIndexed(page: Int = currentPage): List<Pair<Int, T>> = getRange(page).map { it to elements[it] }

    override fun setPlaceholders(message: String, prefix: String): String {
        if ('{' !in message) return message
        val clamped = currentPage.coerceIn(1, totalPages)
        return message
            .replace("{${prefix}previous_page}", (clamped - 1).coerceAtLeast(1).toString())
            .replace("{${prefix}current_page}", clamped.toString())
            .replace("{${prefix}next_page}", (clamped + 1).coerceAtMost(totalPages).toString())
            .replace("{${prefix}last_page}", totalPages.toString())
            .replace("{${prefix}per_page}", perPage.toString())
            .replace("{${prefix}elements}", elements.size.toString())
    }
}
