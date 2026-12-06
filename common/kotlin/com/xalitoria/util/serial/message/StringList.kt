package com.xalitoria.util.serial.message

import com.xalitoria.util.message.Pager
import com.xalitoria.util.message.Placeholderable
import kotlinx.serialization.Serializable

/**
 * Template for rendering a paged list with an optional [header], per-item [element] line, and optional [footer].
 */
@Serializable
data class StringList(
    val element: String,
    val header: String? = "&m-----------------------------------------------------",
    val footer: String? = "&m-----------------------------------------------------",
) {
    /** Renders the current page of [paginate], filling `{<prefix>index}`, `{<prefix>line}`, pager, and element placeholders. */
    fun <T> setPlaceholders(paginate: Pager<T>, prefix: String = ""): String = buildString {
        header?.let { append(paginate.setPlaceholders(it, prefix)).appendLine() }
        val page = paginate.currentPage
        val baseElement = paginate.setPlaceholders(element, prefix)
        val indexToken = "{${prefix}index}"
        val lineToken = "{${prefix}line}"
        val hasIndex = indexToken in baseElement
        val hasLine = lineToken in baseElement
        paginate.getPageIndexed(page).forEach { (i = first, v = second) ->
            var result = baseElement
            if (hasIndex || hasLine) {
                val number = (i + 1).toString()
                if (hasIndex) result = result.replace(indexToken, number)
                if (hasLine) result = result.replace(lineToken, number)
            }
            if (v is Placeholderable)
                result = v.setPlaceholders(result, prefix)
            append(result).appendLine()
        }
        footer?.let { append(paginate.setPlaceholders(it, prefix)).appendLine() }
    }
}
