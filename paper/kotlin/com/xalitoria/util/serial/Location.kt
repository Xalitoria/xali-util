package com.xalitoria.util.serial

import com.xalitoria.util.bukkit.placeholder.placeholderable
import com.xalitoria.util.message.Placeholderable
import kotlinx.serialization.*
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.World
import java.math.RoundingMode
import java.text.DecimalFormat
import kotlin.math.*

/** Converts this Bukkit [Location] into a serializable [LocationData]. */
val Location.xData: LocationData get() = LocationData(
    [x, y, z, direction.x, direction.y, direction.z],
).apply { world = this@xData.world }

/** Returns the position component of this [Location] as a serializable [XVector]. */
val Location.position: XVector get() = XVector(x, y, z)

/** Serializes a Bukkit [Location] as world UUID/name plus position and direction vectors. */
@OptIn(ExperimentalSerializationApi::class)
object LocationSerializer : KSerializer<Location> {
    override val descriptor: SerialDescriptor =
        buildClassSerialDescriptor("Location") {
            element<String>("world")
            element("position", VectorSerializer.descriptor)
            element("rotation", VectorSerializer.descriptor)
        }

    override fun serialize(encoder: Encoder, value: Location) {
        val c = encoder.beginStructure(descriptor)
        c.encodeNullableSerializableElement(descriptor, 0, UuidSerializer.nullable, value.world?.uid)
        c.encodeSerializableElement(descriptor, 1, VectorSerializer, value.position)
        c.encodeSerializableElement(descriptor, 2, VectorSerializer, value.direction)
        c.endStructure(descriptor)
    }

    override fun deserialize(decoder: Decoder): Location {
        val d = decoder.beginStructure(descriptor)
        var world: String? = null
        var position: XVector? = null
        var rotation: XVector? = null

        while (true) {
            when (val idx = d.decodeElementIndex(descriptor)) {
                0 -> world = d.decodeNullableSerializableElement(descriptor, 0, String.serializer().nullable)
                1 -> position = d.decodeSerializableElement(descriptor, 1, VectorSerializer)
                2 -> rotation = d.decodeSerializableElement(descriptor, 2, VectorSerializer)
                CompositeDecoder.DECODE_DONE -> break
                else -> error("Unexpected index: $idx")
            }
        }
        d.endStructure(descriptor)

        position ?: throw SerializationException("Position is null")
        return Location(
            world?.let { it.toUuidOrNull()?.let(Bukkit::getWorld) ?: Bukkit.getWorld(it) },
            position.x,
            position.y,
            position.z
        ).setDirection(rotation ?: XVector())
    }
}

/** A Bukkit [Location] serialized with [LocationSerializer]. */
typealias XLocation = @Serializable(with = LocationSerializer::class) Location

/**
 * Serializable position, direction vector, and world reference backing saved locations and `{pos_*}`/`{rot_*}`
 * placeholders.
 */
