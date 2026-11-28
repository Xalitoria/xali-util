@file:Suppress("NOTHING_TO_INLINE", "unused")

package com.xalitoria.util.color

import com.xalitoria.util.color.resolver.AllColorResolver
import com.xalitoria.util.color.resolver.BukkitCodeResolver
import com.xalitoria.util.color.resolver.BukkitColorResolver
import com.xalitoria.util.color.resolver.BukkitDecorResolver
import com.xalitoria.util.color.resolver.HexColorResolver
import com.xalitoria.util.color.resolver.TemplateColorResolver
import com.xalitoria.util.color.resolver.TemplateGradientResolver

/**
 * What a color does besides coloring: it ends the decorations before it, as in legacy chat. Negations rather than
 * `<reset>`, which closes every open tag, so that `<click:...>&b&lText &9&lMore</click>` keeps its click.
 */

inline fun String.componentBukkitCodes(): String = BukkitColorResolver.component(this)
inline fun <T : Iterable<String>> T.componentBukkitCodes(): List<String> =
    map { it.componentBukkitCodes() }
inline fun Array<String>.componentBukkitCodes() =
    map { it.componentBukkitCodes() }.toTypedArray()


inline fun String.componentColorCodes(): String = BukkitCodeResolver.component(this)
inline fun <T : Iterable<String>> T.componentColorCodes(): List<String> =
    map { it.componentColorCodes() }
inline fun Array<String>.componentColorCodes() =
    map { it.componentColorCodes() }.toTypedArray()


inline fun String.componentDecorCodes(): String = BukkitDecorResolver.component(this)
inline fun <T : Iterable<String>> T.componentDecorCodes(): List<String> =
    map { it.componentDecorCodes() }
inline fun Array<String>.componentDecorCodes() =
    map { it.componentDecorCodes() }.toTypedArray()


inline fun String.componentHexCodes(): String = HexColorResolver.component(this)
inline fun <T : Iterable<String>> T.componentHexCodes(): List<String> =
    map { it.componentHexCodes() }
inline fun Array<String>.componentHexCodes() =
    map { it.componentHexCodes() }.toTypedArray()


inline fun String.componentNamedColors(): String = TemplateColorResolver.component(this)
inline fun <T : Iterable<String>> T.componentNamedColors(): List<String> =
    map { it.componentNamedColors() }
inline fun Array<String>.componentNamedColors() =
    map { it.componentNamedColors() }.toTypedArray()


inline fun String.componentCmiGradients(): String = TemplateGradientResolver.component(this)
inline fun <T : Iterable<String>> T.componentCmiGradients(): List<String> =
    map { it.componentCmiGradients() }
inline fun Array<String>.componentCmiGradients() =
    map { it.componentCmiGradients() }.toTypedArray()


inline fun String.componentColors(): String = AllColorResolver.component(this)
inline fun <T : Iterable<String>> T.componentColors(): List<String> =
    map { it.componentColors() }
inline fun Array<String>.componentColors() =
    map { it.componentColors() }.toTypedArray()
