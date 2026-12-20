package com.xalitoria.util.paper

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
    getArgument(arg, PlayerSelectorArgumentResolver::class.java).resolve(source).firstOrNull()

/** Suggests the [names] that match what has been typed so far, ignoring case (see [stringFilter]). */
fun SuggestionsBuilder.suggestMatching(names: Collection<String>): CompletableFuture<Suggestions> {
    names.stringFilter(remaining).forEach { suggest(it) }
    return buildFuture()
}

private val WHITESPACE = Regex("""\s+""")

/**
 * Suggests tokens for the last space-separated word inside a `greedyString` argument, shifting the suggestion
 * offset so the client replaces only the trailing word being typed.
 */
fun SuggestionsBuilder.suggestLastToken(
    candidates: (prior: List<String>) -> Collection<String>,
): CompletableFuture<Suggestions> {
    val raw = remaining
    val lastSpace = raw.lastIndexOf(' ')
    val prior: List<String> = if (lastSpace < 0) [] else raw.substring(0, lastSpace).trim().split(WHITESPACE).filter { it.isNotEmpty() }
    return (if (lastSpace < 0) this else createOffset(start + lastSpace + 1)).suggestMatching(candidates(prior))
}

/**
 * Expands [names] so every alias is listed bare and with a leading `x` (except single-letter aliases such as `r` or `f`,
 * which have no `x` form), matching workspace command naming conventions.
 */
fun withAndWithoutX(names: Collection<String>): List<String> =
    names.flatMap { name ->
        if (name.length <= 1) return@flatMap [name]
        if (name.startsWith('x') && name.length == 2) return@flatMap [name]
        val bare = name.removePrefix("x")
        if (bare.length > 1) [bare, "x$bare"] else [bare]
    }.distinct()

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