@Serializable
data class LocationData(
    val coordinates: DoubleArray = DoubleArray(6),
    @SerialName("world-id")
    var worldId: UniqueId? = null,
) : Placeholderable {

    /** Cached world name, updated whenever [world] resolves or is assigned. */
    @SerialName("world-name")
    var worldName: String? = null
        private set

    /** X position coordinate. */
    var posX: Double
        get() = coordinates[0]
        set(v) { coordinates[0] = v }

    /** Y position coordinate. */
    var posY: Double
        get() = coordinates[1]
        set(v) { coordinates[1] = v }

    /** Z position coordinate. */
    var posZ: Double
        get() = coordinates[2]
        set(v) { coordinates[2] = v }

    /** X component of the look direction vector. */
    var rotX: Float
        get() = coordinates[3].toFloat()
        set(v) { coordinates[3] = v.toDouble() }

    /** Y component of the look direction vector. */
    var rotY: Float
        get() = coordinates[4].toFloat()
        set(v) { coordinates[4] = v.toDouble() }

    /** Z component of the look direction vector. */
    var rotZ: Float
        get() = coordinates[5].toFloat()
        set(v) { coordinates[5] = v.toDouble() }

    /** Position vector (`[posX, posY, posZ]`). */
    var position: XVector
        get() = XVector(posX, posY, posZ)
        set(v) { posX = v.x; posY = v.y; posZ = v.z }

    /** Direction vector (`[rotX, rotY, rotZ]`). */
    var rotation: XVector
        get() = XVector(rotX, rotY, rotZ)
        set(v) { rotX = v.x.toFloat(); rotY = v.y.toFloat(); rotZ = v.z.toFloat() }

    /** Resolves the live Bukkit [World] by [worldId] or [worldName], refreshing both identifiers when found. */
    var world: World?
        get() {
            val result = worldId?.let { Bukkit.getWorld(it) } ?: worldName?.let { Bukkit.getWorld(it) }
            if (result != null) {
                worldId = result.uid
                worldName = result.name
            }
            return result
        }
        set(v) {
            worldId = v?.uid
            worldName = v?.name ?: worldName
        }

    /** Look pitch in degrees, derived from and written back to the direction vector. */
    var pitch: Float
        get() {
            if (rotX == 0.0F && rotZ == 0.0F) return if (rotY > 0) -90F else 90F
            return atan(-rotY.div(sqrt(rotX * rotX + rotZ * rotZ))).times(RADIANS_TO_DEGREES).toFloat()
        }
        set(v) = setDirection(pitchDeg = v)

    /** Look yaw in degrees, derived from and written back to the direction vector. */
    var yaw: Float
        get() {
            val twoPI = 2 * Math.PI
            return atan2(-rotX, rotZ).plus(twoPI).mod(twoPI).times(RADIANS_TO_DEGREES).toFloat()
        }
        set(v) = setDirection(yawDeg = v)

    /** Rebuilds the direction vector from [yawDeg]/[pitchDeg] together, since neither angle alone determines it. */
    private fun setDirection(yawDeg: Float = yaw, pitchDeg: Float = pitch) {
        val yawRad = yawDeg.div(RADIANS_TO_DEGREES)
        val pitchRad = pitchDeg.div(RADIANS_TO_DEGREES)
        val xz = cos(pitchRad)
        rotX = -sin(yawRad).times(xz).toFloat()
        rotY = -sin(pitchRad).toFloat()
        rotZ = cos(yawRad).times(xz).toFloat()
    }

    /** Converts between this data holder and a Bukkit [Location]. */
    var location: XLocation
        get() = XLocation(world, posX, posY, posZ).setDirection(XVector(rotX, rotY, rotZ))
        set(v) {
            world = v.world
            position = v.position
            rotation = v.direction
        }

    override fun setPlaceholders(message: String, prefix: String): String {
        if ('{' !in message) return message
        var out = com.xalitoria.util.bukkit.placeholder.PlayerValues.fill(message, prefix) { _, raw ->
            when (raw) {
                "pos_x", "position_x" -> posX.formatCoord()
                "pos_y", "position_y" -> posY.formatCoord()
                "pos_z", "position_z" -> posZ.formatCoord()
                "rot_x", "rotation_x" -> rotX.formatCoord()
                "rot_y", "rotation_y" -> rotY.formatCoord()
                "rot_z", "rotation_z" -> rotZ.formatCoord()
                else -> null
            }
        }
        if (out.contains("{$prefix")) {
            out = world?.placeholderable?.setPlaceholders(out, prefix) ?: out
        }
        return out
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as LocationData
        if (worldId != other.worldId) return false
        if (!coordinates.contentEquals(other.coordinates)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = worldId.hashCode()
        result = 31 * result + coordinates.contentHashCode()
        return result
    }

    override fun toString(): String =
        "LocationData(" +
            "world=World(" +
                "uuid=$worldId, " +
                "name=${world?.name}" +
            "), " +
            "position=Vector$position, " +
            "rotation=Vector$rotation" +
        ")"

    companion object {
        private const val RADIANS_TO_DEGREES = 57.29577951308232
        private val threadFormat = ThreadLocal.withInitial {
            DecimalFormat("#.###").apply { roundingMode = RoundingMode.HALF_UP }
        }
        /** Legacy decimal formatter retained for binary compatibility; prefer [formatCoord]. */
        @Transient
        var df3 = DecimalFormat("#.###").apply { roundingMode = RoundingMode.HALF_UP }

        /** Formats this coordinate to at most three decimal places using [RoundingMode.HALF_UP]. */
        fun Double.formatCoord(): String = threadFormat.get().format(this)

        /** Formats this coordinate to at most three decimal places using [RoundingMode.HALF_UP]. */
        fun Float.formatCoord(): String = threadFormat.get().format(this)
    }
}
