package com.xalitoria.color.resolver

import com.xalitoria.color.Color
import com.xalitoria.color.expandCmiGradientSeparators
import com.xalitoria.color.gradient
import com.xalitoria.color.namedColorGradientRegex

/**
 * Formats: {#start>}text{#end<}, with {#color<>} between two gradients
 */
object TemplateGradientResolver : ColorResolver() {
    override fun legacy(text: String): String = text.expandCmiGradientSeparators().replace(namedColorGradientRegex) { match ->
        match.groupValues[2].gradient(
            Color[match.groupValues[1]] ?: return@replace match.value,
            Color[match.groupValues[3]] ?: return@replace match.value
        )
    }

    override fun component(text: String): String = text.expandCmiGradientSeparators().replace(namedColorGradientRegex) { match ->
        val start = Color[match.groupValues[1]] ?: return@replace match.value
        val end = Color[match.groupValues[3]] ?: return@replace match.value
        "<gradient:#$start:#$end>${match.groupValues[2]}</gradient>"
    }

    override fun strip(text: String): String = text.expandCmiGradientSeparators().replace(namedColorGradientRegex) { match ->
        match.groupValues[2]
    }
}
