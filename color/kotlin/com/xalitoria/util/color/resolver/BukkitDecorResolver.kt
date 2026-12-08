package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.CLEAR
import com.xalitoria.util.color.COLOR_DELIM
import com.xalitoria.util.color.SECTION
import com.xalitoria.util.color.codeDecorRegex

/**
 * Formats: &k, &l, &m, &n, &o, &r
 */
object BukkitDecorResolver : ColorResolver() {
    override fun legacy(text: String): String {
        if (COLOR_DELIM !in text) return text
        return text.replace(codeDecorRegex) { match ->
            SECTION.toString() + match.value[1]
        }
    }

    override fun component(text: String): String {
        val len = text.length
        var i = text.indexOf(COLOR_DELIM)
        if (i < 0 || i + 1 >= len) return text
        var out: StringBuilder? = null
        var last = 0
        while (i >= 0 && i + 1 < len) {
            val replacement = when (text[i + 1]) {
                'k' -> "<obf>"
                'l' -> "<b>"
                'm' -> "<st>"
                'n' -> "<u>"
                'o' -> "<i>"
                'r' -> "$CLEAR<white>"
                else -> null
            }
            if (replacement != null) {
                val sb = out ?: StringBuilder(len + 16).also { out = it }
                sb.append(text, last, i).append(replacement)
                last = i + 2
                i = text.indexOf(COLOR_DELIM, last)
            } else {
                i = text.indexOf(COLOR_DELIM, i + 1)
            }
        }
        val sb = out ?: return text
        if (last < len) sb.append(text, last, len)
        return sb.toString()
    }

    override fun strip(text: String): String {
        if (COLOR_DELIM !in text) return text
        return text.replace(codeDecorRegex, "")
    }
}
