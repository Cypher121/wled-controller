package coffee.cypher.wledcontroller.ddp.device

import coffee.cypher.wledcontroller.ddp.connection.DDPConnection
import java.net.InetSocketAddress

sealed class DDPDevice(
    val address: InetSocketAddress
) {
    class Strip(val length: Int, address: InetSocketAddress) : DDPDevice(address)

    fun connect() = DDPConnection(address)
}
