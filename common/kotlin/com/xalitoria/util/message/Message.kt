package com.xalitoria.util.message

import com.xalitoria.util.color.CodedColor
import com.xalitoria.util.color.applyColors
import com.xalitoria.util.color.componentColors
import com.xalitoria.util.color.unescapeGradients
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import java.util.logging.Level
import java.util.logging.Logger

val GCOMP = GsonComponentSerializer.gson()
val MINI = MiniMessage.miniMessage()
val PLAIN = PlainTextComponentSerializer.plainText()

var PASS_COLOR = CodedColor.GREEN.toString()
var INFO_COLOR = CodedColor.BLUE.toString()
var WARN_COLOR = CodedColor.YELLOW.toString()
var FAIL_COLOR = CodedColor.RED.toString()

fun String.formatArgs(vararg args: Any?): String {
    var result = this
    args.forEachIndexed { index, arg ->
        result = result.replace("{$index}", arg.toString())
    }
    return result
}

fun String.toComponent(): Component =
    unescapeGradients()
    .applyColors()
    .componentColors()
    .let(MINI::deserialize)

private fun Audience.sendFormatted(message: String?, vararg replace: Any?) {
    message
        ?.formatArgs(*replace)
        // Not minified: that takes redundant codes out, and what was on both sides of one would join into a tag that was never checked.
        ?.applyColors()
        ?.componentColors()
        ?.let(MINI::deserialize)
        ?.let(::sendMessage)
}
fun Audience.send(message: String, vararg replace: Any?) { sendFormatted(message, *replace) }
fun Audience.pass(message: String, vararg replace: Any?) { send(PASS_COLOR + message, *replace) }
fun Audience.info(message: String, vararg replace: Any?) { send(INFO_COLOR + message, *replace) }
fun Audience.warn(message: String, vararg replace: Any?) { send(WARN_COLOR + message, *replace) }
fun Audience.fail(message: String, vararg replace: Any?) { send(FAIL_COLOR + message, *replace) }

infix fun Audience.send(message: String?) { message?.let { sendFormatted(it) } }
infix fun Audience.pass(message: String?) { message?.let(::pass) }
infix fun Audience.info(message: String?) { message?.let(::info) }
infix fun Audience.warn(message: String?) { message?.let(::warn) }
infix fun Audience.fail(message: String?) { message?.let(::fail) }

fun Logger.send(message: String, vararg replace: Any?) { message.formatArgs(*replace).toComponent().let(PLAIN::serialize).let(::info) }
fun Logger.pass(message: String, vararg replace: Any?) { send(PASS_COLOR + message, *replace) }
fun Logger.info(message: String, vararg replace: Any?) { send(INFO_COLOR + message, *replace) }
fun Logger.warn(message: String, vararg replace: Any?) { (WARN_COLOR + message).formatArgs(*replace).toComponent().let(PLAIN::serialize).let(::warning) }
fun Logger.fail(message: String, vararg replace: Any?) { (FAIL_COLOR + message).formatArgs(*replace).toComponent().let(PLAIN::serialize).let(::severe) }
fun Logger.fail(message: String, throwable: Throwable, vararg replace: Any?) {
    // Passed to Logger.log so the stack trace never runs through formatArgs or MiniMessage (`<init>` is not a tag).
    val rendered = (FAIL_COLOR + message).formatArgs(*replace).toComponent().let(PLAIN::serialize)
    log(Level.SEVERE, rendered, throwable)
}

infix fun Logger.send(message: String?) { message?.let(::send) }
infix fun Logger.pass(message: String?) { message?.let(::pass) }
infix fun Logger.info(message: String?) { message?.let { send(INFO_COLOR + it) } } // info is shadowed by original Logger class
infix fun Logger.warn(message: String?) { message?.let(::warn) }
infix fun Logger.fail(message: String?) { message?.let(::fail) }
