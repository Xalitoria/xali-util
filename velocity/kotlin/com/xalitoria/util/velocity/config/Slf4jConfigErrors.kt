package com.xalitoria.util.velocity.config

import com.xalitoria.util.config.ConfigErrors
import com.xalitoria.util.config.ConfigLoadException
import org.slf4j.Logger
import java.nio.file.Path

/** Logs a formatted configuration error to this SLF4J [Logger], omitting the stack trace unless [debug] is true. */
fun Logger.logConfigError(
    error: Throwable,
    file: Path? = null,
    source: String? = null,
    displayName: String? = null,
    debug: Boolean = false,
    warn: Boolean = false,
    hint: String? = null,
): ConfigErrors.Formatted {
    val formatted = ConfigErrors.format(error, file, source, displayName)
    val text = buildString {
        append(formatted.details)
        if (!hint.isNullOrBlank()) append('\n').append(hint)
    }
    val cause = (error as? ConfigLoadException)?.cause ?: error
    when {
        warn && debug -> warn(text, cause)
        warn -> warn(text)
        debug -> error(text, cause)
        else -> error(text)
    }
    return formatted
}
