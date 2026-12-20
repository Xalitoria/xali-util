package com.xalitoria.util.strings

import com.xalitoria.util.color.stripCmiGradients
import com.xalitoria.util.color.stripColors

/** Replaces positional `{0}`, `{1}`, ... tokens with [args]; intended for debug logs, not player-supplied text. */
fun String.formatArgs(vararg args: Any?): String {
    if (args.isEmpty() || '{' !in this) return this
    var result = this
    args.forEachIndexed { index, arg -> result = result.replace("{$index}", arg.toString()) }
    return result
}

/**
 * This text as a message argument shows as it is written: the color codes and CMI gradients it holds are taken out and it cannot be a
 * MiniMessage tag, since the message functions would otherwise read them as formatting. For text that comes from a file, a command
 * line, a player or a network error rather than from the messages file.
 */
fun String.verbatim(): String = stripFormatting().escapeTagOpenings()

/**
 * Strips legacy color codes, hex codes, and CMI gradients until convergence without escaping MiniMessage `<` tags.
 * Used internally by [SafeFiller] before case conversion so `<` and trailing `\` are escaped only once afterward.
 */
internal fun String.stripFormatting(): String {
    var hasFormattingChar = false
    for (i in indices) {
        val c = this[i]
        if (c == '&' || c == '\u00a7' || c == '{') {
            hasFormattingChar = true
            break
        }
    }
    if (!hasFormattingChar) return this
    // Taking a code out can put another together (`&&aa` leaves `&a`), so it is repeated until there is nothing left to take.
    var text = this
    while (true) {
        val stripped = text.stripCmiGradients().stripColors()
        if (stripped == text) return text
        text = stripped
    }
}

/**
 * This text with nothing in it that MiniMessage reads as a tag, its color codes left as they are. Every `<` that could open one is
 * escaped, also one that is never closed here: what follows the text in a message (a `->` of the template, the next value) would close it.
 */
fun String.escapeTagOpenings(): String = escapeOpenings { _, _ -> true }

/**
 * This text with the tags it holds from `<` to `>` left to work, and every `<` that is not closed within it escaped, so that what
 * follows it in a message cannot finish the tag. For text whose formatting has been cut to what its writer may use.
 */
fun String.escapeUnclosedTags(): String {
    if ('<' !in this) return if (endsWith('\\')) escapeOpenings { _, _ -> false } else this
    val closes = computeTagClosures(this)
    return escapeOpenings { start, slashes -> (slashes and 1) == 0 && !closes[start] }
}

private inline fun String.escapeOpenings(escapes: (Int, Int) -> Boolean): String {
    if ('<' !in this && !endsWith('\\')) return this
    var result: StringBuilder? = null
    var lastCopied = 0
    var slashes = 0
    var i = 0
    while (i < length) {
        val char = this[i]
        if (char == '<') {
            // No tag begins with a space or a digit, so `a < b` and `<3` stay as they are.
            val next = getOrNull(i + 1)
            val opens = next == null || !(next.isWhitespace() || next in '0'..'9')
            if (opens && escapes(i, slashes)) {
                val sb = result ?: StringBuilder(length + 8).also { result = it }
                sb.append(this, lastCopied, i)
                // The backslashes before it are doubled, to stand for themselves and leave the new one to the `<`.
                repeat(slashes) { sb.append('\\') }
                sb.append('\\')
                lastCopied = i
            }
        }
        slashes = if (char == '\\') slashes + 1 else 0
        i++
    }
    if (slashes > 0) {
        val sb = result ?: StringBuilder(length + slashes).also { result = it }
        sb.append(this, lastCopied, length)
        // At the end they would escape whatever comes after the text.
        repeat(slashes) { sb.append('\\') }
        return sb.toString()
    }
    val sb = result ?: return this
    if (lastCopied < length) sb.append(this, lastCopied, length)
    return sb.toString()
}

/**
 * Computes in O(N) whether each `<` at index `start` is closed by a `>` outside quotes before another `<`,
 * matching the exact semantics of scanning forward from `start + 1`.
 */
private fun computeTagClosures(text: String): BooleanArray {
    val len = text.length
    val closes = BooleanArray(len)
    var n1None = false
    var n1Single = false
    var n1Double = false
    var n2None = false
    var n2Single = false
    var n2Double = false
    for (i in len - 1 downTo 0) {
        val c = text[i]
        if (c == '<') closes[i] = n1None
        val cNone: Boolean
        val cSingle: Boolean
        val cDouble: Boolean
        if (c == '\\') {
            cNone = n2None
            cSingle = n2Single
            cDouble = n2Double
        } else {
            cSingle = if (c == '\'') n1None else n1Single
            cDouble = if (c == '"') n1None else n1Double
            cNone = when (c) {
                '\'' -> n1Single
                '"' -> n1Double
                '>' -> true
                '<' -> false
                else -> n1None
            }
        }
        n2None = n1None; n2Single = n1Single; n2Double = n1Double
        n1None = cNone; n1Single = cSingle; n1Double = cDouble
    }
    return closes
}
