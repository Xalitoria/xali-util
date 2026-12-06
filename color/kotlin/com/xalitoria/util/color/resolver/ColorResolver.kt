@file:Suppress("NOTHING_TO_INLINE")

package com.xalitoria.util.color.resolver

/** Base strategy for converting a color syntax family to legacy `§` codes, MiniMessage tags, or plain stripped text. */
abstract class ColorResolver {
    /** Converts supported syntax in [text] to legacy `§` formatting codes. */
    open fun legacy(text: String): String = text
    /** Converts each line in [text] via [legacy]. */
    inline fun <T : Iterable<String>> legacy(text: T): List<String> = text.map { legacy(it) }
    /** Converts each element in [text] via [legacy]. */
    inline fun legacy(text: Array<String>) = text.map { legacy(it) }.toTypedArray()

    /** Converts supported syntax in [text] to MiniMessage tags. */
    open fun component(text: String): String = text
    /** Converts each line in [text] via [component]. */
    inline fun <T : Iterable<String>> component(text: T): List<String> = text.map { component(it) }
    /** Converts each element in [text] via [component]. */
    inline fun component(text: Array<String>) = text.map { component(it) }.toTypedArray()

    /** Removes supported color syntax from [text]. */
    open fun strip(text: String): String = text
    /** Strips supported color syntax from each line in [text]. */
    inline fun <T : Iterable<String>> strip(text: T): List<String> = text.map { strip(it) }
    /** Strips supported color syntax from each element in [text]. */
    inline fun strip(text: Array<String>) = text.map { strip(it) }.toTypedArray()
}
