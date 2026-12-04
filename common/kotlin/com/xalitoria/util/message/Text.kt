package com.xalitoria.util.message

import com.xalitoria.util.color.stripCmiGradients
import com.xalitoria.util.color.stripColors

/**
 * This text as a message argument shows as it is written: the color codes and CMI gradients it holds are taken out and it cannot be a
 * MiniMessage tag, since the message functions would otherwise read them as formatting. For text that comes from a file, a command
 * line, a player or a network error rather than from the messages file.
 */
fun String.verbatim(): String {
    // Taking a code out can put another together (`&&aa` leaves `&a`), so it is repeated until there is nothing left to take.
    var text = this
    while (true) {
        val stripped = text.stripCmiGradients().stripColors()
        if (stripped == text) return text.escapeTagOpenings()
        text = stripped
    }
}

/**
 * This text with nothing in it that MiniMessage reads as a tag, its color codes left as they are. Every `<` that could open one is
 * escaped, also one that is never closed here: what follows the text in a message (a `->` of the template, the next value) would close it.
 */
fun String.escapeTagOpenings(): String = escapeOpenings { true }

/**
 * This text with the tags it holds from `<` to `>` left to work, and every `<` that is not closed within it escaped, so that what
 * follows it in a message cannot finish the tag. For text whose formatting has been cut to what its writer may use.
 */
fun String.escapeUnclosedTags(): String = escapeOpenings { start -> !closesTag(start) }

private inline fun String.escapeOpenings(escapes: (Int) -> Boolean): String {
    if ('<' !in this && !endsWith('\\')) return this
    val result = StringBuilder(length + 8)
    var slashes = 0
    var i = 0
    while (i < length) {
        val char = this[i]
        if (char == '<') {
            // No tag begins with a space or a digit, so `a < b` and `<3` stay as they are.
            val next = getOrNull(i + 1)
            val opens = next == null || !(next.isWhitespace() || next in '0'..'9')
            if (opens && escapes(i)) {
                // The backslashes before it are doubled, to stand for themselves and leave the new one to the `<`.
                repeat(slashes) { result.append('\\') }
                result.append('\\')
            }
        }
        slashes = if (char == '\\') slashes + 1 else 0
        result.append(char)
        i++
    }
    // At the end they would escape whatever comes after the text.
    repeat(slashes) { result.append('\\') }
    return result.toString()
}

/** Whether the tag opened at [start] is closed in this text: a `>` outside quotes, before another `<`. A `<` that is escaped opens none. */
private fun String.closesTag(start: Int): Boolean {
    var before = start - 1
    while (before >= 0 && this[before] == '\\') before--
    if ((start - 1 - before) % 2 == 1) return true
    var quote: Char? = null
    var i = start + 1
    while (i < length) {
        val char = this[i]
        when {
            char == '\\' -> i++
            quote != null -> if (char == quote) quote = null
            char == '\'' || char == '"' -> quote = char
            char == '>' -> return true
            char == '<' -> return false
        }
        i++
    }
    return false
}
