package com.xalitoria.util.config

import com.charleskorn.kaml.DuplicateKeyException
import com.charleskorn.kaml.EmptyYamlDocumentException
import com.charleskorn.kaml.ForbiddenAnchorOrAliasException
import com.charleskorn.kaml.IncorrectTypeException
import com.charleskorn.kaml.InvalidPropertyValueException
import com.charleskorn.kaml.MalformedYamlException
import com.charleskorn.kaml.MissingRequiredPropertyException
import com.charleskorn.kaml.MissingTypeTagException
import com.charleskorn.kaml.NoAnchorForExtensionException
import com.charleskorn.kaml.UnexpectedNullValueException
import com.charleskorn.kaml.UnknownAnchorException
import com.charleskorn.kaml.UnknownPolymorphicTypeException
import com.charleskorn.kaml.UnknownPropertyException
import com.charleskorn.kaml.YamlException
import com.charleskorn.kaml.YamlPath
import com.charleskorn.kaml.YamlScalarFormatException
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.nio.charset.MalformedInputException
import java.nio.file.AccessDeniedException
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.util.logging.Level
import java.util.logging.Logger

/**
 * Thrown when a configuration file fails to load, parse, or validate.
 *
 * [summary] is a concise single-line description suitable for chat messages and logs; [details] adds an indented source
 * snippet with a caret pointer when the line number and source text are known. The original exception is preserved as
 * [cause] so full stack traces remain available when debug logging is enabled.
 */
class ConfigLoadException(
    val file: Path?,
    val summary: String,
    val details: String = summary,
    val line: Int? = null,
    val column: Int? = null,
    val keyPath: String? = null,
    cause: Throwable? = null,
) : RuntimeException(summary, cause)

/**
 * Formats configuration parse, schema, validation, and I/O errors into concise, admin-friendly messages with line
 * numbers, key paths, and source snippets, keeping stack traces out of the console unless debug logging is on.
 */
object ConfigErrors {
    /** Structured result of formatting a configuration error. */
    data class Formatted(
        val summary: String,
        val details: String,
        val line: Int? = null,
        val column: Int? = null,
        val keyPath: String? = null,
    )

    private val ENUM_SERIALIZATION = Regex(
        """^.+\s+does not contain element with name '([^']+)'(?: at path .*)?$""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val SNAKE_LOCATION = Regex("""(?m)^\s*in '[^']+', line \d+, column \d+:?\s*$""")
    private val SNAKE_CARET_BLOCK = Regex("""(?m)^\s*\^\s*$""")

