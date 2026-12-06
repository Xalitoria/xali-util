package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.CLEAR
import com.xalitoria.util.color.COLOR_DELIM
import com.xalitoria.util.color.SECTION
import com.xalitoria.util.color.mojangCodeRegex
import com.xalitoria.util.color.mojangColorRegex

/**
 * Formats: §C, §D and §x§R§R§G§G§B§B, the codes the client reads
 *
 * They are what the other resolvers write for [legacy], so there is nothing to convert to. For [component] the hex
 * codes become `<color:#RRGGBB>` and every other `§` becomes `&`, left for the resolvers that read `&` codes.
 */
object MojangCodeResolver : ColorResolver() {
    override fun component(text: String): String {
        if (SECTION !in text) return text
        val converted = if (!text.contains("${SECTION}x", ignoreCase = true)) {
            text
        } else {
            text.replace(mojangColorRegex) { match ->
                val v = match.value
                if (v.length < 14) v
                else StringBuilder(CLEAR.length + 15)
                    .append(CLEAR).append("<color:#")
                    .append(v[3]).append(v[5]).append(v[7])
                    .append(v[9]).append(v[11]).append(v[13])
                    .append('>')
                    .toString()
            }
        }
        return converted.replace(SECTION, COLOR_DELIM)
    }

    override fun strip(text: String): String {
        if (SECTION !in text) return text
        return text.replace(mojangCodeRegex, "")
    }
}
