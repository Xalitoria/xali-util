package com.xalitoria.util.cache

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * What a database holds of something that is asked for where it must not wait for the database (a placeholder on a region
 * thread, a menu refresh), kept in memory and read again in the background.
 *
 * The first request for a key starts a read and has no answer yet ([get] is null). After that the answer is what was read (or
 * written directly by [put]), and it is read again in the background once it is older than [maxAge] milliseconds, while it keeps
 * being asked for; until the new read arrives the old answer is given. What nobody asks for in [IDLE_MINUTES] minutes is dropped
 * by [sweep].
 *
 * [load] gives null for a key that has no row, which is an answer too: [Read.value] is null then. A read that fails is given to
 * [failed] and tried again on the next request.
 *
 * A [Read] never changes once it has been handed out, so what a caller holds is one consistent answer even while a newer one is
 * being read. A background read that finishes after [put], [invalidate], [forget] or [clear] was called for its key is dropped
 * instead of overwriting the newer state.
 */
class OfflineCache<K : Any, T : Any>(
    private val scope: CoroutineScope,
    private val maxAge: () -> Long,
    private val failed: (K, Exception) -> Unit,
    private val maxEntries: Int,
    private val load: suspend (K) -> T?,
) {
    constructor(
        scope: CoroutineScope,
        maxAge: () -> Long,
        failed: (K, Exception) -> Unit,
        load: suspend (K) -> T?,
    ) : this(scope, maxAge, failed, DEFAULT_MAX_ENTRIES, load)

    /** One answer: [value] (null: there is no row) as it was read at [at] (milliseconds since the epoch; 0 for out of date). */
    class Read<T : Any>(val value: T?, val at: Long)

    private class Slot<T : Any>(@Volatile var read: Read<T>, now: Long, @Volatile var epoch: Long) {
        @Volatile
        var asked = now

        /** Raised by every change that a read already under way must not overwrite. */
        @Volatile
        var version = 0L
    }

    private val slots = ConcurrentHashMap<K, Slot<T>>()
    private val loading = ConcurrentHashMap.newKeySet<K>()
    private val epoch = AtomicLong()

    /** What was read of [key], or null while the first read is under way. */
    fun get(key: K): Read<T>? {
        val slot = slots[key]
        if (slot == null) {
            start(key)
            return null
        }
        val now = System.currentTimeMillis()
        slot.asked = now
        val read = slot.read
        val stale = slot.epoch != epoch.get() || now - read.at > maxAge()
        if (stale) start(key)
        return if (slot.epoch != epoch.get() && read.at != 0L) Read(read.value, 0L) else read
    }

    /** What is held of [key] right now, without starting a read or counting as a request. */
    fun peek(key: K): Read<T>? {
        val slot = slots[key] ?: return null
        val read = slot.read
        return if (slot.epoch != epoch.get() && read.at != 0L) Read(read.value, 0L) else read
    }

    /** Writes [value] straight in for [key] as fresh now, so that a local change shows at once; a read under way is dropped. */
    fun put(key: K, value: T?) {
        val now = System.currentTimeMillis()
        slots[key] = Slot(Read(value, now), now, epoch.get())
        evictIfOverCap(key, now)
    }

    /** What is held of [key] is out of date: it is read again on the next request, and answers with what it has until then. */
    fun invalidate(key: K) {
        slots.computeIfPresent(key) { _, slot ->
            slot.read = Read(slot.read.value, 0)
            slot.version++
            slot
        }
    }

    /** Everything that is held is out of date, as after a command that changed many keys. */
    fun invalidateAll() {
        epoch.incrementAndGet()
    }

    /** Forgets what is held of [key]. */
    fun forget(key: K) {
        slots.remove(key)
    }

    /** Forgets everything, and drops every read that is under way. */
    fun clear() {
        epoch.incrementAndGet()
        slots.clear()
    }

    /** Drops what has not been asked for since [IDLE_MINUTES] before [now], except keys for which [keep] is true. Run on a timer. */
    fun sweep(keep: (K) -> Boolean = { false }, now: Long = System.currentTimeMillis()) {
        val limit = now - IDLE_MINUTES * 60_000
        slots.entries.removeIf { !keep(it.key) && it.value.asked < limit }
    }

    private fun evictIfOverCap(keepKey: K, now: Long) {
        if (maxEntries <= 0 || slots.size <= maxEntries) return
        val limit = now - IDLE_MINUTES * 60_000
        slots.entries.removeIf { it.key != keepKey && it.value.asked < limit }
        if (slots.size <= maxEntries) return
        val excess = slots.size - maxEntries
        var removed = 0
        val it = slots.entries.iterator()
        while (it.hasNext() && removed < excess) {
            val entry = it.next()
            if (entry.key != keepKey) {
                it.remove()
                removed++
            }
        }
    }

    private fun start(key: K) {
        if (!loading.add(key)) return
        val startedEpoch = epoch.get()
        val seen = slots[key]
        val seenVersion = seen?.version ?: 0L
        scope.launch {
            try {
                val value = load(key)
                val now = System.currentTimeMillis()
                var inserted = false
                slots.compute(key) { _, current ->
                    when {
                        epoch.get() != startedEpoch -> current
                        current !== seen -> current
                        current == null -> {
                            inserted = true
                            Slot(Read(value, now), now, startedEpoch)
                        }
                        current.version != seenVersion -> current
                        else -> current.also {
                            it.read = Read(value, now)
                            it.epoch = startedEpoch
                        }
                    }
                }
                if (inserted) evictIfOverCap(key, now)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed(key, e)
            } finally {
                loading.remove(key)
            }
        }
    }

    companion object {
        const val IDLE_MINUTES = 10L
        const val DEFAULT_MAX_ENTRIES = 10_000
    }
}
