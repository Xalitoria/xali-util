@file:Suppress("UnstableApiUsage")

package com.xalitoria.util.paper.serial

import com.xalitoria.util.serial.BlockPos
import io.papermc.paper.math.BlockPosition
import io.papermc.paper.math.Position
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.entity.Entity
import org.bukkit.util.BlockVector
import org.bukkit.util.Vector
import org.joml.Vector3i
import org.joml.Vector3ic

/** Returns the floored block position of this [Location]. */
val Location.blockPos: BlockPos get() = BlockPos.of(x, y, z)

/** Returns the floored block position of this [LocationData]. */
val LocationData.blockPos: BlockPos get() = BlockPos.of(posX, posY, posZ)

/** Returns the block position of this [Block]. */
val Block.blockPos: BlockPos get() = BlockPos(x, y, z)

/** Returns the floored block position of this [Entity]. */
val Entity.blockPos: BlockPos get() = location.blockPos

/** Returns the floored block position of this [Vector] (including [XVector] and [BlockVector]). */
val Vector.blockPos: BlockPos get() = BlockPos.of(x, y, z)

/** Returns the block position of this Paper [Position]. */
val Position.blockPos: BlockPos get() = BlockPos(blockX(), blockY(), blockZ())

/** Returns the unit offset vector of this [BlockFace] as a [BlockPos]. */
val BlockFace.blockPos: BlockPos get() = BlockPos(modX, modY, modZ)

/** Returns the block position of this JOML [Vector3ic] (including [Vector3i]). */
val Vector3ic.blockPos: BlockPos get() = BlockPos(x(), y(), z())

/** Converts this [BlockPos] to a Bukkit [Location] at its integer corner. */
fun BlockPos.toLocation(world: World? = null): Location =
    Location(world, x.toDouble(), y.toDouble(), z.toDouble())

/** Converts this [BlockPos] to a Bukkit [Location] at the block's center (`+0.5`). */
fun BlockPos.toCenterLocation(world: World? = null): Location =
    Location(world, centerX, centerY, centerZ)

/** Converts this [BlockPos] to a serializable [LocationData] at its integer corner. */
fun BlockPos.toLocationData(world: World? = null): LocationData =
    LocationData([x.toDouble(), y.toDouble(), z.toDouble(), 0.0, 0.0, 0.0]).apply { this.world = world }

/** Converts this [BlockPos] to a serializable [LocationData] at the block's center (`+0.5`). */
fun BlockPos.toCenterLocationData(world: World? = null): LocationData =
    LocationData([centerX, centerY, centerZ, 0.0, 0.0, 0.0]).apply { this.world = world }

/** Converts this [BlockPos] to a Bukkit [Vector] at its integer corner. */
fun BlockPos.toVector(): Vector = Vector(x.toDouble(), y.toDouble(), z.toDouble())

/** Converts this [BlockPos] to a Bukkit [Vector] at the block's center (`+0.5`). */
fun BlockPos.toCenterVector(): Vector = Vector(centerX, centerY, centerZ)

/** Converts this [BlockPos] to a Bukkit [BlockVector]. */
fun BlockPos.toBlockVector(): BlockVector = BlockVector(x.toDouble(), y.toDouble(), z.toDouble())

/** Converts this [BlockPos] to a Paper [BlockPosition]; throws [ArithmeticException] if outside `Int` range. */
fun BlockPos.toPaperPosition(): BlockPosition =
    Position.block(Math.toIntExact(x), Math.toIntExact(y), Math.toIntExact(z))

/** Converts this [BlockPos] to a JOML [Vector3i]; throws [ArithmeticException] if outside `Int` range. */
fun BlockPos.toJoml(): Vector3i = Vector3i(Math.toIntExact(x), Math.toIntExact(y), Math.toIntExact(z))

/** Returns the [Block] at this position in [world]; throws [ArithmeticException] if outside `Int` range. */
fun BlockPos.blockIn(world: World): Block =
    world.getBlockAt(Math.toIntExact(x), Math.toIntExact(y), Math.toIntExact(z))

/** Returns a new [BlockPos] shifted [distance] blocks along [face]. */
fun BlockPos.offset(face: BlockFace, distance: Long = 1L): BlockPos =
    BlockPos(x + face.modX * distance, y + face.modY * distance, z + face.modZ * distance)

/** Returns a new [BlockPos] shifted [distance] blocks along [face]. */
fun BlockPos.offset(face: BlockFace, distance: Int): BlockPos = offset(face, distance.toLong())
