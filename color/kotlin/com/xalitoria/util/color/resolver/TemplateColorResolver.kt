package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.CLEAR
import com.xalitoria.util.color.Color
import com.xalitoria.util.color.NamedColor
import com.xalitoria.util.color.namedColorRegex

/**
 * Formats: {#name}, {#RRGGBB}, {#RGB}
 */
object TemplateColorResolver : ColorResolver() {
    override fun legacy(text: String): String {
        if ("{#" !in text) return text
        return text.replace(namedColorRegex) { match ->
            Color[match.groupValues[1]]?.hexMojang() ?: match.value
        }
    }

    override fun component(text: String): String {
        if ("{#" !in text) return text
        return text.replace(namedColorRegex) { match ->
            NamedColor[match.groupValues[1]]
                ?.let { "$CLEAR<color:#${it.color}>" }
                ?: match.value
        }
    }

    override fun strip(text: String): String {
        if ("{#" !in text) return text
        return text.replace(namedColorRegex) { match ->
            if (Color[match.groupValues[1]] != null) "" else match.value
        }
    }
}
