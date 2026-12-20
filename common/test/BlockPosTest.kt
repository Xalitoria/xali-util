import com.xalitoria.util.serial.BlockPos
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockPosTest {
    @Test
    fun `floors floating-point coordinates and computes chunk and center values`() {
        val pos = BlockPos.of(-0.1, 64.9, -16.1)
        assertEquals(BlockPos(-1, 64, -17), pos)
        assertEquals(-1L, pos.chunkX)
        assertEquals(-2L, pos.chunkZ)
        assertEquals(-0.5, pos.centerX)
        assertEquals(64.5, pos.centerY)
        assertEquals(-16.5, pos.centerZ)
    }

    @Test
    fun `supports 64-bit coordinates beyond Int range, offsets, arithmetic, and distances`() {
        val a = BlockPos(10, 64, -5)
        val b = a.offset(2, -4, 5)
        assertEquals(BlockPos(12L, 60L, 0L), b)
        assertEquals(BlockPos(22L, 124L, -5L), a + b)
        assertEquals(BlockPos(-2L, 4L, -5L), a - b)
        assertEquals(BlockPos(-10L, -64L, 5L), -a)
        assertEquals(11L, a.manhattanDistance(b))
        assertEquals(45L, a.distanceSquared(b))

        val huge = BlockPos.of(3_000_000_000.75, 64.0, -3_000_000_000.25)
        assertEquals(BlockPos(3_000_000_000L, 64L, -3_000_000_001L), huge)
        assertEquals(187_500_000L, huge.chunkX)
        assertEquals(-187_500_001L, huge.chunkZ)
        assertEquals(10_000_000_000L, BlockPos.ZERO.distanceSquared(BlockPos(100_000L, 0L, 0L)))
    }

    @Test
    fun `round-trips 64-bit coordinates through kotlinx serialization`() {
        val pos = BlockPos(-3_000_000_000L, 128L, 3_000_000_999L)
        val json = Json.encodeToString(pos)
        assertEquals(pos, Json.decodeFromString<BlockPos>(json))
    }
}
