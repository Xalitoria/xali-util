package com.xalitoria.util.velocity.message

import com.xalitoria.util.message.FAIL_COLOR
import com.xalitoria.util.message.INFO_COLOR
import com.xalitoria.util.message.PASS_COLOR
import com.xalitoria.util.message.PLAIN
import com.xalitoria.util.message.WARN_COLOR
import com.xalitoria.util.strings.formatArgs
import com.xalitoria.util.message.toComponent
import org.slf4j.Logger

private fun formatPlain(message: String, vararg replace: Any?): String =
    PLAIN.serialize(message.formatArgs(*replace).toComponent())

/** Strips color/MiniMessage formatting from [message] and logs it at `INFO` level. */
fun Logger.send(message: String, vararg replace: Any?) = info(formatPlain(message, *replace))

/** Strips formatting and logs [message] at `INFO` level with [PASS_COLOR] semantics. */
fun Logger.pass(message: String, vararg replace: Any?) = info(formatPlain(PASS_COLOR + message, *replace))

/** Strips formatting and logs [message] at `INFO` level with [INFO_COLOR] semantics. */
fun Logger.sendInfo(message: String, vararg replace: Any?) = info(formatPlain(INFO_COLOR + message, *replace))

/** Strips formatting and logs [message] at `WARN` level. */
fun Logger.sendWarn(message: String, vararg replace: Any?) = warn(formatPlain(WARN_COLOR + message, *replace))

/** Strips formatting and logs [message] at `ERROR` level. */
fun Logger.fail(message: String, vararg replace: Any?) = error(formatPlain(FAIL_COLOR + message, *replace))

/** Strips formatting and logs [message] with [throwable] at `ERROR` level. */
fun Logger.fail(message: String, throwable: Throwable, vararg replace: Any?) =
    error(formatPlain(FAIL_COLOR + message, *replace), throwable)

/** Logs [message] at `INFO` level if non-null. */
infix fun Logger.send(message: String?) { message?.let { send(it) } }
/** Logs [message] at `INFO` level if non-null. */
infix fun Logger.pass(message: String?) { message?.let { pass(it) } }
/** Logs [message] at `INFO` level if non-null. */
infix fun Logger.sendInfo(message: String?) { message?.let { sendInfo(it) } }
/** Logs [message] at `WARN` level if non-null. */
infix fun Logger.sendWarn(message: String?) { message?.let { sendWarn(it) } }
/** Logs [message] at `ERROR` level if non-null. */
infix fun Logger.fail(message: String?) { message?.let { fail(it) } }
