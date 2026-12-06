package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.CLEAR
import com.xalitoria.util.color.COLOR_DELIM
import com.xalitoria.util.color.CodedColor
import com.xalitoria.util.color.SECTION
import com.xalitoria.util.color.codeColorRegex

/**
 * Formats: &C (0-f)
 */
object BukkitCodeResolver: ColorResolver() {
    private val tags = arrayOfNulls<String>(128).apply {
        for (entry in CodedColor.entries) {
            val tag = "$CLEAR<${entry.name.lowercase()}>"
            val lower = entry.code.lowercaseChar().code
            val upper = entry.code.uppercaseChar().code
            if (lower < size && this[lower] == null) this[lower] = tag
            if (upper < size && this[upper] == null) this[upper] = tag
        }
    }

    override fun legacy(text: String): String {
        if (COLOR_DELIM !in text) return text
        return text.replace(codeColorRegex) { match ->
            SECTION + match.groupValues[1]
        }
    }

    override fun component(text: String): String {
        if (COLOR_DELIM !in text) return text
        return text.replace(codeColorRegex) { match ->
            val idx = match.value[1].code
            (if (idx < tags.size) tags[idx] else null) ?: match.value
        }
    }

    override fun strip(text: String): String {
        if (COLOR_DELIM !in text) return text
        return text.replace(codeColorRegex, "")
    }
}
