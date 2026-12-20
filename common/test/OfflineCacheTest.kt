import com.xalitoria.util.cache.OfflineCache
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** What a plugin keeps of a key it must not wait for: read in the background, never waited for. */
class OfflineCacheTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val reads = AtomicInteger()
    private val rows = ConcurrentHashMap<UUID, Long>()
    private val failures = CopyOnWriteArrayList<UUID>()

    @Volatile
    private var maxAge = 60_000L
    private val cache = OfflineCache<UUID, Long>(scope, { maxAge }, { key, _ -> failures.add(key) }) {
        reads.incrementAndGet()
        rows[it]
    }
    private val alice = UUID.randomUUID()

    @AfterTest
    fun stop() = scope.cancel()

    private fun <T : Any> waitFor(read: () -> T?): T? {
        repeat(300) {
            read()?.let { return it }
            Thread.sleep(10)
        }
        return null
    }

    @Test
    fun `the first request has no answer and starts one read`() {
        rows[alice] = 7
        assertNull(cache.get(alice))
        cache.get(alice)
        assertEquals(7, waitFor { cache.get(alice) }?.value)
        assertEquals(1, reads.get())
    }

    @Test
    fun `a key with no row is an answer, not a missing one`() {
        val read = waitFor { cache.get(alice) }
        assertNotNull(read)
        assertNull(read.value)
    }

    @Test
    fun `an old answer is given again while it is read anew`() {
        rows[alice] = 1
        waitFor { cache.get(alice) }
        rows[alice] = 2
        cache.invalidate(alice)
        // The answer in hand stays what it was, however quickly the new read lands.
        val old = cache.get(alice)
        Thread.sleep(50)
        assertEquals(1, old?.value)
        assertEquals(2, waitFor { cache.get(alice)?.takeIf { it.value == 2L } }?.value)
        maxAge = 0
        rows[alice] = 3
        Thread.sleep(5)
        cache.get(alice)
        assertEquals(3, waitFor { cache.get(alice)?.takeIf { it.value == 3L } }?.value)
    }

    @Test
    fun `an answer that has been handed out never changes`() {
        rows[alice] = 1
        val first = waitFor { cache.get(alice) }
        assertNotNull(first)
        maxAge = 0
        rows[alice] = 2
        Thread.sleep(5)
        cache.get(alice)
        waitFor { cache.get(alice)?.takeIf { it.value == 2L } }
        assertEquals(1, first.value)
        assertTrue(cache.peek(alice) !== first)
    }

    @Test
    fun `a read that fails is told and tried again on the next request`() {
        val broken = OfflineCache<UUID, Long>(scope, { 60_000 }, { key, _ -> failures.add(key) }) { error("down") }
        assertNull(broken.get(alice))
        assertEquals(alice, waitFor { failures.firstOrNull() })
        assertNull(broken.get(alice))
    }

    @Test
    fun `forgotten keys are read again`() {
        rows[alice] = 1
        waitFor { cache.get(alice) }
        cache.forget(alice)
        assertNull(cache.get(alice))
        assertEquals(1, waitFor { cache.get(alice) }?.value)
        assertEquals(2, reads.get())
    }

    @Test
    fun `put writes immediately and supersedes a read under way`() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val slow = OfflineCache<UUID, Long>(scope, { 60_000 }, { key, _ -> failures.add(key) }) {
            started.complete(Unit)
            release.await()
            10L
        }
        assertNull(slow.get(alice))
        waitFor { if (started.isCompleted) Unit else null }
        slow.put(alice, 42L)
        assertEquals(42L, slow.get(alice)?.value)
        release.complete(Unit)
        Thread.sleep(50)
        assertEquals(42L, slow.peek(alice)?.value)
    }

    @Test
    fun `invalidating during a read drops its stale result and reads again`() {
        val firstStarted = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val attempt = AtomicInteger()
        val age = AtomicLong(60_000L)
        val slow = OfflineCache<UUID, Long>(scope, { age.get() }, { key, _ -> failures.add(key) }) {
            if (attempt.incrementAndGet() == 1) {
                firstStarted.complete(Unit)
                releaseFirst.await()
                1L
            } else 2L
        }
        slow.put(alice, 0L)
        age.set(0L)
        Thread.sleep(5)
        assertEquals(0L, slow.get(alice)?.value)
        waitFor { if (firstStarted.isCompleted) Unit else null }
        age.set(60_000L)
        slow.invalidate(alice)
        releaseFirst.complete(Unit)
        assertEquals(2L, waitFor { slow.get(alice)?.takeIf { it.value == 2L } }?.value)
        assertEquals(2, attempt.get())
    }

    @Test
    fun `invalidateAll makes every key read again`() {
        val bob = UUID.randomUUID()
        cache.put(alice, 1L)
        cache.put(bob, 2L)
        rows[alice] = 10
        rows[bob] = 20
        cache.invalidateAll()
        cache.get(alice)
        cache.get(bob)
        assertEquals(10L, waitFor { cache.get(alice)?.takeIf { it.value == 10L } }?.value)
        assertEquals(20L, waitFor { cache.get(bob)?.takeIf { it.value == 20L } }?.value)
    }

    @Test
    fun `sweep drops idle keys unless kept`() {
        val bob = UUID.randomUUID()
        cache.put(alice, 1L)
        cache.put(bob, 2L)
        cache.sweep(keep = { it == alice }, now = System.currentTimeMillis() + (OfflineCache.IDLE_MINUTES + 1) * 60_000)
        assertEquals(1L, cache.peek(alice)?.value)
        assertNull(cache.peek(bob))
    }

    @Test
    fun `clear drops a read under way`() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val slow = OfflineCache<UUID, Long>(scope, { 60_000 }, { key, _ -> failures.add(key) }) {
            started.complete(Unit)
            release.await()
            5L
        }
        assertNull(slow.get(alice))
        waitFor { if (started.isCompleted) Unit else null }
        slow.clear()
        release.complete(Unit)
        Thread.sleep(50)
        assertNull(slow.peek(alice))
        assertSame(null, slow.peek(alice))
    }
}
