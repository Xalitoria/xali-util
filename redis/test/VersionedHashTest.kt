import com.xalitoria.util.redis.Assigned
import com.xalitoria.util.redis.RedisConfig
import com.xalitoria.util.redis.RedisLink
import com.xalitoria.util.redis.RedisLog
import com.xalitoria.util.redis.Versioned
import com.xalitoria.util.redis.VersionedHash
import org.junit.jupiter.api.Assumptions.assumeTrue
import redis.clients.jedis.Jedis
import redis.clients.jedis.args.ClientType
import redis.clients.jedis.params.ClientKillParams
import java.net.ServerSocket
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** The parts that need a server run against the Redis named by `XALI_REDIS_TEST` (`host:port`, the password in `XALI_REDIS_PASSWORD`) and are skipped without one. */
class VersionedHashTest {
    private val address = System.getenv("XALI_REDIS_TEST")?.split(":")
    private val password = System.getenv("XALI_REDIS_PASSWORD").orEmpty()

    private val quiet = object : RedisLog {
        override fun info(message: String) {}
        override fun warn(message: String, error: Throwable?) { error?.printStackTrace() }
        override fun debug(message: String) {}
    }

    private fun config(prefix: String) = RedisConfig(enable = true, host = address!![0], port = address[1].toInt(), password = password, prefix = prefix)

    private fun eventually(what: String, check: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < end) {
            if (check()) return
            Thread.sleep(25)
        }
        fail("Gave up waiting for $what")
    }

    @Test
    fun `a field is the time and the value and a removal has no value`() {
        val kept = VersionedHash.decode("a", VersionedHash.encode(Versioned("a", 42, """{"messages":["x|y"]}""")))!!
        assertEquals(42L, kept.modified)
        assertEquals("""{"messages":["x|y"]}""", kept.value)
        val removed = VersionedHash.decode("a", VersionedHash.encode(Versioned("a", 43, null)))!!
        assertEquals(43L, removed.modified)
        assertNull(removed.value)
        assertNull(VersionedHash.decode("a", "garbage"))
        assertNull(VersionedHash.decode("a", "|no time"))
        assertFailsWith<IllegalArgumentException>("an empty value would read back as a removal") { VersionedHash.encode(Versioned("a", 44, "")) }
    }

    @Test
    fun `a login that is never answered is given up on`() {
        // Takes the connection and says nothing, as a hung server or a wrong port does.
        ServerSocket(0).use { silent ->
            val warned = CompletableFuture<String>()
            val log = object : RedisLog {
                override fun info(message: String) {}
                override fun warn(message: String, error: Throwable?) { warned.complete(message) }
                override fun debug(message: String) {}
            }
            val config = RedisConfig(enable = true, host = "127.0.0.1", port = silent.localPort, password = "secret")
            RedisLink(config, ["x"], log, "util-test-silent", "nothing is shared", object : RedisLink.Listener {
                override fun message(channel: String, message: String) {}
            }).use { link ->
                link.start()
                assertTrue("not reachable" in warned.get(20, TimeUnit.SECONDS))
            }
        }
    }

    @Test
    fun `the newest save wins and everyone is told what changed`() {
        assumeTrue(address != null, "XALI_REDIS_TEST is not set")
        val prefix = "util-test-${UUID.randomUUID()}"
        val hash = VersionedHash("$prefix:things", "$prefix:things:changed")
        val told = CopyOnWriteArrayList<String>()
        RedisLink(config(prefix), [hash.channel], quiet, "util-test-redis", "nothing is shared", object : RedisLink.Listener {
            override fun message(channel: String, message: String) { told += message }
        }).use { link ->
            link.start()
            eventually("the connection") { link.connected }
            val client = link.commands!!
            try {
                val first = assertIs<Assigned.Taken>(hash.assign(client, "a", 500, "one"))
                eventually("being told about a") { told == listOf("a") }

                // An older save (it happened longer ago than the first one did) is turned down and the copy held is handed back.
                val older = assertIs<Assigned.Newer>(hash.assign(client, "a", 60_000, "old"))
                assertEquals("one", older.held?.value)
                assertEquals("one", hash.read(client, "a")?.value)

                // A removal is kept as a removal, and a copy that is not newer than it cannot bring the key back.
                assertIs<Assigned.Taken>(hash.assign(client, "a", 0, null))
                assertNull(hash.read(client, "a")?.value)
                assertNotNull(hash.read(client, "a"), "the removal is kept")
                assertFalse(hash.restore(client, Versioned("a", first.modified, "one")))

                // Offering what is already known refills a hash that lacks it, with the time it has.
                assertTrue(hash.restore(client, Versioned("b", 1_000, "kept")))
                assertEquals(1_000L, hash.read(client, "b")?.modified)
                assertEquals(setOf("a", "b"), hash.readAll(client).map { it.key }.toSet())
            } finally {
                client.del(hash.hash)
            }
        }
    }

    @Test
    fun `a link that lost its server comes back`() {
        assumeTrue(address != null, "XALI_REDIS_TEST is not set")
        val prefix = "util-test-${UUID.randomUUID()}"
        val channel = "$prefix:ping"
        val connections = AtomicInteger()
        val heard = CopyOnWriteArrayList<String>()
        RedisLink(config(prefix), [channel], quiet, "util-test-redis", "nothing is shared", object : RedisLink.Listener {
            override fun connected() { connections.incrementAndGet() }
            override fun message(channel: String, message: String) { heard += message }
        }).use { link ->
            link.start()
            eventually("the connection") { connections.get() == 1 }
            Jedis(address!![0], address[1].toInt()).also { if (password.isNotEmpty()) it.auth(password) }.use { other ->
                other.publish(channel, "hello")
                eventually("hello") { heard == listOf("hello") }
                // Redis drops every connection that is subscribed, as if it had been restarted.
                other.clientKill(ClientKillParams.clientKillParams().type(ClientType.PUBSUB))
                eventually("a second connection") { connections.get() == 2 }
                other.publish(channel, "again")
                eventually("again") { heard == listOf("hello", "again") }
            }
        }
    }
}
