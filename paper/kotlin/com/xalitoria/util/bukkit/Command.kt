package com.xalitoria.util.bukkit

import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import com.mojang.brigadier.tree.LiteralCommandNode
import com.xalitoria.util.kotlin.stringFilter
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver
import org.bukkit.plugin.Plugin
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

/** Resolves the first player matched by the Paper selector argument [arg], or null if none matched. */
fun CommandContext<CommandSourceStack>.getPlayer(arg: String) =
    getArgument(arg, PlayerSelectorArgumentResolver::class.java)
        .resolve(source).firstOrNull()

/** Suggests the [names] that match what has been typed so far, ignoring case (see [stringFilter]). */
fun SuggestionsBuilder.suggestMatching(names: Collection<String>): CompletableFuture<Suggestions> {
    names.stringFilter(remaining).forEach { suggest(it) }
    return buildFuture()
}

/**
 * Registers [node] with [aliases] and tells the plugin's log about each label that another command already holds, as
 * that one keeps it. The command is still there as `/<plugin>:<label>`.
 */
fun Commands.register(plugin: Plugin, node: LiteralCommandNode<CommandSourceStack>, description: String?, aliases: Collection<String>) {
    val registered = register(node, description, aliases)
    val lost = (listOf(node.literal) + aliases).filter { it !in registered }
    if (lost.isEmpty()) return
    val prefix = plugin.pluginMeta.name.lowercase()
    plugin.logger.warning("/${lost.joinToString(", /")} is used by another command; use /${node.literal} or /$prefix:${node.literal}.")
}
