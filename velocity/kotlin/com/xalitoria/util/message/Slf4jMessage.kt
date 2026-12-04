package com.xalitoria.util.message

import org.slf4j.Logger

private fun formatPlain(message: String, vararg replace: Any?): String =
    PLAIN.serialize(message.formatArgs(*replace).toComponent())

fun Logger.send(message: String, vararg replace: Any?) {
    info(formatPlain(message, *replace))
}

fun Logger.pass(message: String, vararg replace: Any?) {
    info(formatPlain(PASS_COLOR + message, *replace))
}

fun Logger.sendInfo(message: String, vararg replace: Any?) {
    info(formatPlain(INFO_COLOR + message, *replace))
}

fun Logger.sendWarn(message: String, vararg replace: Any?) {
    warn(formatPlain(WARN_COLOR + message, *replace))
}

fun Logger.fail(message: String, vararg replace: Any?) {
    error(formatPlain(FAIL_COLOR + message, *replace))
}

fun Logger.fail(message: String, throwable: Throwable, vararg replace: Any?) {
    error(formatPlain(FAIL_COLOR + message, *replace), throwable)
}

infix fun Logger.send(message: String?) { message?.let { send(it) } }
infix fun Logger.pass(message: String?) { message?.let { pass(it) } }
infix fun Logger.sendInfo(message: String?) { message?.let { sendInfo(it) } }
infix fun Logger.sendWarn(message: String?) { message?.let { sendWarn(it) } }
infix fun Logger.fail(message: String?) { message?.let { fail(it) } }