    /** Formats [error] for [file] (and optional raw [source] text) into a clean single-line [Formatted.summary] and snippet-bearing [Formatted.details]. */
    fun format(
        error: Throwable,
        file: Path? = null,
        source: String? = null,
        displayName: String? = null,
    ): Formatted {
        if (error is ConfigLoadException && (source == null || error.details != error.summary)) {
            return Formatted(error.summary, error.details, error.line, error.column, error.keyPath)
        }
        val unwrapped = if (error is ConfigLoadException && error.cause != null) error.cause!! else error
        val resolvedFile = file ?: (error as? ConfigLoadException)?.file
        val label = displayName?.takeIf { it.isNotBlank() } ?: resolvedFile?.fileName?.toString() ?: resolvedFile?.toString()

        var line: Int? = null
        var column: Int? = null
        var keyPath: String? = null
        val reason: String

        when (unwrapped) {
            is DuplicateKeyException -> {
                line = unwrapped.duplicateLocation.line.takeIf { it > 0 }
                column = unwrapped.duplicateLocation.column.takeIf { it > 0 }
                keyPath = humanPath(unwrapped.duplicatePath)
                val key = unwrapped.key.removeSurrounding("'")
                val firstLine = unwrapped.originalLocation.line
                reason = if (firstLine > 0) "duplicate key '$key' (first defined on line $firstLine)" else "duplicate key '$key'"
            }
            is MissingRequiredPropertyException -> {
                line = unwrapped.line.takeIf { it > 0 }
                column = unwrapped.column.takeIf { it > 0 }
                keyPath = humanPath(unwrapped.path)
                reason = "missing required setting '${unwrapped.propertyName}'"
            }
            is InvalidPropertyValueException -> {
                line = unwrapped.line.takeIf { it > 0 }
                column = unwrapped.column.takeIf { it > 0 }
                keyPath = humanPath(unwrapped.path)
                val inner = unwrapped.cause as? YamlScalarFormatException
                val cleaned = if (inner != null) cleanScalarFormat(inner) else cleanScalarReason(unwrapped.reason)
                val redundant = keyPath == unwrapped.propertyName || keyPath?.endsWith(".${unwrapped.propertyName}") == true
                reason = if (redundant) cleaned else "invalid value for '${unwrapped.propertyName}': $cleaned"
            }
            is YamlScalarFormatException -> {
                line = unwrapped.line.takeIf { it > 0 }
                column = unwrapped.column.takeIf { it > 0 }
                keyPath = humanPath(unwrapped.path)
                reason = cleanScalarFormat(unwrapped)
            }
            is IncorrectTypeException -> {
                line = unwrapped.line.takeIf { it > 0 }
                column = unwrapped.column.takeIf { it > 0 }
                keyPath = humanPath(unwrapped.path)
                reason = cleanReason(unwrapped.message)
            }
            is UnexpectedNullValueException -> {
                line = unwrapped.line.takeIf { it > 0 }
                column = unwrapped.column.takeIf { it > 0 }
                keyPath = humanPath(unwrapped.path)
                reason = "expected a value here, not null or empty"
            }
            is EmptyYamlDocumentException -> {
                reason = "file is empty"
            }
            is MalformedYamlException -> {
                line = unwrapped.line.takeIf { it > 0 }
                column = unwrapped.column.takeIf { it > 0 }
                keyPath = humanPath(unwrapped.path)
                reason = cleanMalformedYaml(unwrapped.message, source, line)
            }
            is UnknownPropertyException -> {
                line = unwrapped.line.takeIf { it > 0 }
                column = unwrapped.column.takeIf { it > 0 }
                keyPath = humanPath(unwrapped.path)
                reason = cleanReason(unwrapped.message)
            }
            is UnknownAnchorException,
            is ForbiddenAnchorOrAliasException,
            is NoAnchorForExtensionException,
            is UnknownPolymorphicTypeException,
            is MissingTypeTagException,
            is YamlException -> {
                line = unwrapped.line.takeIf { it > 0 }
                column = unwrapped.column.takeIf { it > 0 }
                keyPath = humanPath(unwrapped.path)
                reason = cleanReason(unwrapped.message)
            }
            is SerializationException -> {
                reason = cleanSerialization(unwrapped)
            }
            is MalformedInputException -> {
                reason = "file is not valid UTF-8 (save it as UTF-8)"
            }
            is AccessDeniedException -> {
                reason = "permission denied reading file"
            }
            is NoSuchFileException -> {
                reason = "file does not exist"
            }
            is IOException -> {
                reason = "could not read file: ${unwrapped.message ?: unwrapped::class.java.simpleName}"
            }
            is IllegalArgumentException -> {
                reason = unwrapped.message?.trim()?.takeIf { it.isNotEmpty() } ?: "invalid setting"
            }
            else -> {
                val root = generateSequence(unwrapped) { it.cause }.last()
                reason = root.message?.trim()?.takeIf { it.isNotEmpty() } ?: root::class.java.simpleName
            }
        }

        val summary = buildString {
            if (label != null) append(label)
            if (line != null) {
                if (isNotEmpty()) append(' ')
                append("(line ").append(line)
                if (column != null) append(", col ").append(column)
                append(')')
            }
            if (keyPath != null) {
                if (isNotEmpty()) append(' ')
                append("at '").append(keyPath).append('\'')
            }
            if (isNotEmpty()) append(": ")
            append(reason)
        }

        val excerpt = if (source != null && line != null) snippet(source, line, column) else null
        val details = if (excerpt != null) "$summary\n$excerpt" else summary
        return Formatted(summary, details, line, column, keyPath)
    }

    /** Wraps [error] in a [ConfigLoadException] carrying formatted summary/details while preserving [error] as its cause. */
    fun toException(
        file: Path?,
        error: Throwable,
        source: String? = null,
        displayName: String? = null,
    ): ConfigLoadException {
        if (error is ConfigLoadException) return error
        val formatted = format(error, file, source, displayName)
        return ConfigLoadException(
            file = file,
            summary = formatted.summary,
            details = formatted.details,
            line = formatted.line,
            column = formatted.column,
            keyPath = formatted.keyPath,
            cause = error,
        )
    }

    /** Single-line admin-friendly summary of [error]. */
    fun describe(error: Throwable, file: Path? = null, source: String? = null, displayName: String? = null): String =
        format(error, file, source, displayName).summary

    /** Multi-line admin-friendly report of [error] (including source snippet when [source] and line number are known). */
    fun details(error: Throwable, file: Path? = null, source: String? = null, displayName: String? = null): String =
        format(error, file, source, displayName).details

    /**
     * Renders a two-line excerpt pointing at 1-based [line] (and optional 1-based [column]) in [source], e.g.:
     * ```
     *   14 |   port: abc
     *      |         ^
     * ```
     */
    fun snippet(source: String, line: Int, column: Int? = null, maxWidth: Int = 160): String? {
        if (line < 1 || source.isEmpty()) return null
        val lines = source.split('\n')
        if (line > lines.size) return null
        val raw = lines[line - 1].removeSuffix("\r")
        val lineNo = line.toString()
        val pad = " ".repeat(lineNo.length)
        val shown = raw.replace('\t', ' ').let { if (it.length > maxWidth) it.substring(0, maxWidth - 3) + "..." else it }
        return buildString {
            append("  ").append(lineNo).append(" | ").append(shown)
            if (column != null && column >= 1) {
                val caretOffset = (column - 1).coerceIn(0, shown.length)
                append('\n').append("  ").append(pad).append(" | ").append(" ".repeat(caretOffset)).append('^')
            }
        }
    }

