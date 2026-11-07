@file:Suppress("NOTHING_TO_INLINE", "unused")

package com.xalitoria.color

import com.xalitoria.color.resolver.BukkitCodeResolver
import com.xalitoria.color.resolver.BukkitColorResolver
import com.xalitoria.color.resolver.BukkitDecorResolver
import com.xalitoria.color.resolver.HexColorResolver
import com.xalitoria.color.resolver.TemplateColorResolver
import com.xalitoria.color.resolver.TemplateGradientResolver

internal val bukkitColor = BukkitColorResolver()
internal val bukkitCode = BukkitCodeResolver()
internal val bukkitDecor = BukkitDecorResolver()
internal val hex = HexColorResolver()
internal val template = TemplateColorResolver()
internal val templateGradient = TemplateGradientResolver()

/**
 * What a color does besides coloring: it ends the decorations before it, as in legacy chat. Negations rather than
 * `<reset>`, which closes every open tag, so that `<click:...>&b&lText &9&lMore</click>` keeps its click.
 */

fun String.componentBukkitCodes(): String = bukkitColor.component(this)
inline fun <T : Iterable<String>> T.componentBukkitCodes(): List<String> =
    map { it.componentBukkitCodes() }
inline fun Array<String>.componentBukkitCodes() =
    map { it.componentBukkitCodes() }.toTypedArray()


fun String.componentColorCodes(): String = bukkitCode.component(this)
inline fun <T : Iterable<String>> T.componentColorCodes(): List<String> =
    map { it.componentColorCodes() }
inline fun Array<String>.componentColorCodes() =
    map { it.componentColorCodes() }.toTypedArray()


private fun String.componentDecorCodes2(): String =
    replace(codeDecorRegex) { match ->
        when (match.groupValues[1]) {
            "k" -> "obf"
            "l" -> "b"
            "m" -> "st"
            "n" -> "u"
            "o" -> "i"
            "r" -> "reset"
            else -> match.value
        }.let { "<$it>" }
    }
fun String.componentDecorCodes(): String = bukkitDecor.component(this)
inline fun <T : Iterable<String>> T.componentDecorCodes(): List<String> =
    map { it.componentDecorCodes() }
inline fun Array<String>.componentDecorCodes() =
    map { it.componentDecorCodes() }.toTypedArray()


fun String.componentHexCodes(): String = hex.component(this)
inline fun <T : Iterable<String>> T.componentHexCodes(): List<String> =
    map { it.componentHexCodes() }
inline fun Array<String>.componentHexCodes() =
    map { it.componentHexCodes() }.toTypedArray()


fun String.componentNamedColors(): String = template.component(this)
inline fun <T : Iterable<String>> T.componentNamedColors(): List<String> =
    map { it.componentNamedColors() }
inline fun Array<String>.componentNamedColors() =
    map { it.componentNamedColors() }.toTypedArray()


fun String.componentCmiGradients(): String = templateGradient.component(this)
inline fun <T : Iterable<String>> T.componentCmiGradients(): List<String> =
    map { it.componentCmiGradients() }
inline fun Array<String>.componentCmiGradients() =
    map { it.componentCmiGradients() }.toTypedArray()


fun String.componentColors(): String = applyCmiGradients()
    .replace(mojangColorRegex) { match ->
        if (match.value.length < 14) match.value
        else match.value.drop(3).replace(SECTION.toString(), "").let { "$CLEAR<color:#$it>" }
    }
    .replace(SECTION, COLOR_DELIM)
    .componentNamedColors()
    .componentHexCodes().componentBukkitCodes()
    .componentDecorCodes().componentColorCodes()
inline fun <T : Iterable<String>> T.componentColors(): List<String> =
    map { it.componentColors() }
inline fun Array<String>.componentColors() =
    map { it.componentColors() }.toTypedArray()
