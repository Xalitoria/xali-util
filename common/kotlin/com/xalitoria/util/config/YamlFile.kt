package com.xalitoria.util.config

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import java.nio.charset.MalformedInputException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.createDirectories
import kotlin.io.path.exists

/**
 * Typed YAML configuration file backed by `kaml` with atomic saves, missing-file default generation, and automatic
 * `.bak` rotation for malformed configs via [loadOrBackup]. Unknown keys are ignored so existing admin files keep working.
 */
class YamlFile<T>(
    private val path: Path,
    private val serializer: KSerializer<T>,
    private val default: () -> T,
    private val yaml: Yaml = Yaml(
        configuration = YamlConfiguration(strictMode = false, encodeDefaults = true)
    )
) {
    /** Path of the backing YAML file. */
    val file: Path get() = path

    /** Currently loaded configuration snapshot. */
    @Volatile
    var data: T = default()
        private set

    /** Loads [path] into [data], writing [default] if missing; calls [copyDefaultFromResources] first when provided. */
    fun load(copyDefaultFromResources: (Path) -> Unit = {}) {
        loadValidated(validate = {}, copyDefaultFromResources = copyDefaultFromResources)
    }

    /**
     * Loads [path] and runs [validate] before updating [data], so a syntax, schema, or validation error leaves the
     * previous [data] intact and throws a formatted [ConfigLoadException].
     */
    fun loadValidated(validate: (T) -> Unit, copyDefaultFromResources: (Path) -> Unit = {}) {
        var text: String? = null
        try {
            copyDefaultFromResources(path)
            val loaded = if (!path.exists()) {
                val d = default()
                validate(d)
                save(d)
                return
            } else {
                text = Files.readString(path)
                val decoded = yaml.decodeFromString(serializer, text)
                validate(decoded)
                decoded
            }
            data = loaded
        } catch (e: Exception) {
            throw ConfigErrors.toException(path, e, text)
        }
    }

    /**
     * Loads [path]; if the existing file is malformed or incompatible with the current schema (for example after a
     * plugin update), moves it aside to `<file>.bak` (or `<file>.bak.<n>` so earlier backups are never overwritten),
     * writes the default configuration in its place, invokes [onBackup], and returns the backup path.
     *
     * Returns `null` when the file loaded cleanly or was created fresh because it did not exist.
     */
    fun loadOrBackup(
        copyDefaultFromResources: (Path) -> Unit = {},
        validate: (T) -> Unit = {},
        onBackup: (backup: Path, error: Exception) -> Unit = { _, _ -> },
    ): Path? {
        var text: String? = null
        return try {
            copyDefaultFromResources(path)
            if (!path.exists()) {
                val d = default()
                validate(d)
                save(d)
            } else {
                text = Files.readString(path)
                val loaded = yaml.decodeFromString(serializer, text)
                validate(loaded)
                data = loaded
            }
            null
        } catch (e: Exception) {
            val formatted = ConfigErrors.toException(path, e, text)
            if (!isBrokenConfigError(e) || !path.exists()) throw formatted
            val backup = backup(path)
            copyDefaultFromResources(path)
            if (path.exists()) {
                val freshText = Files.readString(path)
                val loaded = yaml.decodeFromString(serializer, freshText)
                validate(loaded)
                data = loaded
            } else {
                val defaults = default()
                save(defaults)
            }
            onBackup(backup, formatted)
            backup
        }
    }

    /** Atomically serializes and writes [value] to [path] via a temporary file and updates [data]. */
    fun save(value: T = this.data) {
        val dir = path.parent
        dir?.createDirectories()
        val text = yaml.encodeToString(serializer, value)
        val tmp = Files.createTempFile(dir ?: Path.of("."), path.fileName.toString(), ".tmp")
        try {
            Files.writeString(tmp, text)
            try {
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Throwable) {
            runCatching { Files.deleteIfExists(tmp) }
            throw e
        }
        this.data = value
    }

    companion object {
        /** Whether [error] indicates a malformed or schema-incompatible configuration rather than an I/O failure. */
        fun isBrokenConfigError(error: Throwable): Boolean {
            if (error is ConfigLoadException) return error.cause?.let(::isBrokenConfigError) ?: true
            return error is SerializationException || error is IllegalArgumentException || error is MalformedInputException
        }

        /**
         * Moves [path] aside to `<name>.bak` (or `<name>.bak.1`, `<name>.bak.2`, ... if earlier backups already exist)
         * without overwriting an existing backup, and returns the created backup path.
         */
        fun backup(path: Path): Path {
            val fileName = path.fileName.toString()
            var index = 0
            while (true) {
                val suffix = if (index == 0) ".bak" else ".bak.$index"
                val candidate = path.resolveSibling(fileName + suffix)
                if (candidate.exists()) {
                    index++
                    continue
                }
                try {
                    return Files.move(path, candidate)
                } catch (_: FileAlreadyExistsException) {
                    index++
                }
            }
        }
    }
}
