package coffee.cypher.wledcontroller.ddp.connection

import java.awt.Color
import java.nio.ByteBuffer
import kotlin.experimental.or
import kotlin.math.roundToInt

interface DDPPacket {
    fun toByteArray(): ByteArray
    fun getBodyLength(): Int

    data class V1<T : PixelType>(
        val pixelType: T,
        val sequenceNumber: Byte,
        val isPush: Boolean,
        val body: List<Pixel<T>>,
        val offset: Int = 0,
    ) : DDPPacket {
        override fun toByteArray(): ByteArray {

            val bodyBytes = body.flatMap { it.getBytes() }.toByteArray()
            val buf = ByteBuffer.allocate(bodyBytes.size + 10)

            var flags = DDPFlags.VERSION_1

            if (isPush) {
                flags = flags or DDPFlags.PUSH
            }

            buf.put(flags)
            buf.put(sequenceNumber)
            val format = (pixelType.dataType.toInt() shl 3).toByte() or pixelType.pixelSize.id
            buf.put(format)

            buf.put(DDPFlags.DEFAULT)
            buf.putInt(offset)
            buf.putShort(bodyBytes.size.toShort())

            buf.put(bodyBytes)
            return buf.array()
        }

        override fun getBodyLength() = (body.size * pixelType.pixelSize.bytesPerPixel * pixelType.pixelCount).roundToInt()
    }
}

object DDPFlags {
    const val VERSION_1: Byte = 0x40
    const val PUSH: Byte = 0x01

    const val DEFAULT: Byte = 1
    const val CONTROL: Byte = -10 // 246
}


sealed interface PixelType {
    enum class PixelSize(val id: Byte, val bytesPerPixel: Double) {
        BITS_8(3, 1.0)
    }

    val dataType: Byte
    val pixelSize: PixelSize
    val pixelCount: Byte

    data object HSV : PixelType {
        override val dataType: Byte = 0b010
        override val pixelSize = PixelSize.BITS_8
        override val pixelCount: Byte = 3
    }

    data object RGB : PixelType {
        override val dataType: Byte = 0b001
        override val pixelSize = PixelSize.BITS_8
        override val pixelCount: Byte = 3
    }
}

sealed interface Pixel<T : PixelType> {
    fun getBytes(): List<Byte>

    companion object {
        fun fromColor(color: Color) = RGB(color.red.toUByte(), color.green.toUByte(), color.blue.toUByte())
    }

    data class RGB(
        val red: UByte,
        val green: UByte,
        val blue: UByte,
    ) : Pixel<PixelType.RGB> {
        override fun getBytes(): List<Byte> {
            return listOf(red.toByte(), green.toByte(), blue.toByte())
        }
    }

    data class HSV(
        val hue: Short,
        val saturation: Byte,
        val value: Byte,
    ) {
        init {
            require(hue in 0..360)
            require(saturation in 0..100)
            require(value in 0..100)
        }
    }
}