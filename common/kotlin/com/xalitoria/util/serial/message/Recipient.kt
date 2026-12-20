package com.xalitoria.util.serial.message

import com.xalitoria.util.message.send
import com.xalitoria.util.strings.formatArgs
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import net.kyori.adventure.audience.Audience

/**
 * A two-sided message template: one wording for the actor ([toSender]) and one for the other player ([toTarget]).
 * Setting either side to `null` silences it. Platform modules (`util/paper`, `util/velocity`) add relational player
 * placeholder extensions (`toSender`, `toTarget`, `message`) in `com.xalitoria.util.paper.message` and
 * `com.xalitoria.util.velocity.message`.
 */
@Serializable
open class Recipient(
    @SerialName("to-sender")
    open val toSender: String? = null,
    @SerialName("to-target")
    open val toTarget: String? = null,
) {
    /** Formats [toSender] using positional [formatArgs], or returns `null` if silenced. */
    fun formatSender(vararg args: Any?): String? = toSender?.formatArgs(*args)

    /** Formats [toTarget] using positional [formatArgs], or returns `null` if silenced. */
    fun formatTarget(vararg args: Any?): String? = toTarget?.formatArgs(*args)

    /** Sends [toSender] to [sender] and [toTarget] to [target] after applying [format] to each side. */
    fun send(sender: Audience?, target: Audience?, format: String.() -> String = { this }) {
        sender?.send(toSender?.format())
        target?.send(toTarget?.format())
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Recipient || javaClass != other.javaClass) return false
        return toSender == other.toSender && toTarget == other.toTarget
    }

    override fun hashCode(): Int = 31 * (toSender?.hashCode() ?: 0) + (toTarget?.hashCode() ?: 0)

    override fun toString(): String = "Recipient(toSender=$toSender, toTarget=$toTarget)"
}
