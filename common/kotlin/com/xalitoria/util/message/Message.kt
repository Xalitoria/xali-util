package com.xalitoria.util.message

import com.xalitoria.util.color.CodedColor
import com.xalitoria.util.color.applyCmiGradients
import com.xalitoria.util.color.applyNamedColors
import com.xalitoria.util.color.componentColors
import com.xalitoria.util.color.unescapeGradients
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import java.util.logging.Level
import java.util.logging.Logger

/** Shared Adventure Gson component serializer. */
val GCOMP = GsonComponentSerializer.gson()
/** Shared Adventure MiniMessage parser and serializer. */
val MINI = MiniMessage.miniMessage()
/** Shared Adventure plain-text component serializer. */
val PLAIN = PlainTextComponentSerializer.plainText()

/** Default color prefix prepended by [pass]. */
var PASS_COLOR = CodedColor.GREEN.toString()
/** Default color prefix prepended by [info]. */
var INFO_COLOR = CodedColor.BLUE.toString()
/** Default color prefix prepended by [warn]. */
var WARN_COLOR = CodedColor.YELLOW.toString()
/** Default color prefix prepended by [fail]. */
var FAIL_COLOR = CodedColor.RED.toString()

/** Replaces positional `{0}`, `{1}`, ... tokens with [args]; intended for debug logs, not player-supplied text. */
fun String.formatArgs(vararg args: Any?): String {
    if (args.isEmpty() || '{' !in this) return this
    var result = this
    args.forEachIndexed { index, arg ->
        result = result.replace("{$index}", arg.toString())
    }
    return result
}

/** Parses legacy color codes, hex/named colors, CMI gradients, and MiniMessage tags into an Adventure [Component]. */
fun String.toComponent(): Component =
    unescapeGradients()
    .applyCmiGradients()
    .applyNamedColors()
    .componentColors()
    .let(MINI::deserialize)

private fun Audience.sendFormatted(message: String?, vararg replace: Any?) {
    message
        ?.formatArgs(*replace)
        // Not minified: that takes redundant codes out, and what was on both sides of one would join into a tag that was never checked.
        ?.applyCmiGradients()
        ?.applyNamedColors()
        ?.componentColors()
        ?.let(MINI::deserialize)
        ?.let(::sendMessage)
}
/** Formats and sends [message] to this [Audience]. */
fun Audience.send(message: String, vararg replace: Any?) { sendFormatted(message, *replace) }
/** Formats and sends [message] prefixed with [PASS_COLOR]. */
fun Audience.pass(message: String, vararg replace: Any?) { send(PASS_COLOR + message, *replace) }
/** Formats and sends [message] prefixed with [INFO_COLOR]. */
fun Audience.info(message: String, vararg replace: Any?) { send(INFO_COLOR + message, *replace) }
/** Formats and sends [message] prefixed with [WARN_COLOR]. */
fun Audience.warn(message: String, vararg replace: Any?) { send(WARN_COLOR + message, *replace) }
/** Formats and sends [message] prefixed with [FAIL_COLOR]. */
fun Audience.fail(message: String, vararg replace: Any?) { send(FAIL_COLOR + message, *replace) }

/** Sends [message] if non-null. */
infix fun Audience.send(message: String?) { message?.let { sendFormatted(it) } }
/** Sends [message] prefixed with [PASS_COLOR] if non-null. */
infix fun Audience.pass(message: String?) { message?.let(::pass) }
/** Sends [message] prefixed with [INFO_COLOR] if non-null. */
infix fun Audience.info(message: String?) { message?.let(::info) }
/** Sends [message] prefixed with [WARN_COLOR] if non-null. */
infix fun Audience.warn(message: String?) { message?.let(::warn) }
/** Sends [message] prefixed with [FAIL_COLOR] if non-null. */
infix fun Audience.fail(message: String?) { message?.let(::fail) }

/** Strips color/MiniMessage formatting from [message] and logs it at `INFO` level. */
fun Logger.send(message: String, vararg replace: Any?) { message.formatArgs(*replace).toComponent().let(PLAIN::serialize).let(::info) }
/** Strips formatting and logs [message] at `INFO` level with [PASS_COLOR] semantics. */
fun Logger.pass(message: String, vararg replace: Any?) { send(PASS_COLOR + message, *replace) }
/** Strips formatting and logs [message] at `INFO` level with [INFO_COLOR] semantics. */
fun Logger.info(message: String, vararg replace: Any?) { send(INFO_COLOR + message, *replace) }
/** Strips formatting and logs [message] at `WARNING` level. */
fun Logger.warn(message: String, vararg replace: Any?) { (WARN_COLOR + message).formatArgs(*replace).toComponent().let(PLAIN::serialize).let(::warning) }
/** Strips formatting and logs [message] at `SEVERE` level. */
fun Logger.fail(message: String, vararg replace: Any?) { (FAIL_COLOR + message).formatArgs(*replace).toComponent().let(PLAIN::serialize).let(::severe) }
/** Strips formatting and logs [message] with [throwable] at `SEVERE` level. */
fun Logger.fail(message: String, throwable: Throwable, vararg replace: Any?) {
    // Passed to Logger.log so the stack trace never runs through formatArgs or MiniMessage (`<init>` is not a tag).
    val rendered = (FAIL_COLOR + message).formatArgs(*replace).toComponent().let(PLAIN::serialize)
    log(Level.SEVERE, rendered, throwable)
}

/** Logs [message] at `INFO` level if non-null. */
infix fun Logger.send(message: String?) { message?.let(::send) }
/** Logs [message] at `INFO` level if non-null. */
infix fun Logger.pass(message: String?) { message?.let(::pass) }
/** Logs [message] at `INFO` level if non-null (infix variant avoiding shadowing of `Logger.info`). */
infix fun Logger.info(message: String?) { message?.let { send(INFO_COLOR + it) } }
/** Logs [message] at `WARNING` level if non-null. */
infix fun Logger.warn(message: String?) { message?.let(::warn) }
/** Logs [message] at `SEVERE` level if non-null. */
infix fun Logger.fail(message: String?) { message?.let(::fail) }
