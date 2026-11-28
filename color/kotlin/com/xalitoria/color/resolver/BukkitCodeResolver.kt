package com.xalitoria.color.resolver

import com.xalitoria.color.CLEAR
import com.xalitoria.color.CodedColor
import com.xalitoria.color.SECTION
import com.xalitoria.color.codeColorRegex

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
