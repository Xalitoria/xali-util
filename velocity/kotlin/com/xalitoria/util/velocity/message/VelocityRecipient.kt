package com.xalitoria.util.velocity.message

import com.velocitypowered.api.proxy.Player
import com.xalitoria.util.message.send
import com.xalitoria.util.serial.message.Recipient
import com.xalitoria.util.strings.verbatim

private val VELOCITY_PLACEHOLDER = Regex("""\{(sender|target)_(name|uuid|server)\}""")

private fun replaceVelocityPlaceholders(text: String, sender: Player?, target: Player?): String {
    if ('{' !in text) return text
    return VELOCITY_PLACEHOLDER.replace(text) { match ->
        val player = if (match.groupValues[1] == "sender") sender else target
        if (player == null) return@replace match.value
        when (match.groupValues[2]) {
            "name" -> player.username.verbatim()
            "uuid" -> player.uniqueId.toString()
            "server" -> player.currentServer.map { it.serverInfo.name }.orElse("").orEmpty().verbatim()
            else -> match.value
        }
    }
}

/** Formats [com.xalitoria.util.serial.message.Recipient.toSender] with Velocity `{sender_*}` / `{target_*}` placeholders, or returns `null` if silenced. */
fun Recipient.toSender(sender: Player?, target: Player?): String? =
    toSender?.let { replaceVelocityPlaceholders(it, sender, target) }

/** Formats [Recipient.toTarget] with Velocity `{sender_*}` / `{target_*}` placeholders, or returns `null` if silenced. */
fun Recipient.toTarget(sender: Player?, target: Player?): String? =
    toTarget?.let { replaceVelocityPlaceholders(it, sender, target) }

/** Sends both sides of this [Recipient] on Velocity with `{sender_*}` / `{target_*}` placeholders and [format] applied. */
fun Recipient.message(sender: Player?, target: Player?, format: String.() -> String = { this }) {
    sender?.send(toSender(sender, target)?.format())
    target?.send(toTarget(sender, target)?.format())
}
