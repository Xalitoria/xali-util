import com.charleskorn.kaml.Yaml
import com.xalitoria.util.config.YamlFile
import com.xalitoria.util.kotlin.parseDuration
import com.xalitoria.util.kotlin.stringFilter
import com.xalitoria.util.kotlin.toggle
import com.xalitoria.util.message.PLAIN
import com.xalitoria.util.message.Pager
import com.xalitoria.util.message.Placeholderable
import com.xalitoria.util.message.fail
import com.xalitoria.util.message.formatArgs
import com.xalitoria.util.message.pass
import com.xalitoria.util.message.send
import com.xalitoria.util.message.verbatim
import com.xalitoria.util.serial.message.Recipient
import com.xalitoria.util.serial.message.State
import com.xalitoria.util.serial.message.StringList
import com.xalitoria.util.serial.toBigDecimalOrNull
import com.xalitoria.util.serial.toUuidOrNull
import kotlinx.serialization.Serializable
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import java.math.BigDecimal
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class Durations {
    @Test
    fun `times are read like 30s, 5m, 2h and 1h 30m`() {
        assertEquals(30.seconds, parseDuration("key", "30s"))
        assertEquals(5.minutes, parseDuration("key", " 5m "))
        assertEquals(90.minutes, parseDuration("key", "1h 30m"))
        assertEquals(0.seconds, parseDuration("key", "0s"))
    }

    @Test
    fun `a wrong time names the setting`() {
        val error = assertFailsWith<IllegalArgumentException> { parseDuration("cooldown", "soon") }
        assertTrue("cooldown" in error.message.orEmpty())
        assertTrue("soon" in error.message.orEmpty())
        assertFailsWith<IllegalArgumentException> { parseDuration("cooldown", "-5m") }
        assertFailsWith<IllegalArgumentException> { parseDuration("cooldown", "Infinity") }
        assertFailsWith<IllegalArgumentException> { parseDuration("cooldown", "") }
        assertEquals(2.hours, parseDuration("cooldown", "2h"))
    }
}

class Text {
    @Test
    fun `verbatim keeps what is written and drops what would format it`() {
        assertEquals("Steve", "Steve".verbatim())
        assertEquals("hello", "&ahello".verbatim())
        assertEquals("\\<red>x", "<red>x".verbatim())
    }

    @Test
    fun `arguments fill the numbered holes`() {
        assertEquals("a b a", "{0} {1} {0}".formatArgs("a", "b"))
        assertEquals("null", "{0}".formatArgs(null))
        assertEquals("{1}", "{1}".formatArgs("a"))
    }

    @Test
    fun `Audience messaging formats and delivers components without Bukkit`() {
        val received = mutableListOf<Component>()
        val audience = object : Audience {
            override fun sendMessage(message: Component) {
                received += message
            }
        }
        audience.pass("Hello {0}", "Steve")
        audience.fail("Denied {0}", "Alex")
        audience send null
        assertEquals(2, received.size)
        assertEquals("Hello Steve", PLAIN.serialize(received[0]))
        assertEquals("Denied Alex", PLAIN.serialize(received[1]))
    }
}

class Collections {
    @Test
    fun `toggle adds and removes`() {
        val set = mutableSetOf("a")
        assertFalse(set.toggle("a"))
        assertTrue(set.isEmpty())
        assertTrue(set.toggle("a"))
        assertTrue(set.toggle("a", state = true))
        assertEquals(["a"], set.toList())
    }

    @Test
    fun `toggle leaves the collection in the state it returns`() {
        val list = mutableListOf("a")
        assertTrue(list.toggle("a", state = true))
        assertEquals(["a"], list)
        list += "a"
        assertFalse(list.toggle("a", state = false))
        assertTrue(list.isEmpty())
        assertTrue(list.toggle("a", state = true))
        assertEquals(["a"], list)
    }

    @Test
    fun `a short query matches the start and a longer one anywhere`() {
        val names = ["Steve", "Alex", "Stella", "Esteban"]
        assertEquals(["Steve", "Stella"], names.stringFilter("s"))
        assertEquals(["Steve", "Stella", "Esteban"], names.stringFilter("ste"))
        assertEquals(["Alex"], names.stringFilter("LE"))
    }
}

class Pagers {
    @Test
    fun `pages hold perPage elements and the last holds the rest`() {
        val pager = Pager(perPage = 3, elements = [1, 2, 3, 4, 5, 6, 7].toTypedArray())
        assertEquals(3, pager.totalPages)
        assertEquals([1, 2, 3], pager.getPage(1))
        assertEquals([7], pager.getPage(3))
        assertEquals([7], pager.getPage(99))
    }

