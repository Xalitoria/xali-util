package com.xalitoria.util.velocity

import com.velocitypowered.api.proxy.ProxyServer
import com.velocitypowered.api.scheduler.ScheduledTask
import java.util.concurrent.TimeUnit
import kotlin.time.Duration

/** Runs [block] asynchronously on Velocity's scheduler. */
fun ProxyServer.runTask(plugin: Any, block: () -> Unit): ScheduledTask =
    scheduler.buildTask(plugin, Runnable(block)).schedule()

/** Runs [block] asynchronously after [delay] on Velocity's scheduler. */
fun ProxyServer.runTaskLater(plugin: Any, delay: Duration, block: () -> Unit): ScheduledTask =
    scheduler.buildTask(plugin, Runnable(block))
        .delay(delay.inWholeMilliseconds.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        .schedule()

/** Runs [block] repeatedly on Velocity's scheduler with [delay] before the first run and [period] between runs. */
fun ProxyServer.runTaskTimer(plugin: Any, delay: Duration, period: Duration, block: () -> Unit): ScheduledTask =
    scheduler.buildTask(plugin, Runnable(block))
        .delay(delay.inWholeMilliseconds.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
        .repeat(period.inWholeMilliseconds.coerceAtLeast(1L), TimeUnit.MILLISECONDS)
        .schedule()
