package com.xalitoria.util.serial.message

import com.xalitoria.util.message.FAIL_COLOR
import com.xalitoria.util.message.PASS_COLOR
import kotlinx.serialization.Serializable

/**
 * Configurable text labels for a boolean flag (`true` and `false`), rendered with pass/fail colors.
 */
@Serializable
open class State(
    open val `true`: String? = "true",
    open val `false`: String? = "false",
) {
    /** Returns the colored label for [state], or `null` if that side is omitted. */
    fun get(state: Boolean): String? =
        if (state) `true`?.let { PASS_COLOR + it } else `false`?.let { FAIL_COLOR + it }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is State || javaClass != other.javaClass) return false
        return `true` == other.`true` && `false` == other.`false`
    }

    override fun hashCode(): Int = 31 * (`true`?.hashCode() ?: 0) + (`false`?.hashCode() ?: 0)

    override fun toString(): String = "State(true=$`true`, false=$`false`)"
}
