/*
 * Terminology used in this file:
 *  - "Codes" (color codes, hex codes) are Minecraft-specific coded colors such as `&c`, `&#RRGGBB` and `§x§R§R§G§G§B§B`.
 *  - "Colors" (hex colors) are standard hex colors, a [NamedColor] or a [Color] object.
 */

@file:Suppress("NOTHING_TO_INLINE", "unused")

package com.xalitoria.util.color

import com.xalitoria.util.color.CodedColor.RESET
import com.xalitoria.util.color.Color.Companion.ANSI_ESC
import com.xalitoria.util.color.Color.Companion.ANSI_LINK
import com.xalitoria.util.color.resolver.AllColorResolver
import com.xalitoria.util.color.resolver.BukkitCodeResolver
import com.xalitoria.util.color.resolver.BukkitColorResolver
import com.xalitoria.util.color.resolver.BukkitDecorResolver
import com.xalitoria.util.color.resolver.HexColorResolver
import com.xalitoria.util.color.resolver.MojangCodeResolver
import com.xalitoria.util.color.resolver.TemplateColorResolver
import com.xalitoria.util.color.resolver.TemplateGradientResolver

/** Removes legacy section-sign representations matching [query] from this string. */
fun String.stripMatching(query: Color): String =
    replace(query.hexMojang(), "")
    .replace(query.hexMinify(), "")

/** Removes named colors, hex codes, and Bukkit color/decoration codes from this string. */
inline fun String.stripStyling(): String =
    stripNamedColors().stripHexCodes().stripBukkitCodes()

/**
 * STRIP CMI GRADIENTS
 */
inline fun String.stripCmiGradients(): String = TemplateGradientResolver.strip(this)
inline fun <T : Iterable<String>> T.stripCmiGradients(): List<String> =
    map { it.stripCmiGradients() }
inline fun Array<String>.stripCmiGradients() =
    map { it.stripCmiGradients() }.toTypedArray()

/**
 * STRIP NAMED COLORS
 */
inline fun String.stripNamedColors(): String = TemplateColorResolver.strip(this)
inline fun <T : Iterable<String>> T.stripNamedColors(): List<String> =
    map { it.stripNamedColors() }
inline fun Array<String>.stripNamedColors() =
    map { it.stripNamedColors() }.toTypedArray()

/**
 * STRIP HEX CODES
 */
inline fun String.stripHexCodes(): String = HexColorResolver.strip(this)
inline fun <T : Iterable<String>> T.stripHexCodes(): List<String> =
    map { it.stripHexCodes() }
inline fun Array<String>.stripHexCodes() =
    map { it.stripHexCodes() }.toTypedArray()

/**
 * STRIP BUKKIT CODES
 */
inline fun String.stripBukkitCodes(): String =
    stripBukkitHexCodes().stripColorCodes().stripDecorCodes()
inline fun <T : Iterable<String>> T.stripBukkitCodes(): List<String> =
    map { it.stripBukkitCodes() }
inline fun Array<String>.stripBukkitCodes() =
    map { it.stripBukkitCodes() }.toTypedArray()

/**
 * STRIP BUKKIT HEX CODES
 */
inline fun String.stripBukkitHexCodes(): String = BukkitColorResolver.strip(this)
inline fun <T : Iterable<String>> T.stripBukkitHexCodes(): List<String> =
    map { it.stripBukkitHexCodes() }
inline fun Array<String>.stripBukkitHexCodes() =
    map { it.stripBukkitHexCodes() }.toTypedArray()

/**
 * STRIP DECOR CODES
 */
inline fun String.stripDecorCodes(): String = BukkitDecorResolver.strip(this)
inline fun <T : Iterable<String>> T.stripDecorCodes(): List<String> =
    map { it.stripDecorCodes() }
inline fun Array<String>.stripDecorCodes() =
    map { it.stripDecorCodes() }.toTypedArray()

/**
 * STRIP COLOR CODES
 */
inline fun String.stripColorCodes(): String = BukkitCodeResolver.strip(this)
inline fun <T : Iterable<String>> T.stripColorCodes(): List<String> =
    map { it.stripColorCodes() }
