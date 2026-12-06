package com.xalitoria.util.velocity

import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import com.mojang.brigadier.tree.LiteralCommandNode
import com.velocitypowered.api.command.BrigadierCommand
import com.velocitypowered.api.command.CommandManager
import com.velocitypowered.api.command.CommandSource
import com.velocitypowered.api.permission.PermissionSubject
import com.xalitoria.util.kotlin.stringFilter
import java.util.concurrent.CompletableFuture

/** What a command returns to Brigadier, which counts `1` ([com.mojang.brigadier.Command.SINGLE_SUCCESS]) as success and `0` as none. */
enum class CommandResult(private val value: Int) {
    PASS(1),
    FAIL(0);

    /** Returns the integer code Brigadier expects (`1` for [PASS], `0` for [FAIL]). */
    operator fun invoke(): Int = value
}

/** Appends a child argument node built by [builder] to this Brigadier builder. */
inline fun <S, T : ArgumentBuilder<S, T>> ArgumentBuilder<S, T>.nextArg(crossinline builder: () -> ArgumentBuilder<S, *>): T =
    then(builder())

/** Attaches [block] as the fallback executor for this Brigadier argument node. */
inline fun <S, T : ArgumentBuilder<S, T>> ArgumentBuilder<S, T>.orElse(crossinline block: (CommandContext<S>) -> Int): T =
    executes { block(it) }

/** Suggests the [names] that match what has been typed so far, ignoring case (see [stringFilter]). */
fun SuggestionsBuilder.suggestMatching(names: Collection<String>): CompletableFuture<Suggestions> {
    names.stringFilter(remaining).forEach { suggest(it) }
    return buildFuture()
}

/** @return `true` if the [PermissionSubject] has the permission or [permission] is `null` or empty. */
fun PermissionSubject.hasOptionalPermission(permission: String?): Boolean =
    permission?.takeIf { it.isNotEmpty() }?.let(::hasPermission) != false

/** Checks the dot-joined permission node built from [permission] segments. */
fun PermissionSubject.hasPermission(vararg permission: String): Boolean =
    hasOptionalPermission(permission.joinToString("."))

/** Returns whether this subject satisfies at least one of [permissions]. */
fun PermissionSubject.hasAnyPermission(vararg permissions: String): Boolean = permissions.any(::hasOptionalPermission)
/** Returns whether this subject satisfies at least one of [permissions]. */
fun PermissionSubject.hasAnyPermission(permissions: List<String>): Boolean = permissions.any(::hasOptionalPermission)
/** Returns whether this subject holds `<prefix>.<suffix>` for any suffix in [suffixes]. */
fun PermissionSubject.hasAnyPermission(prefix: String, suffixes: List<String>): Boolean =
    suffixes.any { hasPermission("$prefix.$it") }
/** Returns whether this subject holds `<prefix>.<alias>.<suffix>` for any alias in [aliases]. */
fun PermissionSubject.hasAnyPermission(prefix: String, aliases: List<String>, suffix: String): Boolean =
    aliases.any { hasPermission("$prefix.$it.$suffix") }

/** Registers a Velocity [BrigadierCommand] built from [node] with optional [aliases] owned by [plugin]. */
fun CommandManager.registerBrigadier(
    plugin: Any,
    node: LiteralCommandNode<CommandSource>,
    vararg aliases: String,
) {
    val command = BrigadierCommand(node)
    val meta = metaBuilder(command).plugin(plugin).apply {
        if (aliases.isNotEmpty()) aliases(*aliases)
    }.build()
    register(meta, command)
}
