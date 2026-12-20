package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.CLEAR
import com.xalitoria.util.color.Color
import com.xalitoria.util.color.namedColorRegex

/**
 * Formats: {#name}, {#RRGGBB}, {#RGB}
 */
object TemplateColorResolver : ColorResolver() {
    override fun legacy(text: String): String {
        if ("{#" !in text) return text
        return text.replace(namedColorRegex) { Color[it.groupValues[1]]?.hexMojang() ?: it.value }
    }

    override fun component(text: String): String {
        if ("{#" !in text) return text
        return text.replace(namedColorRegex) { Color[it.groupValues[1]]?.let { c -> "$CLEAR<color:#$c>" } ?: it.value }
    }

    override fun strip(text: String): String {
        if ("{#" !in text) return text
        return text.replace(namedColorRegex) { if (Color[it.groupValues[1]] != null) "" else it.value }
    }
}
