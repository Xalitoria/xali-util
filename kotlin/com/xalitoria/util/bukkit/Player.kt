package com.xalitoria.util.bukkit

import com.xalitoria.util.serial.UniqueId
import com.xalitoria.util.serial.toUuidOrNull
import org.bukkit.OfflinePlayer
import org.bukkit.Server
import org.bukkit.entity.Player
import org.bukkit.permissions.Permissible

typealias SenderPlayer = Player
typealias TargetPlayer = Player
typealias SenderId = UniqueId
typealias TargetId = UniqueId

/**
 * @return `true` if the [Permissible] has the permission or [permission] is `null` or empty
 */
fun Permissible.hasPermission(permission: String?): Boolean = permission?.takeIf { it.isNotEmpty() }?.let(::hasPermission) != false
fun Permissible.hasPermission(vararg permission: String): Boolean = permission.joinToString(".").let(::hasPermission)
fun Permissible.hasAnyPermission(vararg permissions: String): Boolean = permissions.any(::hasPermission)
fun Permissible.hasAnyPermission(permissions: List<String>): Boolean = permissions.any(::hasPermission)
fun Permissible.hasAnyPermission(prefix: String, suffixes: List<String>): Boolean = suffixes.any { hasPermission("$prefix.$it") }
fun Permissible.hasAnyPermission(prefix: String, aliases: List<String>, suffix: String): Boolean =
    aliases.any { hasPermission("$prefix.$it.$suffix") }

/** The player who is online with this UUID or exact username, or `null`. */
fun Server.findOnlinePlayer(input: String): Player? =
    input.toUuidOrNull()?.let { getPlayer(it) } ?: getPlayerExact(input)

/** The player seen on this server (online, or played before) with this UUID or exact username, never asked of Mojang. */
fun Server.findKnownPlayer(input: String): OfflinePlayer? {
    val uuid = input.toUuidOrNull()
    val player: OfflinePlayer? =
        if (uuid != null) getOfflinePlayer(uuid) else getPlayerExact(input) ?: getOfflinePlayerIfCached(input)
    return player?.takeIf { it.isOnline || it.hasPlayedBefore() }
}

/** The username, or the UUID for a player whose name isn't cached. */
val OfflinePlayer.nameOrId: String
    get() = name ?: uniqueId.toString()
