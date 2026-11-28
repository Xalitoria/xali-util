package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.CLEAR
import com.xalitoria.util.color.CodedColor
import com.xalitoria.util.color.SECTION
import com.xalitoria.util.color.codeColorRegex

/**
 * Formats: &C (0-f)
 */
object BukkitCodeResolver: ColorResolver() {
    override fun legacy(text: String): String = text.replace(codeColorRegex) { match ->
        SECTION + match.groupValues[1]
    }

    override fun component(text: String): String = text.replace(codeColorRegex) { match ->
        CodedColor[match.value[1]]?.let { "$CLEAR<${it.name.lowercase()}>" } ?: match.value
    }

    override fun strip(text: String): String = text.replace(codeColorRegex, "")
}
