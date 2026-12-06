package com.xalitoria.util.serial.message

import com.velocitypowered.api.proxy.Player
import com.xalitoria.util.message.send
import com.xalitoria.util.message.verbatim

private fun replaceVelocityPlaceholders(text: String, sender: Player?, target: Player?): String {
    if ('{' !in text) return text
    var result = text
    if (sender != null && "{sender_" in result) {
        if ("{sender_name}" in result) result = result.replace("{sender_name}", sender.username.verbatim())
        if ("{sender_uuid}" in result) result = result.replace("{sender_uuid}", sender.uniqueId.toString())
        if ("{sender_server}" in result) result = result.replace("{sender_server}", sender.currentServer.map { it.serverInfo.name }.orElse(""))
    }
    if (target != null && "{target_" in result) {
        if ("{target_name}" in result) result = result.replace("{target_name}", target.username.verbatim())
        if ("{target_uuid}" in result) result = result.replace("{target_uuid}", target.uniqueId.toString())
        if ("{target_server}" in result) result = result.replace("{target_server}", target.currentServer.map { it.serverInfo.name }.orElse(""))
    }
    return result
}

/** Formats [Recipient.toSender] with Velocity `{sender_*}` / `{target_*}` placeholders, or returns `null` if silenced. */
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
