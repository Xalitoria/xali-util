@file:Suppress("NOTHING_TO_INLINE", "unused")

package com.xalitoria.util.color

import com.xalitoria.util.color.resolver.AllColorResolver
import com.xalitoria.util.color.resolver.BukkitCodeResolver
import com.xalitoria.util.color.resolver.BukkitColorResolver
import com.xalitoria.util.color.resolver.BukkitDecorResolver
import com.xalitoria.util.color.resolver.HexColorResolver
import com.xalitoria.util.color.resolver.TemplateColorResolver
import com.xalitoria.util.color.resolver.TemplateGradientResolver

/** Converts Bukkit `&x` hex sequences to MiniMessage tags, ending prior decorations like legacy chat. */
inline fun String.componentBukkitCodes(): String = BukkitColorResolver.component(this)
/** Applies [componentBukkitCodes] to each string in this iterable. */
inline fun <T : Iterable<String>> T.componentBukkitCodes(): List<String> =
    map { it.componentBukkitCodes() }
/** Applies [componentBukkitCodes] to each string in this array. */
inline fun Array<String>.componentBukkitCodes() =
    map { it.componentBukkitCodes() }.toTypedArray()

/** Converts legacy `&0`..`&f`/`&r` color codes to MiniMessage tags. */
inline fun String.componentColorCodes(): String = BukkitCodeResolver.component(this)
/** Applies [componentColorCodes] to each string in this iterable. */
inline fun <T : Iterable<String>> T.componentColorCodes(): List<String> =
    map { it.componentColorCodes() }
/** Applies [componentColorCodes] to each string in this array. */
inline fun Array<String>.componentColorCodes() =
    map { it.componentColorCodes() }.toTypedArray()

/** Converts legacy `&k`..`&o` decoration codes to MiniMessage tags. */
inline fun String.componentDecorCodes(): String = BukkitDecorResolver.component(this)
/** Applies [componentDecorCodes] to each string in this iterable. */
inline fun <T : Iterable<String>> T.componentDecorCodes(): List<String> =
    map { it.componentDecorCodes() }
/** Applies [componentDecorCodes] to each string in this array. */
inline fun Array<String>.componentDecorCodes() =
    map { it.componentDecorCodes() }.toTypedArray()

/** Converts `&#RRGGBB` and `&#RGB` hex codes to MiniMessage tags. */
inline fun String.componentHexCodes(): String = HexColorResolver.component(this)
/** Applies [componentHexCodes] to each string in this iterable. */
inline fun <T : Iterable<String>> T.componentHexCodes(): List<String> =
    map { it.componentHexCodes() }
/** Applies [componentHexCodes] to each string in this array. */
inline fun Array<String>.componentHexCodes() =
    map { it.componentHexCodes() }.toTypedArray()

/** Converts `{#name}` and `{#RRGGBB}` template colors to MiniMessage tags. */
inline fun String.componentNamedColors(): String = TemplateColorResolver.component(this)
/** Applies [componentNamedColors] to each string in this iterable. */
inline fun <T : Iterable<String>> T.componentNamedColors(): List<String> =
    map { it.componentNamedColors() }
/** Applies [componentNamedColors] to each string in this array. */
inline fun Array<String>.componentNamedColors() =
    map { it.componentNamedColors() }.toTypedArray()

/** Converts CMI `{#start>}...{#end<}` gradients to MiniMessage tags. */
inline fun String.componentCmiGradients(): String = TemplateGradientResolver.component(this)
/** Applies [componentCmiGradients] to each string in this iterable. */
inline fun <T : Iterable<String>> T.componentCmiGradients(): List<String> =
    map { it.componentCmiGradients() }
/** Applies [componentCmiGradients] to each string in this array. */
inline fun Array<String>.componentCmiGradients() =
    map { it.componentCmiGradients() }.toTypedArray()

/** Converts every supported legacy, hex, named color, and CMI gradient syntax to MiniMessage tags. */
inline fun String.componentColors(): String = AllColorResolver.component(this)
/** Applies [componentColors] to each string in this iterable. */
inline fun <T : Iterable<String>> T.componentColors(): List<String> =
    map { it.componentColors() }
/** Applies [componentColors] to each string in this array. */
inline fun Array<String>.componentColors() =
    map { it.componentColors() }.toTypedArray()
