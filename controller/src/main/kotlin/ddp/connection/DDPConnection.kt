package coffee.cypher.wledcontroller.ddp.connection

import java.awt.Color
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.time.Instant

private const val MAX_SEQUENCE_NUMBER = 15
private const val MAX_PIXELS_PER_PACKET = 480
private const val RATE_LIMIT_MILLIS = 10L

class DDPConnection(val address: InetSocketAddress, val rateLimit: Boolean = true) : AutoCloseable {
    private val socket = DatagramSocket()
    private var sequenceNumber = 1
    private var lastTransmittedAtInstant: Instant = Instant.EPOCH

    fun <T : PixelType> send(pixelType: T, pixels: List<Pixel<T>>) {
        if (pixels.isEmpty()) {
            return
        }

        if (rateLimit) {
            if (Instant.now() < lastTransmittedAtInstant.plusMillis(RATE_LIMIT_MILLIS)) {
                throw IllegalStateException("Transmitted a second set of packets within ${RATE_LIMIT_MILLIS}ms, set rateLimit=false to ignore")
            }

            lastTransmittedAtInstant = Instant.now()
        }

        var offset = 0

        val packets = pixels.windowed(size = MAX_PIXELS_PER_PACKET, step = MAX_PIXELS_PER_PACKET, partialWindows = true).map { p ->
            DDPPacket.V1(
                pixelType = pixelType,
                sequenceNumber = sequenceNumber.toByte(),
                isPush = false,
                body = p,
                offset = offset,
            ).also {
                sequenceNumber = (sequenceNumber % MAX_SEQUENCE_NUMBER) + 1
                offset += it.getBodyLength()
            }
        }

        val packetsToSend = packets.dropLast(1) + packets.last().copy(isPush = true)

        packetsToSend.forEach {
            val bytes = it.toByteArray()
            socket.send(DatagramPacket(bytes, bytes.size, address.address, address.port))
        }
    }

    override fun close() {
        socket.close()
    }
}

fun DDPConnection.send(colors: List<Color>) = send(PixelType.RGB, colors.map(Pixel.Companion::fromColor))