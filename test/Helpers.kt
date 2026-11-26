import com.xalitoria.util.bukkit.CommandResult
import com.xalitoria.util.bukkit.isVanished
import com.xalitoria.util.bukkit.isVisibleTo
import com.xalitoria.util.bukkit.placeholder.placeholderable
import org.bukkit.entity.Player
import org.bukkit.metadata.MetadataValue
import java.lang.reflect.Proxy
import java.util.UUID
import com.xalitoria.util.kotlin.parseDuration
import com.xalitoria.util.kotlin.stringFilter
import com.xalitoria.util.kotlin.toggle
import com.xalitoria.util.message.Pager
import com.xalitoria.util.message.formatArgs
import com.xalitoria.util.message.verbatim
import com.xalitoria.util.serial.toBigDecimalOrNull
import com.xalitoria.util.serial.toUuidOrNull
import java.math.BigDecimal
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

class CommandResults {
    @Test
    fun `a pass is Brigadier's success and a fail is none`() {
        assertEquals(com.mojang.brigadier.Command.SINGLE_SUCCESS, CommandResult.PASS())
        assertEquals(0, CommandResult.FAIL())
    }
}

class TimePlaceholders {
    @Test
    fun `the hours are what is left of the day`() {
        // A day and an hour.
        assertEquals("1 1", 90_000_000L.placeholderable.setPlaceholders("{time_duration_days} {time_duration_hours}", "time_"))
        // The total is the whole of it.
        assertEquals("25", 90_000_000L.placeholderable.setPlaceholders("{time_hours}", "time_"))
    }
}

class VanishMetadata {
    private fun fakePlayer(
        vararg flags: Boolean,
        id: UUID = UUID.randomUUID(),
        bukkitCanSee: Boolean = true,
        permissions: Set<String> = emptySet(),
    ): Player {
        val values = flags.map { flag ->
            Proxy.newProxyInstance(MetadataValue::class.java.classLoader, arrayOf(MetadataValue::class.java)) { _, method, _ ->
                if (method.name == "asBoolean") flag else null
            } as MetadataValue
        }
        return Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, args ->
            when (method.name) {
                "getUniqueId" -> id
                "getMetadata" -> if (args?.firstOrNull() == "vanished") values else emptyList<MetadataValue>()
                "canSee" -> bukkitCanSee
                "hasPermission" -> (args?.firstOrNull() as? String) in permissions
                else -> null
            }
        } as Player
    }

    @Test
    fun `a player is vanished when any vanished metadata value is true`() {
        assertFalse(fakePlayer().isVanished())
        assertFalse(fakePlayer(false).isVanished())
        assertTrue(fakePlayer(false, true).isVanished())
    }

    @Test
    fun `isVisibleTo checks Bukkit canSee and vanish see permissions`() {
        val normalTarget = fakePlayer()
        val vanishedTarget = fakePlayer(true)
        val regularViewer = fakePlayer()
        val hiddenBukkitViewer = fakePlayer(bukkitCanSee = false)
        val staffViewer = fakePlayer(permissions = setOf("pv.see.level10"))

        assertTrue(normalTarget.isVisibleTo(null))
        assertTrue(vanishedTarget.isVisibleTo(null))
        assertTrue(vanishedTarget.isVisibleTo(vanishedTarget))
        assertTrue(normalTarget.isVisibleTo(regularViewer))
        assertFalse(normalTarget.isVisibleTo(hiddenBukkitViewer))
        assertFalse(vanishedTarget.isVisibleTo(regularViewer))
        assertFalse(vanishedTarget.isVisibleTo( fakePlayer(bukkitCanSee = false, permissions = setOf("pv.see"))))
        assertTrue(vanishedTarget.isVisibleTo(staffViewer))
    }
}
