import com.xalitoria.util.bukkit.CommandResult
import com.xalitoria.util.bukkit.isVanished
import com.xalitoria.util.bukkit.isVisibleTo
import com.xalitoria.util.bukkit.placeholder.placeholderable
import org.bukkit.entity.Player
import org.bukkit.metadata.MetadataValue
import java.lang.reflect.Proxy
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
        assertFalse(vanishedTarget.isVisibleTo(fakePlayer(bukkitCanSee = false, permissions = setOf("pv.see"))))
        assertTrue(vanishedTarget.isVisibleTo(staffViewer))
    }
}
