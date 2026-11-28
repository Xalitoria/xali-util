@file:Suppress("NOTHING_TO_INLINE")

package com.xalitoria.util.color.resolver

abstract class ColorResolver {
    open fun legacy(text: String): String = text      // to § codes
    inline fun <T : Iterable<String>> legacy(text: T): List<String> = text.map { legacy(it) }
    inline fun legacy(text: Array<String>) = text.map { legacy(it) }.toTypedArray()

    open fun component(text: String): String = text   // to MiniMessage tags
    inline fun <T : Iterable<String>> component(text: T): List<String> = text.map { component(it) }
    inline fun component(text: Array<String>) = text.map { component(it) }.toTypedArray()

    open fun strip(text: String): String = text
    inline fun <T : Iterable<String>> strip(text: T): List<String> = text.map { strip(it) }
    inline fun strip(text: Array<String>) = text.map { strip(it) }.toTypedArray()
}
