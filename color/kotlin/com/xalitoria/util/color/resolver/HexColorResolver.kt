package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.CLEAR
import com.xalitoria.util.color.Color
import com.xalitoria.util.color.hexColorRegex

/**
 * Formats: &#RRGGBB, &#RGB
 */
object HexColorResolver : ColorResolver() {
    override fun legacy(text: String): String {
        if ("&#" !in text) return text
        return text.replace(hexColorRegex) { match ->
            Color[match.groupValues[1]]?.hexMojang() ?: match.value
        }
    }

    override fun component(text: String): String {
        if ("&#" !in text) return text
        return text.replace(hexColorRegex) { match ->
            Color[match.groupValues[1]]?.toString()
                ?.let { "$CLEAR<color:#$it>" }
                ?: match.value
        }
    }

    override fun strip(text: String): String {
        if ("&#" !in text) return text
        return text.replace(hexColorRegex, "")
    }
}
