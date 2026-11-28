package com.xalitoria.color.resolver

import com.xalitoria.color.CLEAR
import com.xalitoria.color.COLOR_DELIM
import com.xalitoria.color.Color
import com.xalitoria.color.bukkitColorRegex

/**
 * Formats: &x&R&R&G&G&B&B, &x&R&G&B
 */
object BukkitColorResolver : ColorResolver() {
    override fun legacy(text: String): String = text.replace(bukkitColorRegex) { match ->
        Color[match.groupValues[1].replace("&", "")]!!.hexMojang()
    }

    override fun component(text: String): String = text.replace(bukkitColorRegex) { match ->
        val hex = match.value
        when (hex.length) {
            8 -> buildString {
                append(CLEAR).append("<color:#")
                for (c in hex.drop(3)) {
                    if (c == COLOR_DELIM) continue
                    append(c).append(c)
                }
                append(">")
            }
            14 -> hex
                .replace(COLOR_DELIM.toString(), "")
                .replace("x", "#")
                .let { "$CLEAR<color:$it>" }
            else -> hex
        }
    }

    override fun strip(text: String): String = text.replace(bukkitColorRegex, "")
}
