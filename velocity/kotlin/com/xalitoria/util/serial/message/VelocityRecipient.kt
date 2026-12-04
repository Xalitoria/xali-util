package com.xalitoria.util.serial.message

import com.velocitypowered.api.proxy.Player
import com.xalitoria.util.message.send
import com.xalitoria.util.message.verbatim

private fun replaceVelocityPlaceholders(text: String, sender: Player?, target: Player?): String {
    var result = text
    if (sender != null) {
        result = result
            .replace("{sender_name}", sender.username.verbatim())
            .replace("{sender_uuid}", sender.uniqueId.toString())
            .replace("{sender_server}", sender.currentServer.map { it.serverInfo.name }.orElse(""))
    }
    if (target != null) {
        result = result
            .replace("{target_name}", target.username.verbatim())
            .replace("{target_uuid}", target.uniqueId.toString())
            .replace("{target_server}", target.currentServer.map { it.serverInfo.name }.orElse(""))
    }
    return result
}

fun Recipient.toSender(sender: Player?, target: Player?): String? =
    toSender?.let { replaceVelocityPlaceholders(it, sender, target) }

fun Recipient.toTarget(sender: Player?, target: Player?): String? =
    toTarget?.let { replaceVelocityPlaceholders(it, sender, target) }

fun Recipient.message(sender: Player?, target: Player?, format: String.() -> String = { this }) {
    sender?.send(toSender(sender, target)?.format())
    target?.send(toTarget(sender, target)?.format())
}