inline fun Array<String>.stripColorCodes() =
    map { it.stripColorCodes() }.toTypedArray()

/**
 * STRIP MOJANG CODES
 */
inline fun String.stripMojangCodes(): String = MojangCodeResolver.strip(this)
inline fun <T : Iterable<String>> T.stripMojangCodes(): List<String> =
    map { it.stripMojangCodes() }
inline fun Array<String>.stripMojangCodes() =
    map { it.stripMojangCodes() }.toTypedArray()

/**
 * Does not remove gradient codes; run [applyCmiGradients] first
 *
 * @return the [String] without any color codes ("&C") and hex codes ("&#RRGGBB" and "&#RGB")
 */
inline fun String.stripColors(): String = AllColorResolver.strip(this)
inline fun <T : Iterable<String>> T.stripColors(): List<String> =
    map { it.stripColors() }
inline fun Array<String>.stripColors() =
    map { it.stripColors() }.toTypedArray()


/**
 * ================================
 * CONVERT COLORS AND CODES
 * ================================
 */

/**
 * @return the [String] with "{#RRGGBB}", "{#RGB}" or "{#[NamedColor]}" applied
 * to minified mojang color codes ("&C" or "§x§R§R§G§G§B§B")
 */
inline fun String.applyNamedColors(): String = TemplateColorResolver.legacy(this)
inline fun <T : Iterable<String>> T.applyNamedColors(): List<String> =
    map { it.applyNamedColors() }
inline fun Array<String>.applyNamedColors() =
    map { it.applyNamedColors() }.toTypedArray()

/**
 * @return the [String] with all hex codes ("&amp;#RRGGBB" and "&amp;#RGB") applied
 * to mojang hex codes ("§x§R§R§G§G§B§B")
 */
inline fun String.applyHexCodes(): String = HexColorResolver.legacy(this)
inline fun <T : Iterable<String>> T.applyHexCodes(): List<String> =
    map { it.applyHexCodes() }
inline fun Array<String>.applyHexCodes() =
    map { it.applyHexCodes() }.toTypedArray()

/**
 * @return the [String] with all color codes ("&C") applied to mojang color codes ("§C")
 */
inline fun String.applyColorsAndDecor(): String =
    applyBukkitColors()
    .applyColorCodes()
    .applyDecorCodes()
inline fun <T : Iterable<String>> T.applyColorsAndDecor(): List<String> =
    map { it.applyColorsAndDecor() }
inline fun Array<String>.applyColorsAndDecor() =
    map { it.applyColorsAndDecor() }.toTypedArray()

/**
 * CONVERT BUKKIT COLORS
 */
inline fun String.applyBukkitColors(): String = BukkitColorResolver.legacy(this)
inline fun <T : Iterable<String>> T.applyBukkitColors(): List<String> =
    map { it.applyBukkitColors() }
inline fun Array<String>.applyBukkitColors() =
    map { it.applyBukkitColors() }.toTypedArray()

/**
 * CONVERT DECOR CODES
 */
inline fun String.applyDecorCodes(): String = BukkitDecorResolver.legacy(this)
inline fun <T : Iterable<String>> T.applyDecorCodes(): List<String> =
    map { it.applyDecorCodes() }
inline fun Array<String>.applyDecorCodes() =
    map { it.applyDecorCodes() }.toTypedArray()

/**
 * CONVERT COLOR CODES
 */
inline fun String.applyColorCodes(): String = BukkitCodeResolver.legacy(this)
inline fun <T : Iterable<String>> T.applyColorCodes(): List<String> =
    map { it.applyColorCodes() }
inline fun Array<String>.applyColorCodes() =
    map { it.applyColorCodes() }.toTypedArray()

/** Restores the `<` of `{#name<}` markers that `MiniMessage.serialize` escaped, so gradients survive a round trip. */
fun String.unescapeGradients(): String = if ("\\<" !in this) this else replace(namedColorGradientEscapeRegex, "<")

