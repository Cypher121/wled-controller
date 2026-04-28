package coffee.cypher.wledcontroller

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.*
import coffee.cypher.wledcontroller.ddp.connection.DDPConnection
import coffee.cypher.wledcontroller.ddp.connection.send
import java.awt.Color
import java.net.InetAddress
import java.net.InetSocketAddress

@Composable
@Preview
fun App() {
    var text by remember { mutableStateOf("Hello, World!") }

    MaterialTheme {
        Button(onClick = {
            text = "Hello, Desktop!"
        }) {
            Text(text)
        }
    }
}

//fun main() = application {
//    Window(
//        onCloseRequest = ::exitApplication,
//        undecorated = true,
//    ) {
//        App()
//    }
//}

fun main() {
    DDPConnection(InetSocketAddress("wled-1.local", 4048)).use { connection ->
        val colors = listOf(
            Color(91, 206, 250),
            Color(245, 169, 184),
            Color(255, 255, 255),
            Color(245, 169, 184),
            Color(91, 206, 250),
        )

        val ledColors = List(119) {
            colors[it * colors.size / 119].darker()
        }

        var offset = 0

        while (true) {
            connection.send(ledColors.drop(offset) + ledColors.take(offset))

            offset = (offset + 1) % 119

            Thread.sleep(50)
        }
    }
}