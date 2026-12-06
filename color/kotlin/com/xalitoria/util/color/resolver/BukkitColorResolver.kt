package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.CLEAR
import com.xalitoria.util.color.COLOR_DELIM
import com.xalitoria.util.color.Color
import com.xalitoria.util.color.bukkitColorRegex

/**
 * Formats: &x&R&R&G&G&B&B, &x&R&G&B
 */
object BukkitColorResolver : ColorResolver() {
    override fun legacy(text: String): String {
        if (!text.contains("&x", ignoreCase = true)) return text
        return text.replace(bukkitColorRegex) { match ->
            val raw = match.groupValues[1]
            val digits = buildString(raw.length / 2) {
                for (i in 1 until raw.length step 2) append(raw[i])
            }
            Color[digits]!!.hexMojang()
        }
    }

    override fun component(text: String): String {
        if (!text.contains("&x", ignoreCase = true)) return text
        return text.replace(bukkitColorRegex) { match ->
            val hex = match.value
            when (hex.length) {
                8 -> StringBuilder(CLEAR.length + 15)
                    .append(CLEAR).append("<color:#")
                    .append(hex[3]).append(hex[3])
                    .append(hex[5]).append(hex[5])
                    .append(hex[7]).append(hex[7])
                    .append('>')
                    .toString()
                14 -> StringBuilder(CLEAR.length + 15)
                    .append(CLEAR).append("<color:#")
                    .append(hex[3]).append(hex[5]).append(hex[7])
                    .append(hex[9]).append(hex[11]).append(hex[13])
                    .append('>')
                    .toString()
                else -> hex
            }
        }
    }

    override fun strip(text: String): String {
        if (!text.contains("&x", ignoreCase = true)) return text
        return text.replace(bukkitColorRegex, "")
    }
}
