package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.Color
import com.xalitoria.util.color.expandCmiGradientSeparators
import com.xalitoria.util.color.gradient
import com.xalitoria.util.color.namedColorGradientMarkerRegex
import com.xalitoria.util.color.namedColorGradientRegex

/**
 * Formats: {#start>}text{#end<}, with {#color<>} between two gradients
 */
object TemplateGradientResolver : ColorResolver() {
    override fun legacy(text: String): String {
        if ("{#" !in text || '>' !in text) return text
        return text.expandCmiGradientSeparators().replace(namedColorGradientRegex) { match ->
            match.groupValues[2].gradient(
                Color[match.groupValues[1]] ?: return@replace match.value,
                Color[match.groupValues[3]] ?: return@replace match.value
            )
        }
    }

    override fun component(text: String): String {
        if ("{#" !in text || '>' !in text) return text
        return text.expandCmiGradientSeparators().replace(namedColorGradientRegex) { match ->
            val start = Color[match.groupValues[1]] ?: return@replace match.value
            val end = Color[match.groupValues[3]] ?: return@replace match.value
            "<gradient:#$start:#$end>${match.groupValues[2]}</gradient>"
        }
    }

    override fun strip(text: String): String {
        if ("{#" !in text) return text
        val paired = if ('>' in text) text.expandCmiGradientSeparators().replace(namedColorGradientRegex) { it.groupValues[2] } else text
        if ("{#" !in paired) return paired
        return paired.replace(namedColorGradientMarkerRegex) { if (Color[it.groupValues[1]] != null) "" else it.value }
    }
}
