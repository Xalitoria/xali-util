package com.xalitoria.util.bukkit

import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import org.bukkit.Location
import org.bukkit.command.CommandSender
import org.bukkit.entity.Entity
import org.bukkit.plugin.Plugin
import java.util.concurrent.TimeUnit
import java.util.function.Consumer
import kotlin.coroutines.resumeWithException

/*
 * Scheduling that runs on Paper and on Folia. The Bukkit scheduler (`server.scheduler`) does not exist on Folia, where
 * code must run on the thread that owns what it touches. Paper has implemented the global, region, entity and async
 * schedulers used here as well (on the main thread, as before), so nothing here asks which of the two it is on.
 *
 * Which to use:
 *  - [Entity] helpers: anything that reads or changes one player or entity. On Folia that is the region it is in.
 *  - [Location] helpers: anything that reads or changes the world at a place (blocks, chunks, spawning).
 *  - `CommandSender` helpers (`runOwned`): the same for the sender of a command, who may be the console.
 *  - `Plugin` helpers: what belongs to neither, such as console commands, and on Paper the main thread. On Folia this
 *    is the global region, which does not own any player or block.
 *  - `...Asynchronously`: work that touches no server state, off the server's threads.
 *
 * Delays and periods are in ticks. A delay of 0 is one tick, as Folia does not take 0 (the Bukkit scheduler did).
 */

/** What a scheduled block receives: the task it runs as, to cancel from the inside of a repeating one. */
class TaskContext(val task: ScheduledTask) {
    /** Cancels this scheduled task so it will not run again. */
    fun cancel() { task.cancel() }
    /** Whether this scheduled task has already been canceled. */
    val isCancelled: Boolean get() = task.isCancelled
}

private fun ticks(value: Long) = value.coerceAtLeast(1)
private fun millis(ticks: Long) = ticks.coerceAtLeast(0) * MILLIS_PER_TICK
private const val MILLIS_PER_TICK = 50L

private fun consumer(block: TaskContext.() -> Unit) = Consumer<ScheduledTask> { TaskContext(it).block() }

private fun repeatingConsumer(block: TaskContext.() -> Unit): Consumer<ScheduledTask> {
    var context: TaskContext? = null
    return Consumer { task ->
        val ctx = context?.takeIf { it.task === task } ?: TaskContext(task).also { context = it }
        ctx.block()
    }
}

// The server's own thread (Paper), the global region (Folia)

/** Runs [block] on the next tick on the global region scheduler. */
fun Plugin.runTask(block: TaskContext.() -> Unit): ScheduledTask =
    server.globalRegionScheduler.run(this, consumer(block))

/** Runs [block] on the global region scheduler after [delay] ticks (clamped to at least 1). */
fun Plugin.runTaskLater(delay: Long, block: TaskContext.() -> Unit): ScheduledTask =
    server.globalRegionScheduler.runDelayed(this, consumer(block), ticks(delay))

/** Runs [block] repeatedly on the global region scheduler after [delay] ticks every [period] ticks. */
fun Plugin.runTaskTimer(delay: Long, period: Long, block: TaskContext.() -> Unit): ScheduledTask =
    server.globalRegionScheduler.runAtFixedRate(this, repeatingConsumer(block), ticks(delay), ticks(period))

// Off the server's threads

/** Runs [block] as soon as a worker is free. It must not touch the world, players or other server state. */
fun Plugin.runTaskAsynchronously(block: TaskContext.() -> Unit): ScheduledTask =
    server.asyncScheduler.runNow(this, consumer(block))

/** Runs [block] asynchronously after [delay] ticks (`<= 0` runs immediately). */
fun Plugin.runTaskLaterAsynchronously(delay: Long, block: TaskContext.() -> Unit): ScheduledTask =
    if (delay <= 0) runTaskAsynchronously(block)
    else server.asyncScheduler.runDelayed(this, consumer(block), millis(delay), TimeUnit.MILLISECONDS)

/** Runs [block] asynchronously after [delay] ticks and repeats every [period] ticks. */
fun Plugin.runTaskTimerAsynchronously(delay: Long, period: Long, block: TaskContext.() -> Unit): ScheduledTask =
    server.asyncScheduler.runAtFixedRate(
        this,
        repeatingConsumer(block),
        millis(delay).coerceAtLeast(1),
        millis(ticks(period)),
        TimeUnit.MILLISECONDS,
    )

// The thread that owns an entity or player (its region on Folia)

/**
 * Runs [block] on the next tick on the thread that owns this entity. Returns null, running nothing, when the entity
 * is already gone; a task still waiting when it is removed is dropped.
 */
fun Entity.runTask(plugin: Plugin, block: TaskContext.() -> Unit): ScheduledTask? =
    scheduler.run(plugin, consumer(block), null)

/** Runs [block] on this entity's owning thread after [delay] ticks, or returns null if the entity is retired. */
fun Entity.runTaskLater(plugin: Plugin, delay: Long, block: TaskContext.() -> Unit): ScheduledTask? =
    scheduler.runDelayed(plugin, consumer(block), null, ticks(delay))

/** Runs [block] repeatedly on this entity's owning thread after [delay] ticks every [period] ticks. */
fun Entity.runTaskTimer(plugin: Plugin, delay: Long, period: Long, block: TaskContext.() -> Unit): ScheduledTask? =
    scheduler.runAtFixedRate(plugin, repeatingConsumer(block), null, ticks(delay), ticks(period))

// The thread that owns a place in the world (its region on Folia)

/** Runs [block] on the next tick on the thread that owns this location's chunk. */
fun Location.runTask(plugin: Plugin, block: TaskContext.() -> Unit): ScheduledTask =
    plugin.server.regionScheduler.run(plugin, this, consumer(block))

/** Runs [block] on this location's owning region thread after [delay] ticks. */
fun Location.runTaskLater(plugin: Plugin, delay: Long, block: TaskContext.() -> Unit): ScheduledTask =
    plugin.server.regionScheduler.runDelayed(plugin, this, consumer(block), ticks(delay))

/** Runs [block] repeatedly on this location's owning region thread after [delay] ticks every [period] ticks. */
fun Location.runTaskTimer(plugin: Plugin, delay: Long, period: Long, block: TaskContext.() -> Unit): ScheduledTask =
    plugin.server.regionScheduler.runAtFixedRate(plugin, this, repeatingConsumer(block), ticks(delay), ticks(period))

// Who the code is for

/**
 * Runs [block] on the thread that owns this sender: a player's own region on Folia, the main thread on Paper. For the
 * console, and for anyone who isn't an entity, it is the global region. A player who has left by then is skipped.
 */
fun CommandSender.runOwned(plugin: Plugin, block: () -> Unit) {
    if (this is Entity) runTask(plugin) { block() } else plugin.runTask { block() }
}

/** [runOwned] after [ticks] ticks. */
fun CommandSender.runOwnedLater(plugin: Plugin, ticks: Long, block: () -> Unit) {
    if (this is Entity) runTaskLater(plugin, ticks) { block() } else plugin.runTaskLater(ticks) { block() }
}

/** Runs [block] on the global region and returns what it returns, or throws what it threw. */
suspend fun <T> Plugin.onGlobalThread(block: () -> T): T {
    if (!isEnabled) throw CancellationException("Plugin $name is disabled")
    return suspendCancellableCoroutine { cont ->
        val task = try {
            runTask {
                if (cont.isActive) cont.resumeWith(runCatching(block))
            }
        } catch (e: Throwable) {
            cont.resumeWithException(e)
            return@suspendCancellableCoroutine
        }
        cont.invokeOnCancellation { task.cancel() }
    }
}
