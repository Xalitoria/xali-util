package com.xalitoria.color.resolver

import com.xalitoria.color.CLEAR
import com.xalitoria.color.COLOR_DELIM
import com.xalitoria.color.SECTION
import com.xalitoria.color.mojangCodeRegex
import com.xalitoria.color.mojangColorRegex

/**
 * Formats: §C, §D and §x§R§R§G§G§B§B, the codes the client reads
 *
 * They are what the other resolvers write for [legacy], so there is nothing to convert to. For [component] the hex
 * codes become `<color:#RRGGBB>` and every other `§` becomes `&`, left for the resolvers that read `&` codes.
 */
object MojangCodeResolver : ColorResolver() {
    override fun component(text: String): String = text
        .replace(mojangColorRegex) { match ->
            if (match.value.length < 14) match.value
            else match.value.drop(3).replace(SECTION.toString(), "").let { "$CLEAR<color:#$it>" }
        }
        .replace(SECTION, COLOR_DELIM)

    override fun strip(text: String): String = text.replace(mojangCodeRegex, "")
}