    /**
     * Logs a formatted configuration error to [logger]. Stack traces are omitted unless [debug] is true.
     * Optional [hint] is appended as a follow-up line (e.g. telling the admin how to reload).
     */
    fun log(
        logger: Logger,
        error: Throwable,
        file: Path? = null,
        source: String? = null,
        displayName: String? = null,
        debug: Boolean = false,
        level: Level = Level.SEVERE,
        hint: String? = null,
    ): Formatted {
        val formatted = format(error, file, source, displayName)
        val text = buildString {
            append(formatted.details)
            if (!hint.isNullOrBlank()) append('\n').append(hint)
        }
        if (debug) {
            logger.log(level, text, (error as? ConfigLoadException)?.cause ?: error)
        } else {
            logger.log(level, text)
        }
        return formatted
    }

    private fun humanPath(path: YamlPath?): String? {
        val rendered = path?.toHumanReadableString()?.trim().orEmpty()
        if (rendered.isEmpty() || rendered == "<root>") return null
        return rendered.removePrefix("<root>.").removePrefix("<root>")
    }

    private val SCALAR_VALUE = Regex("""^Value '([^']*)' is not a valid (integer|long|short|byte|double|float|boolean).*""", RegexOption.IGNORE_CASE)

    private fun cleanScalarFormat(e: YamlScalarFormatException): String = cleanScalarReason(e.message, e.originalValue)

    private fun cleanScalarReason(raw: String?, originalValue: String? = null): String {
        val msg = cleanReason(raw)
        val match = SCALAR_VALUE.matchEntire(msg)
        val value = originalValue ?: match?.groupValues?.get(1)
        val lower = msg.lowercase()
        return when {
            value != null && ("not a valid integer" in lower || "not a valid long" in lower || "not a valid short" in lower || "not a valid byte" in lower) ->
                "expected a whole number, got '$value'"
            value != null && ("not a valid double" in lower || "not a valid float" in lower) ->
                "expected a number, got '$value'"
            value != null && "not a valid boolean" in lower ->
                "expected true or false, got '$value'"
            else -> msg
        }
    }

    private fun cleanMalformedYaml(raw: String?, source: String?, line: Int?): String {
        val text = raw?.trim().orEmpty()
        val hasTab = line != null && source != null && line in 1..source.count { it == '\n' } + 1 &&
            '\t' in source.split('\n')[line - 1]
        if (hasTab && ("tab" in text.lowercase() || "indent" in text.lowercase() || "token" in text.lowercase())) {
            return "YAML does not allow tab characters for indentation; use spaces instead"
        }
        // Strip SnakeYAML's multi-line reader/snippet dump since ConfigErrors renders its own clean line + snippet.
        val cleaned = text
            .replace(SNAKE_LOCATION, "")
            .replace(SNAKE_CARET_BLOCK, "")
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("; ")
            .removePrefix("Malformed YAML.")
            .trim()
        val base = cleaned.ifEmpty { "malformed YAML syntax" }
        return if (hasTab) "$base (hint: tab character found on this line; YAML requires spaces)" else base
    }

    private fun cleanSerialization(e: SerializationException): String {
        val raw = e.message?.trim().orEmpty()
        if (raw.isEmpty()) return "invalid configuration value"
        ENUM_SERIALIZATION.matchEntire(raw)?.let { match ->
            return "invalid value '${match.groupValues[1]}'"
        }
        return cleanReason(raw)
    }

    private fun cleanReason(raw: String?): String {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return "invalid configuration value"
        // Strip kaml's leading `at <path> on line X, column Y:` prefix if already extracted into the header.
        val stripped = text
            .replace(Regex("""^at .+ on line \d+, column \d+:\s*"""), "")
            .replace(Regex("""\s+at path: .+$"""), "")
            .replace(Regex("""\s+on line \d+, column \d+\.?$"""), "")
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        return stripped.ifEmpty { text }
    }
}

/** Logs a formatted configuration error to this [Logger], omitting the stack trace unless [debug] is true. */
fun Logger.logConfigError(
    error: Throwable,
    file: Path? = null,
    source: String? = null,
    displayName: String? = null,
    debug: Boolean = false,
    level: Level = Level.SEVERE,
    hint: String? = null,
): ConfigErrors.Formatted = ConfigErrors.log(this, error, file, source, displayName, debug, level, hint)