    @Test
    fun `no elements is one empty page`() {
        val pager = Pager<Int>()
        assertEquals(1, pager.totalPages)
        assertTrue(pager.getPage().isEmpty())
    }
}

class Parsing {
    @Test
    fun `a UUID or a number that is wrong is null`() {
        assertNull("nope".toUuidOrNull())
        assertEquals("00000000-0000-4000-8000-000000000000", "00000000-0000-4000-8000-000000000000".toUuidOrNull().toString())
        assertNull("1x".toBigDecimalOrNull())
        assertEquals(BigDecimal("1.50"), "1.50".toBigDecimalOrNull())
    }
}

class SerialMessages {
    @Serializable
    private data class Sample(
        val state: State = State("Enabled.", "Disabled."),
        val pair: Recipient = Recipient("Sent to {0}.", "From {0}."),
        val list: StringList = StringList(element = "{line}. {name}", header = "Page {current_page}/{last_page}", footer = null),
    )

    private class Row(private val name: String) : Placeholderable {
        override fun setPlaceholders(message: String, prefix: String): String =
            message.replace("{${prefix}name}", name)
    }

    @Test
    fun `State, Recipient and StringList round-trip cleanly with structural equality`() {
        val sample = Sample()
        val yaml = Yaml.default.encodeToString(Sample.serializer(), sample)
        val decoded = Yaml.default.decodeFromString(Sample.serializer(), yaml)
        assertEquals(sample, decoded)
        assertEquals("&aEnabled.", decoded.state.get(true))
        assertEquals("&cDisabled.", decoded.state.get(false))
        assertEquals("Sent to Alex.", decoded.pair.formatSender("Alex"))
        assertEquals("From Steve.", decoded.pair.formatTarget("Steve"))

        val pager = Pager(perPage = 2, currentPage = 1, Row("Alex"), Row("Steve"), Row("Notch"))
        val rendered = decoded.list.setPlaceholders(pager).trimEnd('\n', '\r')
        assertEquals("Page 1/2\n1. Alex\n2. Steve", rendered)
    }
}

class YamlFiles {
    @Serializable
    private data class Nested(
        val accepted: Recipient = Recipient("Accepted {0}.", "{0} accepted."),
        val count: Int = 5,
    )

    @Test
    fun `loadOrBackup backs up incompatible config and writes defaults without clobbering earlier backups`() {
        val dir = Files.createTempDirectory("xali-util-yaml")
        try {
            val file = dir.resolve("en-us.yml")
            // Old schema where `accepted` was a scalar instead of a Recipient object.
            val oldV1 = "accepted: \"&aYou are now friends with {0}.\"\ncount: 5\n"
            file.writeText(oldV1)

            // Strict load() still throws and leaves the existing file untouched.
            assertFailsWith<Exception> { YamlFile(file, Nested.serializer(), ::Nested).load() }
            assertEquals(oldV1, file.readText())

            // loadOrBackup moves the broken file to .bak and writes the default config.
            var callbackBackup: Path? = null
            var callbackError: Exception? = null
            val yamlFile = YamlFile(file, Nested.serializer(), ::Nested)
            val firstBackup = yamlFile.loadOrBackup { b, e ->
                callbackBackup = b
                callbackError = e
            }
            assertEquals(dir.resolve("en-us.yml.bak"), firstBackup)
            assertEquals(firstBackup, callbackBackup)
            assertTrue(callbackError != null)
            assertEquals(oldV1, firstBackup!!.readText())
            assertEquals(Nested(), yamlFile.data)

            // Subsequent loadOrBackup on the newly written defaults succeeds with no backup.
            assertNull(YamlFile(file, Nested.serializer(), ::Nested).loadOrBackup())

            // A second broken file creates .bak.1 and preserves the first .bak intact.
            val oldV2 = "accepted: [\ninvalid: yaml"
            file.writeText(oldV2)
            val secondBackup = YamlFile(file, Nested.serializer(), ::Nested).loadOrBackup()
            assertEquals(dir.resolve("en-us.yml.bak.1"), secondBackup)
            assertEquals(oldV1, firstBackup.readText())
            assertEquals(oldV2, secondBackup!!.readText())

            // Validation failure also triggers backup-and-reset.
            file.writeText("count: -1\n")
            val validated = YamlFile(file, Nested.serializer(), ::Nested)
            val thirdBackup = validated.loadOrBackup(validate = { require(it.count > 0) { "count must be positive" } })
            assertEquals(dir.resolve("en-us.yml.bak.2"), thirdBackup)
            assertEquals(5, validated.data.count)
            assertTrue(file.exists())
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
