package com.xalitoria.util.strings

import java.time.Instant
import java.util.Locale

/**
 * Fills the `{name}`s of a message template from a language file, with every text value made [verbatim] on its way in.
 *
 * A message is read as MiniMessage and color codes when it is sent, and the name of an item, a player or a reason is what
 * players typed, so a value that was not made safe could carry a click action of its own (an item renamed to
 * `<click:run_command:/op me>`). Numbers and times are not text and are written by the language (see [LocalizedPlaceholders]).
 * The templates are the admin's and keep their colors. Never build a message by concatenating player text: fill a template.
 *
 * A value that is formatted text the admin wrote (a tag's own `display`, say) is passed to [fillExcept] under a name that
 * is left out, and keeps its colors.
 */
class SafeFiller(val locale: Locale, words: TimeWords = TimeWords()) {
    private val base = LocalizedPlaceholders(locale, words)

    /** [template] with [values] filled in, every text value made verbatim. */
    fun fill(template: String, vararg values: Pair<String, Any?>): String = fillExcept(template, emptySet(), *values)

    /** Every line of [templates] filled in. */
    fun fill(templates: List<String>, vararg values: Pair<String, Any?>): List<String> = fillExcept(templates, emptySet(), *values)

    /** [template] with [values] filled in, every text value made verbatim except those named in [rawKeys]. */
    fun fillExcept(template: String, rawKeys: Set<String>, vararg values: Pair<String, Any?>): String {
        if (values.isEmpty() || '{' !in template) return template
        val lookup: Map<String, Any?>? = if (values.size > 16) buildMap(values.size) { for (p in values) put(p.first, p.second) } else null
        return base.fillResolved(template, postFormat = { key, fmt, formatted -> sanitizeFormatted(key, fmt, formatted, rawKeys) }) { key, fmt ->
            if (lookup != null) {
                if (key !in lookup) return@fillResolved LocalizedPlaceholders.MISSING
                sanitize(key, fmt, lookup[key], rawKeys)
            } else {
                var i = values.size - 1
                while (i >= 0) {
                    if (values[i].first == key) return@fillResolved sanitize(key, fmt, values[i].second, rawKeys)
                    i--
                }
                LocalizedPlaceholders.MISSING
            }
        }
    }

    /** Every line of [templates] filled in, as [fillExcept] does. */
    fun fillExcept(templates: List<String>, rawKeys: Set<String>, vararg values: Pair<String, Any?>): List<String> {
        if (templates.isEmpty() || values.isEmpty()) return templates
        val raw = buildMap<String, Any?>(values.size) { for (p in values) put(p.first, p.second) }
        val sanitized = HashMap<String, Any?>(values.size)
        val post: (String, String, String) -> String = { key, fmt, formatted -> sanitizeFormatted(key, fmt, formatted, rawKeys) }
        return templates.map { template ->
            if ('{' !in template) template
            else base.fillResolved(template, postFormat = post) { key, fmt ->
                if (key !in raw) LocalizedPlaceholders.MISSING
                else if (fmt == "lower" || fmt == "upper") sanitize(key, fmt, raw[key], rawKeys)
                else sanitized.getOrPut(key) { sanitize(key, "", raw[key], rawKeys) }
            }
        }
    }

    /**
     * [template] with the names of [page] (see [PageMeta]), `{command}` and [values] filled in. [command] is the command that shows this
     * list without the page, as in `<click:run_command:'/{command} {next_page}'>`; what could end that quoted argument is taken
     * out of it.
     */
    fun fillPage(template: String, page: PageMeta, command: String, vararg values: Pair<String, Any?>): String =
        fillPageExcept(template, emptySet(), page, command, *values)

    /** As [fillPage], with the values named in [rawKeys] kept as formatted text, as [fillExcept] does. */
    fun fillPageExcept(
        template: String,
        rawKeys: Set<String>,
        page: PageMeta,
        command: String,
        vararg values: Pair<String, Any?>,
    ): String {
        if ('{' !in template) return template
        var safeCommand: String? = null
        val lookup: Map<String, Any?>? = if (values.size > 16) buildMap(values.size) { for (p in values) put(p.first, p.second) } else null
        val post: (String, String, String) -> String = { key, fmt, formatted ->
            if (key == "command") formatted.filterNot { it in UNQUOTABLE } else sanitizeFormatted(key, fmt, formatted, rawKeys)
        }
        return base.fillResolved(template, postFormat = post) { key, fmt ->
            // Explicit [values] override "command" and [page] fields, matching the old array order.
            if (lookup != null) {
                if (key in lookup) {
                    val v = lookup[key]
                    return@fillResolved if (key == "command") v?.toString()?.filterNot { it in UNQUOTABLE } else sanitize(key, fmt, v, rawKeys)
                }
            } else {
                var i = values.size - 1
                while (i >= 0) {
                    if (values[i].first == key) {
                        val v = values[i].second
                        return@fillResolved if (key == "command") v?.toString()?.filterNot { it in UNQUOTABLE } else sanitize(key, fmt, v, rawKeys)
                    }
                    i--
                }
            }
            when (key) {
                "command" -> safeCommand ?: command.filterNot { it in UNQUOTABLE }.also { safeCommand = it }
                "previous_page" -> page.previousPage
                "current_page" -> page.currentPage
                "next_page" -> page.nextPage
                "last_page" -> page.lastPage
                "per_page" -> page.perPage
                "elements" -> page.elements
                else -> LocalizedPlaceholders.MISSING
            }
        }
    }

    private fun sanitizeFormatted(name: String, format: String, formatted: String, rawKeys: Set<String>): String =
        if (name !in rawKeys && (format == "lower" || format == "upper")) formatted.verbatim() else formatted

    private fun sanitize(name: String, format: String, value: Any?, rawKeys: Set<String>): Any? {
        // Anything that is not a number or a time is written with its toString(), which is text like any other.
        if (value == null || value is Number || value is Instant || name in rawKeys) return value
        val text = value.toString()
        // For case transforms, defer tag escaping until [sanitizeFormatted] so `<` and trailing `\` are escaped only once.
        return if (format == "lower" || format == "upper") text.stripFormatting() else text.verbatim()
    }

    private companion object {
        const val UNQUOTABLE = "'\"\\<>\r\n&§{}"
    }
}