/** Expands multi-stop CMI gradient separators (`{#color<>}`) into adjacent closing/opening stops while preserving active decorations. */
fun String.expandCmiGradientSeparators(): String {
    if ("<>}" !in this) return this
    return replace(namedColorSeparatorRegex) { match ->
        val hexCode = Color[match.groupValues[1]] ?: return@replace match.value
        val decor = BooleanArray(5)
        val matches = codeDecorRegex.findAll(substring(0, match.range.first)).toList()
        for (i in matches.indices.reversed()) {
            //reversed for proper sorting
            val f = matches[i].value[1].lowercaseChar()
            if (f == 'r') break
            decor[f - 'k'] = true
        }

        StringBuilder(22 + decor.size * 2).append("{#$hexCode<}{#$hexCode>}").apply {
            for (i in decor.indices) if (decor[i]) append(COLOR_DELIM).append('k' + i)
        }
    }
}

/**
 * @return the [String] with all [NamedColor] gradient codes ("{#color1>}{#color2<>}{#color3<}" etc.) applied
 * to simple color codes ("&#RRGGBB")
 */
inline fun String.applyCmiGradients(): String = TemplateGradientResolver.legacy(this)

/** Converts all supported color syntaxes to legacy `§` codes, optionally running [minifyColors] when [minify] is true. */
fun String.applyColors(minify: Boolean = false): String =
    AllColorResolver.legacy(this).let { if (minify) it.minifyColors() else it }

/**
 * As this does not replace [NamedColor] gradient codes, use String[applyCmiGradients] first
 * @return the following [String]:
 *
 * - shortens color codes, if possible ("§x§a§a§0§0§a§a" -> "§5")
 *
 * - removes unnecessary mojang color codes ("§C" and "§x§R§R§G§G§B§B")
 *
 * - removes unnecessary mojang decor codes ("§D") and sorts leading codes alphabetically
 */
fun String.minifyColors(): String {
    val matches = mojangCodeRegex.findAll(this)
    val result = StringBuilder(length)
        .append(substring(0, matches.firstOrNull()?.range?.first ?: return this))

    var lastColor = ""
    val lastDecor = BooleanArray(5)
    val sift = mutableListOf<String>()

    val iterator = matches.iterator()
    for ((index, match = value) in iterator.withIndex()) {
        val text = substring(match.range.last + 1..<(matches.elementAtOrNull(index + 1)?.range?.first ?: length))
        val m = match.value
        sift.add(m)

        //whitespace handling
        if (iterator.hasNext()) {
            if (text.isEmpty()) continue
            if (text.isBlank() && !(m.contains(SECTION + "m") || m.contains(SECTION + "n"))) {
                result.append(text)
                sift.clear()
                continue
            }
        }

        val newDecor = BooleanArray(5)
        val newColor = buildString {
            //reversing the sift allows alphabetical sorting
            for (s in sift.indices.reversed()) {
                val c = sift[s][1].lowercaseChar()
                if (c in 'k'..'o') {
                    newDecor[c - 'k'] = true
                    continue // this is stupidly important
                } else if (c in "0123456789abcdefr") { // r is considered a color in this case
                    sift[s].let { if (lastColor != it) append(it) }
                } else if (c == 'x') {
                    Color.mojang(sift[s])!!.hexMinify().let { if (lastColor != it) append(it) }
                }
                break
            }
        }
        sift.clear()

        if (newColor.isEmpty()) {
            for (index in newDecor.indices) if (newDecor[index] && !lastDecor[index]) {
                lastDecor[index] = true
                result.append(SECTION).append('k' + index)
            }
        } else {
            lastColor = newColor
            newDecor.copyInto(lastDecor)
            result.append(newColor)
            for (index in lastDecor.indices) if (lastDecor[index]) result.append(SECTION).append('k' + index)
        }

        result.append(text)
    }
    return result.toString()
}
inline fun <T : Iterable<String>> T.minifyColors(): List<String> =
    map { it.minifyColors() }
inline fun Array<String>.minifyColors(): Array<String> =
    map { it.minifyColors() }.toTypedArray()


