package com.xalitoria.util.velocity

import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import com.xalitoria.util.message.fail
import com.xalitoria.util.proxy.ForwardingSecret
import com.xalitoria.util.serial.toUuidOrNull
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.slf4j.Logger
import java.nio.file.Path

/**
 * A scope for a Velocity plugin's coroutines. A child that fails does not cancel the others, and exceptions are logged
 * via [logger]. Cancel it on `ProxyShutdownEvent`.
 */
fun velocityCoroutineScope(logger: Logger): CoroutineScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, throwable ->
        logger.fail("Unhandled coroutine failure", throwable)
    },
)

/** The online player matching this UUID or exact username, or `null`. */
fun ProxyServer.findOnlinePlayer(input: String): Player? =
    input.toUuidOrNull()?.let { getPlayer(it).orElse(null) } ?: getPlayer(input).orElse(null)

/**
 * Reads Velocity's forwarding secret from the proxy root directory (parent of `plugins/`, derived from a plugin's
 * [dataDirectory]). Returns `null` when missing or blank.
 */
fun forwardingSecret(dataDirectory: Path, environment: (String) -> String? = System::getenv): String? {
    val root = dataDirectory.toAbsolutePath().normalize().parent?.parent ?: dataDirectory.toAbsolutePath().normalize()
    return ForwardingSecret.ofProxy(root, environment)
}
