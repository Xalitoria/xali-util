package com.xalitoria.util.strings

/** A source of `{key}` template replacements that can substitute values into a message string. */
interface Placeholderable {
    /** Default prefix prepended to placeholder keys (empty when unprefixed). */
    val placeholderPrefix: String get() = ""

    /** Replaces this object's placeholders in [message], optionally under [prefix]. */
    fun setPlaceholders(message: String, prefix: String = placeholderPrefix): String
}
