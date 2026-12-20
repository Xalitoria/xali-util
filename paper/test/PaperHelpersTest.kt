import com.mojang.brigadier.Command
import com.xalitoria.util.paper.CommandResult
import com.xalitoria.util.paper.isVanished
import com.xalitoria.util.paper.isVisibleTo
import com.xalitoria.util.paper.placeholder.placeholderable
import com.xalitoria.util.paper.serial.LocationData
import com.xalitoria.util.paper.serial.LocationData.Companion.formatCoord
import com.xalitoria.util.paper.withAndWithoutX
import org.bukkit.entity.Player
import org.bukkit.metadata.MetadataValue
import java.lang.reflect.Proxy
import java.util.Locale
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommandResults {
    @Test
    fun `a pass is Brigadier's success and a fail is none`() {
        assertEquals(Command.SINGLE_SUCCESS, CommandResult.PASS())
        assertEquals(0, CommandResult.FAIL())
        assertEquals(["msg", "xmsg", "m", "xp"], withAndWithoutX(["xmsg", "m", "xp"]))
    }

    @Test
    fun `LocationData validates coordinates, formats with ROOT locale and prints without Bukkit`() {
        assertFailsWith<IllegalArgumentException> { LocationData(doubleArrayOf(1.0, 2.0)) }
        val loc = LocationData(doubleArrayOf(1.5, 2.0, 3.25, 0.0, 0.0, 1.0))
        assertTrue("LocationData(" in loc.toString())
        val prev = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("1.5", 1.5.formatCoord())
        } finally {
            Locale.setDefault(prev)
        }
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

@Suppress("DEPRECATION") // Tests legacy Bukkit MetadataValue vanish flag compatibility.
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

        assertTrue(normalTarget.isVisibleTo(null))
        assertTrue(vanishedTarget.isVisibleTo(null))
        assertTrue(vanishedTarget.isVisibleTo(vanishedTarget))
        assertTrue(normalTarget.isVisibleTo(regularViewer))
        assertFalse(normalTarget.isVisibleTo(fakePlayer(bukkitCanSee = false)))
        assertFalse(vanishedTarget.isVisibleTo(regularViewer))
        assertFalse(vanishedTarget.isVisibleTo(fakePlayer(bukkitCanSee = false, permissions = setOf("pv.see"))))
        assertTrue(vanishedTarget.isVisibleTo(fakePlayer(permissions = setOf("pv.see.level10"))))
    }
}
