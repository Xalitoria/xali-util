package com.xalitoria.util.strings

import kotlin.math.max

/**
 * Where a view of a paged list is, for its header and footer: `{previous_page}`, `{current_page}`, `{next_page}`, `{last_page}`,
 * `{per_page}` and `{elements}`, the names a [Pager] fills in too. A [Pager] holds the whole list; this holds only the counts, so a
 * page that a database cut out itself has the same names as one that was cut out in memory.
 *
 * A message takes it through [SafeFiller.fillPage], which also fills `{command}` for clickable page buttons:
 *
 * ```yaml
 * header: "Top players ({current_page}/{last_page}) <click:run_command:'/{command} {next_page}'>>></click>"
 * ```
 */
data class PageMeta(
    val currentPage: Int,
    val lastPage: Int,
    val perPage: Int,
    val elements: Long,
) : Placeholderable {
    val previousPage: Int get() = max(currentPage - 1, 1)
    val nextPage: Int get() = (currentPage + 1).coerceAtMost(max(lastPage, 1))

    /** How many elements come before this page: what a query skips. */
    val offset: Long get() = (currentPage - 1).coerceAtLeast(0).toLong() * perPage

    /** The names and values, to set on a [LocalizedPlaceholders]. */
    fun values(): Array<Pair<String, Any?>> = arrayOf(
        "previous_page" to previousPage,
        "current_page" to currentPage,
        "next_page" to nextPage,
        "last_page" to lastPage,
        "per_page" to perPage,
        "elements" to elements,
    )

    override fun setPlaceholders(message: String, prefix: String): String =
        LocalizedPlaceholders().with(*values()).fill(message, prefix)

    companion object {
        /** The page [page] of [elements] things, [perPage] to a page. A page outside the list is the nearest one in it. */
        fun of(elements: Long, page: Int, perPage: Int): PageMeta {
            require(perPage > 0) { ValidationMessages.PER_PAGE_POSITIVE }
            val total = elements.coerceAtLeast(0)
            val last = if (total == 0L) 1 else ((total - 1) / perPage + 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            return PageMeta(page.coerceIn(1, last), last, perPage, total)
        }

        /** The page [page] of [pager]. */
        fun of(pager: Pager<*>, page: Int = pager.currentPage): PageMeta =
            of(pager.elements.size.toLong(), page, pager.perPage)
    }
}
