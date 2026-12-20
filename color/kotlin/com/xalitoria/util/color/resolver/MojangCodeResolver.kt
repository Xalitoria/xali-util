package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.CLEAR
import com.xalitoria.util.color.COLOR_DELIM
import com.xalitoria.util.color.SECTION

/**
 * Formats: `§C`, `§D`, `§x§R§R§G§G§B§B`, and any unknown `§<char>` or trailing `§` that Minecraft's
 * `StringDecomposer` consumes without drawing (such as plugin lore markers like `§z`).
 *
 * They are what the other resolvers write for [legacy], so there is nothing to convert to. For [component] the hex
 * codes become `<color:#RRGGBB>`, valid `§0-9a-fk-or` codes become `&` for the resolvers that read `&` codes, and any
 * other `§<char>` or trailing `§` is dropped (so no stray `§` can survive into MiniMessage and markers like `§z` never
 * turn into literal `&z`).
 */
object MojangCodeResolver : ColorResolver() {
    override fun component(text: String): String {
        if (SECTION !in text) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch != SECTION) {
                out.append(ch)
                i++
                continue
            }
            if (i + 1 >= text.length) break
            val code = text[i + 1].lowercaseChar()
            if (code == 'x' && hasMojangHex(text, i)) {
                out.append(CLEAR).append("<color:#")
                    .append(text[i + 3]).append(text[i + 5]).append(text[i + 7])
                    .append(text[i + 9]).append(text[i + 11]).append(text[i + 13])
                    .append('>')
                i += 14
                continue
            }
            if (isMojangFormatCode(code)) {
                out.append(COLOR_DELIM).append(text[i + 1])
                i += 2
                continue
            }
            i += 1 + Character.charCount(text.codePointAt(i + 1))
        }
        return out.toString()
    }

    override fun strip(text: String): String {
        if (SECTION !in text) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch != SECTION) {
                out.append(ch)
                i++
                continue
            }
            if (i + 1 >= text.length) break
            if (text[i + 1].lowercaseChar() == 'x' && hasMojangHex(text, i)) {
                i += 14
            } else {
                i += 1 + Character.charCount(text.codePointAt(i + 1))
            }
        }
        return out.toString()
    }

    /** Strips unknown `§<char>` markers (such as `§z`) and trailing `§` while keeping valid Mojang formatting codes. */
    internal fun stripUnknown(text: String): String {
        if (SECTION !in text) return text
        var out: StringBuilder? = null
        var lastCopied = 0
        var i = 0
        while (i < text.length) {
            if (text[i] != SECTION) {
                i++
                continue
            }
            if (i + 1 < text.length) {
                val code = text[i + 1].lowercaseChar()
                if (code == 'x' && hasMojangHex(text, i)) {
                    i += 14
                    continue
                }
                if (isMojangFormatCode(code)) {
                    i += 2
                    continue
                }
            }
            val sb = out ?: StringBuilder(text.length).also { out = it }
            if (i > lastCopied) sb.append(text, lastCopied, i)
            i = if (i + 1 >= text.length) text.length else i + 1 + Character.charCount(text.codePointAt(i + 1))
            lastCopied = i
        }
        val sb = out ?: return text
        if (lastCopied < text.length) sb.append(text, lastCopied, text.length)
        return sb.toString()
    }

    private fun hasMojangHex(text: String, start: Int): Boolean {
        if (start + 13 >= text.length) return false
        for (k in 0 until 6) {
            if (text[start + 2 + k * 2] != SECTION || !isHexDigit(text[start + 3 + k * 2])) return false
        }
        return true
    }

    private fun isHexDigit(c: Char): Boolean = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'

    private fun isMojangFormatCode(lower: Char): Boolean =
        lower in '0'..'9' || lower in 'a'..'f' || lower in 'k'..'o' || lower == 'r'
}
