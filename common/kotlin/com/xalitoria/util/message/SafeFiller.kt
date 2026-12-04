package com.xalitoria.util.message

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
    fun fill(template: String, vararg values: Pair<String, Any?>): String = base.with(*safe(values)).fill(template)

    /** Every line of [templates] filled in. */
    fun fill(templates: List<String>, vararg values: Pair<String, Any?>): List<String> {
        val bound = base.with(*safe(values))
        return templates.map(bound::fill)
    }

    /** [template] with [values] filled in, every text value made verbatim except those named in [rawKeys]. */
    fun fillExcept(template: String, rawKeys: Set<String>, vararg values: Pair<String, Any?>): String =
        base.with(*safe(values, rawKeys)).fill(template)

    /** Every line of [templates] filled in, as [fillExcept] does. */
    fun fillExcept(templates: List<String>, rawKeys: Set<String>, vararg values: Pair<String, Any?>): List<String> {
        val bound = base.with(*safe(values, rawKeys))
        return templates.map(bound::fill)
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
        val safeCommand = command.filterNot { it in UNQUOTABLE }
        val all = arrayOf<Pair<String, Any?>>(*page.values(), "command" to safeCommand, *values)
        return fillExcept(template, rawKeys + "command", *all)
    }

    private fun safe(values: Array<out Pair<String, Any?>>, rawKeys: Set<String> = emptySet()): Array<Pair<String, Any?>> =
        Array(values.size) { index ->
            val [name, value] = values[index]
            // Anything that is not a number or a time is written with its toString(), which is text like any other.
            name to (if (value == null || value is Number || value is Instant || name in rawKeys) value else value.toString().verbatim())
        }

    private companion object {
        const val UNQUOTABLE = "'\"\\<>\r\n&§{}"
    }
}
