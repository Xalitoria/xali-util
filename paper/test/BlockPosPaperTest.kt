@file:Suppress("UnstableApiUsage")

import com.xalitoria.util.paper.serial.LocationData
import com.xalitoria.util.paper.serial.XVector
import com.xalitoria.util.paper.serial.blockPos
import com.xalitoria.util.paper.serial.offset
import com.xalitoria.util.paper.serial.toBlockVector
import com.xalitoria.util.paper.serial.toCenterLocation
import com.xalitoria.util.paper.serial.toCenterLocationData
import com.xalitoria.util.paper.serial.toCenterVector
import com.xalitoria.util.paper.serial.toJoml
import com.xalitoria.util.paper.serial.toLocation
import com.xalitoria.util.paper.serial.toLocationData
import com.xalitoria.util.paper.serial.toPaperPosition
import com.xalitoria.util.paper.serial.toVector
import com.xalitoria.util.serial.BlockPos
import io.papermc.paper.math.Position
import org.bukkit.Location
import org.bukkit.block.BlockFace
import org.bukkit.util.BlockVector
import org.joml.Vector3i
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BlockPosPaperTest {
    @Test
    fun `converts BlockPos to and from Location, LocationData, vectors, Paper Position, BlockFace, and JOML`() {
        val pos = BlockPos(-3, 64, 12)

        val loc = pos.toLocation()
        assertEquals(Location(null, -3.0, 64.0, 12.0), loc)
        assertEquals(pos, loc.blockPos)
        assertEquals(pos, Location(null, -2.1, 64.9, 12.4).blockPos)

        val centerLoc = pos.toCenterLocation()
        assertEquals(Location(null, -2.5, 64.5, 12.5), centerLoc)
        assertEquals(pos, centerLoc.blockPos)

        val data = pos.toLocationData()
        assertEquals(-3.0, data.posX)
        assertEquals(64.0, data.posY)
        assertEquals(12.0, data.posZ)
        assertEquals(pos, data.blockPos)
        assertEquals(pos, LocationData([-2.2, 64.8, 12.1, 0.0, 0.0, 0.0]).blockPos)

        val centerData = pos.toCenterLocationData()
        assertEquals(-2.5, centerData.posX)
        assertEquals(64.5, centerData.posY)
        assertEquals(12.5, centerData.posZ)
        assertEquals(pos, centerData.blockPos)

        val vec = pos.toVector()
        assertEquals(XVector(-3, 64, 12), vec)
        assertEquals(pos, vec.blockPos)
        assertEquals(pos, XVector(-2.1, 64.9, 12.9).blockPos)

        val centerVec = pos.toCenterVector()
        assertEquals(XVector(-2.5, 64.5, 12.5), centerVec)
        assertEquals(pos, centerVec.blockPos)

        val bv = pos.toBlockVector()
        assertEquals(BlockVector(-3, 64, 12), bv)
        assertEquals(pos, bv.blockPos)

        val paperPos = pos.toPaperPosition()
        assertEquals(Position.block(-3, 64, 12), paperPos)
        assertEquals(pos, paperPos.blockPos)
        assertEquals(pos, Position.fine(-2.2, 64.8, 12.9).blockPos)

        val joml = pos.toJoml()
        assertEquals(Vector3i(-3, 64, 12), joml)
        assertEquals(pos, joml.blockPos)

        assertEquals(BlockPos(0, 1, 0), BlockFace.UP.blockPos)
        assertEquals(BlockPos(-3, 66, 12), pos.offset(BlockFace.UP, 2))
        assertEquals(BlockPos(-3, 65, 12), pos.offset(BlockFace.UP))
    }

    @Test
    fun `preserves Long coordinates across Double-backed types and rejects Int overflow on Int-backed targets`() {
        val huge = BlockPos(3_000_000_000L, 64L, -3_000_000_000L)
        assertEquals(huge, huge.toLocation().blockPos)
        assertEquals(huge, huge.toLocationData().blockPos)
        assertEquals(huge, huge.toVector().blockPos)
        assertEquals(huge, huge.toBlockVector().blockPos)
        assertEquals(BlockPos(3_000_000_000L, 64L, 0L), BlockPos(0L, 64L, 0L).offset(BlockFace.EAST, 3_000_000_000L))

        assertFailsWith<ArithmeticException> { huge.toPaperPosition() }
        assertFailsWith<ArithmeticException> { huge.toJoml() }
    }
}
