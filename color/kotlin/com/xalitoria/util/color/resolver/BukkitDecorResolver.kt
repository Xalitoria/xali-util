package com.xalitoria.util.color.resolver

import com.xalitoria.util.color.SECTION
import com.xalitoria.util.color.codeDecorRegex

/**
 * Formats: &k, &l, &m, &n, &o, &r
 */
object BukkitDecorResolver : ColorResolver() {
    override fun legacy(text: String): String = text.replace(codeDecorRegex) { match ->
        SECTION.toString() + match.value[1]
    }

    override fun component(text: String): String = text
        .replace("&k", "<obf>")
        .replace("&l", "<b>")
        .replace("&m", "<st>")
        .replace("&n", "<u>")
        .replace("&o", "<i>")
        .replace("&r", "<reset>")

    override fun strip(text: String): String = text.replace(codeDecorRegex, "")
}