/** Renders Minecraft color codes, hex colors, decorations, and links in this string as ANSI terminal escape sequences. */
fun String.codesToAnsi(): String = mojangToAnsi(applyColors(), includeLinks = true)

private fun mojangToAnsi(raw: String, includeLinks: Boolean): String {
    val text = MojangCodeResolver.stripUnknown(raw)
    val matches = buildList {
        mojangCodeRegex.findAll(text).forEach { add(Triple("code", it, it.range.first)) }
        if (includeLinks) messageLinkRegex.findAll(text).forEach { add(Triple("link", it, it.range.first)) }
    }.sortedWith(compareBy<Triple<String, MatchResult, Int>> { it.third }.thenByDescending { it.first == "link" })
    if (matches.isEmpty()) return text + RESET.ansiFg

    val result = StringBuilder(text.length + 32)
    var cursor = 0

    for ((kind = first, match = second) in matches) {
        val start = match.range.first
        if (start < cursor) continue
        if (start > cursor) result.append(text, cursor, start)

        when (kind) {
            "code" -> {
                val value = match.value
                val tail = if (value.length == 2) value[1].lowercaseChar() else '\u0000'
                when (tail) {
                    'k' -> { /* obfuscate: ignore */ }
                    'l' -> result.append("${ANSI_ESC}1m") // bold
                    'm' -> { /* strikethrough: no ANSI */ }
                    'n' -> result.append("${ANSI_ESC}4m") // underline
                    'o' -> result.append("${ANSI_ESC}3m") // italic
                    'r' -> result.append(RESET.ansiFg)    // reset
                    else -> Color.mojang(value)?.let {
                        result.append(RESET.ansiFg)
                        result.append(it.ansiFg)
                    } ?: result.append(value)
                }
            }

            "link" -> {
                val rawLabel = match.groupValues[1]
                val rawTarget = match.groupValues[2]
                val label = rawLabel.substring(1, rawLabel.length - 1)
                val target = rawTarget.substring(1, rawTarget.length - 1)
                result.append('[').append(mojangToAnsi(label, includeLinks = false)).append(']')
                result.append('(').append(ANSI_LINK).append(target).append(RESET.ansiFg).append(')')
            }
        }

        cursor = match.range.last + 1
    }
    if (cursor < text.length) result.append(text, cursor, text.length)
    result.append(RESET.ansiFg)
    return result.toString()
}

/**
 * @param start the starting [Color]
 * @param end the ending [Color]
 * @return the [String] with a gradient from [start] to [end]
 */
fun String.gradient(start: Color, end: Color): String {
    if (isEmpty()) return end.hexMojang() + this
    if (start == end) return start.hexMojang() + this
    if (length < 2) return start.hexMojang() + this + end.hexMojang()

    val strip = replace(miniTagRegex, "").replace("\\<", "<").stripDecorCodes().lastIndex
    val factor = if (strip <= 0) 0F else 1F / strip

    val result = StringBuilder(length * 14 + (length - strip + 1) * 2)
    var decor = ""
    var textIndex = 0
    var gradientIndex = 0
    while (textIndex < length) {
        val char = this[textIndex]
        if ((char in [SECTION, COLOR_DELIM]) && textIndex < length - 1) {
            val preDecor = substring(textIndex, textIndex + 2)
            if (codeDecorRegex.matches(preDecor)) {
                decor = if (preDecor[1] == 'r') "" else decor + preDecor
                textIndex += 2
                continue
            }
        }
        // Tags stay uncolored and uncounted; an escaped `\<` is one character, so its escape holds.
        if (char == '<') miniTagRegex.matchAt(this, textIndex)?.let {
            result.append(it.value)
            textIndex += it.value.length
            continue
        }
        val escaped = char == '\\' && this.getOrNull(textIndex + 1) == '<'
        result
            .append(start.mixbox(end, gradientIndex * factor).hexMojang())
            .append(decor)
            .append(char)
        if (escaped) result.append('<')
        textIndex += if (escaped) 2 else 1
        gradientIndex++
    }
    return result.toString()
}
