package com.xalitoria.util.serial

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.floor

/** Platform-independent 64-bit integer block coordinates. */
@Serializable
data class BlockPos(
    val x: Long,
    val y: Long,
    val z: Long,
) {
    constructor(x: Int, y: Int, z: Int) : this(x.toLong(), y.toLong(), z.toLong())

    /** Chunk X coordinate containing this block (`x shr 4`). */
    val chunkX: Long get() = x shr 4

    /** Chunk Z coordinate containing this block (`z shr 4`). */
    val chunkZ: Long get() = z shr 4

    /** X coordinate of this block's center (`x + 0.5`). */
    val centerX: Double get() = x + 0.5

    /** Y coordinate of this block's center (`y + 0.5`). */
    val centerY: Double get() = y + 0.5

    /** Z coordinate of this block's center (`z + 0.5`). */
    val centerZ: Double get() = z + 0.5

    /** Returns a new [BlockPos] shifted by ([dx], [dy], [dz]). */
    fun offset(dx: Long, dy: Long, dz: Long): BlockPos = BlockPos(x + dx, y + dy, z + dz)

    /** Returns a new [BlockPos] shifted by ([dx], [dy], [dz]). */
    fun offset(dx: Int, dy: Int, dz: Int): BlockPos = BlockPos(x + dx, y + dy, z + dz)

    operator fun plus(other: BlockPos): BlockPos = BlockPos(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: BlockPos): BlockPos = BlockPos(x - other.x, y - other.y, z - other.z)

    operator fun unaryMinus(): BlockPos = BlockPos(-x, -y, -z)

    /** Manhattan (L1) distance to [other]. */
    fun manhattanDistance(other: BlockPos): Long = abs(x - other.x) + abs(y - other.y) + abs(z - other.z)

    /** Squared Euclidean distance to [other]. */
    fun distanceSquared(other: BlockPos): Long {
        val dx = x - other.x
        val dy = y - other.y
        val dz = z - other.z
        return dx * dx + dy * dy + dz * dz
    }

    companion object {
        /** Origin block position `(0, 0, 0)`. */
        val ZERO = BlockPos(0L, 0L, 0L)

        /** Floors floating-point coordinates into integer block coordinates. */
        fun of(x: Double, y: Double, z: Double): BlockPos =
            BlockPos(floor(x).toLong(), floor(y).toLong(), floor(z).toLong())
    }
}
