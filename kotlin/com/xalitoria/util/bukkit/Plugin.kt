package com.xalitoria.util.bukkit

import com.xalitoria.util.message.fail
import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bukkit.plugin.Plugin

/**
 * A scope for the plugin's own coroutines. A child that fails does not cancel the others, and what it throws is logged
 * rather than lost. Cancel it in `onDisable`.
 */
fun Plugin.coroutineScope(): CoroutineScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, throwable ->
        logger.fail("Unhandled coroutine failure", throwable)
    },
)

/**
 * Runs [command] as the console, from any thread: it is handed to the global region, which is where commands run on Folia
 * (the main thread on Paper). A slash in front of it is dropped.
 */
fun Plugin.runConsoleCommand(command: String): ScheduledTask = runTask {
    server.dispatchCommand(server.consoleSender, command.removePrefix("/"))
}
