import com.mojang.brigadier.Command
import com.velocitypowered.api.permission.PermissionSubject
import com.velocitypowered.api.permission.Tristate
import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ServerConnection
import com.velocitypowered.api.proxy.server.ServerInfo
import com.xalitoria.util.config.ConfigLoadException
import com.xalitoria.util.velocity.config.logConfigError
import com.xalitoria.util.message.PLAIN
import com.xalitoria.util.message.pass
import com.xalitoria.util.velocity.message.fail
import com.xalitoria.util.velocity.message.pass
import com.xalitoria.util.velocity.message.send
import com.xalitoria.util.velocity.message.sendInfo
import com.xalitoria.util.velocity.message.sendWarn
import com.xalitoria.util.serial.message.Recipient
import com.xalitoria.util.serial.message.State
import com.xalitoria.util.velocity.message.message
import com.xalitoria.util.velocity.message.toSender
import com.xalitoria.util.velocity.message.toTarget
import com.xalitoria.util.velocity.CommandResult
import com.xalitoria.util.velocity.hasAnyPermission
import com.xalitoria.util.velocity.hasOptionalPermission
import com.xalitoria.util.velocity.hasPermission
import net.kyori.adventure.text.Component
import org.slf4j.Logger
import java.lang.reflect.Proxy
import java.net.InetSocketAddress
import java.util.Optional
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VelocityHelpersTest {
    private fun fakePlayer(name: String, serverName: String? = null, sent: MutableList<Component> = mutableListOf()): Player {
        val uuid = UUID.nameUUIDFromBytes(name.toByteArray())
        val conn = serverName?.let { s ->
            val info = ServerInfo(s, InetSocketAddress.createUnresolved("127.0.0.1", 25565))
            Proxy.newProxyInstance(ServerConnection::class.java.classLoader, arrayOf(ServerConnection::class.java)) { _, m, _ ->
                if (m.name == "getServerInfo") info else null
            } as ServerConnection
        }
        return Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, args ->
            when (method.name) {
                "getUsername" -> name
                "getUniqueId" -> uuid
                "getCurrentServer" -> Optional.ofNullable(conn)
                "sendMessage" -> {
                    (args?.firstOrNull() as? Component)?.let(sent::add)
                    Unit
                }
                else -> null
            }
        } as Player
    }

    @Test
    fun `Velocity CommandResult and permission helpers work without Bukkit`() {
        assertEquals(Command.SINGLE_SUCCESS, CommandResult.PASS())
        assertEquals(0, CommandResult.FAIL())

        val subject = PermissionSubject { perm -> if (perm == "xalifriendsv.reload") Tristate.TRUE else Tristate.FALSE }
        assertTrue(subject.hasOptionalPermission(null))
        assertTrue(subject.hasOptionalPermission(""))
        assertTrue(subject.hasPermission("xalifriendsv", "reload"))
        assertFalse(subject.hasPermission("xalifriendsv", "other"))
        assertTrue(subject.hasAnyPermission("xalifriendsv.other", "xalifriendsv.reload"))
    }

    @Test
    fun `Velocity Recipient and Audience helpers deliver formatted messages`() {
        val senderMsgs = mutableListOf<Component>()
        val targetMsgs = mutableListOf<Component>()
        val steve = fakePlayer("Steve", "lobby", senderMsgs)
        val alex = fakePlayer("Alex", "survival", targetMsgs)

        val recipient = Recipient(
            toSender = "&aSent to {target_name} on {target_server}",
            toTarget = "&bFrom {sender_name} on {sender_server}",
        )
        assertEquals("&aSent to Alex on survival", recipient.toSender(steve, alex))
        assertEquals("&bFrom Steve on lobby", recipient.toTarget(steve, alex))

        recipient.message(steve, alex)
        assertEquals(["Sent to Alex on survival"], senderMsgs.map(PLAIN::serialize))
        assertEquals(["From Steve on lobby"], targetMsgs.map(PLAIN::serialize))

        steve pass State("Done.", "Nope.").get(true)
        assertEquals("Done.", PLAIN.serialize(senderMsgs.last()))

        val injectedSender = fakePlayer("{target_uuid}", "<red>lobby")
        val singlePass = Recipient(toSender = "{sender_name} on {sender_server} -> {target_name}")
        assertEquals(
            "{target_uuid} on \\<red>lobby -> Alex",
            singlePass.toSender(injectedSender, alex),
        )
    }

    @Test
    fun `SLF4J message helpers format text and route to matching log levels`() {
        val entries = mutableListOf<Triple<String, String, Throwable?>>()
        val logger = Proxy.newProxyInstance(Logger::class.java.classLoader, arrayOf(Logger::class.java)) { _, method, args ->
            when (method.name) {
                "info", "warn", "error" -> {
                    entries.add(Triple(method.name, args?.getOrNull(0) as? String ?: "", args?.getOrNull(1) as? Throwable))
                    Unit
                }
                else -> null
            }
        } as Logger

        logger.send("&aPlain {0}", "one")
        logger.pass("Passed {0}", "two")
        logger.sendInfo("&bInfo {0}", "three")
        logger.sendWarn("&eCareful {0}", "four")
        logger.fail("&cCannot connect to {0}", "db")
        val boom: Throwable = IllegalStateException("boom")
        logger.fail("Exploded on {0}", boom, "sync")

        logger send null
        logger pass null
        logger sendInfo null
        logger sendWarn null
        logger fail null

        logger sendInfo "&7Infix info"
        logger sendWarn "&eInfix warn"
        logger fail "&cInfix fail"

        assertEquals(
            listOf(
                Triple("info", "Plain one", null),
                Triple("info", "Passed two", null),
                Triple("info", "Info three", null),
                Triple("warn", "Careful four", null),
                Triple("error", "Cannot connect to db", null),
                Triple("error", "Exploded on sync", boom),
                Triple("info", "Infix info", null),
                Triple("warn", "Infix warn", null),
                Triple("error", "Infix fail", null),
            ),
            entries,
        )
    }

    @Test
    fun `SLF4J logConfigError omits stacktrace unless debug is enabled`() {
        val entries = mutableListOf<Triple<String, String, Throwable?>>()
        val logger = Proxy.newProxyInstance(Logger::class.java.classLoader, arrayOf(Logger::class.java)) { _, method, args ->
            when (method.name) {
                "warn", "error" -> {
                    entries.add(Triple(method.name, args?.getOrNull(0) as? String ?: "", args?.getOrNull(1) as? Throwable))
                    Unit
                }
                else -> null
            }
        } as Logger
        val root = IllegalArgumentException("port must be 1..65535")
        val wrapped = ConfigLoadException(null, "config.yml: port must be 1..65535", cause = root)

        logger.logConfigError(wrapped, debug = false, hint = "Fix config.yml.")
        logger.logConfigError(wrapped, debug = true, warn = true)

        assertEquals(2, entries.size)
        assertEquals("error", entries[0].first)
        assertEquals("config.yml: port must be 1..65535\nFix config.yml.", entries[0].second)
        assertEquals(null, entries[0].third)
        assertEquals("warn", entries[1].first)
        assertEquals(root, entries[1].third)
    }
}
