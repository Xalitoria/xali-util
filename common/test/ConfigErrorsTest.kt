import com.xalitoria.util.config.ConfigErrors
import com.xalitoria.util.config.ConfigLoadException
import com.xalitoria.util.config.YamlFile
import com.xalitoria.util.config.logConfigError
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.nio.charset.MalformedInputException
import java.nio.file.Files
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConfigErrorsTest {
    @Serializable
    private enum class Mode {
        @SerialName("fast") FAST,
        @SerialName("safe") SAFE,
    }

    @Serializable
    private data class Sample(
        val port: Int = 8123,
        val enabled: Boolean = true,
        val mode: Mode = Mode.FAST,
        val required: String = "ok",
    )

    @Serializable
    private data class StrictSample(
        val required: String,
    )

    private class CapturingHandler : Handler() {
        val records = ArrayList<LogRecord>()
        override fun publish(record: LogRecord) { records += record }
        override fun flush() = Unit
        override fun close() = Unit
    }

    private fun testLogger(): Pair<Logger, CapturingHandler> {
        val logger = Logger.getAnonymousLogger().apply { useParentHandlers = false; level = Level.ALL }
        val handler = CapturingHandler()
        logger.addHandler(handler)
        return logger to handler
    }

    @Test
    fun `scalar format error reports file, line, key path, and caret snippet`() {
        val dir = Files.createTempDirectory("xali-cfg-err")
        try {
            val file = dir.resolve("config.yml")
            file.writeText("enabled: true\nport: not-a-number\n")

            val err = assertFailsWith<ConfigLoadException> {
                YamlFile(file, Sample.serializer(), ::Sample).load()
            }
            assertEquals(2, err.line)
            assertEquals("port", err.keyPath)
            assertTrue("config.yml" in err.summary, err.summary)
            assertTrue("line 2" in err.summary, err.summary)
            assertTrue("expected a whole number" in err.summary, err.summary)
            assertTrue("not-a-number" in err.summary, err.summary)
            assertTrue("2 | port: not-a-number" in err.details, err.details)
            assertTrue("^" in err.details, err.details)
            assertTrue(YamlFile.isBrokenConfigError(err))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `duplicate key and missing required property are formatted cleanly`() {
        val dir = Files.createTempDirectory("xali-cfg-dup")
        try {
            val dupFile = dir.resolve("dup.yml")
            dupFile.writeText("port: 8000\nport: 9000\n")
            val dup = assertFailsWith<ConfigLoadException> {
                YamlFile(dupFile, Sample.serializer(), ::Sample).load()
            }
            assertTrue("duplicate key 'port'" in dup.summary, dup.summary)
            assertTrue("line 1" in dup.summary, dup.summary)
            assertEquals(2, dup.line)

            val missingFile = dir.resolve("strict.yml")
            missingFile.writeText("other: 1\n")
            val missing = assertFailsWith<ConfigLoadException> {
                YamlFile(missingFile, StrictSample.serializer(), default = { StrictSample("x") }).load()
            }
            assertTrue("missing required setting 'required'" in missing.summary, missing.summary)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `malformed YAML with tab indentation gives a clear space-indentation hint`() {
        val dir = Files.createTempDirectory("xali-cfg-tab")
        try {
            val file = dir.resolve("tabs.yml")
            file.writeText("enabled: true\n\tport: 8080\n")
            val err = assertFailsWith<ConfigLoadException> {
                YamlFile(file, Sample.serializer(), ::Sample).load()
            }
            assertTrue("tab" in err.summary.lowercase() && "spaces" in err.summary.lowercase(), err.summary)
            assertTrue("2 |" in err.details, err.details)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `loadValidated keeps previous data on validation failure and wraps error`() {
        val dir = Files.createTempDirectory("xali-cfg-val")
        try {
            val file = dir.resolve("config.yml")
            file.writeText("port: 9001\n")
            val cfg = YamlFile(file, Sample.serializer(), ::Sample)
            cfg.loadValidated({ require(it.port in 1..65535) { "port must be 1..65535" } })
            assertEquals(9001, cfg.data.port)

            file.writeText("port: 99999\n")
            val err = assertFailsWith<ConfigLoadException> {
                cfg.loadValidated({ require(it.port in 1..65535) { "port must be 1..65535" } })
            }
            assertTrue("port must be 1..65535" in err.summary, err.summary)
            assertEquals(9001, cfg.data.port, "previous data remains untouched on validation error")
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `logConfigError suppresses stacktrace unless debug is true`() {
        val [logger, handler] = testLogger()
        val dir = Files.createTempDirectory("xali-cfg-log")
        try {
            val file = dir.resolve("bad.yml")
            file.writeText("enabled: maybe\n")
            val err = assertFailsWith<ConfigLoadException> {
                YamlFile(file, Sample.serializer(), ::Sample).load()
            }

            logger.logConfigError(err, debug = false, hint = "Fix bad.yml and reload.")
            assertEquals(1, handler.records.size)
            assertNull(handler.records[0].thrown, "no stack trace when debug=false")
            assertTrue("expected true or false" in handler.records[0].message, handler.records[0].message)
            assertTrue("Fix bad.yml and reload." in handler.records[0].message, handler.records[0].message)

            logger.logConfigError(err, debug = true)
            assertEquals(2, handler.records.size)
            assertNotNull(handler.records[1].thrown, "stack trace attached when debug=true")
            assertFalse(handler.records[1].thrown is ConfigLoadException, "unwraps original cause for debug stack trace")
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `non-UTF8 and enum errors format cleanly`() {
        val utf8 = ConfigErrors.format(MalformedInputException(4), displayName = "messages.yml")
        assertTrue("UTF-8" in utf8.summary, utf8.summary)

        val dir = Files.createTempDirectory("xali-cfg-enum")
        try {
            val file = dir.resolve("config.yml")
            file.writeText("mode: turbo\n")
            val err = assertFailsWith<ConfigLoadException> {
                YamlFile(file, Sample.serializer(), ::Sample).load()
            }
            assertTrue("turbo" in err.summary, err.summary)
            assertTrue("config.yml" in err.summary, err.summary)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
